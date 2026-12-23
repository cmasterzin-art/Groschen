package com.azimulkabir.actua.ui.transactions

import com.azimulkabir.actua.ui.theme.actuaButtonShape
import com.azimulkabir.actua.ui.theme.layoutAwareShape
import android.content.ActivityNotFoundException
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.diagnostics.DiagnosticsLog
import com.azimulkabir.actua.data.receipts.ReceiptAiClient
import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiFields
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import com.azimulkabir.actua.data.receipts.ReceiptLayout
import com.azimulkabir.actua.data.receipts.ReceiptPhotoStore
import com.azimulkabir.actua.data.receipts.ReceiptScanner
import com.azimulkabir.actua.data.security.CredentialStore
import com.azimulkabir.actua.ui.settings.rememberLocalNetworkGate
import com.azimulkabir.actua.ui.theme.Spacing
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class ReceiptScan(val rows: List<String>, val photo: File?, val ai: ReceiptAiFields?)

private class ReceiptUploadConsent(val config: ReceiptAiConfig, val destination: String) {
    val accepted = CompletableDeferred<Boolean>()
}

/**
 * Reads a captured, picked or shared receipt and prepares a compressed cache copy for the form.
 * With AI enabled, opting in on this scan can also send the photo or OCR text to the chosen provider.
 */
@Composable
internal fun ReceiptScanHost(
    scanner: ReceiptScanner,
    show: Boolean,
    onDismiss: () -> Unit,
    onScanned: (ReceiptScan) -> Unit,
    decimalPlaces: Int,
    sharedImage: Uri? = null,
    onSharedImageRead: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localNetwork = rememberLocalNetworkGate()
    val credentials = remember(context) { CredentialStore(context) }
    var busy by remember { mutableStateOf(false) }
    var activeScan by remember { mutableStateOf<Job?>(null) }
    var waitingForAi by remember { mutableStateOf(false) }
    var consent by remember { mutableStateOf<ReceiptUploadConsent?>(null) }
    var pendingCapture by rememberSaveable { mutableStateOf<Uri?>(null) }
    // A read outlives the composition it started in (a shared image is read while the form's lists are still
    // loading), so it reports to the latest callback, which sees the current accounts and payees.
    val currentOnScanned by rememberUpdatedState(onScanned)

    // Resolved here so it follows the configuration; the error type is substituted when a scan fails.
    val failedMessage = stringResource(R.string.scan_receipt_failed_reason, REASON_TOKEN)

    fun toast(messageRes: Int) = Toast.makeText(context, messageRes, Toast.LENGTH_LONG).show()

    fun read(image: Uri, discardAfter: Boolean) {
        val previous = activeScan
        activeScan = scope.launch {
            var photo: File? = null
            var delivered = false
            var started = false
            try {
                previous?.cancelAndJoin()
                started = true
                busy = true
                val aiEnabled = credentials.receiptAiEnabled
                val config = if (aiEnabled) withContext(Dispatchers.IO) { credentials.receiptAiConfig() } else null
                val endpoint = config?.let { runCatching { it.endpoint() }.getOrNull() }
                val useAi = if (config != null && endpoint != null) {
                    val decision = ReceiptUploadConsent(config, endpoint.toString())
                    consent = decision
                    decision.accepted.await().also { consent = null }
                } else false

                var failure: Throwable? = null
                val lines = try {
                    scanner.recognize(image)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    failure = error
                    emptyList()
                } catch (error: OutOfMemoryError) {
                    failure = error
                    emptyList()
                } catch (error: LinkageError) {
                    failure = error
                    emptyList()
                }
                val rows = ReceiptLayout.rows(lines)
                if (rows.isNotEmpty() || (useAi && config?.textOnly == false)) {
                    withContext(Dispatchers.IO) { photo = ReceiptPhotoStore.createPending(context, image) }
                }

                val ai = if (useAi && config != null && endpoint != null) {
                    waitingForAi = true
                    val allowed = if (config.provider == ReceiptAiProvider.CUSTOM) {
                        val permission = CompletableDeferred<Boolean>()
                        localNetwork.check(endpoint.toString(), { permission.complete(true) }, { permission.complete(false) })
                        permission.await()
                    } else true
                    if (allowed) withContext(Dispatchers.IO) {
                        if (!credentials.receiptAiEnabled) return@withContext null
                        val jpeg = if (config.textOnly) null else try {
                            photo?.takeIf { it.length() in 1..4_000_000 }
                                ?.let { Base64.encodeToString(it.readBytes(), Base64.NO_WRAP) }
                        } catch (_: IOException) {
                            null
                        }
                        if (!config.textOnly && jpeg == null) null
                        else ReceiptAiClient.parse(config, rows.joinToString("\n").takeIf { config.textOnly }, jpeg, decimalPlaces)
                    } else null
                } else null

                if ((useAi || aiEnabled && endpoint == null) && ai == null) toast(R.string.receipt_ai_fallback)
                if (ai != null || rows.isNotEmpty()) {
                    currentOnScanned(ReceiptScan(rows, photo, ai))
                    delivered = true
                } else if (failure != null) {
                    DiagnosticsLog.actionFailed("Scan receipt", failure)
                    Toast.makeText(
                        context, failedMessage.replace(REASON_TOKEN, DiagnosticsLog.errorType(failure)), Toast.LENGTH_LONG,
                    ).show()
                } else {
                    toast(R.string.scan_receipt_no_text)
                }
            } finally {
                if (!delivered) photo?.delete()
                if (discardAfter) scanner.discard(image)
                if (started) {
                    consent = null
                    waitingForAi = false
                    busy = false
                }
            }
        }
    }

    LaunchedEffect(sharedImage) {
        if (sharedImage != null) {
            onSharedImageRead()
            read(sharedImage, discardAfter = false)
        }
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val image = pendingCapture
        pendingCapture = null
        if (image != null) {
            if (saved) read(image, discardAfter = true) else scanner.discard(image)
        }
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { image ->
        if (image != null) read(image, discardAfter = false)
    }

    if (show) {
        Dialog(onDismissRequest = onDismiss) {
            Surface(shape = layoutAwareShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(Spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    Text(
                        stringResource(R.string.scan_receipt_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        stringResource(
                            if (credentials.receiptAiEnabled) R.string.receipt_ai_scan_privacy
                            else R.string.scan_receipt_privacy,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        ScanTile(
                            icon = Icons.Outlined.PhotoCamera,
                            title = stringResource(R.string.scan_receipt_take_photo),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onDismiss()
                                try {
                                    val target = scanner.newCaptureUri()
                                    pendingCapture = target
                                    takePicture.launch(target)
                                } catch (_: ActivityNotFoundException) {
                                    pendingCapture?.let(scanner::discard)
                                    pendingCapture = null
                                    toast(R.string.scan_receipt_no_camera)
                                } catch (_: Exception) {
                                    toast(R.string.scan_receipt_failed)
                                }
                            },
                        )
                        ScanTile(
                            icon = Icons.Outlined.PhotoLibrary,
                            title = stringResource(R.string.scan_receipt_choose_image),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onDismiss()
                                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                        )
                    }
                    FilledTonalButton(shape = actuaButtonShape(), 
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) { Text(stringResource(R.string.action_cancel)) }
                }
            }
        }
    }
    val upload = consent
    if (upload != null) {
        AlertDialog(
            onDismissRequest = { upload.accepted.complete(false) },
            title = { Text(stringResource(R.string.receipt_ai_send_title)) },
            text = {
                Text(stringResource(
                    if (upload.config.textOnly) R.string.receipt_ai_send_text else R.string.receipt_ai_send_image,
                    upload.config.provider.label,
                    upload.destination,
                ))
            },
            confirmButton = {
                TextButton(onClick = { upload.accepted.complete(true) }) { Text(stringResource(R.string.receipt_ai_send)) }
            },
            dismissButton = {
                TextButton(onClick = { upload.accepted.complete(false) }) { Text(stringResource(R.string.receipt_ai_use_device)) }
            },
        )
    } else if (busy) {
        AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            confirmButton = {},
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    CircularProgressIndicator(modifier = Modifier.padding(4.dp))
                    Text(stringResource(if (waitingForAi) R.string.receipt_ai_reading else R.string.scan_receipt_reading))
                }
            },
        )
    }
}

private const val REASON_TOKEN = "\u0001"

@Composable
private fun ScanTile(icon: ImageVector, title: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(layoutAwareShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Box(
            modifier = Modifier.size(64.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Text(title, style = MaterialTheme.typography.labelLarge)
    }
}
