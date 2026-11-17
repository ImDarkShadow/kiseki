package com.kiseki.app.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import com.kiseki.app.data.crypto.BiometricLockManager
import com.kiseki.app.data.crypto.BiometricStatus
import com.kiseki.app.domain.model.Constants
import com.kiseki.app.domain.model.Constants.ThemeMode
import com.kiseki.app.domain.model.VaultStats
import com.kiseki.app.ui.components.KisekiCard
import com.kiseki.app.ui.components.KisekiSectionHeader
import com.kiseki.app.ui.theme.getDiaryTextStyle
import com.kiseki.app.ui.viewmodel.VaultViewModel
import com.kiseki.app.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@Composable
fun SettingsScreen(
    viewModel: VaultViewModel,
    onLockVault: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val currentThemeMode by viewModel.themeMode.collectAsState()
    val currentFont by viewModel.diaryFont.collectAsState()
    val sessionTimeoutMs by viewModel.sessionLockMs.collectAsState()

    var biometricStatus by remember { mutableStateOf<BiometricStatus?>(null) }
    var vaultStats by remember { mutableStateOf<VaultStats?>(null) }

    // Dialog state
    var showThemeDialog by remember { mutableStateOf(false) }
    var showTimeoutDialog by remember { mutableStateOf(false) }
    var showFontDialog by remember { mutableStateOf(false) }
    var showLockConfirmDialog by remember { mutableStateOf(false) }

    // Biometric enrollment modal
    var showBioPasswordDialog by remember { mutableStateOf(false) }
    var bioPasswordInput by remember { mutableStateOf("") }
    var bioError by remember { mutableStateOf<String?>(null) }
    var isBioLoading by remember { mutableStateOf(false) }

    // Export states
    var showExportDialog by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var exportPasswordInput by remember { mutableStateOf("") }

    // Import states
    var showImportPasswordDialog by remember { mutableStateOf(false) }
    var pendingImportFile by remember { mutableStateOf<File?>(null) }
    var importPasswordInput by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }
    var isImporting by remember { mutableStateOf(false) }

    fun refreshStats() {
        biometricStatus = BiometricLockManager.canAuthenticate(context)
        coroutineScope.launch(Dispatchers.IO) {
            val stats = viewModel.summaryRepo.getVaultStats(DateUtils.todayLocalDate())
            withContext(Dispatchers.Main) {
                vaultStats = stats
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshStats()
    }

    fun shareExportedFile(file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Vault"))
    }

    fun executeImport(file: File, pass: String?) {
        isImporting = true
        importError = null
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val res = viewModel.exportImportService.importBackup(file, pass)
                withContext(Dispatchers.Main) {
                    isImporting = false
                    showImportPasswordDialog = false
                    pendingImportFile = null
                    importPasswordInput = ""
                    Toast.makeText(
                        context,
                        "Import successful! ${res.entriesImported} entries restored.",
                        Toast.LENGTH_LONG
                    ).show()
                    refreshStats()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    isImporting = false
                    importError = e.message ?: "Incorrect password or corrupt file"
                }
            }
        }
    }

    // SAF Import Launcher
    val importDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val tempFile = File(context.cacheDir, "import_temp_${System.currentTimeMillis()}")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(tempFile).use { output ->
                            input.copyTo(output)
                        }
                    }

                    val inspect = viewModel.exportImportService.inspectBackup(tempFile)
                    withContext(Dispatchers.Main) {
                        pendingImportFile = tempFile
                        if (inspect.isEncrypted) {
                            showImportPasswordDialog = true
                        } else {
                            executeImport(tempFile, null)
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Failed to read file: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SETTINGS",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        letterSpacing = 2.sp
                    )
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // APPEARANCE & THEME SECTION
            KisekiSectionHeader(title = "APPEARANCE & THEME")
            KisekiCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SettingsItemRow(
                        label = "App Theme",
                        value = currentThemeMode.label,
                        icon = Icons.Default.DarkMode,
                        onClick = { showThemeDialog = true }
                    )
                    SettingsDivider()
                    SettingsItemRow(
                        label = "Diary Font",
                        value = currentFont.label,
                        icon = Icons.Default.FontDownload,
                        onClick = { showFontDialog = true }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // SECURITY SECTION
            KisekiSectionHeader(title = "SECURITY")
            KisekiCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SettingsItemRow(
                        label = "Fingerprint / TEE Lock",
                        value = when {
                            biometricStatus == null -> "Checking..."
                            !biometricStatus!!.isAvailable -> "Not Available"
                            !biometricStatus!!.isEnrolled -> "Not Enrolled"
                            biometricStatus!!.enabledInApp -> "Enabled (TEE)"
                            else -> "Disabled"
                        },
                        icon = Icons.Default.Security,
                        onClick = {
                            val status = biometricStatus ?: return@SettingsItemRow
                            if (!status.isAvailable) {
                                Toast.makeText(context, "Biometric hardware is not available on this device", Toast.LENGTH_SHORT).show()
                                return@SettingsItemRow
                            }
                            if (!status.isEnrolled) {
                                Toast.makeText(context, "Please enroll a fingerprint in Android Settings", Toast.LENGTH_SHORT).show()
                                return@SettingsItemRow
                            }
                            if (status.enabledInApp) {
                                BiometricLockManager.disableBiometric(context)
                                biometricStatus = BiometricLockManager.canAuthenticate(context)
                                Toast.makeText(context, "Fingerprint lock disabled", Toast.LENGTH_SHORT).show()
                            } else {
                                bioPasswordInput = ""
                                bioError = null
                                showBioPasswordDialog = true
                            }
                        }
                    )
                    SettingsDivider()
                    val currentTimeoutLabel = Constants.SESSION_LOCK_OPTIONS.find { it.timeoutMs == sessionTimeoutMs }?.label
                        ?: "5 minutes (Default)"
                    SettingsItemRow(
                        label = "Session Timeout",
                        value = currentTimeoutLabel,
                        icon = Icons.Default.Lock,
                        onClick = { showTimeoutDialog = true }
                    )
                    SettingsDivider()
                    SettingsItemRow(
                        label = "Lock Vault Now",
                        isDanger = true,
                        icon = Icons.Default.Shield,
                        onClick = { showLockConfirmDialog = true }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // VAULT STATS SECTION
            KisekiSectionHeader(title = "VAULT STATISTICS")
            KisekiCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SettingsInfoRow(label = "Encryption", value = "AES-256 + Argon2id")
                    SettingsDivider()
                    SettingsInfoRow(label = "Storage", value = "On-Device Zero-Knowledge")
                    SettingsDivider()
                    SettingsInfoRow(label = "Total Entries", value = (vaultStats?.totalEntries ?: 0).toString())
                    SettingsDivider()
                    SettingsInfoRow(label = "Words Written", value = (vaultStats?.totalWords ?: 0).toString())
                    SettingsDivider()
                    val longestStreak = vaultStats?.longestStreak ?: 0
                SettingsInfoRow(
                    label = "Longest Streak",
                    value = "$longestStreak ${if (longestStreak == 1) "day" else "days"}"
                )
                    SettingsDivider()
                    SettingsInfoRow(label = "Version", value = "1.0.0 (Native)")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // DATA & BACKUP SECTION
            KisekiSectionHeader(title = "DATA & BACKUP")
            KisekiCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SettingsItemRow(
                        label = "Export Encrypted Vault (.kvault)",
                        icon = Icons.Default.Storage,
                        onClick = { showExportDialog = true }
                    )
                    SettingsDivider()
                    SettingsItemRow(
                        label = "Export as Markdown (.md)",
                        icon = Icons.Default.Upload,
                        onClick = {
                            coroutineScope.launch(Dispatchers.IO) {
                                val file = viewModel.exportImportService.exportMarkdown()
                                withContext(Dispatchers.Main) {
                                    shareExportedFile(file, "text/markdown")
                                }
                            }
                        }
                    )
                    SettingsDivider()
                    SettingsItemRow(
                        label = "Export as Plain JSON (.json)",
                        icon = Icons.Default.Upload,
                        onClick = {
                            coroutineScope.launch(Dispatchers.IO) {
                                val file = viewModel.exportImportService.exportJson()
                                withContext(Dispatchers.Main) {
                                    shareExportedFile(file, "application/json")
                                }
                            }
                        }
                    )
                    SettingsDivider()
                    SettingsItemRow(
                        label = "Import Backup",
                        icon = Icons.Default.Storage,
                        onClick = {
                            importDocLauncher.launch(arrayOf("*/*"))
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ABOUT SECTION
            KisekiSectionHeader(title = "ABOUT")
            KisekiCard(modifier = Modifier.fillMaxWidth()) {
                SettingsItemRow(
                    label = "GitHub Repository",
                    isExternal = true,
                    onClick = {
                        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/prasandutta/LifeVault"))
                        context.startActivity(browserIntent)
                    }
                )
            }

            Spacer(modifier = Modifier.height(36.dp))

            // Wordmark
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "軌跡",
                    style = MaterialTheme.typography.displaySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Kiseki · Offline Encrypted Journal",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.outline
                    )
                )
            }

            Spacer(modifier = Modifier.height(80.dp))
        }
    }

    // Theme Mode Dialog
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Choose Theme", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        val isSelected = mode == currentThemeMode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setThemeMode(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    viewModel.setThemeMode(mode)
                                    showThemeDialog = false
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.onSurface)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("Done", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        )
    }

    // Lock Confirm Alert
    if (showLockConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLockConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Lock Vault?", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
            text = { Text("You will need your master password or fingerprint to unlock your memories.", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    showLockConfirmDialog = false
                    viewModel.lockVault()
                    onLockVault()
                }) {
                    Text("Lock Now", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLockConfirmDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    // Session Lock Timeout Dialog
    if (showTimeoutDialog) {
        AlertDialog(
            onDismissRequest = { showTimeoutDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Session Lock Timeout", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
            text = {
                Column {
                    Constants.SESSION_LOCK_OPTIONS.forEach { opt ->
                        val isSelected = opt.timeoutMs == sessionTimeoutMs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setSessionLockTimeout(opt.timeoutMs)
                                    showTimeoutDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    viewModel.setSessionLockTimeout(opt.timeoutMs)
                                    showTimeoutDialog = false
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.onSurface)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = opt.label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimeoutDialog = false }) {
                    Text("Done", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        )
    }

    // Diary Font Dialog
    if (showFontDialog) {
        AlertDialog(
            onDismissRequest = { showFontDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Diary Font", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
            text = {
                Column {
                    Constants.DiaryFont.entries.forEach { font ->
                        val isSelected = font == currentFont
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setDiaryFont(font)
                                    showFontDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    viewModel.setDiaryFont(font)
                                    showFontDialog = false
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.onSurface)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = font.label,
                                style = getDiaryTextStyle(font).copy(
                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 15.sp
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFontDialog = false }) {
                    Text("Done", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        )
    }

    // Biometric Enrollment Password Dialog
    if (showBioPasswordDialog) {
        val activity = context as? FragmentActivity
        AlertDialog(
            onDismissRequest = { if (!isBioLoading) showBioPasswordDialog = false },
            title = { Text("Enable Fingerprint Lock") },
            text = {
                Column {
                    Text(
                        text = "Enter your master password to authorize hardware Android Keystore (TEE) key generation.",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = bioPasswordInput,
                        onValueChange = { bioPasswordInput = it },
                        placeholder = { Text("Master Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (bioError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = bioError!!,
                            style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.error)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (bioPasswordInput.isBlank()) {
                            bioError = "Password cannot be empty"
                            return@TextButton
                        }
                        if (activity != null) {
                            isBioLoading = true
                            bioError = null
                            BiometricLockManager.enableBiometric(
                                activity = activity,
                                masterPassword = bioPasswordInput,
                                onSuccess = {
                                    isBioLoading = false
                                    showBioPasswordDialog = false
                                    biometricStatus = BiometricLockManager.canAuthenticate(context)
                                    Toast.makeText(context, "Fingerprint lock enabled!", Toast.LENGTH_SHORT).show()
                                },
                                onError = { err ->
                                    isBioLoading = false
                                    bioError = err
                                }
                            )
                        }
                    },
                    enabled = !isBioLoading
                ) {
                    if (isBioLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp))
                    } else {
                        Text("Authorize")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBioPasswordDialog = false },
                    enabled = !isBioLoading
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Export Dialog
    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { if (!isExporting) showExportDialog = false },
            title = { Text("Export Encrypted Vault") },
            text = {
                Column {
                    Text(
                        text = "Your entire vault including memories, moods, and photos will be encrypted with Argon2id + AES-256.\n\nOptional: Enter a custom password for this backup, or leave blank to use your master key.",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = exportPasswordInput,
                        onValueChange = { exportPasswordInput = it },
                        placeholder = { Text("Custom backup password (optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        isExporting = true
                        coroutineScope.launch(Dispatchers.IO) {
                            try {
                                val pass = exportPasswordInput.trim().ifEmpty { null }
                                val file = viewModel.exportImportService.exportEncryptedVault(pass)
                                withContext(Dispatchers.Main) {
                                    isExporting = false
                                    showExportDialog = false
                                    exportPasswordInput = ""
                                    shareExportedFile(file, "application/octet-stream")
                                }
                            } catch (e: Exception) {
                                withContext(Dispatchers.Main) {
                                    isExporting = false
                                    Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    },
                    enabled = !isExporting
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp))
                    } else {
                        Text("Export Now")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showExportDialog = false },
                    enabled = !isExporting
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Import Password Dialog
    if (showImportPasswordDialog && pendingImportFile != null) {
        AlertDialog(
            onDismissRequest = { if (!isImporting) showImportPasswordDialog = false },
            title = { Text("Encrypted Backup Detected") },
            text = {
                Column {
                    Text(
                        text = "Enter the password used when creating this backup.",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = importPasswordInput,
                        onValueChange = { importPasswordInput = it },
                        placeholder = { Text("Backup Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (importError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = importError!!,
                            style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.error)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (importPasswordInput.isBlank()) {
                            importError = "Please enter password"
                            return@TextButton
                        }
                        executeImport(pendingImportFile!!, importPasswordInput)
                    },
                    enabled = !isImporting
                ) {
                    if (isImporting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp))
                    } else {
                        Text("Decrypt & Import")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showImportPasswordDialog = false },
                    enabled = !isImporting
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        thickness = 0.8.dp,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun SettingsItemRow(
    label: String,
    value: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    isDanger: Boolean = false,
    isExternal: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = if (isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                )
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.padding(end = 6.dp)
                )
            }
            Icon(
                imageVector = if (isExternal) Icons.AutoMirrored.Filled.OpenInNew else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SettingsInfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}
