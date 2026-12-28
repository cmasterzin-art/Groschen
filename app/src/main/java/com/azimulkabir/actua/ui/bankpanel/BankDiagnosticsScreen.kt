package com.azimulkabir.actua.ui.bankpanel

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.components.SheetAction
import com.azimulkabir.actua.data.bank.institution.BankResource
import com.azimulkabir.actua.data.bank.institution.ConnectionReport
import com.azimulkabir.actua.data.bank.institution.DataState
import com.azimulkabir.actua.data.bank.institution.DiagnosticsFile
import com.azimulkabir.actua.data.bank.institution.DiagnosticsReport
import com.azimulkabir.actua.data.bank.institution.ResourceReport
import com.azimulkabir.actua.data.bank.institution.SyncRun
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.actuaButtonShape

const val BANK_DIAGNOSTICS_TAG = "bank_diagnostics"

@StringRes
internal fun BankResource.label(): Int = when (this) {
    BankResource.ACCOUNTS -> R.string.diag_accounts
    BankResource.INVESTED_BALANCE -> R.string.panel_earning
    BankResource.RESERVED_BALANCES -> R.string.diag_reserved
    BankResource.TRANSACTIONS -> R.string.diag_transactions
    BankResource.CARDS -> R.string.diag_cards
    BankResource.BILLS -> R.string.panel_card_bills
    BankResource.INVESTMENTS -> R.string.diag_investments
    BankResource.INVESTMENT_MOVEMENTS -> R.string.diag_investment_movements
    BankResource.LOANS -> R.string.diag_loans
    BankResource.CONSENTS -> R.string.diag_consents
}

/** An account whose bank balance and Groschen balance differ: name and difference. */
data class DiagnosticsDivergence(val accountName: String, val differenceCents: Long)

data class DiagnosticsState(
    val configured: Boolean,
    val running: Boolean = false,
    val report: DiagnosticsReport? = null,
    val problem: String? = null,
    val history: List<SyncRun> = emptyList(),
    val accountNames: Map<String, String> = emptyMap(),
    val divergences: List<DiagnosticsDivergence> = emptyList(),
    val intervalHours: Int = 24,
    /** What changed since the file the user opened; null before one is opened. */
    val changes: List<DiagnosticsFile.Change>? = null,
)

/** What the bank connection delivers, what it does not and why. The check only reads. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BankDiagnosticsScreen(
    state: DiagnosticsState,
    hideDecimals: Boolean,
    onRun: () -> Unit,
    onExport: () -> Unit,
    onIntervalChange: (Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onCompare: () -> Unit = {},
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxSize().testTag(BANK_DIAGNOSTICS_TAG)) {
        ActuaScreenHeader(title = stringResource(R.string.diag_title), onBack = onBack)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.screenHorizontal, end = Spacing.screenHorizontal, top = Spacing.sm, bottom = floatingBarClearance() + Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item("intro") {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(stringResource(if (state.configured) R.string.diag_intro else R.string.diag_not_configured), style = MaterialTheme.typography.bodyMedium)
                    if (state.configured) Button(onClick = onRun, enabled = !state.running, shape = actuaButtonShape(), modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(if (state.running) R.string.diag_running else R.string.diag_run))
                    }
                    if (state.running) LinearProgressIndicator(Modifier.fillMaxWidth())
                    state.problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                }
            }
            state.report?.connections?.forEachIndexed { index, connection -> item("connection-$index") { ConnectionCard(connection) } }
            if (state.report != null) item("export") {
                PanelCard {
                    PanelTitle(stringResource(R.string.diag_export_title))
                    PanelNote(stringResource(R.string.diag_export_note))
                    OutlinedButton(onClick = { confirming = true }, shape = actuaButtonShape(), modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.diag_export)) }
                    SheetAction(onClick = onCompare) { Text(stringResource(R.string.diag_compare)) }
                    state.changes?.let { changes ->
                        if (changes.isEmpty()) PanelNote(stringResource(R.string.diag_compare_same))
                        changes.forEach { change ->
                            TextLine(stringResource(change.resource.label()), side(change.before) + " → " + side(change.after))
                        }
                    }
                }
            }
            if (state.divergences.isNotEmpty()) item("divergences") {
                PanelCard {
                    PanelTitle(stringResource(R.string.diag_divergences))
                    state.divergences.forEach { MoneyLine(it.accountName, it.differenceCents, hideDecimals, signed = true) }
                }
            }
            if (state.configured) item("interval") {
                PanelCard {
                    PanelTitle(stringResource(R.string.diag_interval_title))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        com.azimulkabir.actua.data.bank.pluggy.PluggyDailySync.INTERVALS.forEach { hours ->
                            FilterChip(selected = hours == state.intervalHours, onClick = { onIntervalChange(hours) }, label = {
                                Text(if (hours == 0) stringResource(R.string.diag_interval_off) else stringResource(R.string.diag_interval_hours, hours))
                            })
                        }
                    }
                    PanelNote(stringResource(R.string.panel_sync_cache_note))
                }
            }
            if (state.history.isNotEmpty()) item("history") {
                PanelCard {
                    PanelTitle(stringResource(R.string.diag_history))
                    SyncHistory(state.history, state.accountNames)
                }
            }
        }
    }
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text(stringResource(R.string.diag_export_title)) },
        text = { Text(stringResource(R.string.diag_export_confirm)) },
        confirmButton = { TextButton(onClick = { confirming = false; onExport() }) { Text(stringResource(R.string.diag_export)) } },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun side(value: Pair<DataState, Int?>?): String =
    if (value == null) "–" else listOfNotNull(value.second?.toString(), stringResource(value.first.label())).joinToString(" · ")

@Composable
private fun ConnectionCard(connection: ConnectionReport) {
    PanelCard {
        val connector = connection.connectorName ?: stringResource(R.string.pluggy_unknown_bank)
        val profile = connection.profileNumber?.let { stringResource(R.string.pluggy_profile_number, it) }
        PanelTitle(listOfNotNull(profile, connector).joinToString(" · "))
        TextLine(stringResource(R.string.panel_sync_state), stringResource(connection.state.label()))
        PanelNote(connection.bankUpdatedAt?.let { stringResource(R.string.panel_bank_updated, formatMoment(it.toEpochMilli())) } ?: stringResource(R.string.panel_bank_updated_unknown))
        connection.nextUpdateAt?.let { PanelNote(stringResource(R.string.diag_next_update, formatMoment(it.toEpochMilli()))) }
        PanelNote(connection.consentExpiresAt?.let { stringResource(R.string.panel_consent_until, formatMoment(it.toEpochMilli())) } ?: stringResource(R.string.panel_consent_unknown))
        if (connection.state == DataState.CONSENT_EXPIRED) Text(stringResource(R.string.diag_renew), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        connection.resources.forEach { ResourceLine(it) }
        connection.reserves?.let { PanelNote(stringResource(R.string.diag_reserves, it.recognized, it.count)) }
        connection.unknownOperations.sumOf { it.rows }.takeIf { it > 0 }?.let { PanelNote(stringResource(R.string.diag_unknown_operations, it)) }
    }
}

@Composable
private fun ResourceLine(report: ResourceReport) {
    val state = stringResource(report.state.label())
    val value = listOfNotNull(report.count?.toString(), state, report.httpStatus?.let { "HTTP $it" }).joinToString(" · ")
    val bad = report.state in setOf(DataState.ERROR, DataState.CONSENT_EXPIRED)
    TextLine(stringResource(report.resource.label()), value, color = if (bad) MaterialTheme.colorScheme.error else androidx.compose.ui.graphics.Color.Unspecified)
    if (report.missing.isNotEmpty()) PanelNote(stringResource(R.string.diag_missing, report.missing.joinToString(", ")))
}
