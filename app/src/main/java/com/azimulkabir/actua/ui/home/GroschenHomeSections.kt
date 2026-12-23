package com.azimulkabir.actua.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import com.azimulkabir.actua.ui.components.BalanceVisibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.finance.MoneyFlow
import com.azimulkabir.actua.data.finance.MoneySummary
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.ui.components.ActuaHeroAmount
import com.azimulkabir.actua.ui.components.ActuaHeroSize
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.actuaPillShape
import com.azimulkabir.actua.ui.theme.success

/** The test tag of a Home section's whole block: its [HomeSection] name in lower case, after `home_`. */
internal val HomeSection.blockTag: String get() = "home_" + name.lowercase()

/** The sum of the open accounts that are not credit cards, large, in the tinted hero container. */
@Composable
fun OverallBalanceSection(cents: Long, hideDecimals: Boolean, onClick: () -> Unit) {
    Column(Modifier.testTag(HomeSection.OVERALL_BALANCE.blockTag)) {
        DashboardSectionHeader(stringResource(HomeSection.OVERALL_BALANCE.titleRes))
        CollapsibleBody {
            Surface(
                modifier = Modifier.padding(horizontal = Spacing.screenHorizontal).fillMaxWidth()
                    .clip(MaterialTheme.shapes.large).clickable(onClick = onClick),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                ActuaHeroAmount(
                    amount = formatMoneyCents(cents, hideDecimals),
                    modifier = Modifier.padding(vertical = Spacing.xs),
                    caption = stringResource(R.string.home_overall_balance_caption),
                    amountColor = if (cents < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer,
                    captionColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    size = ActuaHeroSize.Medium,
                )
            }
        }
    }
}

/** The month's income and expenses, transfers and card payments left out, with the difference between them. */
@Composable
fun MonthIncomeExpensesSection(money: MoneySummary, hideDecimals: Boolean, onClick: () -> Unit, onUncategorizedClick: () -> Unit = onClick) {
    val incomeCents = money.incomeCents
    val expenseCents = money.expenseCents
    val net = incomeCents - expenseCents
    val scale = maxOf(incomeCents, expenseCents, 1L).toFloat()
    Column(Modifier.testTag(HomeSection.MONTH_INCOME_EXPENSES.blockTag)) {
        DashboardSectionHeader(stringResource(HomeSection.MONTH_INCOME_EXPENSES.titleRes))
        CollapsibleBody {
            Surface(
                modifier = Modifier.padding(horizontal = Spacing.screenHorizontal).fillMaxWidth()
                    .clip(MaterialTheme.shapes.large).clickable(onClick = onClick),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(Modifier.padding(Spacing.lg)) {
                    CashFlowRow(stringResource(R.string.home_income), incomeCents, hideDecimals,
                        MaterialTheme.colorScheme.success, incomeCents / scale, incoming = true)
                    Spacer(Modifier.height(Spacing.lg))
                    CashFlowRow(stringResource(R.string.home_expenses), expenseCents, hideDecimals,
                        MaterialTheme.colorScheme.error, expenseCents / scale, incoming = false)
                    HorizontalDivider(Modifier.padding(vertical = Spacing.md))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.home_month_result), Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.width(Spacing.sm))
                        Text(formatMoneyCents(net, hideDecimals, showPositiveSign = true),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                            color = if (!BalanceVisibility.hidden && net < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    }
                    if (money.pending.count > 0) PendingMoney(money.pending, hideDecimals, onUncategorizedClick)
                    if (money.savedCents != 0L) {
                        Spacer(Modifier.height(Spacing.md))
                        SmallLine(stringResource(if (money.savedCents > 0) R.string.money_saved else R.string.money_taken_out),
                            formatMoneyCents(kotlin.math.abs(money.savedCents), hideDecimals))
                    }
                }
            }
        }
    }
}

/** Movements nothing explains yet: outside income and expenses, never hidden. A tap opens them. */
@Composable
internal fun PendingMoney(pending: MoneyFlow, hideDecimals: Boolean, onClick: () -> Unit) {
    Spacer(Modifier.height(Spacing.md))
    Surface(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).testTag("pendingMoney"),
        color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(stringResource(R.string.money_pending_title, pending.count), style = MaterialTheme.typography.titleSmall)
            SmallLine(stringResource(R.string.money_pending_in), formatMoneyCents(pending.inCents, hideDecimals))
            SmallLine(stringResource(R.string.money_pending_out), formatMoneyCents(pending.outCents, hideDecimals))
            SmallLine(stringResource(R.string.money_pending_net), formatMoneyCents(pending.netCents, hideDecimals, showPositiveSign = true))
        }
    }
}

@Composable
internal fun SmallLine(label: String, value: String) = Row(Modifier.fillMaxWidth()) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
    Spacer(Modifier.width(Spacing.sm))
    Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
}

/** Full-width rows keep each amount beside its label, even when currency symbols take more space. */
@Composable
private fun CashFlowRow(label: String, cents: Long, hideDecimals: Boolean, color: Color, share: Float, incoming: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(if (incoming) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward,
            contentDescription = null, tint = color)
        Spacer(Modifier.width(Spacing.sm))
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(Spacing.sm))
        Text(formatMoneyCents(cents, hideDecimals), style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold, color = color)
    }
    if (!BalanceVisibility.hidden) {
        Spacer(Modifier.height(Spacing.sm))
        LinearProgressIndicator(
            progress = { share.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(actuaPillShape()),
            color = color, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            gapSize = 0.dp, drawStopIndicator = {},
        )
    }
}

/** Every open account that is not a credit card, drawn like the favorite accounts. A tap opens the account. */
@Composable
fun AccountsSection(
    accounts: List<Account>,
    hideDecimals: Boolean,
    showTypeIcon: Boolean,
    showTypeLabel: Boolean,
    onAccountsClick: () -> Unit,
    onAccountClick: (String) -> Unit,
) {
    Column(Modifier.testTag(HomeSection.ACCOUNTS.blockTag)) {
        DashboardSectionHeader(stringResource(HomeSection.ACCOUNTS.titleRes))
        CollapsibleBody {
            if (accounts.isEmpty()) {
                DashboardEmptyCard(stringResource(R.string.home_no_accounts), onAccountsClick)
                return@CollapsibleBody
            }
            DashboardSurface {
                FiveRowScroller(accounts.size, "groschenAccountsList") { index, rowHeight ->
                    val account = accounts[index]
                    AccountRow(account, hideDecimals, showTypeIcon, showTypeLabel, isCreditCard = false, rowHeight) {
                        onAccountClick(account.name)
                    }
                    if (index != accounts.lastIndex) DashboardDivider()
                }
            }
        }
    }
}

/** Each open credit card with what its open statement asks for and when it is due. A tap opens the card's account. */
@Composable
fun CardsSection(cards: List<CardSummary>, hideDecimals: Boolean, onAccountsClick: () -> Unit, onCardClick: (String) -> Unit) {
    Column(Modifier.testTag(HomeSection.CARDS.blockTag)) {
        DashboardSectionHeader(stringResource(HomeSection.CARDS.titleRes))
        CollapsibleBody {
            if (cards.isEmpty()) {
                DashboardEmptyCard(stringResource(R.string.home_no_cards), onAccountsClick)
                return@CollapsibleBody
            }
            DashboardSurface {
                cards.forEachIndexed { index, card ->
                    DashboardRow({ onCardClick(card.name) }) {
                        Column(Modifier.weight(1f)) {
                            Text(card.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                card.dueDate?.let { stringResource(R.string.home_card_due, formatDate(it.localDate)) }
                                    ?: stringResource(R.string.home_card_no_due),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                            )
                        }
                        Spacer(Modifier.width(Spacing.sm))
                        Text(
                            formatMoneyCents(card.openStatementCents, hideDecimals),
                            style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1,
                            color = if (card.openStatementCents > 0) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (index != cards.lastIndex) DashboardDivider()
                }
            }
        }
    }
}

/**
 * The expense categories with a monthly limit, most used first, each with a bar of how much of it is spent. A bar
 * is full and red once spending passes the limit, and the row says by how much. A tap opens the category's budget.
 */
@Composable
fun SpendingLimitsSection(limits: List<LimitUsage>, hideDecimals: Boolean, onBudgetClick: () -> Unit, onCategoryClick: (String) -> Unit) {
    Column(Modifier.testTag(HomeSection.SPENDING_LIMITS.blockTag)) {
        DashboardSectionHeader(stringResource(HomeSection.SPENDING_LIMITS.titleRes))
        CollapsibleBody {
            if (limits.isEmpty()) {
                DashboardEmptyCard(stringResource(R.string.home_no_limits), onBudgetClick)
                return@CollapsibleBody
            }
            DashboardSurface {
                FiveRowScroller(limits.size, "spendingLimitsList", rowHeightSp = LIMIT_ROW_HEIGHT_SP) { index, rowHeight ->
                    LimitRow(limits[index], hideDecimals, Modifier.height(rowHeight)) { onCategoryClick(limits[index].categoryId) }
                    if (index != limits.lastIndex) DashboardDivider()
                }
            }
        }
    }
}

@Composable
private fun LimitRow(limit: LimitUsage, hideDecimals: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val over = limit.fraction > 1f
    val barColor = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    DashboardRow(onClick, modifier) {
        Column(Modifier.weight(1f)) {
            Row {
                Text(limit.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    stringResource(R.string.home_limit_spent_of,
                        formatMoneyCents(limit.spentCents, hideDecimals), formatMoneyCents(limit.limitCents, hideDecimals)),
                    style = MaterialTheme.typography.bodySmall, maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(Spacing.xs))
            LinearProgressIndicator(
                progress = { limit.fraction.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(actuaPillShape()).testTag("limitBar_${limit.categoryId}"),
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            if (over) {
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    stringResource(R.string.home_limit_over, formatMoneyCents(limit.spentCents - limit.limitCents, hideDecimals)),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error, maxLines = 1,
                )
            }
        }
    }
}

private const val LIMIT_ROW_HEIGHT_SP = 84
