package com.azimulkabir.actua.ui.navigation

import com.azimulkabir.actua.ui.theme.actuaButtonShape
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.budget.BudgetFileManager
import com.azimulkabir.actua.data.budget.gdrive.GoogleDriveAuthManager
import com.azimulkabir.actua.data.budget.gdrive.GoogleDriveBackupItem
import com.azimulkabir.actua.data.budget.gdrive.GoogleDriveBackupManager
import com.azimulkabir.actua.data.budget.gdrive.InvalidPassphraseException
import com.azimulkabir.actua.data.budget.gdrive.PassphraseRequiredException
import com.azimulkabir.actua.ui.settings.rememberWebDavRestore
import com.azimulkabir.actua.util.suspendRunCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
internal fun NoBudgetScreen(
    onConnect: () -> Unit,
    onBudgetInstalled: () -> Unit,
    modifier: Modifier = Modifier,
    /** Onboarding's "Restore or import a backup": hides connecting and creating, which have their own steps. */
    restoreOnly: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val driveManager = remember { GoogleDriveBackupManager(context) }
    val authState by GoogleDriveAuthManager.authState.collectAsState()

    var showCreateDialog by remember { mutableStateOf(false) }
    var newBudgetName by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Restoring from a WebDAV server: connect, pick a backup, enter its password, open the new budget.
    val webDavRestore = rememberWebDavRestore(
        onRestored = { imported ->
            ActiveBudgetStore(context).budgetId = imported.id
            onBudgetInstalled()
        },
        onError = { errorMessage = it },
    )

    // Google Drive restore states
    var showConnectDriveDialog by remember { mutableStateOf(false) }
    var showBrowseDriveBackupsDialog by remember { mutableStateOf(false) }
    var remoteBackups by remember { mutableStateOf<List<GoogleDriveBackupItem>>(emptyList()) }
    var selectedRemoteBackup by remember { mutableStateOf<GoogleDriveBackupItem?>(null) }
    var driveLoading by remember { mutableStateOf(false) }

    var showPassphraseDialog by remember { mutableStateOf(false) }
    var passphraseInput by remember { mutableStateOf("") }
    var passphraseVisible by remember { mutableStateOf(false) }
    var passphraseError by remember { mutableStateOf<String?>(null) }

    // Localization for the restore/import callbacks below, resolved at composition.
    val incorrectPasswordMessage = stringResource(R.string.navigation_incorrect_password_or_recovery_key)
    val gdriveRestoreFailedMessage = stringResource(R.string.navigation_gdrive_restore_failed)
    val couldNotOpenArchiveMessage = stringResource(R.string.navigation_could_not_open_archive)
    val importArchiveFailedMessage = stringResource(R.string.navigation_import_archive_failed)

    fun restoreSelectedBackup(item: GoogleDriveBackupItem, passphrase: String?) {
        driveLoading = true
        scope.launch {
            suspendRunCatching {
                withContext(Dispatchers.IO) {
                    driveManager.restoreRemoteBackup(
                        remoteFileId = item.id,
                        passphrase = passphrase?.toCharArray(),
                        targetBudgetId = null,
                    )
                }
            }.onSuccess { imported ->
                ActiveBudgetStore(context).budgetId = imported.id
                showBrowseDriveBackupsDialog = false
                showPassphraseDialog = false
                selectedRemoteBackup = null
                passphraseInput = ""
                driveLoading = false
                onBudgetInstalled()
            }.onFailure { error ->
                driveLoading = false
                if (error is InvalidPassphraseException || error is PassphraseRequiredException) {
                    passphraseError = incorrectPasswordMessage
                    showPassphraseDialog = true
                } else {
                    errorMessage = error.message ?: gdriveRestoreFailedMessage
                    showBrowseDriveBackupsDialog = false
                    showPassphraseDialog = false
                    selectedRemoteBackup = null
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            errorMessage = null
            scope.launch {
                suspendRunCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BudgetFileManager(context).importLocalBudget(stream)
                        } ?: error(couldNotOpenArchiveMessage)
                    }
                }.onSuccess { imported ->
                    ActiveBudgetStore(context).budgetId = imported.id
                    onBudgetInstalled()
                }.onFailure { error ->
                    errorMessage = error.message ?: importArchiveFailedMessage
                }
            }
        }
    }

    webDavRestore.dialogs()

    // Connect to Google Drive Dialog
    if (showConnectDriveDialog) {
        AlertDialog(
            onDismissRequest = { showConnectDriveDialog = false },
            title = { Text(stringResource(R.string.navigation_connect_to_google_drive)) },
            text = {
                Text(stringResource(R.string.navigation_connect_to_google_drive_message))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConnectDriveDialog = false
                        GoogleDriveAuthManager.startAuthorization(context)
                    },
                ) { Text(stringResource(R.string.navigation_connect)) }
            },
            dismissButton = {
                TextButton(onClick = { showConnectDriveDialog = false }) { Text(stringResource(R.string.navigation_cancel)) }
            },
        )
    }

    // Browse and Select Remote Backup Dialog
    if (showBrowseDriveBackupsDialog) {
        val encryptedSuffix = stringResource(R.string.navigation_encrypted_suffix)
        AlertDialog(
            onDismissRequest = { if (!driveLoading) showBrowseDriveBackupsDialog = false },
            title = { Text(stringResource(R.string.navigation_restore_from_google_drive)) },
            text = {
                if (driveLoading) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.padding(end = 12.dp))
                        Text(stringResource(R.string.navigation_loading_backups))
                    }
                } else if (remoteBackups.isEmpty()) {
                    Text(stringResource(R.string.navigation_no_gdrive_backups))
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        remoteBackups.forEach { backup ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !driveLoading) {
                                        selectedRemoteBackup = backup
                                        if (backup.isEncrypted && !driveManager.hasEncryptionPassphrase()) {
                                            passphraseInput = ""
                                            passphraseError = null
                                            showPassphraseDialog = true
                                        } else {
                                            restoreSelectedBackup(backup, null)
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                            ) {
                                Text(backup.budgetName ?: backup.name, fontWeight = FontWeight.Medium)
                                Text(
                                    formatFileSize(backup.sizeBytes) + if (backup.isEncrypted) encryptedSuffix else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    enabled = !driveLoading,
                    onClick = { showBrowseDriveBackupsDialog = false },
                ) { Text(stringResource(R.string.navigation_cancel)) }
            },
        )
    }

    // Remote Restore Passphrase Prompt
    if (showPassphraseDialog && selectedRemoteBackup != null) {
        AlertDialog(
            onDismissRequest = { if (!driveLoading) { showPassphraseDialog = false; selectedRemoteBackup = null } },
            title = { Text(stringResource(R.string.navigation_enter_backup_password)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.navigation_backup_password_message),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = passphraseInput,
                        onValueChange = { passphraseInput = it; passphraseError = null },
                        label = { Text(stringResource(R.string.navigation_password_or_recovery_key)) },
                        singleLine = true,
                        isError = passphraseError != null,
                        supportingText = passphraseError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (passphraseVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { passphraseVisible = !passphraseVisible }) {
                                Icon(
                                    imageVector = if (passphraseVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (passphraseVisible) {
                                        stringResource(R.string.navigation_hide_password)
                                    } else {
                                        stringResource(R.string.navigation_show_password)
                                    },
                                )
                            }
                        },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !driveLoading && passphraseInput.isNotBlank(),
                    onClick = {
                        restoreSelectedBackup(selectedRemoteBackup!!, passphraseInput.trim())
                    },
                ) {
                    if (driveLoading) CircularProgressIndicator(Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.navigation_restore))
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !driveLoading,
                    onClick = { showPassphraseDialog = false; selectedRemoteBackup = null },
                ) { Text(stringResource(R.string.navigation_cancel)) }
            },
        )
    }

    if (showCreateDialog) {
        CreateLocalBudgetDialog(
            onDismiss = { showCreateDialog = false },
            onCreated = { showCreateDialog = false; newBudgetName = ""; onBudgetInstalled() },
        )
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(if (restoreOnly) R.string.onboarding_restore_title else R.string.navigation_no_budget_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            stringResource(if (restoreOnly) R.string.onboarding_restore_message else R.string.navigation_no_budget_standalone_message),
            modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!restoreOnly) {
            Button(shape = actuaButtonShape(), 
                onClick = onConnect,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            ) { Text(stringResource(R.string.navigation_connect_to_actual)) }
            FilledTonalButton(shape = actuaButtonShape(), 
                onClick = {
                    errorMessage = null
                    newBudgetName = ""
                    showCreateDialog = true
                },
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            ) { Text(stringResource(R.string.navigation_create_local_budget)) }
        }
        OutlinedButton(shape = actuaButtonShape(), 
            onClick = {
                errorMessage = null
                importLauncher.launch(
                    arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*")
                )
            },
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) { Text(stringResource(R.string.navigation_import_budget_archive)) }
        OutlinedButton(shape = actuaButtonShape(), 
            onClick = {
                errorMessage = null
                if (!driveManager.isConnected()) {
                    showConnectDriveDialog = true
                } else {
                    showBrowseDriveBackupsDialog = true
                    driveLoading = true
                    scope.launch {
                        val list = suspendRunCatching {
                            withContext(Dispatchers.IO) { driveManager.listRemoteBackups(null) }
                        }.getOrDefault(emptyList())
                        remoteBackups = list
                        driveLoading = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) { Text(stringResource(R.string.navigation_restore_from_google_drive)) }
        OutlinedButton(shape = actuaButtonShape(), 
            onClick = {
                errorMessage = null
                webDavRestore.start()
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.webdav_restore_from)) }

        errorMessage?.let { error ->
            Text(
                error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

private fun formatFileSize(bytes: Long): String = when {
    bytes <= 0L -> "0 B"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes.toDouble() / (1024L * 1024L))
}

/** Asks for a name and creates an empty standalone budget on this device, then opens it. */
@Composable
internal fun CreateLocalBudgetDialog(onDismiss: () -> Unit, onCreated: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    val budgetNameExistsFormat = stringResource(R.string.navigation_budget_name_exists)
    val createFailedMessage = stringResource(R.string.navigation_create_local_budget_failed)
    AlertDialog(
        onDismissRequest = { if (!creating) onDismiss() },
        title = { Text(stringResource(R.string.navigation_create_local_budget)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.navigation_local_budget_message))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text(stringResource(R.string.navigation_budget_name)) },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && !creating,
                onClick = {
                    val trimmed = name.trim()
                    val files = BudgetFileManager(context)
                    if (trimmed.lowercase() in files.listLocalBudgets().mapNotNull { it.budgetName?.lowercase() }) {
                        error = budgetNameExistsFormat.format(trimmed)
                        return@TextButton
                    }
                    creating = true
                    scope.launch {
                        suspendRunCatching { withContext(Dispatchers.IO) { files.createBudget(trimmed) } }
                            .onSuccess { created ->
                                ActiveBudgetStore(context).budgetId = created.id
                                onCreated()
                            }
                            .onFailure { error = it.message ?: createFailedMessage }
                        creating = false
                    }
                },
            ) { Text(stringResource(R.string.navigation_create)) }
        },
        dismissButton = {
            TextButton(enabled = !creating, onClick = onDismiss) { Text(stringResource(R.string.navigation_cancel)) }
        },
    )
}
