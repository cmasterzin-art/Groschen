package com.azimulkabir.actua.ui.bankpanel

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.CdiRate
import com.azimulkabir.actua.data.bank.institution.InvestedRelation
import com.azimulkabir.actua.data.bank.institution.OperationKind
import com.azimulkabir.actua.data.bank.institution.PotRules
import com.azimulkabir.actua.data.bank.institution.ReservedRelation
import com.azimulkabir.actua.data.bank.institution.PotSettings
import com.azimulkabir.actua.data.bank.institution.SyncProgress
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.ui.theme.Spacing
import java.time.LocalDate

const val BANK_PANEL_TAG = "bank_panel"

enum class PanelTab(val label: Int) {
    OVERVIEW(R.string.panel_tab_overview), STATEMENT(R.string.panel_tab_statement), POTS(R.string.panel_tab_pots),
    /** Contracts and cards: what is owed. */
    CREDIT(R.string.loan_tab),
}

/** Detail targets used by both the section chooser and the overview shortcuts. */
internal enum class PanelSection(val tab: PanelTab, val label: Int) {
    POSITIONS(PanelTab.POTS, R.string.g080_bankpanel_positions),
    YIELDS(PanelTab.POTS, R.string.panel_tab_yields),
    CARDS(PanelTab.CREDIT, R.string.diag_cards),
    LOANS(PanelTab.CREDIT, R.string.diag_loans),
}

/** Map a vanished card selection to the first one still present, never another institution's id. */
internal fun selectedPanelCard(requested: String?, ids: List<String>): String? =
    requested?.takeIf { it in ids } ?: ids.firstOrNull()

/** The panel's extra data that is not part of [BankPanel]. */
data class PanelPotRules(val byAccount: Map<String, PotRules> = emptyMap(), val defaultWords: List<String> = emptyList())

/** What the panel can ask for. Nothing here moves money: every write is to the budget or to Groschen's own settings. */
class BankPanelActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onOpenRegister: (accountId: String) -> Unit = {},
    val onEditTransaction: (transactionId: String) -> Unit = {},
    val onDiagnostics: () -> Unit = {},
    val onSavePot: (PotSettings) -> Unit = {},
    val onDeletePot: (key: String) -> Unit = {},
    val onSaveRules: (accountId: String, PotRules?) -> Unit = { _, _ -> },
    val onAssignRow: (transactionId: String, answer: String?, text: String, remember: Boolean) -> Unit = { _, _, _, _ -> },
    val onAnswerRefund: (refundId: String, purchaseId: String?) -> Unit = { _, _ -> },
    val onInvestedChoice: (accountId: String, InvestedRelation?) -> Unit = { _, _ -> },
    val onAdjust: (accountId: String, cents: Long) -> Unit = { _, _ -> },
    val onUseCardData: (accountId: String, closeDay: Int, dueDay: Int, limitCents: Long?) -> Unit = { _, _, _, _ -> },
    val onReservedChoice: (accountId: String, ReservedRelation?) -> Unit = { _, _ -> },
    val onAssignRows: (Map<String, String?>) -> Unit = {},
    val onOperationKind: (transactionId: String, OperationKind?) -> Unit = { _, _ -> },
    val onLoanPayment: (paymentKey: String, rowId: String?) -> Unit = { _, _ -> },
    val onCategorize: (rowIds: List<String>, categoryId: String) -> Unit = { _, _ -> },
    val fetchCdi: suspend () -> CdiRate? = { null },
    val paymentReview: (@Composable () -> Unit)? = null,
)

/** The institution's own panel: what the bank says, what the statement says, and where each figure comes from. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankPanelScreen(
    panel: BankPanel?,
    rules: PanelPotRules,
    progress: SyncProgress?,
    refreshing: Boolean,
    hideDecimals: Boolean,
    actions: BankPanelActions,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    initialTab: PanelTab = PanelTab.OVERVIEW,
) {
    // Never carry an open statement, pot or Pix sheet into a different linked account.
    val scope = Triple(panel?.institution?.id, panel?.profileNumber, panel?.main?.id ?: panel?.accounts?.firstOrNull()?.id)
    var tabName by rememberSaveable(scope) { mutableStateOf(initialTab.name) }
    var fundsSection by rememberSaveable(scope) { mutableStateOf(PanelSection.POSITIONS.name) }
    var creditSection by rememberSaveable(scope) { mutableStateOf<String?>(null) }
    var requestedCard by rememberSaveable(scope) { mutableStateOf<String?>(null) }
    var openRow by rememberSaveable(scope) { mutableStateOf<String?>(null) }
    var openPot by rememberSaveable(scope) { mutableStateOf<String?>(null) }
    var openPix by rememberSaveable(scope) { mutableStateOf(false) }
    val pages = key(scope) { rememberSaveableStateHolder() }
    val opened = panel?.rows?.firstOrNull { it.id == openRow }
    if (panel != null && opened != null) MovementDialog(opened, panel, hideDecimals, actions) { openRow = null }
    val pot = panel?.pots?.firstOrNull { it.key == openPot }
    if (panel != null && pot != null) {
        PotDetailScreen(pot, panel.pots.filter { it.missing && it.accountId == pot.accountId && it.key != pot.key }, today, hideDecimals, actions, { openPot = null }, modifier)
        return
    }
    if (panel != null && openPix) {
        PixContactsScreen(panel.pix, today, hideDecimals, actions, { openRow = it }, { openPix = false }, modifier)
        return
    }
    Column(modifier.fillMaxSize().testTag(BANK_PANEL_TAG)) {
        val bankName = panel?.institution?.displayName ?: stringResource(R.string.fs_loading)
        val profile = panel?.profileNumber?.let { stringResource(R.string.pluggy_profile_number, it) }
        ActuaScreenHeader(title = if (profile == null) bankName else "$bankName · $profile", onBack = actions.onBack) {
            IconButton(onClick = actions.onDiagnostics) {
                Icon(Icons.Outlined.MonitorHeart, contentDescription = stringResource(R.string.diag_title))
            }
            IconButton(onClick = actions.onRefresh, enabled = panel != null && !refreshing && progress == null) {
                Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.panel_refresh))
            }
        }
        // The sync channel is process-wide. Do not name a different profile's account during background sync.
        if (refreshing || progress != null) SyncProgressBar(if (refreshing) progress else null)
        if (panel == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        val tabs = PanelTab.entries
        val tab = tabs.firstOrNull { it.name == tabName } ?: PanelTab.OVERVIEW
        val labels: @Composable () -> Unit = {
            tabs.forEach { choice ->
                Tab(selected = choice == tab, onClick = { tabName = choice.name }, text = {
                    Text(stringResource(if (choice == PanelTab.POTS) panel.institution.fundsTabLabel() else choice.label),
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                })
            }
        }
        if (LocalDensity.current.fontScale > 1.15f) {
            PrimaryScrollableTabRow(selectedTabIndex = tabs.indexOf(tab), edgePadding = Spacing.sm,
                containerColor = MaterialTheme.colorScheme.background, tabs = labels)
        } else {
            PrimaryTabRow(selectedTabIndex = tabs.indexOf(tab), containerColor = MaterialTheme.colorScheme.background, tabs = labels)
        }
        val section = when (tab) {
            PanelTab.POTS -> if (fundsSection == PanelSection.YIELDS.name) PanelSection.YIELDS else PanelSection.POSITIONS
            PanelTab.CREDIT -> when (creditSection) {
                PanelSection.LOANS.name -> PanelSection.LOANS
                PanelSection.CARDS.name -> PanelSection.CARDS
                else -> if (panel.cards.isEmpty() && panel.loans.isNotEmpty()) PanelSection.LOANS else PanelSection.CARDS
            }
            else -> null
        }
        val cardId = selectedPanelCard(requestedCard, panel.cards.map { it.account.id })
        fun showSection(target: PanelSection, card: String?) {
            if (target.tab == PanelTab.POTS) fundsSection = target.name else creditSection = target.name
            if (card != null) requestedCard = card
            tabName = target.tab.name
        }
        // Back to a section restores its scroll position. An account switch discards all its detail state.
        key(scope) {
            val page = section?.name ?: tab.name
            pages.SaveableStateProvider(if (section == PanelSection.CARDS) "$page:${cardId.orEmpty()}" else page) {
                val open: (String) -> Unit = { openRow = it }
                val statementView = if (tab == PanelTab.STATEMENT) rememberStatement(panel) else null
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Spacing.screenHorizontal, end = Spacing.screenHorizontal,
                        top = Spacing.md, bottom = floatingBarClearance() + Spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(if (tab == PanelTab.STATEMENT) Spacing.sm else Spacing.md),
                ) {
                    if (section != null) item("product-picker") {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            PanelSection.entries.filter { it.tab == tab }.forEach { choice ->
                                FilterChip(selected = choice == section, onClick = { showSection(choice, null) },
                                    label = { Text(stringResource(choice.label)) })
                            }
                        }
                    }
                    when (tab) {
                        PanelTab.OVERVIEW -> overview(panel, hideDecimals, today, actions, open,
                            onStatement = { tabName = PanelTab.STATEMENT.name }, onSection = ::showSection)
                        PanelTab.STATEMENT -> statement(panel, hideDecimals, actions, requireNotNull(statementView), open) { openPix = true }
                        PanelTab.POTS -> if (section == PanelSection.YIELDS) yields(panel, hideDecimals, actions)
                            else pots(panel, rules, hideDecimals, actions) { openPot = it }
                        PanelTab.CREDIT -> if (section == PanelSection.LOANS) loans(panel, hideDecimals, today, actions) else {
                            if (panel.cards.size > 1) item("card-picker") {
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                    panel.cards.forEach { card ->
                                        FilterChip(selected = card.account.id == cardId, onClick = { requestedCard = card.account.id },
                                            label = { Text(card.account.name) })
                                    }
                                }
                            }
                            cards(panel, hideDecimals, today, actions, open, cardId)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncProgressBar(progress: SyncProgress?) {
    val text = when {
        progress == null -> stringResource(R.string.panel_syncing)
        progress.accountName.isBlank() -> stringResource(R.string.panel_syncing_writing)
        else -> stringResource(R.string.panel_syncing_account, (progress.done + 1).coerceIn(1, progress.total.coerceAtLeast(1)), progress.total, com.azimulkabir.actua.util.PrivacyText.mask(progress.accountName))
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.xs).semantics(mergeDescendants = true) { contentDescription = text }) {
        Text(text, style = MaterialTheme.typography.bodySmall)
        if (progress == null || progress.total == 0) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
        else LinearProgressIndicator(progress = { (progress.done.toFloat() / progress.total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    }
}
