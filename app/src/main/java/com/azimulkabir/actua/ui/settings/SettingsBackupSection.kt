package com.azimulkabir.actua.ui.settings

import com.azimulkabir.actua.ui.theme.actuaButtonShape
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.budget.gdrive.BackupEncryptionException
import com.azimulkabir.actua.data.settingsbackup.SettingsBackupCodec
import com.azimulkabir.actua.data.settingsbackup.SettingsBackupService
import com.azimulkabir.actua.data.settingsbackup.SettingsSnapshot
import com.azimulkabir.actua.data.settingsbackup.UnsupportedSettingsBackupException
import com.azimulkabir.actua.ui.components.ActuaFormCard
import com.azimulkabir.actua.ui.components.ActuaGroupLabel
import com.azimulkabir.actua.util.suspendRunCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Backs up this phone's Actua settings (not the budget) to a password-protected file and restores them.
 * The file is separate from budget backups, so a budget backup stays a plain Actual-compatible archive.
 */
@Composable
fun SettingsBackupSection(
    busy: Boolean,
    onBusyChange: (Boolean) -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val service = remember { SettingsBackupService(context) }

    var showExport by remember { mutableStateOf(false) }
    var exportPassword by remember { mutableStateOf("") }
    var includeLogin by remember { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) }

    var pendingFile by remember { mutableStateOf<ByteArray?>(null) }
    var restorePassword by remember { mutableStateOf("") }
    var snapshot by remember { mutableStateOf<SettingsSnapshot?>(null) }
    var restoreLogin by remember { mutableStateOf(false) }
    var openingFile by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf(false) }

    fun clearExport() {
        exportPassword = ""
        passwordVisible = false
        includeLogin = false
    }

    val create = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri: Uri? ->
        if (uri == null) {
            clearExport()
            return@rememberLauncherForActivityResult
        }
        // Never persist the password across recreation. If the picker outlived this UI,
        // ask for a fresh export, rather than writing a file encrypted with an empty password.
        if (exportPassword.isBlank()) {
            clearExport()
            onMessage(resources.getString(R.string.could_not_export_backup))
            return@rememberLauncherForActivityResult
        }
        val password = exportPassword.toCharArray()
        val withLogin = includeLogin
        clearExport()
        onBusyChange(true)
        scope.launch {
            try {
                suspendRunCatching {
                    withContext(Dispatchers.IO) {
                        val bytes = SettingsBackupCodec.encode(service.capture(withLogin), password)
                        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                    }
                }.onSuccess { onMessage(resources.getString(R.string.settings_backup_exported)) }
                    .onFailure { onMessage(resources.getString(R.string.could_not_export_backup)) }
            } finally {
                password.fill('\u0000')
                onBusyChange(false)
            }
        }
    }

    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            onBusyChange(true)
            suspendRunCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)!!.use { input ->
                        val out = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            out.write(buffer, 0, read)
                            require(out.size() <= SettingsBackupCodec.MAX_FILE_BYTES) { "too large" }
                        }
                        out.toByteArray()
                    }
                }
            }.onSuccess { pendingFile = it; restorePassword = ""; passwordVisible = false; passwordError = false }
                .onFailure { onMessage(resources.getString(R.string.could_not_read_selected_file)) }
            onBusyChange(false)
        }
    }

    fun clearRestore() {
        pendingFile = null
        snapshot = null
        restorePassword = ""
        passwordVisible = false
        passwordError = false
    }

    ActuaGroupLabel(stringResource(R.string.settings_backup_section))
    ActuaFormCard {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.settings_backup_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(shape = actuaButtonShape(), enabled = !busy, onClick = { showExport = true }) {
                    Text(stringResource(R.string.settings_backup_export))
                }
                OutlinedButton(shape = actuaButtonShape(), enabled = !busy, onClick = { open.launch(arrayOf("*/*")) }) {
                    Text(stringResource(R.string.settings_backup_restore))
                }
            }
        }
    }

    if (showExport) {
        AlertDialog(
            onDismissRequest = { showExport = false; clearExport() },
            title = { Text(stringResource(R.string.settings_backup_export)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PasswordField(exportPassword, { exportPassword = it }, passwordVisible) { passwordVisible = !passwordVisible }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.settings_backup_include_login), Modifier.weight(1f))
                        Switch(checked = includeLogin, onCheckedChange = { includeLogin = it })
                    }
                    if (includeLogin) {
                        Text(
                            stringResource(R.string.settings_backup_include_login_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = exportPassword.isNotBlank(), onClick = {
                    showExport = false
                    create.launch("actua-settings-${LocalDate.now()}.${SettingsBackupCodec.EXTENSION}")
                }) { Text(stringResource(R.string.export)) }
            },
            dismissButton = {
                TextButton(onClick = { showExport = false; clearExport() }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    val file = pendingFile
    if (file != null && snapshot == null) {
        AlertDialog(
            onDismissRequest = { if (!openingFile) clearRestore() },
            title = { Text(stringResource(R.string.settings_backup_restore)) },
            text = {
                Column {
                    PasswordField(restorePassword, { restorePassword = it; passwordError = false }, passwordVisible) {
                        passwordVisible = !passwordVisible
                    }
                    if (passwordError) Text(stringResource(R.string.settings_backup_wrong_password),
                        color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(enabled = !openingFile && restorePassword.isNotBlank(), onClick = {
                    val password = restorePassword.toCharArray()
                    openingFile = true
                    scope.launch {
                        try {
                            suspendRunCatching {
                                withContext(Dispatchers.IO) { SettingsBackupCodec.decode(file, password) }
                            }.onSuccess {
                                snapshot = it
                                restoreLogin = false
                                restorePassword = ""
                                passwordVisible = false
                            }.onFailure {
                                if (it is BackupEncryptionException.AuthenticationFailed) {
                                    // Retain the encrypted file so the user can retry without opening the picker.
                                    restorePassword = ""
                                    passwordVisible = false
                                    passwordError = true
                                } else {
                                    clearRestore()
                                    onMessage(resources.getString(if (it is UnsupportedSettingsBackupException)
                                        R.string.settings_backup_newer else R.string.settings_backup_invalid))
                                }
                            }
                        } finally {
                            password.fill('\u0000')
                            openingFile = false
                        }
                    }
                }) { Text(stringResource(R.string.restore)) }
            },
            dismissButton = { TextButton(enabled = !openingFile, onClick = ::clearRestore) { Text(stringResource(R.string.cancel)) } },
        )
    }

    val loaded = snapshot
    if (loaded != null) {
        val summary = service.preview(loaded, restoreLogin)
        AlertDialog(
            onDismissRequest = ::clearRestore,
            title = { Text(stringResource(R.string.settings_backup_restore)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.settings_backup_restore_summary, summary.settings, summary.preferenceFiles))
                    if (loaded.login != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.settings_backup_restore_login), Modifier.weight(1f))
                            Switch(checked = restoreLogin, onCheckedChange = { restoreLogin = it })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val withLogin = restoreLogin
                    clearRestore()
                    scope.launch {
                        onBusyChange(true)
                        suspendRunCatching { withContext(Dispatchers.IO) { service.restore(loaded, withLogin) } }
                            .onSuccess {
                                onMessage(
                                    resources.getString(
                                        if (it.serverUrlRestored && !it.loginRestored) {
                                            R.string.settings_backup_restored_signin
                                        } else {
                                            R.string.settings_backup_restored
                                        },
                                    ),
                                )
                            }
                            .onFailure { onMessage(resources.getString(R.string.settings_backup_invalid)) }
                        onBusyChange(false)
                    }
                }) { Text(stringResource(R.string.restore)) }
            },
            dismissButton = { TextButton(onClick = ::clearRestore) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, visible: Boolean, toggle: () -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(R.string.settings_backup_password)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = toggle) {
                Icon(
                    imageVector = if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = stringResource(if (visible) R.string.hide_password else R.string.show_password),
                )
            }
        },
    )
}
