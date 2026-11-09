package com.kiseki.app.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import com.kiseki.app.data.backup.BackupMetadata
import com.kiseki.app.data.crypto.BiometricLockManager
import com.kiseki.app.data.crypto.BiometricStatus
import com.kiseki.app.domain.model.Constants
import com.kiseki.app.domain.model.VaultStats
import com.kiseki.app.ui.theme.*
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

    val currentFont by viewModel.diaryFont.collectAsState()
    val sessionTimeoutMs by viewModel.sessionLockMs.collectAsState()

    var biometricStatus by remember { mutableStateOf<BiometricStatus?>(null) }
    var vaultStats by remember { mutableStateOf<VaultStats?>(null) }

    // Dialog state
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
                            // Plain JSON or Markdown import directly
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
        containerColor = AmoledBlack
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Header
            Text(
                text = "SETTINGS",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = PureWhite,
                    letterSpacing = 2.sp
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // SECURITY SECTION
            SettingsSectionHeader(title = "SECURITY")

            SettingsRow(
                label = "Fingerprint / TEE Lock",
                value = when {
                    biometricStatus == null -> "Checking..."
                    !biometricStatus!!.isAvailable -> "Not Available"
                    !biometricStatus!!.isEnrolled -> "Not Enrolled"
                    biometricStatus!!.enabledInApp -> "Enabled (TEE)"
                    else -> "Disabled"
                },
                onClick = {
                    val status = biometricStatus ?: return@SettingsRow
                    if (!status.isAvailable) {
                        Toast.makeText(context, "Biometric hardware is not available on this device", Toast.LENGTH_SHORT).show()
                        return@SettingsRow
                    }
                    if (!status.isEnrolled) {
                        Toast.makeText(context, "Please enroll a fingerprint in Android Settings", Toast.LENGTH_SHORT).show()
                        return@SettingsRow
                    }
                    if (status.enabledInApp) {
                        // Disable biometric
                        BiometricLockManager.disableBiometric(context)
                        biometricStatus = BiometricLockManager.canAuthenticate(context)
                        Toast.makeText(context, "Fingerprint lock disabled", Toast.LENGTH_SHORT).show()
                    } else {
                        // Open password confirmation to enable
                        bioPasswordInput = ""
                        bioError = null
                        showBioPasswordDialog = true
                    }
                }
            )

            val currentTimeoutLabel = Constants.SESSION_LOCK_OPTIONS.find { it.timeoutMs == sessionTimeoutMs }?.label
                ?: "5 minutes (Default)"
            SettingsRow(
                label = "Session Lock Timeout",
                value = currentTimeoutLabel,
                onClick = { showTimeoutDialog = true }
            )

            SettingsRow(
                label = "Lock Vault Now",
                isDanger = true,
                onClick = { showLockConfirmDialog = true }
            )

            Spacer(modifier = Modifier.height(28.dp))

            // APPEARANCE SECTION
            SettingsSectionHeader(title = "APPEARANCE & TYPOGRAPHY")

            SettingsRow(
                label = "Diary Font",
                value = currentFont.label,
                onClick = { showFontDialog = true }
            )

            Spacer(modifier = Modifier.height(28.dp))

            // VAULT STATS SECTION
            SettingsSectionHeader(title = "VAULT")

            SettingsInfoRow(label = "Encryption", value = "AES-256 + Argon2id")
            SettingsInfoRow(label = "Storage", value = "On-Device Only (Zero-Knowledge)")
            SettingsInfoRow(label = "Total Entries", value = (vaultStats?.totalEntries ?: 0).toString())
            SettingsInfoRow(label = "Words Written", value = (vaultStats?.totalWords ?: 0).toString())
            SettingsInfoRow(label = "Longest Streak", value = "${vaultStats?.longestStreak ?: 0} days")
            SettingsInfoRow(label = "Version", value = "1.0.0 (Native)")

            Spacer(modifier = Modifier.height(28.dp))

            // DATA & BACKUP SECTION
            SettingsSectionHeader(title = "DATA & BACKUP")

            SettingsRow(
                label = "Export Encrypted Vault (.kvault)",
                onClick = { showExportDialog = true }
            )

            SettingsRow(
                label = "Export as Markdown (.md)",
                onClick = {
                    coroutineScope.launch(Dispatchers.IO) {
                        val file = viewModel.exportImportService.exportMarkdown()
                        withContext(Dispatchers.Main) {
                            shareExportedFile(file, "text/markdown")
                        }
                    }
                }
            )

            SettingsRow(
                label = "Export as Plain JSON (.json)",
                onClick = {
                    coroutineScope.launch(Dispatchers.IO) {
                        val file = viewModel.exportImportService.exportJson()
                        withContext(Dispatchers.Main) {
                            shareExportedFile(file, "application/json")
                        }
                    }
                }
            )

            SettingsRow(
                label = "Import Backup",
                onClick = {
                    importDocLauncher.launch(arrayOf("*/*"))
                }
            )

            Spacer(modifier = Modifier.height(28.dp))

            // ABOUT SECTION
            SettingsSectionHeader(title = "ABOUT")

            SettingsRow(
                label = "GitHub Repository",
                isExternal = true,
                onClick = {
                    val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/prasandutta/LifeVault"))
                    context.startActivity(browserIntent)
                }
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Wordmark
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "軌跡",
                    style = MaterialTheme.typography.displaySmall.copy(
                        color = SurfaceDark,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Kiseki • Offline Encrypted Journal",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
                )
            }

            Spacer(modifier = Modifier.height(80.dp))
        }
    }

    // Lock Confirm Alert
    if (showLockConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLockConfirmDialog = false },
            title = { Text("Lock Vault?", color = PureWhite) },
            text = { Text("You will need your master password or fingerprint to unlock your memories.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showLockConfirmDialog = false
                    viewModel.lockVault()
                    onLockVault()
                }) {
                    Text("Lock Now", color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLockConfirmDialog = false }) {
                    Text("Cancel", color = PureWhite)
                }
            },
            containerColor = SurfaceDark
        )
    }

    // Session Lock Timeout Dialog
    if (showTimeoutDialog) {
        AlertDialog(
            onDismissRequest = { showTimeoutDialog = false },
            title = { Text("Session Lock Timeout", color = PureWhite) },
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
                                colors = RadioButtonDefaults.colors(selectedColor = Accent)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = opt.label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = if (isSelected) PureWhite else TextSecondary
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimeoutDialog = false }) {
                    Text("Done", color = PureWhite)
                }
            },
            containerColor = SurfaceDark
        )
    }

    // Diary Font Dialog
    if (showFontDialog) {
        AlertDialog(
            onDismissRequest = { showFontDialog = false },
            title = { Text("Diary Font", color = PureWhite) },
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
                                colors = RadioButtonDefaults.colors(selectedColor = Accent)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = font.label,
                                style = getDiaryTextStyle(font).copy(
                                    color = if (isSelected) PureWhite else TextSecondary,
                                    fontSize = 16.sp
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFontDialog = false }) {
                    Text("Done", color = PureWhite)
                }
            },
            containerColor = SurfaceDark
        )
    }

    // Biometric Enrollment Password Dialog
    if (showBioPasswordDialog) {
        val activity = context as? FragmentActivity
        AlertDialog(
            onDismissRequest = { if (!isBioLoading) showBioPasswordDialog = false },
            title = { Text("Enable Fingerprint Lock", color = PureWhite) },
            text = {
                Column {
                    Text(
                        text = "Enter your master password to authorize hardware Android Keystore (TEE) key generation.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = bioPasswordInput,
                        onValueChange = { bioPasswordInput = it },
                        placeholder = { Text("Master Password", color = TextMuted) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite,
                            focusedBorderColor = Accent,
                            unfocusedBorderColor = SurfaceCard
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (bioError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = bioError!!,
                            style = MaterialTheme.typography.labelSmall.copy(color = Danger)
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
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = PureWhite)
                    } else {
                        Text("Authorize", color = PureWhite)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBioPasswordDialog = false },
                    enabled = !isBioLoading
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = SurfaceDark
        )
    }

    // Export Dialog
    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { if (!isExporting) showExportDialog = false },
            title = { Text("Export Encrypted Vault", color = PureWhite) },
            text = {
                Column {
                    Text(
                        text = "Your entire vault including memories, moods, and photos will be encrypted with Argon2id + AES-256.\n\nOptional: Enter a custom password for this backup, or leave blank to use your master key.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = exportPasswordInput,
                        onValueChange = { exportPasswordInput = it },
                        placeholder = { Text("Custom backup password (optional)", color = TextMuted) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite,
                            focusedBorderColor = Accent,
                            unfocusedBorderColor = SurfaceCard
                        ),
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
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = PureWhite)
                    } else {
                        Text("Export Now", color = PureWhite)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showExportDialog = false },
                    enabled = !isExporting
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = SurfaceDark
        )
    }

    // Import Password Dialog
    if (showImportPasswordDialog && pendingImportFile != null) {
        AlertDialog(
            onDismissRequest = { if (!isImporting) showImportPasswordDialog = false },
            title = { Text("Encrypted Backup Detected", color = PureWhite) },
            text = {
                Column {
                    Text(
                        text = "Enter the password used when creating this backup.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = importPasswordInput,
                        onValueChange = { importPasswordInput = it },
                        placeholder = { Text("Backup Password", color = TextMuted) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite,
                            focusedBorderColor = Accent,
                            unfocusedBorderColor = SurfaceCard
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (importError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = importError!!,
                            style = MaterialTheme.typography.labelSmall.copy(color = Danger)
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
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = PureWhite)
                    } else {
                        Text("Decrypt & Import", color = PureWhite)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showImportPasswordDialog = false },
                    enabled = !isImporting
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = SurfaceDark
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
            color = TextMuted,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        ),
        modifier = Modifier.padding(bottom = 10.dp)
    )
}

@Composable
private fun SettingsRow(
    label: String,
    value: String? = null,
    isDanger: Boolean = false,
    isExternal: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        color = SurfaceCard,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = if (isDanger) Danger else PureWhite,
                    fontWeight = FontWeight.Medium
                )
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (value != null) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary),
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
                Icon(
                    imageVector = if (isExternal) Icons.AutoMirrored.Filled.OpenInNew else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsInfoRow(
    label: String,
    value: String
) {
    Surface(
        color = SurfaceCard,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = PureWhite,
                    fontWeight = FontWeight.Medium
                )
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary)
            )
        }
    }
}
