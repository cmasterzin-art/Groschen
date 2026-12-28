package com.azimulkabir.actua.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.home.ActionCenter
import com.azimulkabir.actua.data.home.ActionCenterSummary
import com.azimulkabir.actua.data.home.ActionKind
import com.azimulkabir.actua.data.home.ActionRoute
import com.azimulkabir.actua.data.home.ActionSource
import com.azimulkabir.actua.data.home.CenterAction
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.Text
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate

private const val ACTIONS_VISIBLE = 3

@Composable
internal fun HomeActionCenter(
    today: LocalDate,
    forecast: DailyForecast?,
    bankPanels: List<BankPanel>?,
    uncategorizedCount: Int?,
    overLimitCount: Int?,
    onRoute: (ActionRoute) -> Unit,
) {
    Column(Modifier.testTag(HomeSection.ACTION_CENTER.blockTag)) {
        DashboardSectionHeader(stringResource(R.string.g090_actions_title))
        CollapsibleBody {
            DashboardSurface {
                if (BalanceVisibility.hidden) {
                    // Not merely hidden amounts: row labels, badges, warnings, dates and their TalkBack nodes disappear.
                    ActionNote(stringResource(R.string.g090_actions_private), "actionCenterPrivate")
                } else {
                    val summary = remember(today, forecast, bankPanels, uncategorizedCount, overLimitCount) {
                        ActionCenter.build(today, forecast, uncategorizedCount, bankPanels, overLimitCount, Instant.now())
                    }
                    ActionCenterRows(summary, onRoute)
                }
            }
        }
    }
}

@Composable
private fun ActionCenterRows(summary: ActionCenterSummary, onRoute: (ActionRoute) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val visible = if (expanded) summary.actions else summary.actions.take(ACTIONS_VISIBLE)
    visible.forEachIndexed { index, row ->
        if (index != 0) DashboardDivider()
        ActionRow(row) { onRoute(row.route) }
    }
    if (summary.actions.size > ACTIONS_VISIBLE) {
        TextButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.padding(horizontal = Spacing.sm).testTag("actionCenterExpand"),
        ) {
            Text(if (expanded) stringResource(R.string.g090_actions_less) else
                stringResource(R.string.g090_actions_more, summary.actions.size - ACTIONS_VISIBLE))
        }
    }
    if (summary.isClear) {
        ActionNote(stringResource(R.string.g090_actions_clear), "actionCenterClear")
    } else if (summary.unavailable.isNotEmpty()) {
        if (visible.isNotEmpty()) DashboardDivider()
        val names = mutableListOf<String>()
        if (ActionSource.FORECAST in summary.unavailable) names += stringResource(R.string.g090_actions_source_forecast)
        if (ActionSource.CATEGORIES in summary.unavailable) names += stringResource(R.string.category_order_categories_tab)
        if (ActionSource.BANKS in summary.unavailable) names += stringResource(R.string.g090_actions_source_banks)
        if (ActionSource.BUDGET in summary.unavailable) names += stringResource(R.string.navigation_budget)
        ActionNote(stringResource(R.string.g090_actions_partial, names.joinToString(", ")), "actionCenterPartial")
    }
}

@Composable
private fun ActionNote(text: String, tag: String) {
    Text(text, Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md).testTag(tag),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ActionRow(row: CenterAction, onClick: () -> Unit) {
    val title = stringResource(when (row.kind) {
        ActionKind.OVERDUE -> R.string.g090_actions_overdue
        ActionKind.DUE_SOON -> R.string.g090_actions_due
        ActionKind.DUE_BILLS -> R.string.g090_actions_bills
        ActionKind.REVIEW_COMMITMENTS -> R.string.g090_actions_commitments
        ActionKind.BANK_CONNECTION -> R.string.g090_actions_connection
        ActionKind.BANK_DIVERGENCE -> R.string.g090_actions_divergence
        ActionKind.UNCATEGORIZED -> R.string.g090_actions_uncategorized
        ActionKind.OVER_BUDGET -> R.string.g090_actions_budget
        ActionKind.CHECK_FORECAST -> R.string.g090_actions_forecast
    })
    val destination = stringResource(when (row.route) {
        ActionRoute.FORECAST_CALENDAR -> R.string.forecast_calendar_title
        ActionRoute.FORECAST_CALCULATION -> R.string.forecast_calculation_title
        ActionRoute.BANKS -> R.string.navigation_accounts
        ActionRoute.UNCATEGORIZED -> R.string.review_title
        ActionRoute.BUDGET -> R.string.navigation_budget
    })
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("actionCenterRow_${row.id}")
        .clickable(role = Role.Button, onClickLabel = destination, onClick = onClick)
        .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            // Keep count and its meaning in the same text, without a detached icon-only badge.
            Text(stringResource(R.string.g090_actions_count, title, row.count), style = MaterialTheme.typography.titleSmall)
            val detail = row.dueDate?.let { day ->
                stringResource(if (row.kind == ActionKind.CHECK_FORECAST) R.string.g090_actions_risk_date else
                    R.string.g090_actions_earliest, formatDate(day), destination)
            } ?: destination
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}
