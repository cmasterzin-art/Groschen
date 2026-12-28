package com.azimulkabir.actua.ui.budget

import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.CreditScore
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Edit
import com.azimulkabir.actua.ui.components.ActuaCardDivider
import com.azimulkabir.actua.ui.components.HeroFigure
import com.azimulkabir.actua.ui.components.HeroSlab
import com.azimulkabir.actua.ui.components.SheetAction
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.BankCategorySuggestions.normalize
import com.azimulkabir.actua.data.budget.BrazilianCategories
import com.azimulkabir.actua.data.finance.MoneyNature
import com.azimulkabir.actua.data.finance.MoneySummary
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.LocalCategoryEmojis
import com.azimulkabir.actua.ui.components.Text
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.components.lucideIconFor
import com.azimulkabir.actua.ui.components.LucideIconGlyph
import com.azimulkabir.actua.ui.home.PendingMoney
import com.azimulkabir.actua.ui.home.SmallLine
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.success
import java.time.format.DateTimeFormatter

/** What the tracking screen can do; each opens the sheet or the list the budget already had. */
internal class TrackingActions(
    val onOpenCategory: (BudgetCategory) -> Unit,
    val onEditLimit: (BudgetGroup, BudgetCategory) -> Unit,
    val onCategoryMenu: (BudgetCategory) -> Unit,
    val onReview: () -> Unit,
    val onAddCategory: (() -> Unit)?,
    val onUseBrazilianCategories: () -> Unit,
    val onAddFirstGroup: (() -> Unit)? = null,
)

/** The tracking budget: what came in, what went out, what was kept and how each limit is doing. */
@Composable
internal fun TrackingBudgetContent(
    month: TrackingMonth, hideDecimals: Boolean, bottomPadding: androidx.compose.ui.unit.Dp, listState: LazyListState,
    migration: List<BrazilianCategories.Change>, actions: TrackingActions,
) {
    var quietChoice by rememberSaveable { mutableStateOf<Boolean?>(null) }
    // A new budget has only these: hiding them would leave the screen with nothing to set up.
    val showQuiet = quietChoice ?: month.categories.isEmpty()
    var limitsOnlyRequested by rememberSaveable(month.month.toString()) { mutableStateOf(false) }
    val limited = remember(month.categories) { month.limitsByPriority() }
    // Always offer a way back. A live edit may remove the last limit or the last unlimited category.
    val canFilter = limited.isNotEmpty() && (limited.size != month.categories.size || month.quiet.isNotEmpty())
    val limitsOnly = canFilter && limitsOnlyRequested
    LazyColumn(
        state = listState, modifier = Modifier.fillMaxSize().testTag("trackingBudget"),
        contentPadding = PaddingValues(start = Spacing.screenHorizontal, end = Spacing.screenHorizontal, top = Spacing.sm, bottom = bottomPadding + Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item("summary") { SummaryCard(month, hideDecimals) }
        if (migration.isNotEmpty()) item("migration") { MigrationCard(migration, actions.onUseBrazilianCategories) }
        if (month.money.pending.count > 0) item("pending") {
            Box(Modifier.testTag("reviewPending")) { PendingMoney(month.money.pending, hideDecimals, onClick = actions.onReview) }
        }
        if (month.limitCents > 0) item("limits") { LimitsCard(month, hideDecimals) }
        item("spending-title") {
            Column {
                SectionTitle(stringResource(R.string.track_spending))
                if (canFilter) FilterChip(
                    selected = limitsOnly,
                    onClick = { limitsOnlyRequested = !limitsOnly },
                    label = { Text(stringResource(R.string.g080_budget_with_limits)) },
                    modifier = Modifier.testTag("trackingLimitFilter"),
                )
            }
        }
        if (month.categories.isEmpty()) item("spending-empty") {
            Card {
                Text(stringResource(R.string.track_empty), style = MaterialTheme.typography.bodyMedium)
                if (month.quiet.isNotEmpty()) {
                    Text(stringResource(R.string.g080_budget_empty_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.xs))
                } else if (actions.onAddFirstGroup != null) {
                    TextButton(onClick = actions.onAddFirstGroup) { Text(stringResource(R.string.categories_add_group)) }
                } else actions.onAddCategory?.let { add ->
                    TextButton(onClick = add) { Text(stringResource(R.string.track_add_category)) }
                }
            }
        }
        // One sheet, one line each: twelve boxes said nothing twelve times.
        if (month.categories.isNotEmpty()) item("categories") { CategorySheet(if (limitsOnly) limited else month.categories) { CategoryLine(it, hideDecimals, actions) } }
        if (!limitsOnly && month.quiet.isNotEmpty()) item("quiet-toggle") {
            TextButton(onClick = { quietChoice = !showQuiet }, modifier = Modifier.testTag("quietCategories")) {
                Text(stringResource(if (showQuiet) R.string.track_quiet_hide else R.string.track_quiet_show, month.quiet.size))
            }
        }
        if (!limitsOnly && showQuiet && month.quiet.isNotEmpty()) item("quiet") { CategorySheet(month.quiet) { CategoryLine(it, hideDecimals, actions) } }
        if (month.income.isNotEmpty()) {
            item("income-title") { SectionTitle(stringResource(R.string.track_income)) }
            item("income") { CategorySheet(month.income) { IncomeLine(it, hideDecimals, actions) } }
        }
        if (month.categories.isNotEmpty() || month.quiet.isNotEmpty()) actions.onAddCategory?.let { add -> item("add") { TextButton(onClick = add) { Text(stringResource(R.string.track_add_category)) } } }
    }
}

@Composable
private fun SectionTitle(text: String) = Text(text, style = MaterialTheme.typography.titleMedium,
    modifier = Modifier.padding(top = Spacing.md).semantics { heading() })

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(Spacing.lg)) { content() }
    }

@Composable
private fun SummaryCard(month: TrackingMonth, hideDecimals: Boolean) {
    var explained by rememberSaveable { mutableStateOf(false) }
    val money = month.money
    HeroSlab(Modifier.testTag("trackingSummary")) {
        val ink = LocalContentColor.current
        HeroFigure(stringResource(R.string.home_month_result), formatMoneyCents(money.resultCents, hideDecimals, showPositiveSign = true))
        if (stackedFigures()) {
            Column(Modifier.padding(top = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Figure(stringResource(R.string.home_income), money.incomeCents, change(money.incomeCents, month.previous.incomeCents), hideDecimals, Modifier.fillMaxWidth())
                Figure(stringResource(R.string.home_expenses), money.expenseCents, change(money.expenseCents, month.previous.expenseCents), hideDecimals, Modifier.fillMaxWidth())
            }
        } else Row(Modifier.padding(top = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            Figure(stringResource(R.string.home_income), money.incomeCents, change(money.incomeCents, month.previous.incomeCents), hideDecimals, Modifier.weight(1f))
            Figure(stringResource(R.string.home_expenses), money.expenseCents, change(money.expenseCents, month.previous.expenseCents), hideDecimals, Modifier.weight(1f))
        }
        Text(comparedWith(month), style = MaterialTheme.typography.bodySmall)
        SheetAction(onClick = { explained = !explained }, modifier = Modifier.testTag("explainSummary")) {
            Text(stringResource(R.string.track_explain), color = ink)
            Icon(if (explained) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, tint = ink)
        }
        if (explained) {
            SmallLine(stringResource(R.string.track_saved_month), formatMoneyCents(money.savedCents, hideDecimals))
            Explanation(money, hideDecimals)
        }
    }
}

/** Every part of the month, down to the cash flow, so the figures can be checked against the statement. */
@Composable
private fun Explanation(money: MoneySummary, hideDecimals: Boolean) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    money.flows.entries.filter { it.key != MoneyNature.OPENING && it.key != MoneyNature.OFF_BUDGET && it.value.count > 0 }.forEach { (nature, flow) ->
        SmallLine(stringResource(nature.label()), formatMoneyCents(flow.netCents, hideDecimals, showPositiveSign = true))
    }
    HorizontalDivider(color = LocalContentColor.current.copy(alpha = 0.25f))
    SmallLine(stringResource(R.string.track_cash_flow), formatMoneyCents(money.cashFlowCents, hideDecimals, showPositiveSign = true))
    Text(stringResource(R.string.track_explain_note), style = MaterialTheme.typography.bodySmall)
}

@StringRes
internal fun MoneyNature.label(): Int = when (this) {
    MoneyNature.INCOME -> R.string.nature_income
    MoneyNature.YIELD -> R.string.nature_yield
    MoneyNature.EXPENSE -> R.string.nature_expense
    MoneyNature.FEE -> R.string.nature_fee
    MoneyNature.REFUND -> R.string.nature_refund
    MoneyNature.OWN_TRANSFER -> R.string.nature_transfer
    MoneyNature.APPLICATION -> R.string.nature_application
    MoneyNature.REDEMPTION -> R.string.nature_redemption
    MoneyNature.LOAN_RECEIVED -> R.string.nature_loan_in
    MoneyNature.LOAN_PAYMENT -> R.string.nature_loan_out
    MoneyNature.PENDING -> R.string.nature_pending
    MoneyNature.OPENING, MoneyNature.OFF_BUDGET -> R.string.nature_other
}

@Composable
private fun stackedFigures(): Boolean = LocalConfiguration.current.screenWidthDp < 360 || LocalDensity.current.fontScale >= 1.3f

@Composable
private fun Figure(label: String, cents: Long, change: Int?, hideDecimals: Boolean, modifier: Modifier) = Column(modifier) {
    Text(label, style = MaterialTheme.typography.labelMedium)
    Text(formatMoneyCents(cents, hideDecimals), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (change != null && !BalanceVisibility.hidden) Text(signedPercent(change), style = MaterialTheme.typography.labelSmall)
}

private fun signedPercent(value: Int) = (if (value > 0) "+" else if (value < 0) "−" else "") + kotlin.math.abs(value) + "%"

@Composable
private fun comparedWith(month: TrackingMonth): String {
    val locale = LocalConfiguration.current.locales[0]
    return month.comparedThrough?.let { stringResource(R.string.track_compared_day, formatDate(it)) }
        ?: stringResource(R.string.track_compared_month, month.month.minusMonths(1).format(DateTimeFormatter.ofPattern("LLLL", locale)))
}

@Composable
private fun LimitsCard(month: TrackingMonth, hideDecimals: Boolean) = Card(Modifier.testTag("trackingLimits")) {
    Row {
        Text(stringResource(R.string.track_limits), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.home_limit_spent_of, formatMoneyCents(month.spentInLimitsCents, hideDecimals), formatMoneyCents(month.limitCents, hideDecimals)),
            style = MaterialTheme.typography.bodySmall)
    }
    LimitBar(month.spentInLimitsCents, month.limitCents)
    month.exceeded.takeIf { !BalanceVisibility.hidden && it.isNotEmpty() }?.let { over ->
        Row(Modifier.padding(top = Spacing.sm).testTag("exceededLimits"), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Spacing.sm))
            Text(stringResource(R.string.track_exceeded, over.joinToString { it.category.name }), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun LimitBar(spent: Long, limit: Long) {
    if (BalanceVisibility.hidden) return
    val fraction = if (limit > 0) spent.coerceAtLeast(0).toFloat() / limit else 0f
    LinearProgressIndicator(
        progress = { fraction.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm).height(8.dp).clip(CircleShape),
        color = when (spendingLimitStatus(spent, limit)) {
            SpendingLimitStatus.OVER -> MaterialTheme.colorScheme.error
            SpendingLimitStatus.NEAR, SpendingLimitStatus.REACHED -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.primary
        },
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, gapSize = 0.dp, drawStopIndicator = {},
    )
}

@Composable
private fun CategorySheet(items: List<TrackedCategory>, line: @Composable (TrackedCategory) -> Unit) =
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column { items.forEachIndexed { index, item -> if (index > 0) ActuaCardDivider(inset = 68.dp); line(item) } }
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryLine(item: TrackedCategory, hideDecimals: Boolean, actions: TrackingActions) {
    val category = item.category
    val limit = item.limitCents
    Row(
        Modifier.fillMaxWidth().combinedClickable(onClick = { actions.onOpenCategory(category) }, onLongClick = { actions.onCategoryMenu(category) })
            .testTag("tracked_${category.id}").padding(start = Spacing.lg, end = Spacing.xs, top = Spacing.md, bottom = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(category)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            if (stackedFigures()) {
                Text(category.name, style = MaterialTheme.typography.bodyLarge)
                Text(formatMoneyCents(item.spentCents, hideDecimals), style = AmountTypography.rowAmount)
            } else Row {
                Text(category.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(Spacing.sm))
                Text(formatMoneyCents(item.spentCents, hideDecimals), style = AmountTypography.rowAmount)
            }
            if (limit != null) LimitBar(item.spentCents, limit)
            if (limit != null && !BalanceVisibility.hidden) {
                val status = item.status
                val limitText = formatMoneyCents(limit, hideDecimals)
                val remaining = formatMoneyCents(item.remainingCents ?: 0, hideDecimals)
                val detail = when (status) {
                    SpendingLimitStatus.OVER -> stringResource(R.string.home_limit_over, formatMoneyCents(item.spentCents - limit, hideDecimals))
                    SpendingLimitStatus.REACHED -> stringResource(R.string.g080_budget_limit_reached, limitText)
                    SpendingLimitStatus.NEAR -> stringResource(R.string.g080_budget_limit_near, remaining, limitText)
                    else -> stringResource(R.string.track_left, remaining, limitText, item.percent ?: 0)
                }
                Text(detail, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = Spacing.xs),
                    color = when (status) {
                        SpendingLimitStatus.OVER -> MaterialTheme.colorScheme.error
                        SpendingLimitStatus.NEAR, SpendingLimitStatus.REACHED -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    })
            } else if (limit == null && item.previousCents > 0) Text(stringResource(R.string.track_before, formatMoneyCents(item.previousCents, hideDecimals)),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { actions.onEditLimit(item.group, category) }, modifier = Modifier.testTag("limit_${category.id}")) {
            Icon(Icons.Outlined.Edit, contentDescription = stringResource(if (limit == null) R.string.track_set_limit else R.string.track_edit_limit) + ": " + category.name,
                tint = if (limit == null) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun IncomeLine(item: TrackedCategory, hideDecimals: Boolean, actions: TrackingActions) = Row(
    Modifier.fillMaxWidth().clickable { actions.onOpenCategory(item.category) }.padding(horizontal = Spacing.lg, vertical = Spacing.md), verticalAlignment = Alignment.CenterVertically,
) {
    CategoryBadge(item.category)
    Spacer(Modifier.width(Spacing.md))
    Column(Modifier.weight(1f)) {
        Text(item.category.name, style = MaterialTheme.typography.bodyLarge)
        if (item.previousCents > 0) Text(stringResource(R.string.track_before, formatMoneyCents(item.previousCents, hideDecimals)),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    // Income categories hold what they received as negative spending.
    Text(formatMoneyCents(-item.spentCents, hideDecimals), style = AmountTypography.rowAmount, color = MaterialTheme.colorScheme.success)
}

/** The untouched English defaults, and exactly what would change. */
@Composable
private fun MigrationCard(changes: List<BrazilianCategories.Change>, onAccept: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Card(Modifier.testTag("categoryMigration")) {
        Text(stringResource(R.string.migrate_title), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.migrate_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (open) {
            Spacer(Modifier.height(Spacing.sm))
            changes.forEach { Text(if (it.from != null) it.from + " → " + it.to else "+ " + it.to, style = MaterialTheme.typography.bodySmall) }
            FilledTonalButton(onClick = onAccept, modifier = Modifier.padding(top = Spacing.sm).testTag("acceptMigration")) { Text(stringResource(R.string.migrate_accept)) }
        } else TextButton(onClick = { open = true }) { Text(stringResource(R.string.migrate_preview)) }
    }
}

/** Middle tones that stay readable on the light and the dark surface. */
private val BADGE_COLORS = listOf(0xFF3A8A68, 0xFFBD7A45, 0xFF5588BD, 0xFF966FC2, 0xFFCB645D, 0xFF8F8D3A, 0xFF3E8E96, 0xFFB0618F).map { Color(it) }

/** Words in a category's name → its icon and color. A name with none gets a neutral icon and a color of its own. */
private val BADGES: List<Triple<List<String>, ImageVector, Int>> = listOf(
    Triple(listOf("mercado", "grocer", "supermercado"), Icons.Outlined.ShoppingCart, 0),
    Triple(listOf("alimenta", "restaurante", "food", "dining", "comida"), Icons.Outlined.Restaurant, 1),
    Triple(listOf("moradia", "aluguel", "casa", "rent", "housing", "home"), Icons.Outlined.Home, 2),
    Triple(listOf("transporte", "carro", "transport", "car ", "fuel"), Icons.Outlined.DirectionsCar, 3),
    Triple(listOf("saude", "health", "medic", "farmacia"), Icons.Outlined.LocalHospital, 4),
    Triple(listOf("educa", "escola", "curso", "school"), Icons.Outlined.School, 5),
    Triple(listOf("assinatura", "subscription", "streaming"), Icons.Outlined.Subscriptions, 7),
    Triple(listOf("lazer", "entreten", "leisure", "fun"), Icons.Outlined.SportsEsports, 6),
    Triple(listOf("compra", "roupa", "shopping", "clothing"), Icons.Outlined.Checkroom, 7),
    Triple(listOf("conta", "bill", "luz", "internet"), Icons.Outlined.Receipt, 2),
    Triple(listOf("divida", "emprestimo", "debt", "loan"), Icons.Outlined.CreditScore, 4),
    Triple(listOf("imposto", "tax", "tarifa"), Icons.Outlined.AccountBalance, 5),
    Triple(listOf("rendimento", "interest", "yield"), Icons.Outlined.TrendingUp, 0),
    Triple(listOf("salario", "salary", "receita", "income"), Icons.Outlined.Payments, 0),
    Triple(listOf("reserva", "saving", "invest", "poupanca"), Icons.Outlined.Savings, 0),
)

@Composable
private fun CategoryBadge(category: BudgetCategory) {
    val name = normalize(category.name)
    val known = BADGES.firstOrNull { (words) -> words.any { it in name } }
    val color = BADGE_COLORS[known?.third ?: Math.floorMod((category.id ?: name).hashCode(), BADGE_COLORS.size)]
    val own = LocalCategoryEmojis.current[category.id]
    Box(Modifier.size(40.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        val lucide = lucideIconFor(own)
        when {
            lucide != null -> LucideIconGlyph(lucide, 22.dp, tint = color)
            own != null -> Text(own, style = MaterialTheme.typography.titleMedium)
            else -> Icon(known?.second ?: Icons.Outlined.Label, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        }
    }
}
