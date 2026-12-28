package com.azimulkabir.actua.ui.categories

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.CategoryReview
import com.azimulkabir.actua.data.bank.ProposalGroup
import com.azimulkabir.actua.data.bank.ProposalSource
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.components.Text
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.components.formatStoredDate
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Spacing

/**
 * Uncategorized movements grouped by party, each with a proposed category to accept, change or leave out. Nothing
 * is written before the preview is confirmed, and the last batch can be taken back. [review] is null while it loads.
 */
@Composable
fun CategoryReviewScreen(
    review: CategoryReview?, hideDecimals: Boolean, onApply: (Map<String, String>) -> Unit, onUndo: (Map<String, String>) -> Unit,
    onBack: () -> Unit, modifier: Modifier = Modifier,
) {
    // The user's own picks, and the groups left out, by group.
    var picked by rememberSaveable { mutableStateOf(mapOf<String, String>()) }
    var left by rememberSaveable { mutableStateOf(listOf<String>()) }
    var choosing by rememberSaveable { mutableStateOf<String?>(null) }
    var previewing by rememberSaveable { mutableStateOf(false) }
    var last by rememberSaveable { mutableStateOf(mapOf<String, String>()) }
    val groups = review?.groups.orEmpty()
    val names = remember(review?.categories) { review?.categories.orEmpty().associate { it.id to it.name } }
    fun category(group: ProposalGroup): String? = (picked[group.key] ?: group.categoryId)?.takeIf { it in names }
    val chosen = groups.filter { it.key !in left && category(it) != null }
    val count = chosen.sumOf { it.rows.size }

    Column(modifier.fillMaxSize()) {
        ActuaScreenHeader(title = stringResource(R.string.review_title), onBack = onBack)
        LazyColumn(
            Modifier.weight(1f).testTag("categoryReview"),
            contentPadding = PaddingValues(start = Spacing.screenHorizontal, end = Spacing.screenHorizontal, bottom = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (review == null) item("loading") { Panel {
                Text(stringResource(R.string.fs_loading), style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm))
            } }
            if (groups.isNotEmpty()) item("note") {
                Text(stringResource(R.string.review_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (last.isNotEmpty()) item("undo") {
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.g080_budget_last_batch, last.size), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { onUndo(last); last = emptyMap() }, modifier = Modifier.testTag("undoReview")) { Text(stringResource(R.string.batch_undo)) }
                    }
                }
            }
            if (review != null && groups.isEmpty()) item("empty") { Panel { Text(stringResource(R.string.g080_budget_no_review), style = MaterialTheme.typography.bodyMedium) } }
            items(groups, key = { it.key }) { group ->
                val current = category(group)
                GroupRow(group, current?.let(names::get), byUser = group.key in picked, ticked = current != null && group.key !in left, hideDecimals,
                    onTick = { on -> if (current == null) choosing = group.key else left = if (on) left - group.key else left + group.key },
                    onChoose = { choosing = group.key })
            }
        }
        if (groups.isNotEmpty()) Button(
            onClick = { previewing = true }, enabled = chosen.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.sm).padding(bottom = floatingBarClearance()).testTag("previewReview"),
        ) { Text(stringResource(R.string.review_preview, count)) }
    }

    groups.firstOrNull { it.key == choosing }?.let { group ->
        val choices = review?.categories.orEmpty()
        var query by rememberSaveable(group.key) { mutableStateOf("") }
        val incoming = group.totalCents > 0
        val showSearch = choices.size > 7
        val hits = remember(choices, incoming, query) {
            reviewCategoryOptions(choices, incoming, if (showSearch) query else "")
        }
        AlertDialog(
            onDismissRequest = { choosing = null },
            title = { Text(group.party.ifBlank { stringResource(R.string.transaction_unknown_payee) }) },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    if (showSearch) OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        label = { Text(stringResource(R.string.picker_search, stringResource(R.string.category_order_categories_tab))) },
                        modifier = Modifier.fillMaxWidth().testTag("reviewCategorySearch"),
                    )
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        if (hits.isEmpty()) Text(
                            stringResource(if (choices.isEmpty()) R.string.transactions_no_categories else R.string.picker_no_matches),
                            modifier = Modifier.padding(vertical = Spacing.md), style = MaterialTheme.typography.bodyMedium,
                        )
                        hits.groupBy { it.isIncome }.forEach { (income, options) ->
                            Text(stringResource(if (income) R.string.home_income else R.string.home_expenses),
                                modifier = Modifier.padding(top = Spacing.sm).semantics { heading() },
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            options.forEach { option ->
                                TextButton(onClick = { picked = picked + (group.key to option.id); left = left - group.key; choosing = null },
                                    modifier = Modifier.fillMaxWidth()) { Text(option.name, Modifier.fillMaxWidth()) }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosing = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (previewing) AlertDialog(
        onDismissRequest = { previewing = false },
        title = { Text(stringResource(R.string.review_preview, count)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                chosen.groupBy { category(it)!! }.forEach { (id, list) ->
                    Row {
                        Text(names[id].orEmpty() + " (" + list.sumOf { it.rows.size } + ")", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(formatMoneyCents(list.sumOf { it.totalCents }, hideDecimals, showPositiveSign = true), style = AmountTypography.rowAmount)
                    }
                }
                Text(stringResource(R.string.review_preview_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.testTag("applyReview"), enabled = chosen.isNotEmpty(), onClick = {
                previewing = false
                last = chosen.flatMap { group -> group.rows.map { it.id to category(group)!! } }.toMap()
                onApply(last)
            }) { Text(stringResource(R.string.review_apply)) }
        },
        dismissButton = { TextButton(onClick = { previewing = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun Panel(content: @Composable () -> Unit) = Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
    Column(Modifier.padding(Spacing.md)) { content() }
}

@Composable
private fun GroupRow(
    group: ProposalGroup, category: String?, byUser: Boolean, ticked: Boolean, hideDecimals: Boolean, onTick: (Boolean) -> Unit, onChoose: () -> Unit,
) = Panel {
    val party = group.party.ifBlank { stringResource(R.string.transaction_unknown_payee) }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(ticked, onCheckedChange = onTick, modifier = Modifier.semantics { contentDescription = party })
        Column(Modifier.weight(1f).clickable(role = Role.Button, onClick = onChoose).padding(horizontal = Spacing.sm)) {
            Text(party, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(category ?: stringResource(R.string.review_choose), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            val why = when {
                category == null -> null
                byUser -> R.string.review_by_you
                group.source == ProposalSource.RULE -> R.string.review_by_rule
                group.source == ProposalSource.BANK_MAP -> R.string.review_by_bank
                group.source == ProposalSource.HISTORY -> R.string.review_by_history
                group.source == ProposalSource.HEURISTIC -> R.string.review_by_guess
                else -> null
            }
            val dates = group.rows.let { rows -> if (rows.size == 1) formatStoredDate(rows.single().date.toString()) else stringResource(R.string.review_count, rows.size) }
            Text(listOfNotNull(dates, why?.let { stringResource(it) }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(formatMoneyCents(group.totalCents, hideDecimals, showPositiveSign = true), style = AmountTypography.rowAmount)
    }
}
