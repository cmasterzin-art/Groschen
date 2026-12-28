package com.azimulkabir.actua.ui.cofrinhos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.institution.PotSettings
import com.azimulkabir.actua.data.bank.institution.PotSort
import com.azimulkabir.actua.data.bank.institution.PotsOverview
import com.azimulkabir.actua.data.bank.InvestedBalance
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.success
import com.azimulkabir.actua.ui.transactions.formatTransactionDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

const val COFRINHOS_SCREEN_TAG = "cofrinhos_screen"

/** The keyword editor's text: comma-separated words, trimmed, blanks and repeats (any case) dropped. */
internal fun keywordsFromText(text: String): List<String> =
    text.split(',').map(String::trim).filter(String::isNotEmpty).distinctBy(String::lowercase)

internal fun keywordsToText(keywords: List<String>): String = keywords.joinToString(", ")

/** A checking account's "rendendo" figure from Pluggy, with the account it belongs to. */
data class RendendoLine(val accountId: String, val accountName: String, val balance: InvestedBalance)

/**
 * "Cofrinhos": the cofrinhos the bank lists, the movements recognized in statements, and what the
 * bank reports as rendendo. [month] is the month the in/out figures cover.
 */
@Composable
fun CofrinhosScreen(
    model: CofrinhosScreenModel,
    rendendo: List<RendendoLine>,
    keywords: List<String>,
    month: YearMonth,
    hideDecimals: Boolean,
    onMonthChange: (YearMonth) -> Unit,
    onOpenAccount: (Account) -> Unit,
    onSaveKeywords: (List<String>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** Every bank's cofrinhos, one by one; null while they load. */
    overview: PotsOverview? = null,
    sort: PotSort = PotSort.BALANCE_HIGH,
    onSort: (PotSort) -> Unit = {},
    onReorder: (List<PotSettings>) -> Unit = {},
    onOpenPot: (String) -> Unit = {},
) {
    val shown = overview?.takeIf { it.pots.isNotEmpty() || it.gone.isNotEmpty() }
    // A missing pot may still have a ledger account. Do not relist its old balance as current.
    val knownAccountIds = remember(shown) {
        shown?.let { group -> (group.pots + group.gone).mapNotNullTo(mutableSetOf()) { it.accountId } }.orEmpty()
    }
    val fallback = remember(model.listed, knownAccountIds) { model.listed.filterNot { it.account.id in knownAccountIds } }
    val noFigures = shown == null && fallback.isEmpty() && model.statement.isEmpty() && rendendo.isEmpty()
    var editingKeywords by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxSize().testTag(COFRINHOS_SCREEN_TAG)) {
        ActuaScreenHeader(title = stringResource(R.string.cofrinhos_title), onBack = onBack)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.screenHorizontal,
                end = Spacing.screenHorizontal,
                bottom = floatingBarClearance() + Spacing.xl,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (shown != null) potsOverview(shown, sort, hideDecimals, onSort, onReorder, onOpenPot)
            // This selector changes statement figures, not today's bank snapshot.
            if (fallback.isNotEmpty() || model.statement.isNotEmpty()) item("statement-period") {
                Column {
                    Text(stringResource(R.string.g080_ac_statement_period), style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MonthSwitcher(month, onMonthChange)
                }
            }
            if (noFigures) item("no-figures") {
                if (overview == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(stringResource(R.string.fs_loading), style = MaterialTheme.typography.bodyMedium)
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    CofrinhoCard(onClick = { editingKeywords = true }, clickLabel = stringResource(R.string.cofrinhos_keywords_title)) {
                        Text(stringResource(R.string.cofrinhos_empty), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.cofrinhos_keywords_title), style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            items(fallback, key = { "listed-" + it.account.id }) { ListedCard(it, hideDecimals, onOpenAccount) }
            items(model.statement, key = { "statement-" + it.accountId }) { StatementCard(it, month, hideDecimals) }
            items(rendendo, key = { "rendendo-" + it.accountId }) { RendendoCard(it, hideDecimals) }
            if (!noFigures) item("keywords") {
                CofrinhoCard(onClick = { editingKeywords = true }, clickLabel = stringResource(R.string.cofrinhos_keywords_title)) {
                    Text(stringResource(R.string.cofrinhos_keywords_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (keywords.isEmpty()) stringResource(R.string.cofrinhos_keywords_off) else keywordsToText(keywords),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    if (editingKeywords) {
        KeywordsDialog(
            keywords = keywords,
            onDismiss = { editingKeywords = false },
            onSave = { editingKeywords = false; onSaveKeywords(it) },
        )
    }
}

@Composable
private fun MonthSwitcher(month: YearMonth, onMonthChange: (YearMonth) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onMonthChange(month.minusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = stringResource(R.string.cofrinhos_previous_month))
        }
        Text(
            month.format(DateTimeFormatter.ofPattern("MMMM yyyy")).replaceFirstChar { it.titlecase() },
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { onMonthChange(month.plusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = stringResource(R.string.cofrinhos_next_month))
        }
    }
}

@Composable
private fun CofrinhoCard(onClick: (() -> Unit)? = null, clickLabel: String? = null, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick, onClickLabel = clickLabel, role = Role.Button) else it },
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) { content() }
    }
}

@Composable
private fun ListedCard(item: ListedCofrinho, hideDecimals: Boolean, onOpenAccount: (Account) -> Unit) {
    CofrinhoCard(onClick = { onOpenAccount(item.account) }, clickLabel = stringResource(R.string.ui_view_transactions)) {
        AmountLine(item.account.name, item.account.balanceCents, hideDecimals, bold = true)
        AmountLine(stringResource(R.string.cofrinhos_in), item.inCents, hideDecimals, color = MaterialTheme.colorScheme.success)
        AmountLine(stringResource(R.string.cofrinhos_out), item.outCents, hideDecimals, color = MaterialTheme.colorScheme.error)
        AmountLine(stringResource(R.string.cofrinhos_yield), item.yieldCents, hideDecimals, color = MaterialTheme.colorScheme.success)
    }
}

@Composable
private fun StatementCard(item: StatementCofrinho, month: YearMonth, hideDecimals: Boolean) {
    var expanded by rememberSaveable(item.accountId) { mutableStateOf(false) }
    var visibleRows by rememberSaveable(item.accountId, month.toString()) { mutableIntStateOf(12) }
    val monthRows = remember(item.rows, month) { item.rows.filter { inMonth(it.date, month) } }
    val toggle = stringResource(if (expanded) R.string.cofrinhos_hide_movements else R.string.cofrinhos_show_movements)
    CofrinhoCard(onClick = { expanded = !expanded }, clickLabel = toggle) {
        Text(stringResource(R.string.cofrinhos_statement_title, item.accountName), style = MaterialTheme.typography.titleMedium)
        AmountLine(stringResource(R.string.cofrinhos_saved), item.savedCents, hideDecimals, color = MaterialTheme.colorScheme.success)
        AmountLine(stringResource(R.string.cofrinhos_withdrawn), item.withdrawnCents, hideDecimals, color = MaterialTheme.colorScheme.error)
        item.sinceDate?.let { since ->
            AmountLine(stringResource(R.string.cofrinhos_saved_since, formatTransactionDate(since)), item.netSinceCents, hideDecimals, bold = true)
        }
        Text(
            stringResource(R.string.cofrinhos_statement_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            toggle,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        if (expanded) {
            if (monthRows.isEmpty()) Text(stringResource(R.string.panel_state_empty),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            monthRows.take(visibleRows).forEach { MovementLine(it, hideDecimals) }
            if (monthRows.size > visibleRows) TextButton(onClick = { visibleRows += 12 }) {
                Text(stringResource(R.string.panel_show_more))
            }
        }
    }
}

@Composable
private fun MovementLine(row: Transaction, hideDecimals: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(row.payee.ifBlank { row.notes }, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            Text(formatTransactionDate(row.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(Spacing.sm))
        Text(
            formatMoneyCents(row.amountCents, hideDecimals, showPositiveSign = true),
            style = MaterialTheme.typography.bodyMedium,
            color = if (row.amountCents < 0) MaterialTheme.colorScheme.success else MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun RendendoCard(line: RendendoLine, hideDecimals: Boolean) {
    CofrinhoCard {
        Text(line.accountName, style = MaterialTheme.typography.titleMedium)
        AmountLine(stringResource(R.string.cofrinhos_rendendo), line.balance.cents, hideDecimals, bold = true)
        Text(
            stringResource(R.string.cofrinhos_rendendo_note, formatTransactionDate(line.balance.day.toString())),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AmountLine(label: String, cents: Long, hideDecimals: Boolean, bold: Boolean = false, color: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (bold) FontWeight.SemiBold else null,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(Spacing.sm))
        Text(
            formatMoneyCents(cents, hideDecimals),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (bold) FontWeight.SemiBold else null,
            // A zero is neither money in nor out: it stays in the text color.
            color = if (cents == 0L) Color.Unspecified else color,
        )
    }
}

@Composable
private fun KeywordsDialog(keywords: List<String>, onDismiss: () -> Unit, onSave: (List<String>) -> Unit) {
    var text by rememberSaveable { mutableStateOf(keywordsToText(keywords)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cofrinhos_keywords_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(stringResource(R.string.cofrinhos_keywords_help), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(stringResource(R.string.cofrinhos_keywords_title)) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onSave(keywordsFromText(text)) }) { Text(stringResource(R.string.bank_categories_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
