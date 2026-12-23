package com.azimulkabir.actua.ui.budget

import com.azimulkabir.actua.ui.theme.actuaPillShape
import com.azimulkabir.actua.ui.theme.layoutAwareShape
import com.azimulkabir.actua.ui.components.BudgetTypeConfirmDialog
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import com.azimulkabir.actua.data.preferences.monochromeRes
import com.azimulkabir.actua.data.preferences.AppIcon
import com.azimulkabir.actua.ui.navigation.RootRequestEffect
import com.azimulkabir.actua.ui.navigation.detailNavigationMotion
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.ui.zIndex
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Timelapse
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Output
import androidx.compose.material.icons.outlined.Input
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import com.azimulkabir.actua.ui.components.monthPickerUnderline
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.annotation.StringRes
import androidx.annotation.PluralsRes
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.celebrations.CelebrationPolicy
import com.azimulkabir.actua.ui.celebrations.LocalCelebrate
import com.azimulkabir.actua.data.budget.CategoryDeletePlan
import com.azimulkabir.actua.ui.categories.CategoryDeleteDialog
import com.azimulkabir.actua.ui.categories.CategoryGroupDeleteDialog
import com.azimulkabir.actua.data.budget.model.ActualCategoryGroup
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetCategoryView
import com.azimulkabir.actua.model.BudgetGroup
import com.azimulkabir.actua.model.BudgetOverview
import com.azimulkabir.actua.model.BudgetTarget
import com.azimulkabir.actua.model.categoryKey
import com.azimulkabir.actua.model.findCategory
import com.azimulkabir.actua.model.BudgetTemplatePlanner
import com.azimulkabir.actua.model.BudgetTemplatePreview
import com.azimulkabir.actua.model.BudgetScheduleFunding
import com.azimulkabir.actua.model.CleanupPreview
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.budgetTotalCategories
import com.azimulkabir.actua.model.ZeroBudgetPlanner
import com.azimulkabir.actua.ui.components.CalculatorAmountState
import com.azimulkabir.actua.ui.components.CompactCalculatorPad
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.components.formatStoredDate
import com.azimulkabir.actua.ui.components.ActuaNoteEditorSheet
import com.azimulkabir.actua.ui.components.ActuaSheetTitle
import com.azimulkabir.actua.data.preferences.BudgetDisplayOptions
import com.azimulkabir.actua.data.preferences.reservesCategoryIconSlot
import com.azimulkabir.actua.ui.settings.BudgetSelectionItem
import com.azimulkabir.actua.ui.components.CategoryStatusDot
import com.azimulkabir.actua.ui.components.RenameDialog
import com.azimulkabir.actua.ui.components.ActuaGroupedItem
import com.azimulkabir.actua.ui.components.ActuaHeroAmount
import com.azimulkabir.actua.ui.components.ActuaHeroSize
import com.azimulkabir.actua.ui.components.GroupPosition
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.components.ActuaFormCard
import com.azimulkabir.actua.ui.components.ActuaFormRow
import com.azimulkabir.actua.ui.components.ActuaCardDivider
import com.azimulkabir.actua.ui.components.ActuaGroupLabel
import com.azimulkabir.actua.ui.components.ActuaSecondaryButton
import com.azimulkabir.actua.ui.components.ActuaSheetContent
import com.azimulkabir.actua.ui.components.ActuaSheetCard
import com.azimulkabir.actua.ui.components.ActuaSheetAction
import com.azimulkabir.actua.ui.components.ActuaPrimaryActionBar
import com.azimulkabir.actua.ui.components.CategoryIconLabel
import com.azimulkabir.actua.ui.components.NewCategoryDialog
import com.azimulkabir.actua.ui.components.EditCategoryDialog
import com.azimulkabir.actua.ui.components.EditCategoryIconSheet
import com.azimulkabir.actua.ui.components.LocalCategoryIconEditor
import com.azimulkabir.actua.ui.components.LocalCategoryEmojis
import com.azimulkabir.actua.model.BudgetProgressState
import com.azimulkabir.actua.model.TargetFunding
import com.azimulkabir.actua.ui.theme.categoryStatusColor
import com.azimulkabir.actua.ui.theme.signedBalanceColor
import com.azimulkabir.actua.ui.theme.statusTextColor
import com.azimulkabir.actua.ui.theme.danger
import com.azimulkabir.actua.ui.theme.warning
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.LayoutStyle
import com.azimulkabir.actua.ui.theme.LocalLayoutStyle
import com.azimulkabir.actua.ui.theme.isFlatLayout
import com.azimulkabir.actua.ui.components.actuaFlatBandColor
import com.azimulkabir.actua.ui.theme.Sizes
import com.azimulkabir.actua.ui.transactions.TransactionDetailsSheet
import com.azimulkabir.actua.ui.transactions.PickerTextField
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.absoluteValue
import kotlinx.coroutines.launch
import com.azimulkabir.actua.ui.navigation.bottomContentInset

private val sampleGroups = listOf(
    BudgetGroup("Monthly bills", listOf(
        BudgetCategory("Rent", 35_000, 35_000),
        BudgetCategory("Electricity", 3_500, 2_700),
        BudgetCategory("Internet", 1_500, 1_500),
        BudgetCategory("Mobile phone", 1_000, 720),
    )),
    BudgetGroup("Daily spending", listOf(
        BudgetCategory("Groceries", 8_000, 4_760),
        BudgetCategory("Dining", 4_000, 1_900),
        BudgetCategory("Transport", 5_000, 4_100),
        BudgetCategory("Household", 2_500, 850),
    )),
    BudgetGroup("Quality of life", listOf(
        BudgetCategory("Health & fitness", 3_000, 1_250),
        BudgetCategory("Entertainment", 2_500, 2_800),
        BudgetCategory("Personal care", 2_000, 620),
    )),
    BudgetGroup("Savings goals", listOf(
        BudgetCategory("Emergency fund", 10_000, 0),
        BudgetCategory("Travel", 6_000, 0),
    )),
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
    modifier: Modifier = Modifier,
    groups: List<BudgetGroup> = sampleGroups,
    overview: BudgetOverview = BudgetOverview(1_245_000, 8_400_000, -5_620_000, 2_780_000),
    month: String = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(java.util.Date()),
    onMonthChange: (String) -> Unit = {},
    /** Actual's budget months; the month picker offers only these. Null allows any month. */
    monthRange: ClosedRange<java.time.YearMonth>? = null,
    hideDecimalPlaces: Boolean = false,
    /** The device-local display switches; defaults match the screen's previous per-switch defaults. */
    displayOptions: BudgetDisplayOptions = BudgetDisplayOptions(showSpent = false, showGroupTotals = false),
    onDisplayOptionsChange: (BudgetDisplayOptions) -> Unit = {},
    budgetView: String = "Plan",
    onBudgetViewChange: (String) -> Unit = {},
    categoryView: String = "All",
    onCategoryViewChange: (String) -> Unit = {},
    favoritesOnly: Boolean = false,
    onFavoritesOnlyChange: (Boolean) -> Unit = {},
    favoriteCategoryIds: Set<String> = emptySet(),
    onFavoriteCategoryChange: (String, Boolean) -> Unit = { _, _ -> },
    onFavoriteFeedback: (categoryName: String, favorite: Boolean) -> Unit = { _, _ -> },
    onSetCategoryHidden: (String, String, Boolean, onChanged: () -> Unit) -> Unit = { _, _, _, _ -> },
    onSetGroupHidden: (String, Boolean, onChanged: () -> Unit) -> Unit = { _, _, _ -> },
    onRenameCategory: (String, String, String) -> Unit = { _, _, _ -> },
    onCreateCategory: (String, String) -> Unit = { _, _ -> },
    onRenameGroup: (String, String) -> Unit = { _, _ -> },
    onSortCategories: ((group: String, descending: Boolean) -> Unit)? = null,
    loadCategoryGroupsForDelete: (suspend () -> List<ActualCategoryGroup>)? = null,
    onDeleteGroup: (groupId: String, targetGroupId: String) -> Unit = { _, _ -> },
    onShowCategoryTransactions: (BudgetCategory, Boolean, Boolean) -> Unit = { _, _, _ -> },
    onTransferBudget: (String?, String?, String?, String?, Long) -> Unit = { _, _, _, _, _ -> },
    /**
     * The To Budget sheet's move: funding [category] from To Budget, or (when [covering]) covering a
     * negative To Budget from it. Defaults to a plain transfer.
     */
    onSummaryMove: (group: String, category: String, amount: Long, covering: Boolean) -> Unit = { group, category, amount, covering ->
        if (covering) onTransferBudget(group, category, null, null, amount) else onTransferBudget(null, null, group, category, amount)
    },
    onSetBudgetAmount: (String, String, Long) -> Unit = { _, _, _ -> },
    monthNote: String = "",
    onSetMonthNote: (String) -> Unit = {},
    onSetCategoryNote: (String, String) -> Unit = { _, _ -> },
    onSetCategoryCarryover: (String, Boolean) -> Unit = { _, _ -> },
    onHoldForNextMonth: (Long) -> Unit = {},
    onResetNextMonthBuffer: () -> Unit = {},
    onCopyPreviousMonth: () -> Unit = {},
    /** One category's budget action from its actions sheet (Actual's per-category budget menu). */
    onCategoryBudgetAction: (categoryId: String, action: CategoryBudgetAction) -> Unit = { _, _ -> },
    /** Actual's "Set budgets to N month average" for the whole month, as a preview to confirm. */
    onPreviewAverageBudget: (months: Int) -> BudgetTemplatePreview? = { null },
    /** Actual's `resetIncomeCarryover`: stops every income category holding automatically this month. */
    onResetIncomeHold: () -> Unit = {},
    onEditAutomations: (BudgetGroup, BudgetCategory) -> Unit = { _, _ -> },
    onApplyBudgetTemplate: (BudgetTemplatePreview) -> Unit = {},
    scheduleFunding: List<BudgetScheduleFunding> = emptyList(),
    /** The budget's synced `hideFraction` preference; templates round to whole units with it. */
    templateHideFraction: Boolean = false,
    /** Loan-paired category id → the month its payment target is skipped for; template runs pass over it. */
    loanSnoozedMonths: Map<String, String> = emptyMap(),
    onPreviewCleanup: () -> CleanupPreview = { CleanupPreview("") },
    /** Re-reads notes-managed templates before a template preview opens, as Actual does (#855). */
    onRefreshNoteTemplates: () -> Unit = {},
    /** Pull-to-refresh on the table: runs the same sync as the Transactions and Accounts tabs. */
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onApplyCleanup: (CleanupPreview) -> Unit = {},
    onSearch: () -> Unit = {},
    onCreateGroup: ((String) -> Unit)? = null,
    categoryOrderContent: (@Composable (onDone: () -> Unit) -> Unit)? = null,
    /** Local budgets to switch between; the Switch budget row shows only when there is more than one. */
    budgetOptions: List<BudgetSelectionItem> = emptyList(),
    activeBudgetId: String? = null,
    onBudgetChange: (String) -> Unit = {},
    transactions: List<Transaction> = emptyList(),
    /** Unfiltered by the Transactions tab's own status/reconciled filters, unlike [transactions]. */
    allTransactions: List<Transaction> = emptyList(),
    onShowUncategorizedTransactions: () -> Unit = {},
    onDeleteCategory: (group: String, category: String, transferToId: String?, onChanged: () -> Unit) -> Unit =
        { _, _, _, _ -> },
    /** What deleting a category needs ([CategoryDeletePlan]); null when it can't be determined. */
    loadCategoryDeletePlan: suspend (group: String, category: String) -> CategoryDeletePlan? = { _, _ -> null },
    onEditTransaction: (Transaction) -> Unit = {},
    onDeleteTransaction: (Transaction) -> Unit = {},
    requestedCategoryDetails: String? = null,
    onCategoryDetailsChange: (String?) -> Unit = {},
    returnToRootRequest: Int = 0,
    showNotes: Boolean = true,
    hideIncomeGroup: Boolean = false,
    hasFab: Boolean = true,
    conventionalAmountEntry: Boolean = false,
    /** The launcher icon the user chose; the Budget menu button shows it. */
    appIcon: AppIcon = AppIcon.Default,
    /** The synced budget type, `"envelope"` or `"tracking"`; null leaves Budget type out of the menu. */
    budgetType: String? = null,
    /** Changes the budget type after the Budget menu's confirmation. */
    onBudgetTypeChange: (String) -> Unit = {},
    /** Changes the device-local Hide income group switch; null leaves it out of Display options. */
    onHideIncomeGroupChange: ((Boolean) -> Unit)? = null,
    /** Groschen: a tracking budget's Plan view is the month's summary with limits, instead of a table of budgeted amounts. */
    trackingSummary: Boolean = false,
    /** Portuguese names offered for the budget's untouched English defaults. */
    categoryMigration: List<com.azimulkabir.actua.data.budget.BrazilianCategories.Change> = emptyList(),
    onUseBrazilianCategories: () -> Unit = {},
    /** Opens the batch review of movements without a category. */
    onReviewCategories: () -> Unit = onShowUncategorizedTransactions,
) {
    // Tracking budgets (no "To Budget") read the budgeted column as a spending limit.
    CompositionLocalProvider(LocalTrackingBudget provides (overview.toBudgetCents == null)) {
    // A supporter extra: confetti when Ready to budget reaches exactly zero from a non-zero amount in
    // the same month. The first value seen after this screen opens only sets the baseline.
    val celebrate = LocalCelebrate.current
    var celebrationBaseline by remember { mutableStateOf(month to overview.toBudgetCents) }
    LaunchedEffect(month, overview.toBudgetCents) {
        val (baselineMonth, baselineCents) = celebrationBaseline
        if (CelebrationPolicy.readyToBudgetReachedZero(baselineMonth, baselineCents, month, overview.toBudgetCents)) celebrate()
        celebrationBaseline = month to overview.toBudgetCents
    }
    val showHidden = displayOptions.showHidden
    val showSpent = displayOptions.showSpent
    val showProgressBars = displayOptions.showProgressBars
    val showOverview = displayOptions.showOverview
    val showBudgetStatusBanners = displayOptions.showBudgetStatusBanners
    val showGroupTotals = displayOptions.showGroupTotals
    val showBalancePills = displayOptions.showBalancePills
    val showGoalIcons = displayOptions.showGoalIcons
    val tableStyle = when {
        budgetView == "Plan" -> TableStyle.None
        budgetTableFlat(displayOptions.flatTable, LocalLayoutStyle.current) -> TableStyle.Flat
        else -> TableStyle.Cards
    }
    val hideFullySpent = displayOptions.hideFullySpent
    val showCategoryFilters = displayOptions.showCategoryFilters
    val context = LocalContext.current
    val budgetUiPreferences = remember(context) {
        context.applicationContext.getSharedPreferences("budget_ui_preferences", android.content.Context.MODE_PRIVATE)
    }
    val storedBudgetId = remember(context) { ActiveBudgetStore(context).budgetId ?: "no-budget" }
    val collapsedGroupsKey = "collapsed_groups_$storedBudgetId"
    var selectedCategory by remember { mutableStateOf<BudgetCategory?>(null) }
    var editingCategoryIconId by remember(storedBudgetId) { mutableStateOf<String?>(null) }
    val categoryIconEditor = LocalCategoryIconEditor.current
    var deletingCategory by remember { mutableStateOf<Pair<BudgetGroup, BudgetCategory>?>(null) }
    var deletingGroup by remember { mutableStateOf<String?>(null) }
    var addingGroup by rememberSaveable(storedBudgetId) { mutableStateOf(false) }
    var addingCategoryTo by rememberSaveable(storedBudgetId) { mutableStateOf<String?>(null) }
    // From the Budget menu: New category with a choice of group, unlike a group's own Add category.
    var addingCategory by rememberSaveable(storedBudgetId) { mutableStateOf(false) }
    var selectedGroup by remember { mutableStateOf<BudgetGroup?>(null) }
    var collapsedGroups by remember(storedBudgetId) {
        mutableStateOf(budgetUiPreferences.getStringSet(collapsedGroupsKey, emptySet()).orEmpty().toSet())
    }
    fun saveCollapsedGroups(value: Set<String>) {
        collapsedGroups = value
        budgetUiPreferences.edit().putStringSet(collapsedGroupsKey, value).apply()
    }
    var budgetMenuOpen by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<Pair<BudgetGroup, BudgetCategory>?>(null) }
    var renamingCategory by remember { mutableStateOf<Pair<BudgetGroup, BudgetCategory>?>(null) }
    var renamingGroup by remember { mutableStateOf<BudgetGroup?>(null) }
    var movingBudget by remember { mutableStateOf<Pair<BudgetGroup, BudgetCategory>?>(null) }
    var fundingCategory by remember { mutableStateOf<Pair<BudgetGroup, BudgetCategory>?>(null) }
    var categoryDetails by remember {
        // A returning detail route already has the outer navigation transition.
        mutableStateOf(requestedCategoryDetails?.let { findCategory(groups, it) })
    }
    var autoAssignBudget by remember { mutableStateOf<Pair<BudgetGroup, BudgetCategory>?>(null) }
    var budgetSummaryOpen by remember { mutableStateOf(false) }
    var overspentSheetOpen by remember { mutableStateOf(false) }
    var templatePreviewOpen by remember { mutableStateOf(false) }
    var overwriteTemplates by remember { mutableStateOf(false) }
    var templateGroupTarget by remember { mutableStateOf<BudgetGroup?>(null) }
    var zeroBudgetPreviewOpen by remember { mutableStateOf(false) }
    var cleanupPreview by remember { mutableStateOf<CleanupPreview?>(null) }
    var averagePreview by remember { mutableStateOf<Pair<Int, BudgetTemplatePreview>?>(null) }
    var copyToYearEnd by remember { mutableStateOf<BudgetCategory?>(null) }
    val listState = rememberLazyListState()
    var editingOrder by rememberSaveable(storedBudgetId) { mutableStateOf(false) }
    // The Budget menu's whole-month actions, each opening the same preview or running the same write as before.
    fun runBudgetAction(action: BudgetMenuAction) {
        when (action) {
            is BudgetMenuAction.ApplyTemplates -> {
                templateGroupTarget = null
                overwriteTemplates = action.overwrite
                onRefreshNoteTemplates()
                templatePreviewOpen = true
            }
            BudgetMenuAction.MonthEndCleanup -> cleanupPreview = onPreviewCleanup()
            BudgetMenuAction.CopyLastMonth -> onCopyPreviousMonth()
            is BudgetMenuAction.Average -> averagePreview = onPreviewAverageBudget(action.months)?.let { action.months to it }
            BudgetMenuAction.SetBudgetsToZero -> zeroBudgetPreviewOpen = true
        }
    }
    RootRequestEffect(returnToRootRequest) {
        when {
            editingOrder -> editingOrder = false
            categoryDetails != null -> categoryDetails = null
            else -> listState.animateScrollToItem(0)
        }
    }
    if (editingOrder && categoryOrderContent != null) {
        categoryOrderContent { editingOrder = false }
        return@CompositionLocalProvider
    }

    // The requested category is a key (its id, or a name from a state saved before keys), so a name that repeats
    // across groups opens the category that was asked for, not the first one with that name.
    LaunchedEffect(requestedCategoryDetails, groups) {
        requestedCategoryDetails?.let { requested ->
            findCategory(groups, requested)?.let { categoryDetails = it }
        }
    }
    LaunchedEffect(categoryDetails?.second?.categoryKey) {
        onCategoryDetailsChange(categoryDetails?.second?.categoryKey)
    }

    val overspentCategories = remember(groups) {
        groups.filterNot { it.isIncome }.flatMap { group ->
            group.categories
                .filter { it.balanceCents < 0L && !it.carryoverEnabled && !it.hidden }
                .map { category -> group to category }
        }
    }
    val totalOverspentCents = remember(overspentCategories) {
        overspentCategories.sumOf { it.second.balanceCents }
    }
    val uncategorizedTransactions = remember(allTransactions, month) {
        uncategorizedTransactionsForBudgetMonth(allTransactions, month)
    }
    val totalUncategorizedCents = remember(uncategorizedTransactions) {
        uncategorizedTransactions.sumOf { it.amountCents }
    }

    CompositionLocalProvider(LocalShowBalancePills provides showBalancePills, LocalShowGoalIcons provides showGoalIcons, LocalTableStyle provides tableStyle) { BoxWithConstraints(modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        Column(modifier = Modifier.fillMaxSize()) {
            BudgetToolbar(
                month = month,
                onMonthChange = onMonthChange,
                monthRange = monthRange,
                appIcon = appIcon,
                menuOpen = budgetMenuOpen,
                onMenuOpenChange = { budgetMenuOpen = it },
                budgetView = budgetView,
                displayOptions = displayOptions,
                onBudgetAction = ::runBudgetAction,
                onBudgetViewChange = onBudgetViewChange,
                onDisplayOptionsChange = onDisplayOptionsChange,
                onExpandAll = {
                    saveCollapsedGroups(emptySet())
                    budgetMenuOpen = false
                },
                onCollapseAll = {
                    saveCollapsedGroups(groups.mapTo(mutableSetOf()) { it.name })
                    budgetMenuOpen = false
                },
                onSearch = onSearch,
                onAddCategory = if (groups.isNotEmpty()) ({ addingCategory = true }) else null,
                onAddGroup = onCreateGroup?.let { { addingGroup = true } },
                onEditOrder = categoryOrderContent?.let {
                    {
                        budgetMenuOpen = false
                        editingOrder = true
                    }
                },
                monthNote = if (showNotes) monthNote else null,
                onSetMonthNote = onSetMonthNote,
                budgetOptions = budgetOptions,
                activeBudgetId = activeBudgetId,
                onBudgetChange = onBudgetChange,
                groups = groups,
                onUnhideCategory = { group, category -> onSetCategoryHidden(group, category, false) {} },
                onUnhideGroup = { group -> onSetGroupHidden(group, false) {} },
                budgetType = budgetType,
                onBudgetTypeChange = onBudgetTypeChange,
                hideIncomeGroup = hideIncomeGroup,
                onHideIncomeGroupChange = onHideIncomeGroupChange,
            )
            if (trackingSummary && overview.toBudgetCents == null && budgetView == "Plan") {
                val today = java.time.LocalDate.now()
                val tracking = remember(groups, allTransactions, month, today, showHidden) {
                    TrackingMonth.of(groups, allTransactions, java.time.YearMonth.parse(month), today, showHidden)
                }
                val refreshHaptics = com.azimulkabir.actua.ui.components.rememberActuaHaptics()
                PullToRefreshBox(isRefreshing, { refreshHaptics.refresh(); onRefresh() }, Modifier.fillMaxSize()) {
                    TrackingBudgetContent(
                        tracking, hideDecimalPlaces, bottomContentInset(hasFab), listState, categoryMigration,
                        TrackingActions(
                            onOpenCategory = { onShowCategoryTransactions(it, true, false) },
                            onEditLimit = { group, category -> editingBudget = group to category },
                            onCategoryMenu = { selectedCategory = it },
                            onUncategorized = onShowUncategorizedTransactions,
                            onReview = onReviewCategories,
                            onAddCategory = if (groups.isNotEmpty()) ({ addingCategory = true }) else null,
                            onUseBrazilianCategories = onUseBrazilianCategories,
                        ),
                    )
                }
                return@Column
            }
            AnimatedVisibility(
                visible = showCategoryFilters,
                enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 3 },
                exit = fadeOut(tween(120)) + slideOutVertically(tween(180)) { -it / 3 },
            ) {
                BudgetCategoryFilterRow(selected = categoryView, onSelect = onCategoryViewChange,
                    favoritesOnly = favoritesOnly, onFavoritesOnlyChange = onFavoritesOnlyChange)
            }
            val selectedView = BudgetCategoryView.fromLabel(categoryView)
            // Otherwise this filters every group and category on every recomposition of
            // BudgetScreen (e.g. opening/closing any sheet), not just when the budget or these
            // display toggles actually change. Must live outside the LazyColumn content lambda,
            // which isn't a @Composable context.
            // `headerGroup` is precomputed here (once per data/toggle change) rather than via
            // `group.copy(categories = visibleCategories)` inline at each header call site, which
            // would otherwise allocate a new BudgetGroup on every recomposition of this screen.
            val trackingBudget = overview.toBudgetCents == null
            val visibleGroups = remember(groups, showHidden, hideFullySpent, selectedView, scheduleFunding, favoritesOnly, favoriteCategoryIds, hideIncomeGroup, trackingBudget) {
                // Category filters focus the grouped view on expense rows. The unfiltered view keeps empty groups.
                val categoryFilterActive = hideFullySpent || selectedView != BudgetCategoryView.ALL
                groups.mapNotNull { group ->
                    if ((!showHidden && group.hidden) || (group.isIncome && (hideIncomeGroup || categoryFilterActive))) {
                        return@mapNotNull null
                    }
                    val visibleCategories = group.categories.filter { category ->
                        (showHidden || !category.hidden) &&
                            (!hideFullySpent || category.available != 0) &&
                            selectedView.matches(category, scheduleFunding) &&
                            (!favoritesOnly || category.id in favoriteCategoryIds)
                    }
                    if (categoryFilterActive && visibleCategories.isEmpty()) return@mapNotNull null
                    // Rows follow the view filters; the header shows Actual's group totals.
                    Triple(group, visibleCategories, group.copy(categories = budgetTotalCategories(group, trackingBudget)))
                }
            }

            val categoryEmojis = if (displayOptions.showCategoryIcons) LocalCategoryEmojis.current else emptyMap()
            val reserveCategoryIconSlot = remember(categoryEmojis, visibleGroups, collapsedGroups, favoritesOnly) {
                reservesCategoryIconSlot(categoryEmojis, visibleGroups.asSequence()
                    .filter { (group, _, _) -> favoritesOnly || group.name !in collapsedGroups }
                    .flatMap { (_, categories, _) -> categories.asSequence().map { it.id } })
            }

            // One decision for every table header and row, so their columns stay lined up.
            val tableLayout = rememberTableLayout(
                screenWidth - (if (tableStyle == TableStyle.Flat) TableRowPadding else Spacing.screenHorizontal + TableRowPadding) * 2,
                visibleGroups, showSpent, showGroupTotals, hideDecimalPlaces,
                overview = overview.takeIf { showOverview && budgetView != "Plan" },
            )
            val tableStacked = budgetView != "Plan" && tableLayout == null
            val swipeRight = LocalBudgetSwipeState.current?.right ?: DefaultBudgetSwipeRight
            val swipeLeft = LocalBudgetSwipeState.current?.left ?: DefaultBudgetSwipeLeft
            val addTransaction = LocalBudgetAddTransaction.current
            val runSwipe = { action: BudgetSwipeAction, group: BudgetGroup, category: BudgetCategory ->
                when (action) {
                    BudgetSwipeAction.MOVE_MONEY -> movingBudget = group to category
                    BudgetSwipeAction.ADD_TRANSACTION -> addTransaction?.invoke(category)
                    BudgetSwipeAction.VIEW_TRANSACTIONS -> onShowCategoryTransactions(category, true, false)
                    BudgetSwipeAction.NONE -> Unit
                }
            }
            val swipeRowsAreCards = !isFlatLayout() && tableStyle != TableStyle.Flat
            // One row of the category list, shared by the grouped list and the flat Favorites list. [visible] is false
            // for the rows of a collapsed group.
            val categoryRow: @Composable (BudgetGroup, BudgetCategory, Int, Int, Boolean) -> Unit = { group, category, index, count, visible ->
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 3 },
                    exit = fadeOut(tween(120)) + slideOutVertically(tween(180)) { -it / 3 },
                ) {
                    if (category.isIncome) {
                        IncomeBudgetCategoryRow(
                            category = category,
                            emoji = categoryEmojis[category.id],
                            reserveIconSlot = reserveCategoryIconSlot,
                            position = GroupPosition.of(index, count),
                            flat = tableStyle == TableStyle.Flat,
                            table = tableStyle != TableStyle.None,
                            hideDecimalPlaces = hideDecimalPlaces,
                            onClick = { onShowCategoryTransactions(category, true, false) },
                            onLongClick = { selectedCategory = category },
                        )
                    } else if (budgetView == "Plan") {
                        BudgetCategorySwipeRow(category, swipeRight, swipeLeft, onAction = { runSwipe(it, group, category) },
                            cardPosition = GroupPosition.of(index, count).takeIf { swipeRowsAreCards }) { swipeActions ->
                        PlanBudgetCategoryRow(
                            category = category,
                            emoji = categoryEmojis[category.id],
                            reserveIconSlot = reserveCategoryIconSlot,
                            showSpendingDetails = showSpent,
                            showProgressBar = showProgressBars,
                            position = GroupPosition.of(index, count),
                            hideDecimalPlaces = hideDecimalPlaces,
                            onOpenDetails = { categoryDetails = group to category },
                            onEditBudget = { editingBudget = group to category },
                            onOpenSpending = { onShowCategoryTransactions(category, true, false) },
                            onMoveMoney = { movingBudget = group to category },
                            onLongClick = { selectedCategory = category },
                            scheduleFunding = scheduleFunding,
                            swipeActions = swipeActions,
                        )
                        }
                    } else {
                        BudgetCategorySwipeRow(category, swipeRight, swipeLeft, onAction = { runSwipe(it, group, category) },
                            cardPosition = GroupPosition.of(index, count).takeIf { swipeRowsAreCards }) { swipeActions ->
                        CategoryRow(
                            category = category,
                            emoji = categoryEmojis[category.id],
                            reserveIconSlot = reserveCategoryIconSlot,
                            showSpent = showSpent,
                            stacked = tableStacked,
                            showProgressBar = showProgressBars,
                            position = GroupPosition.of(index, count),
                            onLongClick = { selectedCategory = category },
                            onOpenDetails = { categoryDetails = group to category },
                            onEditBudget = { editingBudget = group to category },
                            onOpenSpending = { onShowCategoryTransactions(category, true, false) },
                            onMoveMoney = { movingBudget = group to category },
                            hideDecimalPlaces = hideDecimalPlaces,
                            scheduleFunding = scheduleFunding,
                            swipeActions = swipeActions,
                        )
                        }
                    }
                }
            }
            val categoryRowType: (BudgetCategory) -> String = { category ->
                when {
                    category.isIncome -> "income-row"
                    budgetView == "Plan" -> "plan-row"
                    else -> "table-row"
                }
            }
            // With the Favorites filter on, the same visible categories as a single flat list.
            val flatFavorites = remember(visibleGroups, favoritesOnly) {
                if (favoritesOnly) visibleGroups.flatMap { (group, categories, _) -> categories.map { group to it } } else null
            }
            val pinColumnLabels = tableStyle != TableStyle.None && tableLayout != null &&
                visibleGroups.any { (group, _, _) -> !group.isIncome }
            // Card rows sit inside the screen margin, so their column labels start there too.
            val labelInset = if (tableStyle == TableStyle.Flat) TableRowPadding else Spacing.screenHorizontal + TableRowPadding
            var columnLabelHeight by remember { mutableStateOf(0) }
            val columnLabelsPinned by remember(listState) {
                androidx.compose.runtime.derivedStateOf {
                    // The overview and two status banners precede the column labels.
                    listState.firstVisibleItemIndex > 3 ||
                        (listState.firstVisibleItemIndex == 3 && listState.firstVisibleItemScrollOffset > 0)
                }
            }
            val haptics = com.azimulkabir.actua.ui.components.rememberActuaHaptics()
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { haptics.refresh(); onRefresh() },
                modifier = Modifier.fillMaxSize(),
            ) {
            CompositionLocalProvider(LocalTableLayout provides tableLayout) { LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = bottomContentInset(hasFab)),
            ) {
                // The Ready to Budget hero and warnings scroll with the categories; the toolbar stays.
                item(key = "budget-overview", contentType = "budget-overview") {
                    this@Column.AnimatedVisibility(
                        visible = showOverview,
                        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 3 },
                        exit = fadeOut(tween(120)) + slideOutVertically(tween(180)) { -it / 3 },
                    ) {
                        if (budgetView == "Plan") {
                            PlanBudgetOverview(
                                overview = overview,
                                hideDecimalPlaces = hideDecimalPlaces,
                                onClick = { budgetSummaryOpen = true },
                            )
                        } else {
                            BudgetOverviewRow(
                                overview,
                                showSpent = showSpent,
                                hideDecimalPlaces = hideDecimalPlaces,
                                onToBudgetClick = { budgetSummaryOpen = true },
                            )
                        }
                    }
                }
                item(key = "overspent-warning", contentType = "overspent-warning") {
                    this@Column.AnimatedVisibility(
                        visible = showBudgetStatusBanners && overspentCategories.isNotEmpty(),
                        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 3 },
                        exit = fadeOut(tween(120)) + slideOutVertically(tween(180)) { -it / 3 },
                    ) {
                        OverspentWarningBanner(
                            totalOverspentCents = totalOverspentCents,
                            categoryCount = overspentCategories.size,
                            hideDecimalPlaces = hideDecimalPlaces,
                            onClick = {
                                if (overspentCategories.size == 1) {
                                    val (group, category) = overspentCategories.first()
                                    movingBudget = group to category
                                } else {
                                    overspentSheetOpen = true
                                }
                            },
                        )
                    }
                }
                item(key = "uncategorized-warning", contentType = "uncategorized-warning") {
                    this@Column.AnimatedVisibility(
                        visible = showBudgetStatusBanners && uncategorizedTransactions.isNotEmpty(),
                        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 3 },
                        exit = fadeOut(tween(120)) + slideOutVertically(tween(180)) { -it / 3 },
                    ) {
                        UncategorizedWarningBanner(
                            totalUncategorizedCents = totalUncategorizedCents,
                            transactionCount = uncategorizedTransactions.size,
                            hideDecimalPlaces = hideDecimalPlaces,
                            onClick = onShowUncategorizedTransactions,
                        )
                    }
                }
                if (pinColumnLabels) {
                    item(key = "budget-table-columns", contentType = "budget-table-columns") {
                        BudgetTableColumnLabels(tableLayout, showSpent, inset = labelInset)
                    }
                }
                if (flatFavorites != null) {
                    // The Favorites filter lists just the favorite categories, with no group headers, in budget order.
                    // Groups are not collapsible here (there is no header to expand them from).
                    if (flatFavorites.isEmpty()) {
                        item(key = "no-favorites", contentType = "no-favorites") {
                            Text(
                                stringResource(R.string.home_no_favorite_categories),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.lg),
                            )
                        }
                    }
                    val favoriteKeys = uniqueLazyKeys(flatFavorites.map { (group, category) -> "favorite-${group.name}-${category.id ?: category.name}" })
                    itemsIndexed(
                        flatFavorites,
                        key = { index, _ -> favoriteKeys[index] },
                        contentType = { _, row -> categoryRowType(row.second) },
                    ) { index, (group, category) ->
                        categoryRow(group, category, index, flatFavorites.size, true)
                    }
                } else {
                    // Group and category names are not unique (a sync or import can repeat them), and a repeated lazy key crashes.
                    val headerKeys = uniqueLazyKeys(visibleGroups.map { "header-${it.first.name}" })
                    visibleGroups.forEachIndexed { groupIndex, (group, visibleCategories, headerGroup) ->
                    val collapsed = group.name in collapsedGroups
                    val headerType = when {
                        group.isIncome -> "income-header"
                        budgetView == "Plan" -> "plan-header"
                        else -> "table-header"
                    }
                    val groupHeader: @Composable () -> Unit = {
                        val onGroupClick = {
                                saveCollapsedGroups(if (collapsed) {
                                    collapsedGroups - group.name
                                } else {
                                    collapsedGroups + group.name
                                })
                            }
                        if (group.isIncome) {
                            IncomeBudgetGroupHeader(
                                group = headerGroup,
                                collapsed = collapsed,
                                flat = tableStyle == TableStyle.Flat,
                                hideDecimalPlaces = hideDecimalPlaces,
                                onClick = onGroupClick,
                                onLongClick = { selectedGroup = group },
                            )
                        } else if (budgetView == "Plan") {
                            PlanBudgetGroupHeader(
                                group = headerGroup,
                                collapsed = collapsed,
                                showTotals = showGroupTotals,
                                hideDecimalPlaces = hideDecimalPlaces,
                                onClick = onGroupClick,
                                onLongClick = { selectedGroup = group },
                            )
                        } else {
                            BudgetGroupHeader(
                                group = headerGroup,
                                collapsed = collapsed,
                                showSpent = showSpent,
                                showTotals = showGroupTotals,
                                stacked = tableStacked,
                                hideDecimalPlaces = hideDecimalPlaces,
                                onClick = onGroupClick,
                                onLongClick = { selectedGroup = group },
                            )
                        }
                    }
                    val headerKey = headerKeys[groupIndex]
                    stickyHeader(key = headerKey, contentType = headerType) {
                        if (pinColumnLabels) {
                            // The visual offset can move a header over rows before LazyColumn pins it.
                            Box(Modifier.zIndex(1f).offset {
                                if (!columnLabelsPinned) return@offset IntOffset.Zero
                                val headers = listState.layoutInfo.visibleItemsInfo.filter {
                                    it.contentType == "income-header" || it.contentType == "table-header"
                                }
                                val index = headers.indexOfFirst { it.key == headerKey }
                                val current = headers.getOrNull(index) ?: return@offset IntOffset.Zero
                                if (current.offset > columnLabelHeight) return@offset IntOffset.Zero
                                val next = headers.getOrNull(index + 1)
                                val top = minOf(columnLabelHeight, next?.let { it.offset - current.size } ?: columnLabelHeight)
                                IntOffset(0, (top - current.offset).coerceAtLeast(0))
                            }) { groupHeader() }
                        } else {
                            groupHeader()
                        }
                    }
                    val categoryKeys = uniqueLazyKeys(visibleCategories.map { "${headerKeys[groupIndex]}-${it.id ?: it.name}" })
                    itemsIndexed(
                        visibleCategories,
                        key = { index, _ -> categoryKeys[index] },
                        contentType = { _, category -> categoryRowType(category) },
                    ) { index, category ->
                        categoryRow(group, category, index, visibleCategories.size, !collapsed)
                    }
                    }
                }
                // The Transaction button's clearance already ends the list, so the spacer would double the gap above it.
                if (!hasFab) item { Spacer(Modifier.height(20.dp)) }
            } }
                if (pinColumnLabels && columnLabelsPinned) {
                    BudgetTableColumnLabels(
                        tableLayout,
                        showSpent,
                        Modifier.onSizeChanged { columnLabelHeight = it.height },
                        inset = labelInset,
                    )
                }
            }
        }
    } }

    selectedCategory?.let { category ->
        val parent = groups.firstOrNull { category in it.categories } ?: return@let
        CategoryActionsSheet(
            category = category,
            onDismiss = { selectedCategory = null },
            onRename = { selectedCategory = null; renamingCategory = parent to category },
            onEditIcon = category.id?.takeIf { displayOptions.showCategoryIcons && categoryIconEditor != null }?.let { id ->
                { selectedCategory = null; editingCategoryIconId = id }
            },
            onDelete = category.id?.let {
                {
                    selectedCategory = null
                    deletingCategory = parent to category
                }
            },
            onEditBudget = { selectedCategory = null; editingBudget = parent to category },
            onSetTarget = { selectedCategory = null; onEditAutomations(parent, category) },
            onDetails = { selectedCategory = null; categoryDetails = parent to category },
            onTransactionsThisMonth = { selectedCategory = null; onShowCategoryTransactions(category, true, false) },
            onAllTransactions = { selectedCategory = null; onShowCategoryTransactions(category, false, false) },
            onMoveMoney = { selectedCategory = null; movingBudget = parent to category },
            // Envelope budgets only: Actual 26.11's "Fund goal from To Budget".
            fundGoalCents = if (category.isIncome) null else overview.toBudgetCents?.let(category::goalFundAmountCents),
            hideDecimalPlaces = hideDecimalPlaces,
            onFundGoal = { amount ->
                selectedCategory = null
                onSummaryMove(parent.name, category.name, amount, false)
            },
            budgetActions = category.id != null && (!category.isIncome || overview.toBudgetCents == null),
            onBudgetAction = { action ->
                selectedCategory = null
                if (action == CategoryBudgetAction.COPY_TO_YEAR_END) copyToYearEnd = category
                else category.id?.let { onCategoryBudgetAction(it, action) }
            },
            // Envelope income categories hold automatically through their carryover flag.
            incomeHold = category.carryoverEnabled.takeIf { category.isIncome && overview.toBudgetCents != null && category.id != null },
            onSetIncomeHold = { enabled ->
                selectedCategory = null
                onSetCategoryCarryover(category.id.orEmpty(), enabled)
            },
            favorite = category.id in favoriteCategoryIds,
            onFavoriteChange = { favorite ->
                category.id?.let {
                    onFavoriteCategoryChange(it, favorite)
                    onFavoriteFeedback(category.name, favorite)
                }
                selectedCategory = null
            },
            hidden = category.hidden,
            onSetHidden = { hidden ->
                onSetCategoryHidden(parent.name, category.name, hidden) { selectedCategory = null }
            },
        )
    }
    deletingCategory?.let { (group, category) ->
        CategoryDeleteDialog(
            categoryName = category.name,
            loadPlan = { loadCategoryDeletePlan(group.name, category.name) },
            onDismiss = { deletingCategory = null },
            onDelete = { target -> onDeleteCategory(group.name, category.name, target) { deletingCategory = null } },
        )
    }
    deletingGroup?.let { name ->
        val categoryGroups by produceState<List<ActualCategoryGroup>>(emptyList(), name) {
            value = loadCategoryGroupsForDelete?.invoke().orEmpty()
        }
        categoryGroups.firstOrNull { it.name == name }?.let { group ->
            CategoryGroupDeleteDialog(
                group = group,
                targetGroups = categoryGroups.filterNot { it.isIncome || it.id == group.id },
                onDismiss = { deletingGroup = null },
                onDelete = { target ->
                    deletingGroup = null
                    onDeleteGroup(group.id, target)
                },
            )
        }
    }
    editingCategoryIconId?.let { EditCategoryIconSheet(it) { editingCategoryIconId = null } }
    if (addingGroup && onCreateGroup != null) {
        RenameDialog(
            title = stringResource(R.string.categories_new_group),
            currentName = "",
            onDismiss = { addingGroup = false },
            onSave = { name ->
                addingGroup = false
                onCreateGroup(name)
            },
        )
    }
    if (addingCategory && groups.isNotEmpty()) {
        NewCategoryDialog(
            groups = groups.map { it.name },
            onDismiss = { addingCategory = false },
            onSave = { groupName, name ->
                addingCategory = false
                onCreateCategory(groupName, name)
            },
        )
    }
    addingCategoryTo?.let { group ->
        NewCategoryDialog(
            groups = listOf(group),
            onDismiss = { addingCategoryTo = null },
            onSave = { groupName, name ->
                addingCategoryTo = null
                onCreateCategory(groupName, name)
            },
        )
    }
    selectedGroup?.let { group ->
        val categoryCount = groups.firstOrNull { it.name == group.name }?.categories?.size ?: 0
        GroupActionsSheet(
            group = group,
            onDismiss = { selectedGroup = null },
            onRename = { selectedGroup = null; renamingGroup = group },
            onAddCategory = {
                selectedGroup = null
                addingCategoryTo = group.name
            },
            onSort = onSortCategories?.takeIf { categoryCount > 1 }?.let { sort ->
                { descending ->
                    selectedGroup = null
                    sort(group.name, descending)
                }
            },
            onDelete = if (!group.isIncome && loadCategoryGroupsForDelete != null) {
                {
                    selectedGroup = null
                    deletingGroup = group.name
                }
            } else null,
            hidden = group.hidden,
            onSetHidden = { hidden ->
                onSetGroupHidden(group.name, hidden) { selectedGroup = null }
            },
            onResetIncomeHold = if (group.isIncome && overview.toBudgetCents != null) ({
                selectedGroup = null
                onResetIncomeHold()
            }) else null,
            onApplyTemplate = { overwrite ->
                selectedGroup = null
                templateGroupTarget = group
                overwriteTemplates = overwrite
                onRefreshNoteTemplates()
                templatePreviewOpen = true
            },
        )
    }
    if (zeroBudgetPreviewOpen) {
        // A tracking budget has no "To Budget" amount.
        val trackingBudget = overview.toBudgetCents == null
        val zeroBudgetPreview = remember(groups, month, trackingBudget) {
            ZeroBudgetPlanner.preview(groups, month, trackingBudget)
        }
        BudgetTemplatePreviewSheet(
            preview = zeroBudgetPreview,
            hideDecimalPlaces = hideDecimalPlaces,
            onDismiss = { zeroBudgetPreviewOpen = false },
            onApply = { preview -> onApplyBudgetTemplate(preview); zeroBudgetPreviewOpen = false },
            title = stringResource(R.string.budget_set_budgets_zero),
            description = stringResource(
                R.string.budget_zero_intro,
                formatMonth(month),
            ),
            upToDateMessage = stringResource(R.string.budget_zero_up_to_date),
            unchangedPlural = R.plurals.budget_categories_already_current,
        )
    }
    averagePreview?.let { (months, preview) ->
        BudgetTemplatePreviewSheet(
            preview = preview,
            hideDecimalPlaces = hideDecimalPlaces,
            onDismiss = { averagePreview = null },
            onApply = { onApplyBudgetTemplate(it); averagePreview = null },
            title = averageBudgetTitle(months),
            description = stringResource(
                R.string.budget_average_intro,
                formatMonth(month),
                months,
            ),
            upToDateMessage = stringResource(R.string.budget_average_up_to_date),
            unchangedPlural = R.plurals.budget_categories_already_current,
        )
    }
    copyToYearEnd?.let { category ->
        AlertDialog(
            onDismissRequest = { copyToYearEnd = null },
            title = { Text(stringResource(R.string.budget_copy_year_end_title)) },
            text = {
                Text(stringResource(
                    R.string.budget_copy_year_end_body,
                    category.name,
                    formatMoneyCents(category.assignedCents, hideDecimalPlaces),
                    formatMonth(month),
                ))
            },
            confirmButton = {
                TextButton(onClick = {
                    category.id?.let { onCategoryBudgetAction(it, CategoryBudgetAction.COPY_TO_YEAR_END) }
                    copyToYearEnd = null
                }) { Text(stringResource(R.string.budget_copy)) }
            },
            dismissButton = { TextButton(onClick = { copyToYearEnd = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
    cleanupPreview?.let { preview ->
        CleanupPreviewSheet(
            preview = preview,
            hideDecimalPlaces = hideDecimalPlaces,
            onDismiss = { cleanupPreview = null },
            onApply = { onApplyCleanup(it); cleanupPreview = null },
        )
    }
    if (templatePreviewOpen) {
        val templateGroups = templateGroupTarget?.let { target -> groups.filter { it.name == target.name } } ?: groups
        BudgetTemplatePreviewSheet(
            preview = remember(templateGroups, month, overview.toBudgetCents, overwriteTemplates, scheduleFunding, templateHideFraction, loanSnoozedMonths) {
                BudgetTemplatePlanner.preview(
                    templateGroups, month, overview.toBudgetCents ?: Long.MAX_VALUE, overwriteTemplates,
                    scheduleFunding, templateHideFraction,
                    snoozedCategoryIds = loanSnoozedMonths.filterValues { it == month }.keys,
                )
            },
            hideDecimalPlaces = hideDecimalPlaces,
            onDismiss = { templatePreviewOpen = false; templateGroupTarget = null },
            onApply = { preview -> onApplyBudgetTemplate(preview); templatePreviewOpen = false; templateGroupTarget = null },
            title = templateGroupTarget?.let { stringResource(R.string.budget_review_template_named, it.name) }
                ?: stringResource(R.string.budget_review_template),
        )
    }
    editingBudget?.let { (group, category) ->
        EditBudgetAmountSheet(
            conventionalAmountEntry = conventionalAmountEntry,
            sourceGroup = group,
            category = category,
            month = month,
            groups = groups,
            toBudgetCents = overview.toBudgetCents ?: 0L,
            hideDecimalPlaces = hideDecimalPlaces,
            startInMoveMode = false,
            startInAutoAssignMode = false,
            scheduleFunding = scheduleFunding,
            onDismiss = { editingBudget = null },
            onDetails = { editingBudget = null; categoryDetails = group to category },
            onSave = { amount ->
                onSetBudgetAmount(group.name, category.name, amount)
                editingBudget = null
            },
            onMove = { fromGroup, fromCategory, toGroup, toCategory, amount ->
                onTransferBudget(fromGroup, fromCategory, toGroup, toCategory, amount)
                editingBudget = null
            },
        )
    }
    renamingCategory?.let { (group, category) -> EditCategoryDialog(stringResource(R.string.budget_rename_category), category.name, category.id,
        onDismiss = { renamingCategory = null }, onRename = { name ->
            onRenameCategory(group.name, category.name, name); renamingCategory = null
        }) }
    renamingGroup?.let { group -> RenameDialog(stringResource(R.string.budget_rename_group), group.name,
        onDismiss = { renamingGroup = null }, onSave = { name -> onRenameGroup(group.name, name); renamingGroup = null }) }
    fundingCategory?.let { (group, category) ->
        FundingActionsSheet(
            category = category,
            onDismiss = { fundingCategory = null },
            onEditAssigned = {
                fundingCategory = null
                editingBudget = group to category
            },
            onMoveMoney = {
                fundingCategory = null
                movingBudget = group to category
            },
        )
    }
    if (budgetSummaryOpen) {
        BudgetSummarySheet(
            conventionalAmountEntry = conventionalAmountEntry,
            toBudgetCents = overview.toBudgetCents ?: 0L,
            bufferedCents = overview.bufferedCents,
            autoBufferedCents = overview.autoBufferedCents,
            groups = groups,
            hideDecimalPlaces = hideDecimalPlaces,
            onDismiss = { budgetSummaryOpen = false },
            onMoveToCategory = { group, category, amount ->
                onSummaryMove(group, category, amount, (overview.toBudgetCents ?: 0L) < 0L)
                budgetSummaryOpen = false
            },
            onHoldForNextMonth = { amount ->
                onHoldForNextMonth(amount)
                budgetSummaryOpen = false
            },
            onResetNextMonthBuffer = {
                onResetNextMonthBuffer()
                budgetSummaryOpen = false
            },
            onDisableAutoHold = {
                onResetIncomeHold()
                budgetSummaryOpen = false
            },
        )
    }
    val detailsDirection = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    AnimatedContent(
        targetState = categoryDetails,
        modifier = Modifier.fillMaxSize(),
        contentKey = { it?.second?.categoryKey },
        transitionSpec = {
            detailNavigationMotion(opening = targetState != null, direction = detailsDirection)
        },
        label = "Category details motion",
    ) { shownDetails ->
        val (group, category) = shownDetails ?: return@AnimatedContent
        // Otherwise this filters and sorts the whole transaction list on every recomposition
        // of BudgetScreen while the details sheet is open, to keep only the top 3.
        val recentCategoryTransactions = remember(allTransactions, category.categoryKey) {
            recentTransactionsForCategory(allTransactions, category)
        }
        CategoryDetailsScreen(
            modifier = modifier,
            active = categoryDetails?.second?.categoryKey == category.categoryKey,
            category = category,
            month = month,
            hideDecimalPlaces = hideDecimalPlaces,
            onDismiss = { categoryDetails = null },
            onSaveNote = { note -> onSetCategoryNote(category.id.orEmpty(), note) },
            onSetCarryover = { enabled -> onSetCategoryCarryover(category.id.orEmpty(), enabled) },
            onEditBudget = { categoryDetails = null; editingBudget = group to category },
            onMoveMoney = { categoryDetails = null; movingBudget = group to category },
            onAutoAssign = { categoryDetails = null; autoAssignBudget = group to category },
            onEditTarget = { onEditAutomations(group, category) },
            transactions = recentCategoryTransactions,
            onRename = { categoryDetails = null; renamingCategory = group to category },
            onTransactionsThisMonth = { onShowCategoryTransactions(category, true, true) },
            onAllTransactions = { onShowCategoryTransactions(category, false, true) },
            hidden = category.hidden,
            favorite = category.id in favoriteCategoryIds,
            onFavoriteChange = { favorite ->
                category.id?.let {
                    onFavoriteCategoryChange(it, favorite)
                    onFavoriteFeedback(category.name, favorite)
                }
            },
            onSetHidden = { hidden ->
                onSetCategoryHidden(group.name, category.name, hidden) { categoryDetails = null }
            },
            loadDeletePlan = { loadCategoryDeletePlan(group.name, category.name) },
            onDelete = { transferToId ->
                onDeleteCategory(group.name, category.name, transferToId) { categoryDetails = null }
            },
            onEditTransaction = onEditTransaction,
            onDeleteTransaction = onDeleteTransaction,
            scheduleFunding = scheduleFunding,
            showNotes = showNotes,
        )
    }
    movingBudget?.let { (group, category) ->
        EditBudgetAmountSheet(
            conventionalAmountEntry = conventionalAmountEntry,
            sourceGroup = group,
            category = category,
            month = month,
            groups = groups,
            toBudgetCents = overview.toBudgetCents ?: 0L,
            hideDecimalPlaces = hideDecimalPlaces,
            startInMoveMode = true,
            startInAutoAssignMode = false,
            scheduleFunding = scheduleFunding,
            onDismiss = { movingBudget = null },
            onDetails = { movingBudget = null; categoryDetails = group to category },
            onSave = { amount ->
                onSetBudgetAmount(group.name, category.name, amount)
                movingBudget = null
            },
            onMove = { fromGroup, fromCategory, toGroup, toCategory, amount ->
                onTransferBudget(fromGroup, fromCategory, toGroup, toCategory, amount)
                movingBudget = null
            },
        )
    }
    if (overspentSheetOpen) {
        OverspentCategoriesSheet(
            categories = overspentCategories,
            hideDecimalPlaces = hideDecimalPlaces,
            onDismiss = { overspentSheetOpen = false },
            onSelect = { group, category ->
                overspentSheetOpen = false
                movingBudget = group to category
            },
        )
    }
    autoAssignBudget?.let { (group, category) ->
        EditBudgetAmountSheet(
            conventionalAmountEntry = conventionalAmountEntry,
            sourceGroup = group,
            category = category,
            month = month,
            groups = groups,
            toBudgetCents = overview.toBudgetCents ?: 0L,
            hideDecimalPlaces = hideDecimalPlaces,
            startInMoveMode = false,
            startInAutoAssignMode = true,
            scheduleFunding = scheduleFunding,
            onDismiss = { autoAssignBudget = null },
            onDetails = { autoAssignBudget = null; categoryDetails = group to category },
            onSave = { amount ->
                onSetBudgetAmount(group.name, category.name, amount)
                autoAssignBudget = null
            },
            onMove = { fromGroup, fromCategory, toGroup, toCategory, amount ->
                onTransferBudget(fromGroup, fromCategory, toGroup, toCategory, amount)
                autoAssignBudget = null
            },
        )
    }
    }
}

/** Width of each side of the Budget toolbar, so the month selector stays centred between them. */
private val BudgetToolbarSide = 72.dp

/**
 * The Budget toolbar: the chosen app icon opens the Budget menu, the month selector sits in the
 * centre with previous/next arrows, and Search is on the right.
 */
@Composable
private fun BudgetToolbar(
    month: String,
    onMonthChange: (String) -> Unit,
    monthRange: ClosedRange<java.time.YearMonth>?,
    appIcon: AppIcon,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    budgetView: String,
    displayOptions: BudgetDisplayOptions,
    onBudgetAction: (BudgetMenuAction) -> Unit,
    onBudgetViewChange: (String) -> Unit,
    onDisplayOptionsChange: (BudgetDisplayOptions) -> Unit,
    onExpandAll: () -> Unit,
    onCollapseAll: () -> Unit,
    onSearch: () -> Unit,
    onAddCategory: (() -> Unit)?,
    onAddGroup: (() -> Unit)?,
    onEditOrder: (() -> Unit)?,
    /** The selected month's note; null hides the entry (global Notes display setting is off). */
    monthNote: String?,
    onSetMonthNote: (String) -> Unit,
    budgetOptions: List<BudgetSelectionItem>,
    activeBudgetId: String?,
    onBudgetChange: (String) -> Unit,
    groups: List<BudgetGroup>,
    onUnhideCategory: (group: String, category: String) -> Unit,
    onUnhideGroup: (group: String) -> Unit,
    /** The synced budget type; null leaves Budget type out of the menu. */
    budgetType: String?,
    /** Changes the budget type once the user has confirmed it. */
    onBudgetTypeChange: (String) -> Unit,
    hideIncomeGroup: Boolean,
    onHideIncomeGroupChange: ((Boolean) -> Unit)?,
) {
    var pendingBudgetType by remember { mutableStateOf<String?>(null) }
    var categoryColorsOpen by remember { mutableStateOf(false) }
    var monthPickerOpen by remember { mutableStateOf(false) }
    var optionsSheetOpen by remember { mutableStateOf(false) }
    var hiddenCategoriesOpen by remember { mutableStateOf(false) }
    var monthNoteOpen by remember(month) { mutableStateOf(false) }
    val selectedMonth = remember(month) { java.time.YearMonth.parse(month) }
    val previousMonth = selectedMonth.minusMonths(1)
    val nextMonth = selectedMonth.plusMonths(1)
    val menuLabel = stringResource(R.string.budget_display_options)
    val chooseMonthLabel = stringResource(R.string.budget_choose_month)
    val underlineColor = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.sm, vertical = Spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.align(Alignment.CenterStart)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .width(BudgetToolbarSide)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { onMenuOpenChange(true) }
                    .semantics(mergeDescendants = true) { contentDescription = menuLabel }
                    .padding(horizontal = 4.dp),
            ) {
                // The monochrome layer keeps the adaptive-icon safe zone, so it is drawn larger than a plain 24dp glyph.
                Icon(
                    painterResource(appIcon.monochromeRes),
                    contentDescription = null,
                    modifier = Modifier.size(46.dp),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                    Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            BudgetMenu(
                expanded = menuOpen,
                budgetOptions = budgetOptions,
                activeBudgetId = activeBudgetId,
                onSelectBudget = {
                    onMenuOpenChange(false)
                    onBudgetChange(it)
                },
                budgetType = budgetType,
                onBudgetTypeChange = {
                    onMenuOpenChange(false)
                    pendingBudgetType = it
                },
                onBudgetAction = { action ->
                    onMenuOpenChange(false)
                    onBudgetAction(action)
                },
                planView = budgetView == "Plan",
                onPlanViewChange = {
                    onBudgetViewChange(if (it) "Plan" else "Table")
                    onMenuOpenChange(false)
                },
                onEditOrder = onEditOrder,
                onExpandAll = onExpandAll,
                onCollapseAll = onCollapseAll,
                onAddCategory = onAddCategory?.let {
                    {
                        onMenuOpenChange(false)
                        it()
                    }
                },
                onAddGroup = onAddGroup?.let {
                    {
                        onMenuOpenChange(false)
                        it()
                    }
                },
                monthNote = monthNote,
                onMonthNote = {
                    onMenuOpenChange(false)
                    monthNoteOpen = true
                },
                onDisplayOptions = {
                    onMenuOpenChange(false)
                    optionsSheetOpen = true
                },
                onDismiss = { onMenuOpenChange(false) },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = BudgetToolbarSide),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { onMonthChange(previousMonth.toString()) },
                enabled = monthRange == null || previousMonth >= monthRange.start,
            ) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = stringResource(R.string.budget_previous_month))
            }
            Box(
                modifier = Modifier.weight(1f, fill = false)
                    .heightIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(role = Role.Button, onClickLabel = chooseMonthLabel) { monthPickerOpen = true }
                    .padding(horizontal = Spacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                ShrinkToFitText(
                    formatMonth(month),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.monthPickerUnderline(underlineColor),
                )
            }
            IconButton(
                onClick = { onMonthChange(nextMonth.toString()) },
                enabled = monthRange == null || nextMonth <= monthRange.endInclusive,
            ) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = stringResource(R.string.budget_next_month))
            }
        }
        IconButton(onClick = onSearch, modifier = Modifier.align(Alignment.CenterEnd)) {
            Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.common_search_actua))
        }
    }
    if (monthNoteOpen && monthNote != null) {
        ActuaNoteEditorSheet(
            initialNote = monthNote,
            placeholder = stringResource(R.string.budget_month_note),
            onDismiss = { monthNoteOpen = false },
            onSave = {
                onSetMonthNote(it)
                monthNoteOpen = false
            },
        )
    }
    if (monthPickerOpen) {
        BudgetMonthPicker(
            selectedMonth = month,
            range = monthRange,
            onDismiss = { monthPickerOpen = false },
            onSelect = {
                onMonthChange(it)
                monthPickerOpen = false
            },
        )
    }
    if (optionsSheetOpen) {
        val hiddenCount = remember(groups) { groups.count { it.hidden } + groups.sumOf { group -> group.categories.count { it.hidden } } }
        BudgetDisplayOptionsSheet(
            options = displayOptions,
            onOptionsChange = onDisplayOptionsChange,
            planView = budgetView == "Plan",
            onDismiss = { optionsSheetOpen = false },
            hiddenCount = hiddenCount,
            onOpenHiddenCategories = {
                optionsSheetOpen = false
                hiddenCategoriesOpen = true
            },
            hideIncomeGroup = hideIncomeGroup,
            onHideIncomeGroupChange = onHideIncomeGroupChange,
            onOpenCategoryColors = {
                optionsSheetOpen = false
                categoryColorsOpen = true
            },
        )
    }
    if (categoryColorsOpen) {
        // Back from the colors returns to Display options, where they were opened.
        CategoryStatusColorsSheet(onDismiss = {
            categoryColorsOpen = false
            optionsSheetOpen = true
        })
    }
    pendingBudgetType?.let { newType ->
        BudgetTypeConfirmDialog(
            newType = newType,
            onConfirm = {
                pendingBudgetType = null
                onBudgetTypeChange(newType)
            },
            onDismiss = { pendingBudgetType = null },
        )
    }
    if (hiddenCategoriesOpen) {
        HiddenCategoriesSheet(
            groups = groups,
            onUnhideCategory = onUnhideCategory,
            onUnhideGroup = onUnhideGroup,
            // Back from the list returns to Display options, where it was opened.
            onDismiss = {
                hiddenCategoriesOpen = false
                optionsSheetOpen = true
            },
        )
    }
}

@Composable
private fun BudgetCategoryFilterRow(
    selected: String,
    onSelect: (String) -> Unit,
    favoritesOnly: Boolean,
    onFavoritesOnlyChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .horizontalScroll(androidx.compose.foundation.rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BudgetCategoryView.entries.forEach { view ->
            val isSelected = view.label == selected
            FilterChip(
                selected = isSelected,
                onClick = {
                    onSelect(if (view == BudgetCategoryView.ALL || isSelected) BudgetCategoryView.ALL.label else view.label)
                },
                label = { Text(stringResource(view.labelRes)) },
            )
        }
        FilterChip(
            selected = favoritesOnly,
            onClick = { onFavoritesOnlyChange(!favoritesOnly) },
            label = { Text(stringResource(R.string.budget_favorites)) },
            leadingIcon = { Icon(if (favoritesOnly) Icons.Filled.Star else Icons.Outlined.StarBorder, null) },
        )
    }
}

@Composable
private fun BudgetMonthPicker(
    selectedMonth: String,
    range: ClosedRange<java.time.YearMonth>?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val selected = remember(selectedMonth) { java.time.YearMonth.parse(selectedMonth) }
    var displayedYear by remember(selectedMonth) { mutableStateOf(selected.year) }
    val monthNames = remember {
        (1..12).map { monthNumber ->
            java.time.Month.of(monthNumber).getDisplayName(
                java.time.format.TextStyle.SHORT,
                java.util.Locale.getDefault(),
            )
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { displayedYear-- }, enabled = range == null || displayedYear > range.start.year) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.budget_previous_year))
                }
                Text(
                    displayedYear.toString(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                IconButton(onClick = { displayedYear++ }, enabled = range == null || displayedYear < range.endInclusive.year) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = stringResource(R.string.budget_next_year))
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                monthNames.chunked(3).forEachIndexed { rowIndex, rowMonths ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowMonths.forEachIndexed { columnIndex, label ->
                            val monthNumber = rowIndex * 3 + columnIndex + 1
                            val isSelected = displayedYear == selected.year && monthNumber == selected.monthValue
                            TextButton(
                                onClick = {
                                    onSelect(java.time.YearMonth.of(displayedYear, monthNumber).toString())
                                },
                                enabled = range == null || java.time.YearMonth.of(displayedYear, monthNumber) in range,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.textButtonColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else androidx.compose.ui.graphics.Color.Transparent,
                                ),
                            ) {
                                Text(label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSelect(java.time.YearMonth.now().toString())
            }) { Text(stringResource(R.string.budget_current_month)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun formatMonth(month: String): String {
    val locale = LocalConfiguration.current.locales[0]
    return java.time.YearMonth.parse(month)
        .format(java.time.format.DateTimeFormatter.ofPattern("MMM yyyy", locale))
}

/**
 * Newest [limit] transactions in [category]; callers pass the unfiltered list (#1207). Matches by id, because
 * the same category name can exist in two groups; a category or transaction without an id falls back to the name.
 */
internal fun recentTransactionsForCategory(
    transactions: List<Transaction>,
    category: BudgetCategory,
    limit: Int = 3,
): List<Transaction> =
    transactions.filter { transaction ->
        val id = category.id
        if (id != null && transaction.categoryId != null) transaction.categoryId == id else transaction.category == category.name
    }.sortedByDescending { it.date }.take(limit)

/**
 * On-budget transactions with no category in [month] ("yyyy-MM"). Actua's category fallback
 * ([Transaction.category] literally "Uncategorized") already excludes off-budget accounts,
 * transfers ("") and split parents ("Split"), so this only needs to match that literal and date.
 */
internal fun uncategorizedTransactionsForBudgetMonth(transactions: List<Transaction>, month: String): List<Transaction> {
    val monthDigits = month.replace("-", "")
    return transactions.filter { it.category == "Uncategorized" && it.date.filter(Char::isDigit).startsWith(monthDigits) }
}

/** The overview lead cell's localized label; [toBudgetLabelRes] is the envelope variant's label. */
@Composable
private fun overviewLeadLabel(overview: BudgetOverview, toBudgetLabelRes: Int): String =
    when (overview.leadKind) {
        BudgetOverview.LeadKind.TO_BUDGET -> stringResource(toBudgetLabelRes)
        BudgetOverview.LeadKind.PROJECTED_SAVINGS -> stringResource(R.string.budget_projected_savings)
        BudgetOverview.LeadKind.OVERSPENT -> stringResource(R.string.budget_overspent)
        BudgetOverview.LeadKind.SAVED -> stringResource(R.string.budget_saved)
    }

/** Ready to Budget in an accent-tinted row with signed coloring for the amount. */
@Composable
private fun PlanBudgetOverview(
    overview: BudgetOverview,
    hideDecimalPlaces: Boolean,
    onClick: () -> Unit,
) {
    val leadLabel = overviewLeadLabel(overview, R.string.budget_ready_to_budget)
    val leadCents = overview.leadValue
    val amount = leadCents?.let { formatMoneyCents(it, hideDecimalPlaces) } ?: "—"
    val colors = MaterialTheme.colorScheme
    val bannerFill = colors.primary
    val contentColor = statusTextColor(bannerFill)
    val amountColor = signedBalanceColor(leadCents ?: 0L)?.let { statusTextColor(it) }
        ?: colors.onSurfaceVariant
    val flat = isFlatLayout()
    Surface(
        onClick = onClick,
        color = bannerFill.copy(alpha = 0.16f),
        contentColor = contentColor,
        // The same corner radius as the category group cards below it; a full-width band in Flat.
        shape = if (flat) RectangleShape else MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(
            horizontal = if (flat) 0.dp else Spacing.screenHorizontal,
            vertical = if (flat) 0.dp else Spacing.xs,
        ),
    ) {
        Column(
            modifier = Modifier
                .heightIn(min = 56.dp)
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
                // One announcement for the whole card, as the hero it replaces had.
                .semantics(mergeDescendants = true) { contentDescription = "$leadLabel $amount" },
            verticalArrangement = Arrangement.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    leadLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(Spacing.md))
                // The amount never truncates; the caption gives way first.
                Text(
                    amount,
                    style = AmountTypography.headlineAmount,
                    color = amountColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (overview.bufferedCents != 0L) {
                Text(
                    stringResource(
                        R.string.budget_held_for_next_month,
                        formatMoneyCents(overview.bufferedCents, hideDecimalPlaces),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.78f),
                )
            }
        }
    }
}

@Composable
private fun OverspentWarningBanner(
    totalOverspentCents: Long,
    categoryCount: Int,
    hideDecimalPlaces: Boolean,
    onClick: () -> Unit,
) {
    // Tinted with the (user-configurable) Overspent status color, like an overspent category's
    // balance pill, so the banner and the rows it points to read as the same severity.
    val overspent = categoryStatusColor(BudgetProgressState.OVERSPENT)
    BudgetWarningCard(
        icon = Icons.Outlined.ErrorOutline,
        title = pluralStringResource(R.plurals.budget_overspent_warning, categoryCount, categoryCount),
        subtitle = stringResource(R.string.budget_tap_to_cover),
        amount = formatMoneyCents(totalOverspentCents, hideDecimalPlaces),
        containerColor = overspent.copy(alpha = 0.16f),
        contentColor = overspent,
        onClick = onClick,
    )
}

@Composable
private fun UncategorizedWarningBanner(
    totalUncategorizedCents: Long,
    transactionCount: Int,
    hideDecimalPlaces: Boolean,
    onClick: () -> Unit,
) {
    // A to-do rather than a problem, so it takes the warning tone instead of the overspent red.
    val warning = MaterialTheme.colorScheme.warning
    BudgetWarningCard(
        icon = Icons.Outlined.Category,
        title = pluralStringResource(R.plurals.budget_uncategorized_warning, transactionCount, transactionCount),
        subtitle = stringResource(R.string.budget_tap_to_categorize),
        amount = formatMoneyCents(totalUncategorizedCents, hideDecimalPlaces),
        containerColor = warning.copy(alpha = 0.16f),
        contentColor = warning,
        onClick = onClick,
    )
}

/** A tinted icon row card: icon, title over a hint, the amount and a chevron. */
@Composable
private fun BudgetWarningCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    amount: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    val flat = budgetSurfacesFlat()
    Surface(
        onClick = onClick,
        color = containerColor,
        contentColor = contentColor,
        // Match the flat table's full-width, square edges.
        shape = if (flat) RectangleShape else MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(
            horizontal = if (flat) 0.dp else Spacing.screenHorizontal,
            vertical = if (flat) 0.dp else Spacing.xs,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.formRowMinHeight)
                .padding(start = Spacing.lg, end = Spacing.sm, top = Spacing.sm, bottom = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = contentColor)
            Spacer(Modifier.width(Spacing.lg))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                    color = contentColor)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = contentColor.copy(alpha = 0.85f))
            }
            Text(amount, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                color = contentColor, modifier = Modifier.padding(start = Spacing.sm))
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = contentColor)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OverspentCategoriesSheet(
    categories: List<Pair<BudgetGroup, BudgetCategory>>,
    hideDecimalPlaces: Boolean,
    onDismiss: () -> Unit,
    onSelect: (BudgetGroup, BudgetCategory) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        ActuaSheetContent {
            Column {
                ActuaSheetTitle(stringResource(R.string.budget_cover_overspending))
                Text(
                    stringResource(R.string.budget_choose_category_to_cover),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.xl),
                )
            }
            ActuaSheetCard {
                categories.forEachIndexed { index, (group, category) ->
                    if (index > 0) ActuaCardDivider(inset = Spacing.lg)
                    PreviewChangeRow(
                        title = category.name,
                        subtitle = group.name,
                        value = formatMoneyCents(category.balanceCents, hideDecimalPlaces),
                        valueColor = statusTextColor(categoryStatusColor(BudgetProgressState.OVERSPENT), tinted = false),
                        onClick = { onSelect(group, category) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlanBudgetGroupHeader(
    group: BudgetGroup,
    collapsed: Boolean,
    showTotals: Boolean,
    hideDecimalPlaces: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val assigned = group.categories.sumOf { it.assignedCents }
    val available = group.categories.sumOf { it.balanceCents }
    val compactHeader = LocalConfiguration.current.screenWidthDp < 400 || LocalDensity.current.fontScale >= 1.5f
    val flat = isFlatLayout()
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .budgetGroupHeaderSurface(flat)
                .budgetGroupHeaderClick(flat = false, collapsed, group.name, onClick, onLongClick)
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BudgetGroupName(group, collapsed, Modifier.weight(1f), maxLines = 1)
            if (showTotals) {
                // Budgeted only fits beside Balance on wider screens at normal font sizes.
                if (collapsed && !compactHeader) {
                    AmountColumn(stringResource(budgetLabels().budgeted), assigned, Modifier.widthIn(min = 92.dp), hideDecimalPlaces)
                }
                AmountColumn(
                    stringResource(budgetLabels().balance),
                    available,
                    Modifier.widthIn(min = 92.dp),
                    hideDecimalPlaces,
                    balance = true,
                )
            }
        }
    }
}

/**
 * A Plan view category row with the Table view's tap targets: the name line opens details, the Balance pill moves
 * money, and the line below the bar splits in two, Budgeted on the left (edit) and Spent on the right
 * (transactions). Each half is tappable across its whole width. Long press anywhere opens the category actions.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlanBudgetCategoryRow(
    category: BudgetCategory,
    emoji: String?,
    reserveIconSlot: Boolean,
    showSpendingDetails: Boolean,
    showProgressBar: Boolean,
    position: GroupPosition,
    hideDecimalPlaces: Boolean,
    onOpenDetails: () -> Unit,
    onEditBudget: () -> Unit,
    onOpenSpending: () -> Unit,
    onMoveMoney: () -> Unit,
    onLongClick: () -> Unit,
    scheduleFunding: List<BudgetScheduleFunding> = emptyList(),
    swipeActions: List<CustomAccessibilityAction> = emptyList(),
) {
    val balanceGoal = category.balanceGoalProgress(scheduleFunding)
    val actionsLabel = stringResource(R.string.budget_category_options)
    val detailsLabel = stringResource(R.string.budget_budget_details)
    val editLabel = stringResource(R.string.budget_edit_budgeted)
    val spentLabel = stringResource(R.string.budget_transactions_month)
    val balanceLabel = stringResource(
        if (category.balanceCents < 0L) R.string.budget_cover_overspending else R.string.budget_move_money_plain,
    )
    val detailStyle = MaterialTheme.typography.bodySmall
    val detailColor = MaterialTheme.colorScheme.onSurfaceVariant
    // Every target but the Balance pill shares one press state, so a press lights up the whole row.
    val rowInteraction = remember { MutableInteractionSource() }
    val rowPressed by rowInteraction.collectIsPressedAsState()
    val pressAlpha by animateFloatAsState(if (rowPressed) PlanRowPressAlpha else 0f, tween(90), label = "planRowPress")
    val pressColor = MaterialTheme.colorScheme.onSurface
    ActuaGroupedItem(position = position, dividerInset = Spacing.lg) {
        Column(Modifier.fillMaxWidth().drawBehind { drawRect(pressColor.copy(alpha = pressAlpha)) }.semantics {
            // TalkBack can reach every action from the row as well as from each target.
            customActions = listOf(
                CustomAccessibilityAction(detailsLabel) { onOpenDetails(); true },
                CustomAccessibilityAction(editLabel) { onEditBudget(); true },
                CustomAccessibilityAction(spentLabel) { onOpenSpending(); true },
                CustomAccessibilityAction(balanceLabel) { onMoveMoney(); true },
            ) + swipeActions.filter { it.label !in listOf(detailsLabel, editLabel, spentLabel, balanceLabel) }
        }) {
            Column(
                Modifier.fillMaxWidth()
                    .combinedClickable(interactionSource = rowInteraction, indication = null, role = Role.Button,
                        onClickLabel = detailsLabel, onLongClickLabel = actionsLabel,
                        onClick = onOpenDetails, onLongClick = onLongClick)
                    .padding(start = Spacing.lg, end = Spacing.md, top = Spacing.sm, bottom = 2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryStatusDot(category.statusState(scheduleFunding), modifier = Modifier.padding(end = 8.dp))
                            CategoryIconLabel(
                                if (category.hidden) stringResource(R.string.budget_hidden_name, category.name) else category.name,
                                emoji = emoji,
                                reserveSlot = reserveIconSlot,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        category.target?.let {
                            Text(stringResource(it.type.labelRes), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                        }
                    }
                    PlanAmountTarget(balanceLabel, actionsLabel, onMoveMoney, onLongClick, Alignment.Center,
                        Modifier.testTag("planBalanceTarget")) {
                        BalancePill(
                            category.balanceCents,
                            hideDecimalPlaces,
                            status = balanceGoal?.status ?: category.statusState(scheduleFunding),
                            goalFraction = balanceGoal?.unfinishedFraction,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            horizontalPadding = 10.dp,
                            verticalPadding = 3.dp,
                            targetFunding = category.targetFunding(scheduleFunding, balanceGoal),
                            targetType = category.target?.type,
                        )
                    }
                }
            }
            val showBar = showProgressBar && category.showsProgressBar
            // The halves reach up under the bar, so its band is tappable too; with no bar they start right below.
            val lineTop = if (showBar) PlanBarTop + PlanBarHeight + PlanAmountLineGap else PlanAmountLineGap
            Box(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(end = Spacing.md)) {
                PlanAmountTarget(editLabel, actionsLabel, onEditBudget, onLongClick, Alignment.BottomStart,
                    Modifier.weight(1f).testTag("planBudgetedTarget"), rowInteraction = rowInteraction) {
                    PlanAmountLine(lineTop, Modifier.padding(start = Spacing.lg)) {
                    Text(
                        stringResource(budgetLabels().budgetedAmount, formatMoneyCents(category.assignedCents, hideDecimalPlaces)),
                        style = detailStyle, fontWeight = FontWeight.Medium, color = detailColor,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    }
                }
                if (showSpendingDetails) {
                    PlanAmountTarget(spentLabel, actionsLabel, onOpenSpending, onLongClick, Alignment.BottomEnd,
                        Modifier.weight(1f).testTag("planSpentTarget"), rowInteraction = rowInteraction) {
                        PlanAmountLine(lineTop) {
                            Text(
                                stringResource(R.string.budget_spent_amount, formatMoneyCents(category.spentCents, hideDecimalPlaces)),
                                style = detailStyle, fontWeight = FontWeight.Medium, color = detailColor,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
                                tint = detailColor, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            if (showBar) {
                CategoryProgressBar(category, scheduleFunding,
                    Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.md, top = PlanBarTop).height(PlanBarHeight))
            }
            }
        }
    }
}

/**
 * One tap target of a Plan row, as tall as its content. A target given the row's [rowInteraction] is a Budgeted or
 * Spent half and shows its press as the row's highlight; otherwise it wraps the Balance pill and the ripple stays
 * inside the pill.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlanAmountTarget(
    clickLabel: String,
    longClickLabel: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    alignment: Alignment,
    modifier: Modifier = Modifier,
    rowInteraction: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    val rowRipple = rowInteraction != null
    val interactionSource = rowInteraction ?: remember { MutableInteractionSource() }
    Box(
        modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClickLabel = clickLabel,
            onLongClickLabel = longClickLabel,
            onClick = onClick,
            onLongClick = onLongClick,
        ),
        contentAlignment = alignment,
    ) {
        // The pill's touch area reaches a little above and below it; the name column is taller, so the row doesn't grow.
        if (rowRipple) content()
        else Box(Modifier.padding(vertical = 4.dp)) {
            Box(Modifier.clip(CircleShape).indication(interactionSource, ripple())) { content() }
        }
    }
}

/** How strongly a pressed Plan row is tinted with the content color. */
private const val PlanRowPressAlpha = 0.10f

/** Space above the Budgeted and Spent line (below the bar when there is one) and below it, closing the row. */
private val PlanAmountLineGap = 6.dp
private val PlanRowBottom = 10.dp

/** The Budgeted or Spent line, as tall as its text: [top] above it and the row's bottom padding below. */
@Composable
private fun PlanAmountLine(top: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    // Both lines share a minimum height (the chevron's), so Budgeted and Spent centre on the same baseline.
    Row(modifier.padding(top = top, bottom = PlanRowBottom).heightIn(min = 20.dp), verticalAlignment = Alignment.CenterVertically,
        content = content)
}
private val PlanBarTop = 4.dp
private val PlanBarHeight = 5.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IncomeBudgetGroupHeader(
    group: BudgetGroup,
    collapsed: Boolean,
    /** The table view's flat style (see [BudgetGroupHeader]); false for cards and in the Plan view. */
    flat: Boolean,
    hideDecimalPlaces: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val received = group.categories.sumOf { it.balanceCents }
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            modifier = Modifier.fillMaxWidth()
                // The Plan view keeps its own header layout; the Flat layout only makes it a band.
                .budgetGroupHeaderSurface(flat || isFlatLayout())
                .budgetGroupHeaderClick(flat, collapsed, group.name, onClick, onLongClick)
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BudgetGroupName(group, collapsed, Modifier.weight(1f))
            Text(
                stringResource(R.string.budget_received_amount, formatMoneyCents(received, hideDecimalPlaces)),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (received > 0L) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IncomeBudgetCategoryRow(
    category: BudgetCategory,
    emoji: String?,
    reserveIconSlot: Boolean,
    position: GroupPosition,
    /** The table view's flat style (see [CategoryRow]); false for cards and in the Plan view. */
    flat: Boolean,
    /** In the table view (either style) rows are the denser [TableRowMinHeight]; the Plan view keeps its height. */
    table: Boolean,
    hideDecimalPlaces: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    TableGroupedItem(flat = flat, position = position, dividerInset = Spacing.lg) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = if (table) TableRowMinHeight else Sizes.compactRowMinHeight).combinedClickable(
                role = Role.Button, onClick = onClick, onLongClick = onLongClick,
            ).padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryIconLabel(
                if (category.hidden) stringResource(R.string.budget_hidden_name, category.name) else category.name,
                emoji = emoji,
                reserveSlot = reserveIconSlot,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                formatMoneyCents(category.balanceCents, hideDecimalPlaces),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = signedBalanceColor(category.balanceCents)?.let { statusTextColor(it, tinted = false) }
                    ?: MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BudgetOverviewRow(
    overview: BudgetOverview,
    showSpent: Boolean,
    hideDecimalPlaces: Boolean,
    onToBudgetClick: () -> Unit,
) {
    val flat = budgetSurfacesFlat()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = if (flat) RectangleShape else MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(
            horizontal = if (flat) 0.dp else Spacing.screenHorizontal,
            vertical = if (flat) 0.dp else Spacing.xs,
        ),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(
                start = TableRowPadding,
                end = TableRowPadding,
                top = Spacing.sm,
                bottom = Spacing.xs,
            ),
        ) {
            val leadLabel = overviewLeadLabel(overview, R.string.budget_to_budget)
            val leadCents = overview.leadValue
            val leadAmount = leadCents?.let { formatMoneyCents(it, hideDecimalPlaces) } ?: "—"
            val budgeted = formatMoneyCents(overview.budgetedCents, hideDecimalPlaces)
            val spent = formatMoneyCents(overview.spentCents, hideDecimalPlaces)
            val balance = formatMoneyCents(overview.availableCents, hideDecimalPlaces)
            val summaryAction = Modifier.heightIn(min = OverviewSummaryTargetHeight)
                .clip(TablePillShape)
                .clickable(role = Role.Button, onClick = onToBudgetClick)
            val leadValue = @Composable {
                OverviewPill(leadAmount, leadCents ?: 0L, showFill = true)
            }
            val amountCells = @Composable { cell: (Int) -> Modifier ->
                val colors = MaterialTheme.colorScheme
                OverviewCell(stringResource(budgetLabels().budgeted), cell(0), Alignment.End) {
                    TableAmountText(budgeted, FontWeight.SemiBold, colors.onSurface, Modifier.padding(start = TableAmountGap))
                }
                if (showSpent) {
                    OverviewCell(stringResource(R.string.budget_spent), cell(1), Alignment.End) {
                        TableAmountText(spent, FontWeight.SemiBold, colors.onSurface, Modifier.padding(start = TableAmountGap))
                    }
                }
                OverviewCell(stringResource(budgetLabels().balance), cell(2), Alignment.End) {
                    OverviewPill(
                        balance, overview.availableCents, showFill = LocalShowBalancePills.current,
                        modifier = Modifier.offset(x = OverviewPillPadding),
                    )
                }
            }
            val layout = LocalTableLayout.current
            val canUseColumns = LocalDensity.current.fontScale <= TableStackFontScale
            BoxWithConstraints {
                val fits = canUseColumns && (layout != null || tableAmountsFit(
                    maxWidth,
                    lead = TableAmount(leadAmount, OverviewPillPadding * 2),
                    amounts = listOfNotNull(
                        TableAmount(budgeted),
                        if (showSpent) TableAmount(spent) else null,
                        TableAmount(balance, OverviewPillPadding * 2),
                    ),
                ))
                if (fits) {
                    Row {
                        OverviewCell(leadLabel, Modifier.weight(LeadColumnWeight).then(summaryAction), Alignment.Start, leadValue)
                        // Same columns as the table below, so the totals line up with its amounts.
                        amountCells { column ->
                            when {
                                layout == null -> Modifier.weight(1f)
                                column == 0 -> Modifier.width(layout.budgeted)
                                column == 1 -> Modifier.width(layout.spent)
                                else -> Modifier.width(layout.balance)
                            }
                        }
                    }
                } else {
                    Column {
                        StackedTableAmounts {
                            Row(
                                Modifier.fillMaxWidth().then(summaryAction),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.weight(1f)) { ColumnLabel(leadLabel, MaterialTheme.typography.labelMedium) }
                                Box(Modifier.widthIn(max = this@BoxWithConstraints.maxWidth * 0.65f)) { leadValue() }
                            }
                            Row { amountCells { Modifier.weight(1f) } }
                        }
                    }
                }
            }
            if (overview.bufferedCents != 0L) {
                Text(
                    stringResource(
                        R.string.budget_held_for_next_month,
                        formatMoneyCents(overview.bufferedCents, hideDecimalPlaces),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.xs),
                )
            }
        }
    }
}

@Composable
private fun OverviewCell(
    label: String,
    modifier: Modifier,
    alignment: Alignment.Horizontal,
    value: @Composable () -> Unit,
) {
    Column(modifier = modifier, horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ColumnLabel(
            label,
            MaterialTheme.typography.labelMedium,
            modifier = if (alignment == Alignment.End) Modifier.padding(start = TableAmountGap) else Modifier,
        )
        Box(
            Modifier.heightIn(min = OverviewValueHeight),
            contentAlignment = if (alignment == Alignment.Start) Alignment.CenterStart else Alignment.CenterEnd,
        ) {
            value()
        }
    }
}

@Composable
private fun OverviewPill(amount: String, cents: Long, showFill: Boolean, modifier: Modifier = Modifier) {
    val signColor = signedBalanceColor(cents)
    val fill = if (showFill && signColor != null) signColor.copy(alpha = 0.16f) else Color.Transparent
    val textColor = if (signColor != null) {
        statusTextColor(signColor, tinted = showFill)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }
    Surface(modifier = modifier, color = fill, shape = TablePillShape) {
        OverviewPillAmount(amount, textColor)
    }
}

/** The overview pills' padding (each side); see [TablePillShape]. */
private val OverviewPillPadding = 3.dp

private val OverviewSummaryTargetHeight = 48.dp

/** Align plain totals with the slightly taller balance pill. */
private val OverviewValueHeight = 28.dp

@Composable
private fun OverviewPillAmount(amount: String, color: Color) {
    TableAmountText(amount, fontWeight = FontWeight.SemiBold, color = color,
        modifier = Modifier.padding(horizontal = OverviewPillPadding, vertical = 2.dp))
}

/**
 * The table view's leading (name / To budget) column weight; each amount column weighs 1. Names
 * ellipsize sooner so amounts keep one line on narrow screens and large fonts.
 */
private const val LeadColumnWeight = 1f

/**
 * How far a table amount may shrink to stay on one line (further than Actuali's
 * `.minimumScaleFactor(0.75)`, so one line holds in more cases). Below this the table's columns
 * count as too narrow and the layout stacks instead.
 */
private const val TableAmountMinScale = 0.6f

/**
 * How far an amount may shrink once its row has already stacked (the last resort): on the smallest
 * phones at large font scales even a full-width third can't hold 7-digit amounts at
 * [TableAmountMinScale], and small digits beat clipped ones.
 */
private const val TableAmountLastResortScale = 0.5f

/** The smallest scale [TableAmountText] may shrink to here; see [StackedTableAmounts]. */
private val LocalTableAmountMinScale = compositionLocalOf { TableAmountMinScale }

/** Amounts in a stacked table layout, which may shrink to [TableAmountLastResortScale]. */
@Composable
private fun StackedTableAmounts(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTableAmountMinScale provides TableAmountLastResortScale, content = content)
}

/** A table-view amount: one line, shrinking down to [TableAmountMinScale] of [style] to fit. */
@Composable
private fun TableAmountText(
    amount: String,
    fontWeight: FontWeight,
    color: Color,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium.asTableAmount(),
    textAlign: TextAlign? = null,
) {
    // Side by side, each amount shrinks on its own to fit its column, as Actuali's do.
    val minScale = if (LocalTableLayout.current != null) TableAmountCellMinScale else LocalTableAmountMinScale.current
    val minFontSize = style.fontSize * minScale
    Text(
        amount,
        style = style,
        fontWeight = fontWeight,
        color = color,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = minFontSize, maxFontSize = style.fontSize),
        modifier = modifier,
    )
}

/** A column's label over its amount: one line, shrinking to 65% to fit, as Actuali's `minimumScaleFactor(0.65)`. */
@Composable
private fun ColumnLabel(label: String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier) {
    Text(label, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = style.fontSize * 0.65f, maxFontSize = style.fontSize),
        modifier = modifier)
}

@Composable
private fun BudgetTableColumnLabels(
    layout: TableLayout,
    showSpent: Boolean,
    modifier: Modifier = Modifier,
    /** Space before the first label: the row's own padding, plus the card margin when the rows are cards. */
    inset: androidx.compose.ui.unit.Dp = TableRowPadding,
) {
    val style = MaterialTheme.typography.labelSmall
    Row(
        modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
            .padding(horizontal = inset, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            ColumnLabel(stringResource(R.string.budget_category), style)
        }
        Box(Modifier.width(layout.budgeted).padding(start = TableAmountGap), contentAlignment = Alignment.CenterEnd) {
            ColumnLabel(stringResource(budgetLabels().budgeted), style)
        }
        if (showSpent) {
            Box(Modifier.width(layout.spent).padding(start = TableAmountGap), contentAlignment = Alignment.CenterEnd) {
                ColumnLabel(stringResource(R.string.budget_spent), style)
            }
        }
        Box(Modifier.width(layout.balance).padding(start = TableAmountGap), contentAlignment = Alignment.CenterEnd) {
            ColumnLabel(stringResource(budgetLabels().balance), style)
        }
    }
}

/** Space kept before a table amount, as Actuali's `amountColumnSpacing`, so neighbours never touch. */
private val TableAmountGap = 4.dp

/** An amount in a table column, plus the [padding] (a pill's, or [TableAmountGap]) beside it. */
private data class TableAmount(val text: String, val padding: androidx.compose.ui.unit.Dp = TableAmountGap)

/** The category table's balance pill padding (each side); see [CategoryRow] and [TablePillShape]. */
private val CategoryPillPadding = 3.dp

/** The table's balance pills: only slightly rounded, so the amount needs little side padding to clear the corners. */
private val TablePillShape: androidx.compose.ui.graphics.Shape
    @Composable get() = layoutAwareShape(6.dp)
private val AmountFeedbackHeight = 34.dp
private val AmountFeedbackLeadingPadding = 6.dp

/**
 * Lets a balance pill reach [overhang] past its column's end, so its amount still lines up with the
 * column's other amounts, while bounding it to the column so the amount shrinks rather than spills.
 */
private fun Modifier.overhangEnd(overhang: androidx.compose.ui.unit.Dp) = layout { measurable, constraints ->
    val extra = overhang.roundToPx()
    val maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + extra else constraints.maxWidth
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = maxWidth))
    val width = (placeable.width - extra).coerceIn(constraints.minWidth, constraints.maxWidth)
    layout(width, placeable.height) { placeable.place(width + extra - placeable.width, 0) }
}

/**
 * Whether [lead] and [amounts] fit the table's columns across [maxWidth] (a [LeadColumnWeight]
 * column, then [columns] amount columns, each of which must hold any one of [amounts]) at no less
 * than [TableAmountMinScale] of bodyMedium. Callers stack their layout when they don't, rather than
 * clipping digits.
 */
@Composable
private fun tableAmountsFit(
    maxWidth: androidx.compose.ui.unit.Dp,
    lead: TableAmount?,
    amounts: List<TableAmount>,
    columns: Int = amounts.size,
): Boolean {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val base = MaterialTheme.typography.bodyMedium.asTableAmount()
    val style = base.copy(fontSize = base.fontSize * TableAmountMinScale, fontWeight = FontWeight.Bold)
    return remember(maxWidth, columns, lead?.text, lead?.padding, amounts, density, style) {
        val unit = maxWidth / (LeadColumnWeight + columns)
        fun TableAmount.fitsIn(width: androidx.compose.ui.unit.Dp): Boolean {
            val textWidth = measurer.measure(text, style, maxLines = 1, softWrap = false, density = density).size.width
            return with(density) { textWidth.toDp() } + padding <= width
        }
        // A whole table has many amounts; only the longest of each padding can be the widest.
        val widest = amounts.groupBy { it.padding }.values.flatMap { same ->
            val longest = same.maxOf { it.text.length }
            same.filter { it.text.length >= longest - 1 }.distinctBy { it.text }
        }
        (lead == null || lead.fitsIn(unit * LeadColumnWeight)) && widest.all { it.fitsIn(unit) }
    }
}

/** Horizontal padding inside a table card or group header, between its edge and its content. */
private val TableRowPadding = Spacing.lg

/** How the Budget tab lays out its category rows: [None] is the Plan view, which this change leaves alone. */
private enum class TableStyle { None, Cards, Flat }

private val LocalTableStyle = compositionLocalOf { TableStyle.None }

/** Table amounts are 13 sp, with tabular digits so the columns line up from row to row. */
private val TableAmountFontSize = 13.sp

private fun androidx.compose.ui.text.TextStyle.asTableAmount() =
    copy(fontSize = TableAmountFontSize, fontFeatureSettings = "tnum")

/** A category row's progress bar and the gap above it. */
private val TableProgressBarGap = 8.dp
private val TableProgressBarHeight = 4.dp

/** A table row's minimum height: denser than the 56 dp [Sizes.compactRowMinHeight] used elsewhere. */
private val TableRowMinHeight = 48.dp

@Composable
private fun Modifier.budgetGroupHeaderSurface(flat: Boolean): Modifier {
    if (!flat) {
        return padding(start = Spacing.screenHorizontal, end = Spacing.screenHorizontal, top = Spacing.md)
            .clip(MaterialTheme.shapes.large)
    }
    return clip(RectangleShape).background(actuaFlatBandColor())
}

/**
 * Whether the Budget table draws its groups edge to edge. The app-wide Flat [LayoutStyle] always
 * does, on top of the saved Table choice ([flatTablePreference]), which it never overwrites; Card
 * honors that choice, so switching back restores it.
 */
internal fun budgetTableFlat(flatTablePreference: Boolean, layoutStyle: LayoutStyle): Boolean =
    flatTablePreference || layoutStyle == LayoutStyle.Flat

/** Whether Budget headers, banners and the overview are full-width bands: a flat table, or the Flat layout in any view. */
@Composable
private fun budgetSurfacesFlat(): Boolean = LocalTableStyle.current == TableStyle.Flat || isFlatLayout()

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.budgetGroupHeaderClick(
    flat: Boolean,
    collapsed: Boolean,
    groupName: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
): Modifier {
    val description = stringResource(if (collapsed) R.string.budget_group_collapsed else R.string.budget_group_expanded)
    val actionLabel = stringResource(if (collapsed) R.string.budget_expand_group else R.string.budget_collapse_group, groupName)
    return semantics {
        stateDescription = description
        if (!flat) contentDescription = actionLabel
    }.combinedClickable(
        role = Role.Button,
        onClickLabel = actionLabel.takeIf { flat },
        onClick = onClick,
        onLongClick = onLongClick,
    )
}

@Composable
private fun BudgetGroupName(group: BudgetGroup, collapsed: Boolean, modifier: Modifier, maxLines: Int = 2) {
    val rotation by animateFloatAsState(
        targetValue = if (collapsed) -90f else 0f,
        animationSpec = tween(220),
        label = "group chevron",
    )
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (group.hidden) stringResource(R.string.budget_hidden_name, group.name) else group.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (group.hidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Icon(
            Icons.Outlined.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp).size(16.dp).rotate(rotation),
        )
    }
}

/** Flat rows sit on the screen background and retain the dividers within each group. */
@Composable
private fun TableGroupedItem(
    flat: Boolean,
    position: GroupPosition,
    dividerInset: androidx.compose.ui.unit.Dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!flat) {
        ActuaGroupedItem(position = position, dividerInset = dividerInset, content = content)
        return
    }
    Column(Modifier.fillMaxWidth()) {
        if (!position.isFirst) ActuaCardDivider(inset = dividerInset)
        content()
    }
}

/** The name column's width beside the amount columns, as Actuali's `CompactBudgetTableLayout.titleColumnWidth`. */
internal const val TableNameColumnWidth = 145f

/**
 * How far one amount shrinks on its own to fit its column, as Actuali's `minimumScaleFactor(0.35)`.
 * Amounts that fit stay at full size; only the one that doesn't shrinks.
 */
internal const val TableAmountCellMinScale = 0.35f

/**
 * Above this font scale the table stacks instead of shrinking amounts, as Actuali does at the
 * accessibility text sizes. 1.3 is Android's "Largest" size before Android 14's larger steps.
 */
internal const val TableStackFontScale = 1.3f

/**
 * The table view's amount columns: equal widths, each holding [TableAmountGap] before its amount.
 * The name column takes what's left, [TableNameColumnWidth].
 */
internal data class TableLayout(
    val budgeted: androidx.compose.ui.unit.Dp,
    val spent: androidx.compose.ui.unit.Dp,
    val balance: androidx.compose.ui.unit.Dp,
)

/** Set while the table renders side by side; null when it is stacked (or isn't the table view). */
private val LocalTableLayout = compositionLocalOf<TableLayout?> { null }

/**
 * The table's columns for [availableWidth] (see [tableLayoutFor]), measuring the widest amount each
 * column holds across [groups] and the [overview] above them at the current font size.
 */
@Composable
private fun rememberTableLayout(
    availableWidth: androidx.compose.ui.unit.Dp,
    groups: List<Triple<BudgetGroup, List<BudgetCategory>, BudgetGroup>>,
    showSpent: Boolean,
    showGroupTotals: Boolean,
    hideDecimalPlaces: Boolean,
    overview: BudgetOverview? = null,
): TableLayout? {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val typography = MaterialTheme.typography
    return remember(availableWidth, groups, showSpent, showGroupTotals, hideDecimalPlaces, overview, density, typography) {
        val amountStyle = typography.bodyMedium.asTableAmount().copy(fontWeight = FontWeight.SemiBold)
        val balanceStyle = amountStyle.copy(fontWeight = FontWeight.Bold)
        // A whole table has many amounts; only the longest can be the widest.
        fun widest(cents: List<Long>, style: androidx.compose.ui.text.TextStyle): Float {
            val texts = cents.map { formatMoneyCents(it, hideDecimalPlaces) }
            val longest = texts.maxOfOrNull { it.length } ?: return 0f
            return texts.filter { it.length >= longest - 1 }.distinct().maxOf {
                with(density) { measurer.measure(it, style, maxLines = 1, softWrap = false, density = density).size.width.toDp().value }
            }
        }
        val budgeted = mutableListOf<Long>(); val spent = mutableListOf<Long>(); val balance = mutableListOf<Long>()
        overview?.let { budgeted += it.budgetedCents; spent += it.spentCents; balance += it.availableCents }
        groups.forEach { (group, categories, headerGroup) ->
            if (group.isIncome) return@forEach
            if (showGroupTotals) {
                val totals = headerGroup.categories
                budgeted += totals.sumOf { it.assignedCents }
                spent += -totals.sumOf { it.spentCents }
                balance += totals.sumOf { it.balanceCents }
            }
            categories.filterNot { it.isIncome }.forEach {
                budgeted += it.assignedCents; spent += -it.spentCents; balance += it.balanceCents
            }
        }
        tableLayoutFor(
            availableWidth.value, showSpent, density.fontScale,
            budgetedText = widest(budgeted, amountStyle),
            spentText = if (showSpent) widest(spent, amountStyle) else 0f,
            balanceText = widest(balance, balanceStyle),
        )
    }
}

/**
 * Actuali's compact budget table: a [TableNameColumnWidth] name column, then the rest of
 * [availableWidth] split equally between the amount columns, whose amounts are [budgetedText],
 * [spentText] and [balanceText] dp wide at full size at most. Null (stack the rows) above
 * [TableStackFontScale], or when an amount wouldn't fit its column even at [TableAmountCellMinScale]
 * (a narrow phone, a large font), so amounts stack rather than clip.
 */
internal fun tableLayoutFor(
    availableWidth: Float,
    showSpent: Boolean,
    fontScale: Float,
    budgetedText: Float = 0f,
    spentText: Float = 0f,
    balanceText: Float = 0f,
): TableLayout? {
    if (fontScale > TableStackFontScale) return null
    val column = (availableWidth - TableNameColumnWidth) / (if (showSpent) 3 else 2)
    if (column <= 0f) return null
    fun fits(text: Float, padding: Float = 0f) = text * TableAmountCellMinScale + TableAmountGap.value + padding <= column
    if (!fits(budgetedText) || (showSpent && !fits(spentText)) || !fits(balanceText, CategoryPillPadding.value)) return null
    return TableLayout(budgeted = column.dp, spent = if (showSpent) column.dp else 0.dp, balance = column.dp)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BudgetGroupHeader(
    group: BudgetGroup,
    collapsed: Boolean,
    showSpent: Boolean,
    showTotals: Boolean,
    /** The table is too narrow for its columns: totals go under the name; see [rememberTableLayout]. */
    stacked: Boolean,
    hideDecimalPlaces: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val budgeted = group.categories.sumOf { it.assignedCents }
    val spent = group.categories.sumOf { it.spentCents }
    val balance = group.categories.sumOf { it.balanceCents }
    val flat = budgetSurfacesFlat()

    Surface(color = MaterialTheme.colorScheme.background) {
        Box(
            modifier = Modifier.fillMaxWidth()
                .budgetGroupHeaderSurface(flat)
                .budgetGroupHeaderClick(flat, collapsed, group.name, onClick, onLongClick)
                .padding(horizontal = TableRowPadding, vertical = Spacing.sm),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (!showTotals) {
                // No totals to line up with the columns: the name takes the whole row.
                BudgetGroupName(group, collapsed, Modifier.fillMaxWidth(), maxLines = if (flat) 1 else 2)
                return@Box
            }
            val layout = LocalTableLayout.current
            if (stacked || layout == null) {
                // Too narrow for the table's columns: totals go under the name and share the full width.
                Column {
                    BudgetGroupName(group, collapsed, Modifier.fillMaxWidth())
                    StackedTableAmounts {
                        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            AmountColumn(stringResource(budgetLabels().budgeted), budgeted, Modifier.weight(1f), hideDecimalPlaces)
                            if (showSpent) AmountColumn(stringResource(R.string.budget_spent), -spent, Modifier.weight(1f), hideDecimalPlaces, muted = spent == 0L)
                            AmountColumn(stringResource(budgetLabels().balance), balance, Modifier.weight(1f), hideDecimalPlaces, balance = true)
                        }
                    }
                }
                return@Box
            }
            // The column labels row names the columns, so the totals carry no labels of their own.
            run {
                // Reserve the height of the Plan balance stack, keeping all visible table totals centered.
                AmountColumn(
                    stringResource(budgetLabels().balance), balance,
                    Modifier.width(layout.balance).alpha(0f).clearAndSetSemantics {},
                    hideDecimalPlaces, balance = true,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                BudgetGroupName(group, collapsed, Modifier.weight(1f).padding(end = 4.dp), maxLines = if (flat) 1 else 2)
                AmountColumn(stringResource(budgetLabels().budgeted), budgeted, Modifier.width(layout.budgeted), hideDecimalPlaces, showLabel = false)
                if (showSpent) AmountColumn(stringResource(R.string.budget_spent), -spent, Modifier.width(layout.spent), hideDecimalPlaces, muted = spent == 0L, showLabel = false)
                AmountColumn(
                    stringResource(budgetLabels().balance), balance, Modifier.width(layout.balance), hideDecimalPlaces,
                    balance = true, showLabel = false,
                )
            }
        }
    }
}

@Composable
private fun AmountColumn(
    label: String,
    amount: Long,
    modifier: Modifier,
    hideDecimalPlaces: Boolean,
    balance: Boolean = false,
    muted: Boolean = false,
    showLabel: Boolean = true,
) {
    Column(
        modifier = if (showLabel) modifier else modifier.semantics(mergeDescendants = true) {
            contentDescription = label
        },
        horizontalAlignment = Alignment.End,
    ) {
        if (showLabel) ColumnLabel(label, MaterialTheme.typography.labelSmall)
        TableAmountText(formatMoneyCents(amount, hideDecimalPlaces),
            fontWeight = if (balance) FontWeight.Bold else FontWeight.SemiBold,
            color = when {
                showLabel && balance && amount != 0L -> statusTextColor(signedBalanceColor(amount)!!, tinted = false)
                muted -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.onSurface
            }, modifier = Modifier.padding(start = TableAmountGap))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryRow(
    category: BudgetCategory,
    emoji: String?,
    reserveIconSlot: Boolean,
    showSpent: Boolean,
    /** As [BudgetGroupHeader]'s: the amounts go under the name, sharing the full width. */
    stacked: Boolean,
    showProgressBar: Boolean,
    position: GroupPosition,
    onLongClick: () -> Unit,
    onOpenDetails: () -> Unit,
    onEditBudget: () -> Unit,
    onOpenSpending: () -> Unit,
    onMoveMoney: () -> Unit,
    hideDecimalPlaces: Boolean,
    scheduleFunding: List<BudgetScheduleFunding> = emptyList(),
    swipeActions: List<CustomAccessibilityAction> = emptyList(),
) {
    val balanceGoal = category.balanceGoalProgress(scheduleFunding)
    val actionsLabel = stringResource(R.string.budget_category_options)
    val detailsLabel = stringResource(R.string.budget_budget_details)
    val editLabel = stringResource(R.string.budget_edit_budgeted)
    val spentLabel = stringResource(R.string.budget_transactions_month)
    val balanceLabel = stringResource(
        if (category.balanceCents < 0L) R.string.budget_cover_overspending else R.string.budget_move_money_plain,
    )

    TableGroupedItem(flat = LocalTableStyle.current == TableStyle.Flat, position = position, dividerInset = TableRowPadding) {
        CategoryTableTarget(Modifier.fillMaxWidth().semantics { customActions = swipeActions }, detailsLabel, actionsLabel,
            onOpenDetails, onLongClick, rowFeedback = true) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = TableRowPadding),
                verticalArrangement = Arrangement.Center,
            ) {
                val name = @Composable { modifier: Modifier ->
                    Row(modifier = modifier.heightIn(min = TableRowMinHeight), verticalAlignment = Alignment.CenterVertically) {
                        CategoryStatusDot(category.statusState(scheduleFunding), modifier = Modifier.padding(end = 6.dp))
                        CategoryIconLabel(
                            if (category.hidden) stringResource(R.string.budget_hidden_name, category.name) else category.name,
                            emoji = emoji,
                            reserveSlot = reserveIconSlot,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (category.hidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            maxLines = if (stacked) 1 else 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                val amounts = @Composable { cell: (Int) -> Modifier ->
                    CategoryTableTarget(cell(0), editLabel, actionsLabel, onEditBudget, onLongClick) { interaction ->
                        AmountPressFeedback(interaction, Modifier.padding(start = TableAmountGap)) {
                            CategoryAmount(category.assignedCents, hideDecimalPlaces)
                        }
                    }
                    if (showSpent) {
                        CategoryTableTarget(cell(1), spentLabel, actionsLabel, onOpenSpending, onLongClick) { interaction ->
                            AmountPressFeedback(interaction, Modifier.padding(start = TableAmountGap)) {
                                CategoryAmount(
                                    -category.spentCents,
                                    hideDecimalPlaces,
                                    muted = category.spentCents == 0L,
                                )
                            }
                        }
                    }
                    CategoryTableTarget(cell(2), balanceLabel, actionsLabel, onMoveMoney, onLongClick) { interaction ->
                        AmountPressFeedback(
                            interaction,
                            Modifier.padding(start = TableAmountGap).overhangEnd(CategoryPillPadding),
                        ) {
                            BalancePill(
                                category.balanceCents,
                                hideDecimalPlaces,
                                status = balanceGoal?.status ?: category.statusState(scheduleFunding),
                                goalFraction = balanceGoal?.unfinishedFraction,
                                textStyle = MaterialTheme.typography.bodyMedium.asTableAmount(),
                                fontWeight = FontWeight.Bold,
                                horizontalPadding = CategoryPillPadding,
                                verticalPadding = 3.dp,
                                shape = TablePillShape,
                                tableAmount = true,
                                targetFunding = category.targetFunding(scheduleFunding, balanceGoal),
                                targetType = category.target?.type,
                            )
                        }
                    }
                }
                if (stacked) {
                    name(Modifier.fillMaxWidth())
                    StackedTableAmounts {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            amounts { column -> Modifier.weight(1f) }
                        }
                    }
                } else {
                    val layout = LocalTableLayout.current
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        name(Modifier.weight(1f))
                        amounts { column ->
                            when {
                                layout == null -> Modifier.weight(1f)
                                column == 0 -> Modifier.width(layout.budgeted)
                                column == 1 -> Modifier.width(layout.spent)
                                else -> Modifier.width(layout.balance)
                            }
                        }
                    }
                }
                AnimatedVisibility(visible = showProgressBar && category.showsProgressBar) {
                    CategoryProgressBar(category, scheduleFunding,
                        Modifier.fillMaxWidth().padding(bottom = TableProgressBarGap).height(TableProgressBarHeight))
                }
            }
        }
    }
}

@Composable
private fun CategoryTableTarget(
    modifier: Modifier,
    clickLabel: String,
    longClickLabel: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    rowFeedback: Boolean = false,
    content: @Composable (InteractionSource) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier.heightIn(min = TableRowMinHeight).combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClickLabel = clickLabel,
            onLongClickLabel = longClickLabel,
            onClick = onClick,
            onLongClick = onLongClick,
        ),
        contentAlignment = Alignment.CenterEnd,
    ) {
        content(interactionSource)
        if (rowFeedback) {
            Box(
                Modifier.matchParentSize().clip(TablePillShape)
                    .indication(interactionSource, LocalIndication.current),
            )
        }
    }
}

@Composable
private fun AmountPressFeedback(
    interactionSource: InteractionSource,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier) {
        content()
        Box(
            Modifier.matchParentSize()
                .layout { measurable, constraints ->
                    // Measure the highlight around the amount instead of the wider tap target.
                    val leadingPadding = AmountFeedbackLeadingPadding.roundToPx()
                    val height = AmountFeedbackHeight.roundToPx()
                    val highlight = measurable.measure(Constraints.fixed(constraints.maxWidth + leadingPadding, height))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        highlight.placeRelative(-leadingPadding, (constraints.maxHeight - height) / 2)
                    }
                }
                .clip(TablePillShape)
                .indication(interactionSource, ripple(bounded = false)),
        )
    }
}

@Composable
internal fun CategoryProgressBar(
    category: BudgetCategory,
    scheduleFunding: List<BudgetScheduleFunding>,
    modifier: Modifier = Modifier,
) {
    // Tracking budgets: spent over the month's limit, in the error color once the limit is passed.
    val limitFraction = if (LocalTrackingBudget.current && !category.usesGoalProgress) trackingLimitFraction(category) else null
    val fraction = limitFraction?.coerceIn(0f, 1f) ?: category.progressFraction(scheduleFunding)
    val colors = MaterialTheme.colorScheme
    val color = if (limitFraction != null && limitFraction > 1f) colors.error
        else categoryStatusColor(category.progressBarState(scheduleFunding))
    val percent = kotlin.math.round(fraction * 100).toInt()
    val description = if (category.usesGoalProgress) {
        stringResource(R.string.budget_progress_goal, percent)
    } else stringResource(
        R.string.budget_progress_spending,
        stringResource(category.progressState.labelRes),
        percent,
    )
    LinearProgressIndicator(
        progress = { fraction },
        modifier = modifier.clip(actuaPillShape()).semantics { stateDescription = description },
        color = color,
        trackColor = if (!category.usesGoalProgress && category.progressState == BudgetProgressState.FUNDED)
            color.copy(alpha = 0.25f) else colors.surfaceContainerHighest,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

private enum class EditBudgetMode { NONE, AUTO_ASSIGN, MOVE }

/**
 * The amount the move sheet opens with, as Actual's `TransferMenu` and `CoverMenu` prefill it: a
 * category with money moves its whole balance; an overspent one covers its overspending, held to what
 * the default [sourceBalanceCents] can fund so Done is enabled straight away.
 */
internal fun budgetMovePrefillCents(categoryBalanceCents: Long, sourceBalanceCents: Long): Long = when {
    categoryBalanceCents > 0L -> categoryBalanceCents
    categoryBalanceCents < 0L -> minOf(-categoryBalanceCents, sourceBalanceCents.coerceAtLeast(0L))
    else -> 0L
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditBudgetAmountSheet(
    conventionalAmountEntry: Boolean,
    sourceGroup: BudgetGroup,
    category: BudgetCategory,
    month: String,
    groups: List<BudgetGroup>,
    toBudgetCents: Long,
    hideDecimalPlaces: Boolean,
    startInMoveMode: Boolean,
    startInAutoAssignMode: Boolean,
    scheduleFunding: List<BudgetScheduleFunding> = emptyList(),
    onDismiss: () -> Unit,
    onDetails: () -> Unit,
    onSave: (Long) -> Unit,
    onMove: (String?, String?, String?, String?, Long) -> Unit,
) {
    var moveMode by remember(category, startInMoveMode) { mutableStateOf(startInMoveMode) }
    var autoAssignMode by remember(category, startInMoveMode, startInAutoAssignMode) {
        mutableStateOf(startInAutoAssignMode)
    }
    // Localized once so the endpoint label maps below stay plain String → MoveEndpoint maps.
    val toBudgetTitle = stringResource(R.string.budget_to_budget_endpoint)
    val autoAssignChoices = buildAutoAssignChoices(category, month, scheduleFunding)
    val options = remember(groups, toBudgetCents) {
        listOf(MoveEndpoint(null, null, toBudgetCents)) + groups.filterNot { it.isIncome }.flatMap { group ->
            // Hidden categories stay valid targets, as in Actual's transfer menu; they are only
            // left out of the "From" list below.
            group.categories.map { item ->
                MoveEndpoint(group.name, item.name, item.balanceCents, hidden = item.hidden || group.hidden)
            }
        }
    }
    // Only categories with balance available can fund a move, so the "From" picker is
    // narrower than the "To" picker (which must still be able to target any category,
    // including an overspent one — that's how covering overspending works).
    val fromOptions = remember(options) { options.filter { it.balanceCents > 0L && !it.hidden } }
    val anchor = remember(sourceGroup, category) {
        MoveEndpoint(sourceGroup.name, category.name, category.balanceCents)
    }
    // Covering an overspent category defaults to a source that can actually fund it, as To Budget when it
    // has money and otherwise the first category with a positive balance.
    val coverSource = remember(options, anchor) {
        options.firstOrNull { it.balanceCents > 0L && !(it.group == anchor.group && it.category == anchor.category) }
            ?: options.first()
    }
    var from by remember(anchor) {
        mutableStateOf(if (category.balanceCents < 0) coverSource else anchor)
    }
    var to by remember(anchor) {
        mutableStateOf(if (category.balanceCents < 0) anchor else options.first())
    }
    // Actual prefills a transfer with the category's balance and a cover with the overspent amount.
    val movePrefill = remember(category) {
        budgetMovePrefillCents(category.balanceCents, if (category.balanceCents < 0) coverSource.balanceCents else 0L)
    }
    val calculator = remember(category, moveMode, conventionalAmountEntry) {
        if (moveMode) CalculatorAmountState(movePrefill, allowsNegative = false, conventionalAmountEntry = conventionalAmountEntry)
        else CalculatorAmountState(category.assignedCents, allowsNegative = true, conventionalAmountEntry = conventionalAmountEntry)
    }
    var enteredAmount by remember(category, moveMode) {
        mutableStateOf(if (moveMode) movePrefill else category.assignedCents)
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    // Picker rows show a readable label per endpoint; a category name shared by two groups gets
    // its group appended so every label maps back to exactly one endpoint.
    val endpointLabels = remember(options, toBudgetTitle) {
        val duplicateNames = options.groupingBy { it.title(toBudgetTitle) }.eachCount().filterValues { it > 1 }.keys
        options.associateWith { endpoint ->
            val title = endpoint.title(toBudgetTitle)
            if (title in duplicateNames && endpoint.subtitle != null) "$title (${endpoint.subtitle})"
            else title
        }
    }
    val endpointByLabel = remember(endpointLabels) { endpointLabels.entries.associate { (endpoint, label) -> label to endpoint } }
    val endpointBalances = remember(endpointLabels, hideDecimalPlaces) {
        endpointLabels.entries.associate { (endpoint, label) -> label to formatMoneyCents(endpoint.balanceCents, hideDecimalPlaces) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(end = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ActuaSheetTitle(category.name, Modifier.weight(1f))
                IconButton(onClick = {
                    coroutineScope.launch { sheetState.hide() }.invokeOnCompletion { onDetails() }
                }) {
                    Icon(Icons.Outlined.MoreHoriz, contentDescription = stringResource(R.string.budget_details))
                }
            }
            val caretTransition = rememberInfiniteTransition(label = "budget amount cursor")
            val caretAlpha by caretTransition.animateFloat(
                initialValue = 1f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(tween(520), repeatMode = RepeatMode.Reverse),
                label = "budget amount cursor alpha",
            )
            ActuaHeroAmount(
                amount = formatMoneyCents(enteredAmount, false),
                caption = if (moveMode) stringResource(R.string.budget_amount) else stringResource(budgetLabels().budgeted),
                captionColor = MaterialTheme.colorScheme.onSurfaceVariant,
                size = ActuaHeroSize.Medium,
                amountTrailing = {
                    Box(
                        Modifier.padding(start = 3.dp).height(28.dp).width(2.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = caretAlpha)),
                    )
                },
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                BudgetModeButton(
                    text = stringResource(R.string.budget_auto_assign),
                    icon = Icons.Outlined.Bolt,
                    selected = autoAssignMode,
                    modifier = Modifier.weight(1f),
                ) {
                    val expand = !autoAssignMode
                    moveMode = false
                    autoAssignMode = expand
                }
                BudgetModeButton(
                    text = stringResource(R.string.budget_move_money),
                    icon = Icons.Outlined.SwapHoriz,
                    selected = moveMode,
                    modifier = Modifier.weight(1f),
                ) {
                    val expand = !moveMode
                    autoAssignMode = false
                    moveMode = expand
                }
            }
            val entryMode = when {
                autoAssignMode -> EditBudgetMode.AUTO_ASSIGN
                moveMode -> EditBudgetMode.MOVE
                else -> EditBudgetMode.NONE
            }
            AnimatedContent(
                targetState = entryMode,
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 6 }) togetherWith
                        fadeOut(tween(120)) using
                            SizeTransform(sizeAnimationSpec = { _, _ -> snap() }, clip = false)
                },
                label = "Budget entry mode",
            ) { currentMode ->
                when (currentMode) {
                    EditBudgetMode.AUTO_ASSIGN -> ActuaFormCard(
                        Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.xs),
                    ) {
                        if (autoAssignChoices.isEmpty()) {
                            Text(
                                stringResource(R.string.budget_no_suggestions),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md),
                            )
                        }
                        autoAssignChoices.forEachIndexed { index, (label, amount) ->
                            if (index > 0) ActuaCardDivider()
                            ActuaFormRow(
                                icon = Icons.Outlined.Bolt,
                                label = label,
                                value = null,
                                supportingValue = formatMoneyCents(amount, hideDecimalPlaces),
                                onClick = { onSave(amount) },
                            )
                        }
                    }
                    EditBudgetMode.MOVE -> Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.xs),
                    ) {
                        ActuaFormCard {
                            PickerTextField(
                                label = stringResource(R.string.budget_from),
                                value = endpointLabels[from] ?: from.title(toBudgetTitle),
                                options = fromOptions.filterNot { it.group == to.group && it.category == to.category }
                                    .map { endpointLabels.getValue(it) },
                                onValueChange = { label -> endpointByLabel[label]?.let { from = it } },
                                supportingValues = endpointBalances,
                                rowIcon = Icons.Outlined.Output,
                            )
                            ActuaCardDivider()
                            PickerTextField(
                                label = stringResource(R.string.budget_to),
                                value = endpointLabels[to] ?: to.title(toBudgetTitle),
                                options = options.filterNot { it.group == from.group && it.category == from.category }
                                    .map { endpointLabels.getValue(it) },
                                onValueChange = { label -> endpointByLabel[label]?.let { to = it } },
                                supportingValues = endpointBalances,
                                rowIcon = Icons.Outlined.Input,
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(start = Spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(
                                    R.string.budget_available_to_move,
                                    formatMoneyCents(from.balanceCents.coerceAtLeast(0L), hideDecimalPlaces),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            // Moving the whole overspent amount into the target saves keying it in; it is
                            // capped by what the source has available so the move always stays valid.
                            val coverAmount = minOf(-to.balanceCents, from.balanceCents)
                            if (to.balanceCents < 0L && from.balanceCents > 0L) {
                                TextButton(onClick = {
                                    calculator.setCents(coverAmount)
                                    enteredAmount = coverAmount
                                }) {
                                    Text(
                                        stringResource(
                                            R.string.budget_cover_amount,
                                            formatMoneyCents(coverAmount, hideDecimalPlaces),
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                            IconButton(onClick = { val oldFrom = from; from = to; to = oldFrom }) {
                                Icon(Icons.Outlined.SwapVert, contentDescription = stringResource(R.string.budget_swap_source_destination))
                            }
                        }
                    }
                    EditBudgetMode.NONE -> Box(Modifier.fillMaxWidth())
                }
            }
            CompactCalculatorPad(
                calculator = calculator,
                conventionalAmountEntry = conventionalAmountEntry,
                allowSign = !moveMode,
                moveMoneyMode = moveMode,
                showDisplay = false,
                onValueChange = { enteredAmount = it },
                canFinish = { amount ->
                    !moveMode || (amount > 0L && amount <= from.balanceCents.coerceAtLeast(0L) &&
                        (from.group != to.group || from.category != to.category))
                },
                onDone = {
                    if (moveMode) {
                        calculator.finish().takeIf { it > 0L }?.let { amount ->
                            onMove(from.group, from.category, to.group, to.category, amount)
                        }
                    } else {
                        onSave(calculator.finish())
                    }
                },
            )
        }
    }
}

/** A mode toggle for the budget amount sheet: filled while its mode is open, tonal otherwise. */
@Composable
private fun BudgetModeButton(
    text: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    if (selected) {
        Button(
            onClick = onClick,
            modifier = modifier.height(Sizes.secondaryButtonHeight),
            shape = MaterialTheme.shapes.large,
        ) {
            Icon(icon, contentDescription = null)
            Text(text, maxLines = 1, modifier = Modifier.padding(start = Spacing.sm))
        }
    } else {
        ActuaSecondaryButton(text = text, onClick = onClick, modifier = modifier, icon = icon)
    }
}

@Composable
private fun InlineCalculatorAmount(label: String, amount: Long, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "$label cursor")
    val cursorAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(520), repeatMode = RepeatMode.Reverse),
        label = "$label cursor alpha",
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(formatMoneyCents(amount, false), style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold)
            Box(
                Modifier.padding(start = 3.dp).height(24.dp).width(2.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = cursorAlpha)),
            )
        }
    }
}

@Composable
private fun CategoryAmount(amount: Long, hideDecimalPlaces: Boolean, muted: Boolean = false) {
    TableAmountText(
        formatMoneyCents(amount, hideDecimalPlaces),
        fontWeight = FontWeight.Normal,
        color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.End,
    )
}

private val MinShrinkFontSize = 9.sp

/** Single-line text that steps its font size down (to [MinShrinkFontSize]) until it fits its width. */
@Composable
private fun ShrinkToFitText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
) {
    val baseSize = style.fontSize
    var fontSize by remember(text, baseSize) { mutableStateOf(baseSize) }
    Text(
        text = text,
        style = style,
        fontSize = fontSize,
        fontWeight = fontWeight,
        color = color,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        modifier = modifier,
        onTextLayout = { result ->
            if (result.didOverflowWidth && fontSize.value > MinShrinkFontSize.value) {
                fontSize = (fontSize.value - 0.5f).coerceAtLeast(MinShrinkFontSize.value).sp
            }
        },
    )
}

/** A category balance with its status color and optional tonal background. */
@Composable
internal fun BalancePill(
    amount: Long,
    hideDecimalPlaces: Boolean,
    status: BudgetProgressState,
    modifier: Modifier = Modifier,
    textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodySmall,
    fontWeight: FontWeight = FontWeight.SemiBold,
    horizontalPadding: androidx.compose.ui.unit.Dp = 8.dp,
    verticalPadding: androidx.compose.ui.unit.Dp = 2.dp,
    shape: androidx.compose.ui.graphics.Shape = CircleShape,
    /** In the table view: shrink like the other [TableAmountText]s rather than [ShrinkToFitText]. */
    tableAmount: Boolean = false,
    /** The category's target state: a small icon leads the amount, in the Plan and table views. */
    targetFunding: TargetFunding? = null,
    goalFraction: Float? = null,
    targetType: BudgetTarget.Type? = null,
) {
    val colors = MaterialTheme.colorScheme
    val statusColor = categoryStatusColor(balancePillStatus(amount, status))
    val tone = balancePillTone(amount, status)
    val filled = LocalShowBalancePills.current
    val ring = goalFraction.takeIf { LocalShowGoalIcons.current }
    val ringColor = categoryStatusColor(BudgetProgressState.GOAL_IN_PROGRESS)
    val pillFill = when {
        !filled -> Color.Transparent
        tone == BalancePillTone.ALERT -> statusColor.copy(alpha = 0.16f)
        tone == BalancePillTone.NEUTRAL -> colors.surfaceContainerHighest
        else -> Color.Transparent
    }
    val color = when (tone) {
        BalancePillTone.ALERT -> statusTextColor(statusColor, tinted = filled)
        BalancePillTone.NEUTRAL -> colors.onSurfaceVariant
        BalancePillTone.EMPTY -> colors.onSurfaceVariant.copy(alpha = 0.55f)
    }
    Surface(
        modifier = modifier,
        shape = shape,
        color = pillFill,
    ) {
        val text = formatMoneyCents(amount, hideDecimalPlaces)
        val weight = if (tone == BalancePillTone.EMPTY) FontWeight.Normal else fontWeight
        val padding = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding)
        val funding = targetFunding.takeIf { LocalShowGoalIcons.current }
        // The table view packs the icon close to the amount to save width.
        val iconGap = if (tableAmount) 1.dp else TargetIconGap
        if (funding != null || ring != null) {
            Row(padding, verticalAlignment = Alignment.CenterVertically) {
                if (ring != null) {
                    GoalProgressRing(ring, ringColor, TargetIconSize, Modifier.padding(end = iconGap))
                } else if (funding != null) {
                    Icon(
                        targetFundingIcon(funding, targetType),
                        contentDescription = stringResource(targetFundingDescription(funding, targetType)),
                        modifier = Modifier.padding(end = iconGap).size(TargetIconSize),
                        tint = color,
                    )
                }
                if (tableAmount) TableAmountText(text, fontWeight = weight, color = color, style = textStyle)
                else ShrinkToFitText(text = text, style = textStyle, fontWeight = weight, color = color)
            }
        } else if (tableAmount) {
            TableAmountText(text, fontWeight = weight, color = color, style = textStyle, modifier = padding)
        } else {
            ShrinkToFitText(text = text, style = textStyle, fontWeight = weight, color = color, modifier = padding)
        }
    }
}

@Composable
private fun GoalProgressRing(
    fraction: Float,
    color: Color,
    diameter: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val percent = (fraction * 100).toInt().coerceAtMost(99)
    val description = stringResource(R.string.budget_goal_percent_funded, percent)
    Canvas(modifier.size(diameter).semantics { contentDescription = description }.testTag("goalIcon")) {
        val stroke = 1.5.dp.toPx()
        val inset = Offset(stroke / 2, stroke / 2)
        val bounds = Size(size.width - stroke, size.height - stroke)
        drawArc(color, startAngle = -90f, sweepAngle = fraction * 360f, useCenter = true, topLeft = inset, size = bounds)
        drawCircle(color, radius = bounds.width / 2, style = Stroke(stroke))
    }
}

private val TargetIconSize = 14.dp
private val TargetIconGap = 4.dp

private fun targetFundingIcon(funding: TargetFunding, type: BudgetTarget.Type?) = when (funding) {
    TargetFunding.PLAIN -> when (type) {
        BudgetTarget.Type.FIXED -> Icons.Outlined.Repeat
        BudgetTarget.Type.SCHEDULE -> Icons.Outlined.CalendarMonth
        BudgetTarget.Type.BY_DATE -> Icons.Outlined.Event
        BudgetTarget.Type.PERCENTAGE -> Icons.Outlined.Percent
        BudgetTarget.Type.HISTORICAL -> Icons.Outlined.History
        BudgetTarget.Type.REFILL -> Icons.Outlined.Replay
        BudgetTarget.Type.REMAINDER -> Icons.Outlined.Savings
        BudgetTarget.Type.LIMIT -> Icons.Outlined.VerticalAlignTop
        BudgetTarget.Type.GOAL, null -> Icons.Outlined.TrackChanges
    }
    TargetFunding.NOT_STARTED -> Icons.Outlined.RadioButtonUnchecked
    TargetFunding.PARTIAL -> Icons.Outlined.Timelapse
    TargetFunding.REACHED, TargetFunding.OVERFUNDED -> Icons.Outlined.CheckCircle
}

@StringRes
private fun targetFundingDescription(funding: TargetFunding, type: BudgetTarget.Type?) = when (funding) {
    TargetFunding.PLAIN -> type?.labelRes ?: R.string.budget_balance_has_target
    TargetFunding.NOT_STARTED -> R.string.budget_balance_goal_not_started
    TargetFunding.PARTIAL -> R.string.budget_progress_goal_in_progress
    TargetFunding.REACHED -> R.string.budget_progress_goal_reached
    TargetFunding.OVERFUNDED -> R.string.budget_progress_goal_overfunded
}

/** Budget display option "Show balance pills": whether balances are drawn on a filled pill. */
internal val LocalShowBalancePills = compositionLocalOf { true }

/** Budget display option "Show goal icons": whether a balance pill leads with its target funding icon. */
internal val LocalShowGoalIcons = compositionLocalOf { true }

/** How loudly a category's balance pill is drawn; see [BalancePill]. */
internal enum class BalancePillTone { ALERT, NEUTRAL, EMPTY }

internal fun balancePillTone(amount: Long, status: BudgetProgressState): BalancePillTone = when {
    amount != 0L || status == BudgetProgressState.GOAL_IN_PROGRESS -> BalancePillTone.ALERT
    status == BudgetProgressState.UNASSIGNED -> BalancePillTone.EMPTY
    else -> BalancePillTone.NEUTRAL
}

/** Negative balances are overspent. Other balances retain their category status in either palette. */
internal fun balancePillStatus(amount: Long, status: BudgetProgressState): BudgetProgressState =
    if (amount < 0L) BudgetProgressState.OVERSPENT else status

private enum class BudgetSummaryAction { MOVE, HOLD }

/** Which To Budget actions Actual's `ToBudgetMenu` offers for the month's amounts. */
internal data class BudgetSummaryActions(
    val move: Boolean,
    val cover: Boolean,
    val hold: Boolean,
    val resetManualHold: Boolean,
    val disableAutoHold: Boolean,
) {
    val any: Boolean get() = move || cover || hold || resetManualHold || disableAutoHold
}

internal fun budgetSummaryActions(toBudgetCents: Long, manualBufferedCents: Long, autoBufferedCents: Long): BudgetSummaryActions {
    val forNextMonth = if (manualBufferedCents != 0L) manualBufferedCents else autoBufferedCents
    return BudgetSummaryActions(
        move = toBudgetCents > 0L,
        cover = toBudgetCents < 0L,
        hold = autoBufferedCents == 0L && toBudgetCents > 0L,
        resetManualHold = forNextMonth > 0L && manualBufferedCents != 0L,
        disableAutoHold = forNextMonth > 0L && manualBufferedCents == 0L,
    )
}

/**
 * The amount the To Budget sheet actually moves, or null when nothing can move. Funding a category
 * from To Budget is limited to To Budget, as Actual's `transferAvailable` clamps it; covering a
 * negative To Budget is limited to the source category's positive balance, as `coverOverbudgeted`
 * does.
 */
internal fun budgetSummaryMoveAmount(enteredCents: Long, toBudgetCents: Long, sourceBalanceCents: Long?): Long? {
    val limit = if (toBudgetCents < 0L) sourceBalanceCents ?: 0L else toBudgetCents
    return minOf(enteredCents, limit).takeIf { it > 0L }
}

/**
 * Single entry point for the "To Budget" amount: shows the summary up top and lets the user
 * drill into "move to a category" or "hold for next month" inline, without an overflow menu or
 * a nested popup.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetSummarySheet(
    conventionalAmountEntry: Boolean,
    toBudgetCents: Long,
    bufferedCents: Long,
    autoBufferedCents: Long,
    groups: List<BudgetGroup>,
    hideDecimalPlaces: Boolean,
    onDismiss: () -> Unit,
    onMoveToCategory: (String, String, Long) -> Unit,
    onHoldForNextMonth: (Long) -> Unit,
    onResetNextMonthBuffer: () -> Unit,
    onDisableAutoHold: () -> Unit,
) {
    val covering = toBudgetCents < 0L
    val actions = budgetSummaryActions(toBudgetCents, bufferedCents, autoBufferedCents)
    var action by remember { mutableStateOf<BudgetSummaryAction?>(if (actions.move || actions.cover) BudgetSummaryAction.MOVE else null) }

    // When covering an overbudgeted "To Budget", only categories with balance available can
    // fund the cover, so the picker is narrowed instead of listing every category.
    val options = remember(groups, covering) {
        groups.filterNot { it.isIncome }.flatMap { group ->
            // Funding a category can target hidden ones, as Actual's transfer menu does; covering draws
            // only from visible categories with a balance.
            group.categories
                .filter { !covering || (!it.hidden && !group.hidden && it.balanceCents > 0L) }
                .map { group.name to it.name }
        }
    }
    var selectedCategory by remember(options) { mutableStateOf(options.firstOrNull()) }
    val selectedBalance = remember(groups, selectedCategory) {
        selectedCategory?.let { (groupName, categoryName) ->
            groups.firstOrNull { it.name == groupName && !it.isIncome }
                ?.categories?.firstOrNull { it.name == categoryName }?.balanceCents
        }
    }
    val moveLimit = if (covering) (selectedBalance ?: 0L).coerceAtLeast(0L) else toBudgetCents.coerceAtLeast(0L)
    val moveCalculator = remember(toBudgetCents, conventionalAmountEntry) {
        CalculatorAmountState(kotlin.math.abs(toBudgetCents), allowsNegative = false, conventionalAmountEntry = conventionalAmountEntry)
    }
    var moveAmount by remember(toBudgetCents) { mutableStateOf(kotlin.math.abs(toBudgetCents)) }

    // Actual's hold adds to the current hold and starts at all of To Budget.
    val maxHoldable = remember(toBudgetCents) { maxOf(0L, toBudgetCents) }
    val holdCalculator = remember(maxHoldable, conventionalAmountEntry) {
        CalculatorAmountState(maxHoldable, allowsNegative = false, conventionalAmountEntry = conventionalAmountEntry)
    }
    var holdAmount by remember(maxHoldable) { mutableStateOf(maxHoldable) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val optionLabels = remember(options) { options.associateBy { "${it.first} · ${it.second}" } }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth()
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(bottom = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            ActuaSheetTitle(if (covering) stringResource(R.string.budget_cover_to_budget) else stringResource(R.string.budget_summary))
            ActuaHeroAmount(
                amount = formatMoneyCents(toBudgetCents, hideDecimalPlaces),
                amountColor = if (covering) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                size = ActuaHeroSize.Medium,
                supportingText = if (bufferedCents != 0L) {
                    stringResource(
                        R.string.budget_held_for_next_month,
                        formatMoneyCents(bufferedCents, hideDecimalPlaces),
                    )
                } else null,
            )
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                if (actions.move || actions.cover) BudgetModeButton(
                    text = if (covering) stringResource(R.string.budget_cover_from)
                    else stringResource(R.string.budget_move_to_category),
                    icon = Icons.Outlined.SwapHoriz,
                    selected = action == BudgetSummaryAction.MOVE,
                    modifier = Modifier.fillMaxWidth(),
                ) { action = if (action == BudgetSummaryAction.MOVE) null else BudgetSummaryAction.MOVE }
                if (actions.hold) {
                    BudgetModeButton(
                        text = stringResource(R.string.budget_hold_for_next_month),
                        icon = Icons.Outlined.Savings,
                        selected = action == BudgetSummaryAction.HOLD,
                        modifier = Modifier.fillMaxWidth(),
                    ) { action = if (action == BudgetSummaryAction.HOLD) null else BudgetSummaryAction.HOLD }
                }
            }
            if (actions.resetManualHold || actions.disableAutoHold) {
                ActuaSheetCard {
                    if (actions.resetManualHold) {
                        ActuaSheetAction(stringResource(R.string.budget_reset_hold), icon = Icons.Outlined.RestartAlt, onClick = onResetNextMonthBuffer)
                    } else {
                        ActuaSheetAction(stringResource(R.string.budget_stop_holding_automatically), icon = Icons.Outlined.RestartAlt, onClick = onDisableAutoHold)
                    }
                }
            }
            AnimatedContent(
                targetState = action,
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 6 }) togetherWith
                        fadeOut(tween(120)) using
                            SizeTransform(sizeAnimationSpec = { _, _ -> snap() }, clip = false)
                },
                label = "Budget summary action",
            ) { currentAction ->
                when (currentAction) {
                    BudgetSummaryAction.MOVE -> Column(
                        Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        Text(
                            if (covering) stringResource(R.string.budget_choose_category_cover)
                            else stringResource(R.string.budget_choose_category_fund),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Spacing.xs),
                        )
                        ActuaFormCard {
                            PickerTextField(
                                label = stringResource(R.string.budget_category),
                                value = selectedCategory?.let { "${it.first} · ${it.second}" }.orEmpty(),
                                options = optionLabels.keys.toList(),
                                onValueChange = { label -> optionLabels[label]?.let { selectedCategory = it } },
                                rowIcon = Icons.Outlined.Category,
                                placeholder = stringResource(R.string.budget_no_categories),
                            )
                        }
                        InlineCalculatorAmount(stringResource(R.string.budget_amount), moveAmount)
                        Text(
                            stringResource(R.string.budget_up_to, formatMoneyCents(moveLimit, hideDecimalPlaces)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Spacing.xs),
                        )
                        CompactCalculatorPad(
                            calculator = moveCalculator,
                            conventionalAmountEntry = conventionalAmountEntry,
                            horizontalPadding = 0.dp,
                            showDisplay = false,
                            onValueChange = { moveAmount = it },
                            onDone = {
                                selectedCategory?.let { target ->
                                    budgetSummaryMoveAmount(moveCalculator.finish(), toBudgetCents, selectedBalance)
                                        ?.let { onMoveToCategory(target.first, target.second, it) }
                                }
                            },
                        )
                    }
                    BudgetSummaryAction.HOLD -> Column(
                        Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        Text(
                            stringResource(R.string.budget_set_aside),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Spacing.xs),
                        )
                        InlineCalculatorAmount(stringResource(R.string.budget_amount), holdAmount)
                        CompactCalculatorPad(
                            calculator = holdCalculator,
                            conventionalAmountEntry = conventionalAmountEntry,
                            horizontalPadding = 0.dp,
                            showDisplay = false,
                            onValueChange = { holdAmount = it },
                            onDone = { onHoldForNextMonth(holdCalculator.finish().coerceIn(0L, maxHoldable)) },
                        )
                    }
                    null -> Box(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

private data class MoveEndpoint(
    val group: String?,
    val category: String?,
    val balanceCents: Long,
    val hidden: Boolean = false,
) {
    /** The picker row's label; the To Budget endpoint takes the localized [toBudgetLabel]. */
    fun title(toBudgetLabel: String): String = category ?: toBudgetLabel
    val subtitle: String? get() = group
}

@Composable
private fun CategoryDetailsScreen(
    modifier: Modifier = Modifier,
    active: Boolean,
    category: BudgetCategory,
    month: String,
    hideDecimalPlaces: Boolean,
    onDismiss: () -> Unit,
    onSaveNote: (String) -> Unit,
    onSetCarryover: (Boolean) -> Unit,
    onEditBudget: () -> Unit,
    onMoveMoney: () -> Unit,
    onAutoAssign: () -> Unit,
    onEditTarget: () -> Unit,
    transactions: List<Transaction>,
    onRename: () -> Unit,
    onTransactionsThisMonth: () -> Unit,
    onAllTransactions: () -> Unit,
    hidden: Boolean,
    onSetHidden: (Boolean) -> Unit,
    favorite: Boolean,
    onFavoriteChange: (Boolean) -> Unit,
    loadDeletePlan: suspend () -> CategoryDeletePlan?,
    onDelete: (transferToId: String?) -> Unit,
    onEditTransaction: (Transaction) -> Unit,
    onDeleteTransaction: (Transaction) -> Unit,
    scheduleFunding: List<BudgetScheduleFunding> = emptyList(),
    showNotes: Boolean = true,
) {
    var note by remember(category) { mutableStateOf(category.note) }
    var noteEditorOpen by remember(category) { mutableStateOf(false) }
    var rollover by remember(category) { mutableStateOf(category.carryoverEnabled) }
    var deleteConfirmOpen by remember(category) { mutableStateOf(false) }
    var selectedTransaction by remember { mutableStateOf<Transaction?>(null) }
    var overflowOpen by remember(category) { mutableStateOf(false) }
    BackHandler(enabled = active, onBack = onDismiss)
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            ActuaScreenHeader(title = category.name, onBack = onDismiss) {
                Box {
                    IconButton(onClick = { overflowOpen = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.budget_category_options))
                    }
                    DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(if (favorite) stringResource(R.string.budget_remove_favorite)
                            else stringResource(R.string.budget_add_favorite)) },
                            leadingIcon = { Icon(if (favorite) Icons.Filled.Star else Icons.Outlined.StarBorder, null) },
                            onClick = { overflowOpen = false; onFavoriteChange(!favorite) },
                        )
                        DropdownMenuItem(text = { Text(stringResource(R.string.budget_transactions_month)) }, onClick = {
                            overflowOpen = false; onTransactionsThisMonth()
                        })
                        DropdownMenuItem(text = { Text(stringResource(R.string.budget_rename_category)) }, onClick = {
                            overflowOpen = false; onRename()
                        })
                        DropdownMenuItem(text = { Text(if (hidden) stringResource(R.string.budget_unhide_category)
                        else stringResource(R.string.budget_hide_category)) }, onClick = {
                            overflowOpen = false; onSetHidden(!hidden)
                        })
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text(stringResource(R.string.budget_delete_category), color = MaterialTheme.colorScheme.error) }, onClick = {
                            overflowOpen = false; deleteConfirmOpen = true
                        })
                    }
                }
            }
            Text(
                formatMonth(month),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
            )
            Column(Modifier.fillMaxWidth().weight(1f).padding(horizontal = Spacing.screenHorizontal)
                .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Spacer(Modifier.height(Spacing.xs))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = MaterialTheme.shapes.extraLarge,
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        ActuaHeroAmount(
                            amount = formatMoneyCents(category.balanceCents, hideDecimalPlaces),
                            caption = stringResource(budgetLabels().balance),
                            amountColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            captionColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                            size = ActuaHeroSize.Medium,
                        )
                        if (category.showsProgressBar) {
                            CategoryProgressBar(category, scheduleFunding,
                                Modifier.fillMaxWidth().height(5.dp))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            SummaryValue(stringResource(budgetLabels().budgeted), category.assignedCents, hideDecimalPlaces, Modifier.weight(1f))
                            SummaryValue(stringResource(R.string.budget_spent), -category.spentCents, hideDecimalPlaces, Modifier.weight(1f))
                        }
                    }
                }
                ActuaFormCard {
                    ActuaFormRow(
                        icon = Icons.Outlined.Add,
                        label = stringResource(R.string.budget_budget),
                        value = formatMoneyCents(category.assignedCents, hideDecimalPlaces),
                        onClick = onEditBudget,
                    )
                    ActuaCardDivider()
                    ActuaFormRow(icon = Icons.Outlined.SwapHoriz, label = stringResource(R.string.budget_move_money), value = null, onClick = onMoveMoney)
                    ActuaCardDivider()
                    ActuaFormRow(icon = Icons.Outlined.Bolt, label = stringResource(R.string.budget_auto_assign), value = null, onClick = onAutoAssign)
                }
                ActuaFormCard {
                    TargetDetailsRow(
                        category = category,
                        month = month,
                        hideDecimalPlaces = hideDecimalPlaces,
                        scheduleFunding = scheduleFunding,
                        onClick = onEditTarget,
                    )
                    if (showNotes) {
                        ActuaCardDivider()
                        ActuaFormRow(
                            icon = Icons.AutoMirrored.Outlined.Notes,
                            label = stringResource(R.string.budget_note),
                            value = note.ifBlank { stringResource(R.string.budget_add_note) },
                            valueIsPlaceholder = note.isBlank(),
                            onClick = { noteEditorOpen = true },
                        )
                    }
                    ActuaCardDivider()
                    ActuaFormRow(
                        icon = Icons.Outlined.Replay,
                        label = stringResource(R.string.budget_rollover_overspending),
                        value = null,
                        caption = stringResource(R.string.budget_rollover_description),
                        checked = rollover,
                        onClick = {
                            val enabled = !rollover
                            rollover = enabled
                            onSetCarryover(enabled)
                        },
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    ActuaGroupLabel(stringResource(R.string.budget_recent_activity), Modifier.weight(1f))
                    TextButton(onClick = onAllTransactions) { Text(stringResource(R.string.budget_view_all)) }
                }
                ActuaFormCard {
                    if (transactions.isEmpty()) {
                        Text(stringResource(R.string.budget_no_recent_transactions), color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.lg))
                    } else transactions.forEachIndexed { index, transaction ->
                        if (index > 0) ActuaCardDivider(inset = Spacing.lg)
                        Row(Modifier.fillMaxWidth().heightIn(min = Sizes.compactRowMinHeight)
                            .clickable { selectedTransaction = transaction }
                            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(com.azimulkabir.actua.util.PrivacyText.title(transaction.payee.ifBlank { stringResource(R.string.budget_unknown_payee) }, transaction.notes), fontWeight = FontWeight.SemiBold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(listOf(formatStoredDate(transaction.date), transaction.account)
                                    .filter(String::isNotBlank).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(formatMoneyCents(transaction.amountCents, hideDecimalPlaces),
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(88.dp))
            }
        }
    }
    selectedTransaction?.let { transaction ->
        TransactionDetailsSheet(
            transaction = transaction,
            hideDecimalPlaces = hideDecimalPlaces,
            onDismiss = { selectedTransaction = null },
            onEdit = { selectedTransaction = null; onEditTransaction(transaction) },
            onDelete = { selectedTransaction = null; onDeleteTransaction(transaction) },
        )
    }
    if (noteEditorOpen) {
        ActuaNoteEditorSheet(
            initialNote = note,
            placeholder = stringResource(R.string.budget_category_note),
            onDismiss = { noteEditorOpen = false },
            onSave = {
                note = it
                onSaveNote(it)
                noteEditorOpen = false
            },
        )
    }
    if (deleteConfirmOpen) {
        CategoryDeleteDialog(
            categoryName = category.name,
            loadPlan = loadDeletePlan,
            onDismiss = { deleteConfirmOpen = false },
            onDelete = onDelete,
        )
    }
}

/** The period word in "Every …" timing, pluralized to [count] (Every day / Every 3 days). */
@Composable
private fun periodWord(period: BudgetTarget.Period, count: Int): String = when (period) {
    BudgetTarget.Period.DAY ->
        stringResource(if (count > 1) R.string.automation_period_day_plural else R.string.automation_period_day_singular)
    BudgetTarget.Period.WEEK ->
        stringResource(if (count > 1) R.string.automation_period_week_plural else R.string.automation_period_week_singular)
    BudgetTarget.Period.MONTH ->
        stringResource(if (count > 1) R.string.automation_period_month_plural else R.string.automation_period_month_singular)
    BudgetTarget.Period.YEAR ->
        stringResource(if (count > 1) R.string.automation_period_year_plural else R.string.automation_period_year_singular)
}

/** The adverb naming a balance cap's period ("capped R$10 monthly"). */
@StringRes
private fun limitPeriodLabel(period: BudgetTarget.LimitPeriod): Int = when (period) {
    BudgetTarget.LimitPeriod.DAILY -> R.string.automation_limit_daily
    BudgetTarget.LimitPeriod.WEEKLY -> R.string.automation_limit_weekly
    BudgetTarget.LimitPeriod.MONTHLY -> R.string.automation_limit_monthly
}

/** The category's target as an icon row in Category details' settings card. */
@Composable
private fun TargetDetailsRow(
    category: BudgetCategory,
    month: String,
    hideDecimalPlaces: Boolean,
    scheduleFunding: List<BudgetScheduleFunding> = emptyList(),
    onClick: () -> Unit,
) {
    val target = category.target
    val linkedSchedule = target?.takeIf { it.type == BudgetTarget.Type.SCHEDULE }?.let { scheduled ->
        scheduleFunding.firstOrNull { funding ->
            val reference = scheduled.scheduleId?.takeIf(String::isNotBlank) ?: scheduled.scheduleName?.trim().orEmpty()
            reference in funding.referenceNames
        }
    }
    val title: String
    val detail: String
    val supporting: String
    when {
        category.hasUnsupportedTarget -> {
            title = if (category.automationReadOnly) stringResource(R.string.budget_notes_managed_target)
            else stringResource(R.string.budget_advanced_target)
            detail = if (category.automationReadOnly) stringResource(R.string.budget_managed_notes)
            else stringResource(R.string.budget_managed_actual)
            supporting = stringResource(R.string.budget_view_target_info)
        }
        category.automations.size > 1 -> {
            title = pluralStringResource(R.plurals.budget_automation_count, category.automations.size, category.automations.size)
            detail = category.automations.map { stringResource(it.type.labelRes) }.joinToString()
            supporting = stringResource(R.string.budget_edit_automation_list)
        }
        target == null -> {
            title = stringResource(R.string.budget_set_target)
            detail = stringResource(R.string.budget_plan_amount)
            supporting = stringResource(R.string.budget_auto_assign_target_hint)
        }
        else -> {
            title = stringResource(target.type.labelRes)
            detail = when (target.type) {
                BudgetTarget.Type.HISTORICAL -> when (target.historicalMode) {
                    BudgetTarget.HistoricalMode.AVERAGE ->
                        pluralStringResource(R.plurals.automation_average_recent_plural, target.historicalMonths, target.historicalMonths)
                    BudgetTarget.HistoricalMode.WEEKLY_AVERAGE -> stringResource(
                        R.string.budget_average_weeks_on, target.historicalWeeks,
                        com.azimulkabir.actua.model.WeeklyAverage.weekdayOf(target.weekday)
                            ?.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault()) ?: target.weekday,
                    )
                    BudgetTarget.HistoricalMode.COPY -> stringResource(R.string.budget_copy_months_ago, target.historicalMonths)
                }
                BudgetTarget.Type.REMAINDER -> buildString {
                    append(stringResource(R.string.automation_weight_summary, target.weight))
                    target.limitAmountCents?.let {
                        append(" · ")
                        append(stringResource(
                            R.string.budget_capped_amount,
                            formatMoneyCents(it, hideDecimalPlaces),
                            target.limitPeriod?.let { period -> stringResource(limitPeriodLabel(period)) } ?: "",
                        ))
                        if (target.limitHold) append(" · ").append(stringResource(R.string.budget_hold_short))
                    }
                }
                BudgetTarget.Type.PERCENTAGE -> if (target.percentagePrevious) {
                    stringResource(R.string.budget_percent_last_month, target.percentage, target.percentageSource)
                } else {
                    stringResource(R.string.budget_percent_this_month, target.percentage, target.percentageSource)
                }
                BudgetTarget.Type.SCHEDULE -> target.scheduleName ?: linkedSchedule?.name
                ?: stringResource(R.string.budget_no_schedule_linked)
                BudgetTarget.Type.REFILL -> stringResource(R.string.budget_refill_balance_cap)
                else -> formatMoneyCents(target.amountCents, hideDecimalPlaces)
            }
            val timing = when (target.type) {
                BudgetTarget.Type.FIXED -> if (target.everyCount > 1) {
                    stringResource(R.string.budget_every_count_period, target.everyCount, periodWord(target.period, target.everyCount))
                } else {
                    stringResource(R.string.budget_every_period, periodWord(target.period, 1))
                }
                BudgetTarget.Type.LIMIT -> when (target.limitPeriod ?: BudgetTarget.LimitPeriod.MONTHLY) {
                    BudgetTarget.LimitPeriod.DAILY -> stringResource(R.string.budget_daily_cap)
                    BudgetTarget.LimitPeriod.WEEKLY -> stringResource(R.string.budget_weekly_cap)
                    BudgetTarget.LimitPeriod.MONTHLY -> stringResource(R.string.budget_monthly_cap)
                }
                BudgetTarget.Type.REFILL -> stringResource(R.string.budget_resets_monthly)
                BudgetTarget.Type.BY_DATE -> target.targetMonth?.let {
                    stringResource(R.string.budget_target_month, formatMonth(it))
                } ?: stringResource(R.string.budget_target_date)
                BudgetTarget.Type.HISTORICAL -> stringResource(R.string.budget_recalculates_monthly)
                BudgetTarget.Type.GOAL -> stringResource(R.string.budget_target_only)
                BudgetTarget.Type.REMAINDER -> stringResource(R.string.budget_after_other_automations)
                BudgetTarget.Type.PERCENTAGE -> stringResource(R.string.budget_at_priority)
                BudgetTarget.Type.SCHEDULE -> linkedSchedule?.let {
                    stringResource(R.string.budget_due_amount, formatMoneyCents(it.amountCents, hideDecimalPlaces))
                } ?: stringResource(R.string.budget_schedule_driven)
            }
            supporting = when {
                target.type == BudgetTarget.Type.LIMIT ->
                    "$timing · " + stringResource(R.string.budget_no_auto_funding)
                target.type == BudgetTarget.Type.GOAL ->
                    "$timing · " + stringResource(R.string.budget_no_auto_budgeting)
                target.type == BudgetTarget.Type.REMAINDER ->
                    "$timing · " + stringResource(R.string.budget_applied_preview)
                target.type == BudgetTarget.Type.PERCENTAGE ->
                    "$timing · " + stringResource(R.string.budget_applied_preview)
                target.type == BudgetTarget.Type.REFILL ->
                    "$timing · " + stringResource(R.string.budget_applied_preview)
                target.type == BudgetTarget.Type.SCHEDULE && linkedSchedule == null ->
                    "$timing · " + stringResource(R.string.budget_schedule_missing)
                target.type == BudgetTarget.Type.SCHEDULE ->
                    "$timing · " + stringResource(R.string.budget_applied_preview)
                else -> "$timing · " + stringResource(
                    R.string.budget_auto_assign_amount,
                    formatMoneyCents(target.suggestedBudget(category, month), hideDecimalPlaces),
                )
            }
        }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = Sizes.formRowMinHeight)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.TrackChanges, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(Spacing.lg))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.budget_target), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
            Text(supporting, style = MaterialTheme.typography.bodySmall,
                color = if (target == null && !category.hasUnsupportedTarget) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = stringResource(R.string.budget_edit_target),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SummaryValue(label: String, amount: Long, hideDecimals: Boolean, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
        Text(formatMoneyCents(amount, hideDecimals), style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1, textAlign = TextAlign.Center)
    }
}

/** Auto-Assign suggestions as label → amount; localized, so called from composition directly. */
@Composable
private fun buildAutoAssignChoices(
    category: BudgetCategory,
    month: String,
    scheduleFunding: List<BudgetScheduleFunding>,
): List<Pair<String, Long>> = buildList {
    category.target?.takeUnless { it.type == BudgetTarget.Type.LIMIT }?.let { target ->
        add("${stringResource(R.string.budget_target)} · ${stringResource(target.type.labelRes)}"
            to target.suggestedBudget(category, month, scheduleFunding))
    }
    category.history.firstOrNull()?.let { last ->
        val spent = kotlin.math.abs(minOf(last.spentCents, 0L))
        if (spent > 0) add(stringResource(R.string.budget_spent_last_month) to spent)
        if (last.assignedCents != 0L) add(stringResource(R.string.budget_budgeted_last_month) to last.assignedCents)
    }
    val spending = category.history.map { kotlin.math.abs(minOf(it.spentCents, 0L)) }
    if (spending.size >= 2) {
        val average = (spending.sum().toDouble() / spending.size).toLong()
        if (average > 0) add(pluralStringResource(R.plurals.budget_average_spent, spending.size, spending.size) to average)
    }
    if (category.balanceCents != 0L) {
        add(stringResource(R.string.budget_reset_balance_zero) to (category.assignedCents - category.balanceCents))
    }
    if (category.assignedCents != 0L) add(stringResource(R.string.budget_set_budgeted_zero) to 0L)
}.distinctBy { it.first }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryActionsSheet(
    category: BudgetCategory,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onEditIcon: (() -> Unit)? = null,
    onDelete: (() -> Unit)?,
    onEditBudget: () -> Unit,
    onSetTarget: () -> Unit,
    onDetails: () -> Unit,
    onTransactionsThisMonth: () -> Unit,
    onAllTransactions: () -> Unit,
    onMoveMoney: () -> Unit,
    favorite: Boolean,
    onFavoriteChange: (Boolean) -> Unit,
    hidden: Boolean,
    onSetHidden: (Boolean) -> Unit,
    /** What "Fund goal from To Budget" would move, or null when the action is not offered. */
    fundGoalCents: Long? = null,
    hideDecimalPlaces: Boolean = false,
    onFundGoal: (Long) -> Unit = {},
    budgetActions: Boolean = false,
    onBudgetAction: (CategoryBudgetAction) -> Unit = {},
    /** The envelope income category's "automatically hold" flag; null hides the action. */
    incomeHold: Boolean? = null,
    onSetIncomeHold: (Boolean) -> Unit = {},
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        ActuaSheetContent {
            ActuaSheetTitle(category.name)
            if (onEditIcon != null) {
                ActuaSheetCard {
                    ActuaSheetAction(stringResource(R.string.category_icon), icon = Icons.Outlined.Category, onClick = onEditIcon)
                }
            }
            ActuaSheetCard {
                if (!category.isIncome) {
                    ActuaSheetAction(stringResource(R.string.budget_edit_budgeted), icon = Icons.Outlined.Calculate, onClick = onEditBudget)
                    ActuaCardDivider()
                    if (category.available != 0) {
                        ActuaSheetAction(if (category.available < 0) stringResource(R.string.budget_cover_overspending)
                        else stringResource(R.string.budget_move_money_plain),
                            icon = Icons.Outlined.SwapHoriz, onClick = onMoveMoney)
                        ActuaCardDivider()
                    }
                    fundGoalCents?.let { amount ->
                        ActuaSheetAction(
                            stringResource(R.string.budget_fund_goal, formatMoneyCents(amount, hideDecimalPlaces)),
                            icon = Icons.Outlined.Savings, onClick = { onFundGoal(amount) },
                        )
                        ActuaCardDivider()
                    }
                    ActuaSheetAction(when {
                        category.hasUnsupportedTarget -> stringResource(R.string.budget_view_target)
                        category.automations.isEmpty() -> stringResource(R.string.budget_set_automations)
                        else -> stringResource(R.string.budget_edit_automations)
                    }, icon = Icons.Outlined.AutoAwesome, onClick = onSetTarget)
                    ActuaCardDivider()
                    ActuaSheetAction(stringResource(R.string.budget_budget_details), icon = Icons.Outlined.Info, onClick = onDetails)
                    ActuaCardDivider()
                }
                ActuaSheetAction(stringResource(R.string.budget_transactions_month), icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                    onClick = onTransactionsThisMonth)
                ActuaCardDivider()
                ActuaSheetAction(stringResource(R.string.budget_all_transactions), icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                    onClick = onAllTransactions)
            }
            ActuaSheetCard {
                ActuaSheetAction(
                    if (favorite) stringResource(R.string.budget_remove_favorite)
                    else stringResource(R.string.budget_add_favorite),
                    icon = if (favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    onClick = { onFavoriteChange(!favorite) },
                )
                ActuaCardDivider()
                ActuaSheetAction(stringResource(R.string.budget_rename_category), icon = Icons.Outlined.Edit, onClick = onRename)
                ActuaCardDivider()
                ActuaSheetAction(
                    if (hidden) stringResource(R.string.budget_unhide_category) else stringResource(R.string.budget_hide_category),
                    icon = if (hidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    destructive = !hidden,
                    onClick = { onSetHidden(!hidden) },
                )
                if (onDelete != null) {
                    ActuaCardDivider()
                    ActuaSheetAction(
                        stringResource(R.string.action_delete), icon = Icons.Outlined.Delete,
                        destructive = true, onClick = onDelete,
                    )
                }
            }
            // Below the existing actions, so they keep their place in the half-open sheet.
            if (budgetActions) {
                ActuaSheetCard {
                    CategoryBudgetAction.entries.forEachIndexed { index, action ->
                        if (index > 0) ActuaCardDivider()
                        ActuaSheetAction(stringResource(action.labelRes), icon = action.icon, onClick = { onBudgetAction(action) })
                    }
                }
            }
            incomeHold?.let { holding ->
                ActuaSheetCard {
                    ActuaSheetAction(
                        if (holding) stringResource(R.string.budget_stop_holding_automatically)
                        else stringResource(R.string.budget_hold_automatically_next_month),
                        icon = Icons.Outlined.Replay,
                        onClick = { onSetIncomeHold(!holding) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FundingActionsSheet(
    category: BudgetCategory,
    onDismiss: () -> Unit,
    onEditAssigned: () -> Unit,
    onMoveMoney: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        ActuaSheetContent {
            ActuaSheetTitle(category.name)
            ActuaSheetCard {
                ActuaSheetAction(stringResource(R.string.budget_edit_budgeted), icon = Icons.Outlined.Calculate, onClick = onEditAssigned)
                ActuaCardDivider()
                ActuaSheetAction(
                    if (category.balanceCents < 0L) stringResource(R.string.budget_cover_overspending)
                    else stringResource(R.string.budget_move_money_plain),
                    icon = Icons.Outlined.SwapHoriz,
                    onClick = onMoveMoney,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupActionsSheet(group: BudgetGroup, onDismiss: () -> Unit, onRename: () -> Unit,
    onAddCategory: () -> Unit,
    onSort: ((Boolean) -> Unit)?,
    onDelete: (() -> Unit)?,
    hidden: Boolean, onSetHidden: (Boolean) -> Unit, onApplyTemplate: (Boolean) -> Unit,
    onResetIncomeHold: (() -> Unit)? = null) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        ActuaSheetContent {
            ActuaSheetTitle(group.name)
            ActuaSheetCard {
                ActuaSheetAction(stringResource(R.string.categories_add_category), icon = Icons.Outlined.Add, onClick = onAddCategory)
            }
            onResetIncomeHold?.let { reset ->
                ActuaSheetCard {
                    ActuaSheetAction(stringResource(R.string.budget_stop_all_automatic_holds), icon = Icons.Outlined.RestartAlt, onClick = reset)
                }
            }
            if (!group.isIncome && !hidden) {
                ActuaSheetCard {
                    ActuaSheetAction(stringResource(R.string.budget_apply_templates), icon = Icons.Outlined.AutoAwesome,
                        onClick = { onApplyTemplate(false) })
                    ActuaCardDivider()
                    ActuaSheetAction(stringResource(R.string.budget_overwrite_templates), icon = Icons.Outlined.RestartAlt,
                        onClick = { onApplyTemplate(true) })
                }
            }
            if (onSort != null) {
                ActuaSheetCard {
                    ActuaSheetAction(
                        stringResource(R.string.categories_sort_ascending), icon = Icons.Outlined.SortByAlpha,
                        onClick = { onSort(false) },
                    )
                    ActuaCardDivider()
                    ActuaSheetAction(
                        stringResource(R.string.categories_sort_descending), icon = Icons.Outlined.SortByAlpha,
                        onClick = { onSort(true) },
                    )
                }
            }
            ActuaSheetCard {
                ActuaSheetAction(stringResource(R.string.budget_rename_group), icon = Icons.Outlined.Edit, onClick = onRename)
                if (!group.isIncome || hidden) {
                    ActuaCardDivider()
                    ActuaSheetAction(
                        if (hidden) stringResource(R.string.budget_unhide_group) else stringResource(R.string.budget_hide_group),
                        icon = if (hidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        destructive = !hidden,
                        onClick = { onSetHidden(!hidden) },
                    )
                }
                if (onDelete != null) {
                    ActuaCardDivider()
                    ActuaSheetAction(
                        stringResource(R.string.categories_delete_group), icon = Icons.Outlined.Delete,
                        destructive = true, onClick = onDelete,
                    )
                }
            }
        }
    }
}

/** Actual's per-category budget menu actions (loot-core `budget/actions.ts`). */
enum class CategoryBudgetAction(@StringRes val labelRes: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    COPY_LAST_MONTH(R.string.budget_copy_last_month, Icons.Outlined.Replay),
    AVERAGE_3(R.string.budget_action_average_3, Icons.Outlined.Calculate),
    AVERAGE_6(R.string.budget_action_average_6, Icons.Outlined.Calculate),
    AVERAGE_12(R.string.budget_action_yearly_average, Icons.Outlined.Calculate),
    COPY_TO_YEAR_END(R.string.budget_action_copy_year_end, Icons.Outlined.SwapHoriz),
}

@Composable
private fun averageBudgetTitle(months: Int) =
    if (months == 12) stringResource(R.string.budget_set_yearly_average)
    else stringResource(R.string.budget_set_month_average, months)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CleanupPreviewSheet(
    preview: CleanupPreview,
    hideDecimalPlaces: Boolean,
    onDismiss: () -> Unit,
    onApply: (CleanupPreview) -> Unit,
) {
    val hasChanges = preview.changes.isNotEmpty() || preview.goalChanges.isNotEmpty()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        PreviewSheetLayout(
            title = stringResource(R.string.budget_review_cleanup),
            description = stringResource(R.string.budget_cleanup_intro, formatMonth(preview.month)),
            confirmLabel = stringResource(R.string.budget_apply_cleanup),
            confirmEnabled = hasChanges,
            onConfirm = { onApply(preview) },
        ) {
            if (!hasChanges) {
                PreviewNote(
                    if (preview.isUpToDate) stringResource(R.string.budget_cleanup_current)
                    else stringResource(R.string.budget_cleanup_none),
                    MaterialTheme.colorScheme.onSurface,
                )
            }
            if (preview.changes.isNotEmpty()) ActuaSheetCard {
                preview.changes.forEachIndexed { index, change ->
                    if (index > 0) ActuaCardDivider(inset = Spacing.lg)
                    PreviewChangeRow(
                        title = change.categoryName,
                        subtitle = change.groupName,
                        value = "${formatMoneyCents(change.currentCents, hideDecimalPlaces)} → ${formatMoneyCents(change.proposedCents, hideDecimalPlaces)}",
                    )
                }
            }
            if (preview.goalChanges.isNotEmpty()) ActuaSheetCard {
                preview.goalChanges.forEachIndexed { index, change ->
                    if (index > 0) ActuaCardDivider(inset = Spacing.lg)
                    PreviewChangeRow(
                        title = change.categoryName,
                        subtitle = stringResource(R.string.budget_goal_reset, change.groupName),
                        value = goalChangeValue(change.currentCents, change.proposedCents, hideDecimalPlaces),
                    )
                }
            }
            if (preview.warnings.isNotEmpty()) {
                PreviewNote(preview.warnings.joinToString("\n"), MaterialTheme.colorScheme.tertiary)
            }
            if (preview.invalidCategories.isNotEmpty()) {
                PreviewNote(
                    stringResource(R.string.budget_cleanup_unsupported, preview.invalidCategories.joinToString()),
                    MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

/** "None → R$10" (or an amount → "None") for a cleanup goal-reset row, with a localized None. */
@Composable
private fun goalChangeValue(currentCents: Long?, proposedCents: Long?, hideDecimalPlaces: Boolean): String {
    val none = stringResource(R.string.common_none)
    val current = currentCents?.let { formatMoneyCents(it, hideDecimalPlaces) } ?: none
    val proposed = proposedCents?.let { formatMoneyCents(it, hideDecimalPlaces) } ?: none
    return "$current → $proposed"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetTemplatePreviewSheet(
    preview: BudgetTemplatePreview,
    hideDecimalPlaces: Boolean,
    onDismiss: () -> Unit,
    onApply: (BudgetTemplatePreview) -> Unit,
    title: String = stringResource(R.string.budget_review_template),
    description: String = if (preview.overwriteExisting) {
        stringResource(R.string.budget_template_overwrite_intro, formatMonth(preview.month))
    } else {
        stringResource(R.string.budget_template_apply_intro)
    },
    upToDateMessage: String = if (preview.skippedExistingCount > 0) stringResource(R.string.budget_no_unbudgeted_changes)
    else stringResource(R.string.budget_targets_current),
    /** Plural formatting "${count} <kind> already current." for the unchanged-categories note. */
    @PluralsRes unchangedPlural: Int = R.plurals.budget_targets_already_current,
) {
    val hasChanges = preview.changes.isNotEmpty() || preview.goalChanges.isNotEmpty()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        PreviewSheetLayout(
            title = title,
            description = description,
            confirmLabel = stringResource(R.string.budget_apply_changes),
            confirmEnabled = hasChanges,
            onConfirm = { onApply(preview) },
        ) {
            if (!hasChanges) PreviewNote(upToDateMessage, MaterialTheme.colorScheme.onSurface)
            if (preview.changes.isNotEmpty()) ActuaSheetCard {
                preview.changes.forEachIndexed { index, change ->
                    if (index > 0) ActuaCardDivider(inset = Spacing.lg)
                    PreviewChangeRow(
                        title = change.categoryName,
                        subtitle = change.groupName,
                        value = "${formatMoneyCents(change.currentCents, hideDecimalPlaces)} → ${formatMoneyCents(change.proposedCents, hideDecimalPlaces)}",
                    )
                }
                ActuaCardDivider(inset = Spacing.none)
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.budget_net_change), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(formatMoneyCents(preview.netBudgetChangeCents, hideDecimalPlaces), fontWeight = FontWeight.SemiBold)
                }
            }
            if (preview.goalChanges.isNotEmpty()) ActuaSheetCard {
                preview.goalChanges.forEachIndexed { index, change ->
                    if (index > 0) ActuaCardDivider(inset = Spacing.lg)
                    PreviewChangeRow(
                        title = change.categoryName,
                        subtitle = stringResource(R.string.budget_group_goal, change.groupName),
                        value = goalChangeValue(change.currentCents, change.proposedCents, hideDecimalPlaces),
                    )
                }
            }
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            if (preview.unchangedCount > 0) PreviewNote(
                pluralStringResource(unchangedPlural, preview.unchangedCount, preview.unchangedCount),
                muted,
            )
            if (preview.skippedExistingCount > 0) PreviewNote(
                pluralStringResource(R.plurals.budget_categories_unchanged, preview.skippedExistingCount, preview.skippedExistingCount),
                muted,
            )
            if (preview.unsupportedCategories.isNotEmpty()) PreviewNote(
                stringResource(R.string.budget_unsupported_automations, preview.unsupportedCategories.joinToString()),
                MaterialTheme.colorScheme.error,
            )
            if (preview.passedTargetCategories.isNotEmpty()) PreviewNote(
                stringResource(R.string.budget_passed_targets, preview.passedTargetCategories.joinToString()),
                MaterialTheme.colorScheme.tertiary,
            )
            if (preview.limitedCategories.isNotEmpty()) PreviewNote(
                stringResource(R.string.budget_available_funds_limited, preview.limitedCategories.joinToString()),
                MaterialTheme.colorScheme.tertiary,
            )
            if (preview.snoozedCategories.isNotEmpty()) PreviewNote(
                stringResource(R.string.budget_loan_targets_snoozed, preview.snoozedCategories.joinToString()),
                MaterialTheme.colorScheme.tertiary,
            )
            if (preview.cappedCategories.isNotEmpty()) PreviewNote(
                stringResource(R.string.budget_remainder_caps, preview.cappedCategories.joinToString()),
                MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}

/**
 * A preview sheet: title and explanation, the scrollable [content] cards, and the confirm action
 * pinned below them. Nothing is applied until [onConfirm]; dismissing the sheet cancels.
 */
@Composable
private fun PreviewSheetLayout(
    title: String,
    description: String,
    confirmLabel: String,
    confirmEnabled: Boolean,
    onConfirm: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Column(
            Modifier.weight(1f, fill = false).fillMaxWidth()
                .verticalScroll(androidx.compose.foundation.rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Column {
                ActuaSheetTitle(title)
                Text(
                    description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.xl),
                )
            }
            content()
        }
        ActuaPrimaryActionBar(text = confirmLabel, onClick = onConfirm, enabled = confirmEnabled,
            icon = Icons.Outlined.Check)
    }
}

/** A category row in a preview or picker card: name over group, and the value on the right. */
@Composable
private fun PreviewChangeRow(
    title: String,
    subtitle: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.compactRowMinHeight)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = valueColor,
            modifier = Modifier.padding(start = Spacing.sm))
    }
}

/** An explanatory line under a preview's cards, aligned with the card text. */
@Composable
private fun PreviewNote(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color,
        modifier = Modifier.padding(horizontal = Spacing.screenHorizontal + Spacing.xs))
}

/** [keys] with a repeat suffixed by its occurrence, so every key is unique (a repeated lazy list key crashes). */
internal fun uniqueLazyKeys(keys: List<String>): List<String> {
    val seen = HashMap<String, Int>()
    return keys.map { key ->
        val count = (seen[key] ?: 0) + 1
        seen[key] = count
        if (count == 1) key else "$key#$count"
    }
}
