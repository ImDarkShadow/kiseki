package com.kiseki.app.ui.viewmodel

import android.app.Application
import android.content.Context
import android.database.Cursor
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kiseki.app.data.backup.ExportImportService
import com.kiseki.app.data.crypto.CryptoEngine
import com.kiseki.app.data.crypto.SessionKeyHolder
import com.kiseki.app.data.db.DatabaseManager
import com.kiseki.app.data.repository.DailySummaryRepository
import com.kiseki.app.data.repository.JournalRepository
import com.kiseki.app.data.repository.MediaRepository
import com.kiseki.app.data.repository.MoodRepository
import com.kiseki.app.data.storage.VaultStorage
import com.kiseki.app.domain.model.Constants
import com.kiseki.app.domain.model.Constants.DiaryFont
import com.kiseki.app.domain.model.VaultMeta
import com.kiseki.app.ui.components.DecryptedBitmapCache
import com.kiseki.app.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.zetetic.database.sqlcipher.SQLiteDatabase
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

class WrongPasswordException : Exception("Incorrect master password")

class VaultViewModel(application: Application) : AndroidViewModel(application) {

    val storage = VaultStorage(application)
    val sessionKeyHolder = SessionKeyHolder()
    val dbManager = DatabaseManager(application, storage)

    val journalRepo = JournalRepository(dbManager)
    val moodRepo = MoodRepository(dbManager)
    val summaryRepo = DailySummaryRepository(dbManager)
    val mediaRepo = MediaRepository(dbManager)
    val exportImportService = ExportImportService(
        context = application,
        dbManager = dbManager,
        storage = storage,
        sessionKeyHolder = sessionKeyHolder,
        summaryRepo = summaryRepo,
        journalRepo = journalRepo
    )

    private val _vaultExists = MutableStateFlow<Boolean?>(null)
    val vaultExists: StateFlow<Boolean?> = _vaultExists.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _sessionLockMs = MutableStateFlow<Long?>(Constants.DEFAULT_SESSION_LOCK_MS)
    val sessionLockMs: StateFlow<Long?> = _sessionLockMs.asStateFlow()

    private val _diaryFont = MutableStateFlow(DiaryFont.SANS)
    val diaryFont: StateFlow<DiaryFont> = _diaryFont.asStateFlow()

    private val _themeMode = MutableStateFlow(Constants.ThemeMode.SYSTEM)
    val themeMode: StateFlow<Constants.ThemeMode> = _themeMode.asStateFlow()

    // Kept strictly in memory so private search queries never touch plaintext disk storage
    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    // Incremented on vault mutations (save, delete, mood change, backup restore) so active screens refresh cleanly
    private val _vaultDataVersion = MutableStateFlow(0)
    val vaultDataVersion: StateFlow<Int> = _vaultDataVersion.asStateFlow()

    fun notifyVaultDataChanged() {
        _vaultDataVersion.value += 1
    }

    fun addRecentSearch(term: String) {
        val clean = term.trim()
        if (clean.length < 2) return
        _recentSearches.value = (listOf(clean) + _recentSearches.value.filterNot {
            it.equals(clean, ignoreCase = true)
        }).take(6)
    }

    fun clearRecentSearches() {
        _recentSearches.value = emptyList()
    }

    private val prefs = application.getSharedPreferences("kiseki_settings", Context.MODE_PRIVATE)
    @Volatile
    private var backgroundTimestamp: Long? = null
    @Volatile
    private var suppressNextBackgroundLock = false

    fun ignoreNextBackgroundLock() {
        suppressNextBackgroundLock = true
    }

    init {
        checkVaultExists()
        loadLocalSettings()
    }

    private fun checkVaultExists() {
        viewModelScope.launch(Dispatchers.IO) {
            _vaultExists.value = storage.vaultExists()
        }
    }

    private fun loadLocalSettings() {
        val fontStr = prefs.getString("diary_font", DiaryFont.SANS.id)
        _diaryFont.value = DiaryFont.fromId(fontStr)

        val themeStr = prefs.getString("theme_mode", Constants.ThemeMode.SYSTEM.id)
        _themeMode.value = Constants.ThemeMode.fromId(themeStr)

        val timeoutVal = if (prefs.contains("session_lock_timeout")) {
            val t = prefs.getLong("session_lock_timeout", Constants.DEFAULT_SESSION_LOCK_MS)
            if (t < 0L) null else t
        } else {
            Constants.DEFAULT_SESSION_LOCK_MS
        }
        _sessionLockMs.value = timeoutVal
    }

    fun setDiaryFont(font: DiaryFont) {
        _diaryFont.value = font
        prefs.edit().putString("diary_font", font.id).apply()
        if (dbManager.isOpen) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    dbManager.getDb().execSQL(
                        "INSERT OR REPLACE INTO vault_settings (key, value, updatedAt) VALUES ('diaryFont', ?, datetime('now'));",
                        arrayOf("\"${font.id}\"")
                    )
                } catch (_: Exception) {}
            }
        }
    }

    fun setThemeMode(mode: Constants.ThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString("theme_mode", mode.id).apply()
    }

    fun setSessionLockTimeout(timeoutMs: Long?) {
        _sessionLockMs.value = timeoutMs
        val editor = prefs.edit()
        if (timeoutMs != null) {
            editor.putLong("session_lock_timeout", timeoutMs)
        } else {
            editor.putLong("session_lock_timeout", -1L)
        }
        editor.apply()

        if (dbManager.isOpen) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    dbManager.getDb().execSQL(
                        "INSERT OR REPLACE INTO vault_settings (key, value, updatedAt) VALUES ('sessionLockTimeoutMs', ?, datetime('now'));",
                        arrayOf(timeoutMs?.toString() ?: "null")
                    )
                } catch (_: Exception) {}
            }
        }
    }

    suspend fun createVault(password: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            storage.initialize()

            val salt = CryptoEngine.randomBytes(Constants.ARGON2_SALT_LEN_BYTES)
            val saltHex = CryptoEngine.bytesToHex(salt)
            val masterKey = CryptoEngine.argon2id(
                password = password,
                salt = salt,
                memoryCostKB = Constants.ARGON2_MEMORY_KB,
                timeCost = Constants.ARGON2_TIME_COST,
                parallelism = Constants.ARGON2_PARALLELISM,
                outputLengthBytes = Constants.ARGON2_KEY_LEN_BYTES
            )

            dbManager.open(masterKey)

            val vaultId = UUID.randomUUID().toString()
            val now = DateUtils.nowISO()

            val appVer = try {
                val ctx = getApplication<Application>()
                ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "0.1.0"
            } catch (_: Exception) {
                "0.1.0"
            }
            val metaJson = JSONObject().apply {
                put("vaultVersion", 1)
                put("appVersion", appVer)
                put("vaultId", vaultId)
                put("createdAt", now)
                put("kdf", JSONObject().apply {
                    put("algorithm", "argon2id")
                    put("version", 19)
                    put("memoryCost", Constants.ARGON2_MEMORY_KB)
                    put("timeCost", Constants.ARGON2_TIME_COST)
                    put("parallelism", Constants.ARGON2_PARALLELISM)
                    put("saltHex", saltHex)
                })
                put("dbCipher", JSONObject().apply {
                    put("algorithm", "sqlcipher-aes-256-cbc")
                    put("hmac", "sha512")
                })
                put("mediaEncryption", JSONObject().apply {
                    put("algorithm", "aes-256-cbc-hmac-sha256")
                    put("keySource", "master-key")
                })
            }

            storage.metaFile.writeText(metaJson.toString(2), Charsets.UTF_8)
            sessionKeyHolder.setSession(masterKey, vaultId)

            _isUnlocked.value = true
            _vaultExists.value = true
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun unlockVault(password: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!storage.metaFile.exists()) {
                return@withContext Result.failure(Exception("Vault metadata file not found"))
            }

            val metaRaw = storage.metaFile.readText(Charsets.UTF_8)
            val metaJson = JSONObject(metaRaw)
            val kdfJson = metaJson.getJSONObject("kdf")

            val saltHex = kdfJson.getString("saltHex")
            val memoryCost = kdfJson.optInt("memoryCost", Constants.ARGON2_MEMORY_KB)
            val timeCost = kdfJson.optInt("timeCost", Constants.ARGON2_TIME_COST)
            val parallelism = kdfJson.optInt("parallelism", Constants.ARGON2_PARALLELISM)
            val vaultId = metaJson.getString("vaultId")

            val salt = CryptoEngine.hexToBytes(saltHex)
            val masterKey = CryptoEngine.argon2id(
                password = password,
                salt = salt,
                memoryCostKB = memoryCost,
                timeCost = timeCost,
                parallelism = parallelism,
                outputLengthBytes = Constants.ARGON2_KEY_LEN_BYTES
            )

            try {
                dbManager.open(masterKey)
                // Test decrypting with a test query
                val cursor = dbManager.getDb().rawQuery("SELECT count(*) FROM sqlite_master;", null)
                cursor.close()
            } catch (e: Exception) {
                dbManager.close()
                masterKey.fill(0)
                return@withContext Result.failure(WrongPasswordException())
            }

            sessionKeyHolder.setSession(masterKey, vaultId)
            loadDbSettings()

            _isUnlocked.value = true
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifyMasterPassword(password: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val activeKey = sessionKeyHolder.masterKeyOrNull() ?: return@withContext false
            if (!storage.metaFile.exists()) return@withContext false

            val metaJson = JSONObject(storage.metaFile.readText(Charsets.UTF_8))
            val kdfJson = metaJson.getJSONObject("kdf")
            val salt = CryptoEngine.hexToBytes(kdfJson.getString("saltHex"))
            val memoryCost = kdfJson.optInt("memoryCost", Constants.ARGON2_MEMORY_KB)
            val timeCost = kdfJson.optInt("timeCost", Constants.ARGON2_TIME_COST)
            val parallelism = kdfJson.optInt("parallelism", Constants.ARGON2_PARALLELISM)

            val candidate = CryptoEngine.argon2id(
                password = password,
                salt = salt,
                memoryCostKB = memoryCost,
                timeCost = timeCost,
                parallelism = parallelism,
                outputLengthBytes = Constants.ARGON2_KEY_LEN_BYTES
            )
            try {
                MessageDigest.isEqual(candidate, activeKey)
            } finally {
                candidate.fill(0)
            }
        } catch (_: Exception) {
            false
        }
    }

    fun lockVault() {
        backgroundTimestamp = null
        suppressNextBackgroundLock = false
        sessionKeyHolder.clearSession()
        dbManager.close()
        storage.clearTempCache()
        DecryptedBitmapCache.clear()
        _recentSearches.value = emptyList()
        _isUnlocked.value = false
    }

    private fun loadDbSettings() {
        try {
            val cursor = dbManager.getDb().rawQuery("SELECT key, value FROM vault_settings;", null)
            cursor.use {
                while (it.moveToNext()) {
                    val key = it.getString(0)
                    val rawVal = it.getString(1)
                    if (key == "sessionLockTimeoutMs") {
                        val parsed = rawVal.replace("\"", "").toLongOrNull()
                        _sessionLockMs.value = parsed
                    } else if (key == "diaryFont") {
                        val parsed = rawVal.replace("\"", "")
                        _diaryFont.value = DiaryFont.fromId(parsed)
                    }
                }
            }
        } catch (_: Exception) {}
    }

    fun onAppBackgrounded() {
        if (_isUnlocked.value && !suppressNextBackgroundLock) {
            backgroundTimestamp = System.currentTimeMillis()
        }
    }

    fun onAppForegrounded() {
        suppressNextBackgroundLock = false
        val bgTime = backgroundTimestamp
        backgroundTimestamp = null
        if (bgTime != null && _isUnlocked.value) {
            val timeout = _sessionLockMs.value
            if (timeout != null) {
                val elapsed = System.currentTimeMillis() - bgTime
                if (elapsed >= timeout) {
                    lockVault()
                }
            }
        }
    }
}
