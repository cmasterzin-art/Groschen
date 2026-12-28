package com.azimulkabir.actua.ui.reports

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.theme.actuaPillShape
import com.azimulkabir.actua.ui.navigation.RootRequestEffect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.azimulkabir.actua.model.ReportAccountOption
import com.azimulkabir.actua.model.ReportCategory
import com.azimulkabir.actua.model.ReportViewFilter
import com.azimulkabir.actua.data.reports.DashboardPeriod
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.ui.transactions.TransactionRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AddToPhotos
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Paid
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.SpaceDashboard
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.azimulkabir.actua.ui.components.Text
import com.azimulkabir.actua.ui.components.BalanceVisibility
import androidx.compose.material3.TextButton
import com.azimulkabir.actua.data.reports.SavedReportRow
import com.azimulkabir.actua.data.rules.RuleEditorData
import com.azimulkabir.actua.ui.components.ActuaCardDivider
import com.azimulkabir.actua.ui.components.ActuaGroupLabel
import com.azimulkabir.actua.ui.components.ActuaSecondaryButton
import org.json.JSONObject
import com.azimulkabir.actua.model.DrillDownQuery
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Modifier
import com.azimulkabir.actua.ui.components.monthPickerUnderline
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.model.ForecastBreakdown
import com.azimulkabir.actua.model.ForecastContributor
import com.azimulkabir.actua.model.ReportDashboardPage
import com.azimulkabir.actua.model.ReportPoint
import com.azimulkabir.actua.model.ReportSnapshot
import com.azimulkabir.actua.model.ReportSummary
import com.azimulkabir.actua.model.ReportSummaryKind
import com.azimulkabir.actua.model.ReportWidget
import com.azimulkabir.actua.model.ReportWidgetKind
import com.azimulkabir.actua.ui.components.ActuaFormCard
import com.azimulkabir.actua.ui.components.ActuaFormRow
import com.azimulkabir.actua.ui.components.ActuaHeroAmount
import com.azimulkabir.actua.ui.components.ActuaHeroSize
import com.azimulkabir.actua.ui.reports.charts.ChartCard
import com.azimulkabir.actua.ui.reports.charts.ChartTrend
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.ui.semantics.heading
import com.azimulkabir.actua.data.reports.IncomeBreakdown
import com.azimulkabir.actua.model.ReportRange
import com.azimulkabir.actua.ui.reports.charts.LocalChartScale
import com.azimulkabir.actua.ui.reports.charts.BudgetAnalysisChart
import com.azimulkabir.actua.ui.reports.charts.GroupDonutChart
import com.azimulkabir.actua.ui.reports.charts.LineChartBand
import com.azimulkabir.actua.ui.reports.charts.SankeyChart
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.azimulkabir.actua.ui.reports.charts.calendarBarFraction
import com.azimulkabir.actua.ui.reports.charts.calendarSwipeStep
import com.azimulkabir.actua.ui.reports.charts.clampMonthIndex
import com.azimulkabir.actua.ui.reports.charts.DonutChart
import com.azimulkabir.actua.ui.reports.charts.LineChart
import com.azimulkabir.actua.ui.reports.charts.LineChartSeries
import com.azimulkabir.actua.ui.reports.charts.findCrossoverPosition
import com.azimulkabir.actua.ui.reports.charts.formatCompactMoney
import com.azimulkabir.actua.ui.reports.charts.rememberChartPalette
import com.azimulkabir.actua.ui.reports.charts.ChartTrendDirection
import com.azimulkabir.actua.ui.reports.charts.GroupedBarChart
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.Spacing
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.absoluteValue
import kotlin.math.max
import kotlin.math.roundToInt
import com.azimulkabir.actua.ui.navigation.bottomContentInset
import com.azimulkabir.actua.ui.navigation.floatingBarClearance

enum class DrillDownSortOrder {
    DATE_DESC,
    DATE_ASC,
    AMOUNT_DESC,
    AMOUNT_ASC,
}

/** A new period/filter must never show figures from a previous successful request. */
private sealed interface ReportRead<out T> {
    data object Loading : ReportRead<Nothing>
    data object Unavailable : ReportRead<Nothing>
    data class Ready<T>(val value: T) : ReportRead<T>
}

@Composable
private fun <T : Any> reportRead(vararg keys: Any?, enabled: Boolean, read: suspend () -> T?): ReportRead<T> {
    if (!enabled) return ReportRead.Unavailable
    val latest by androidx.compose.runtime.rememberUpdatedState(read)
    return androidx.compose.runtime.key(keys.toList()) {
        val state by produceState<ReportRead<T>>(ReportRead.Loading) {
            value = try {
                latest()?.let { ReportRead.Ready(it) } ?: ReportRead.Unavailable
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                ReportRead.Unavailable
            }
        }
        state
    }
}

@Composable
private fun ReportUnavailable(onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(stringResource(R.string.g080_reports_unavailable), color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = onRetry) { Text(stringResource(R.string.navigation_unopened_budget_try_again)) }
    }
}

@Composable
private fun ReportPrivacyNotice() {
    Text(stringResource(R.string.g080_reports_private), style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
}

@Composable
fun ReportsScreen(
    snapshot: ReportSnapshot,
    hideDecimalPlaces: Boolean,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    favoriteReportIds: Set<String> = emptySet(),
    onFavoriteReportChange: (String, Boolean) -> Unit = { _, _ -> },
    loadSavedReports: suspend (ReportViewFilter) -> List<ReportWidget> = { emptyList() },
    loadTransactions: suspend (List<String>) -> List<Transaction> = { emptyList() },
    loadDrillDownTransactions: (suspend (DrillDownQuery) -> List<Transaction>)? = null,
    onEditTransaction: ((Transaction) -> Unit)? = null,
    onOpenInTransactions: ((DrillDownQuery?, ReportCategory) -> Unit)? = null,
    onOpenSchedule: ((String) -> Unit)? = null,
    activeDrillDown: Pair<ReportCategory, String>? = null,
    onDrillDownChange: ((Pair<ReportCategory, String>?) -> Unit)? = null,
    showReportSummary: Boolean = false,
    onShowReportSummaryChange: (Boolean) -> Unit = {},
    scrollToTopRequest: Int = 0,
    initialPageId: String? = null,
    initialPageRequest: Int = 0,
    hasFab: Boolean = true,
    loadWidgetForRange: (suspend (String, ReportRange) -> ReportWidget?)? = null,
    loadDashboardPeriod: (suspend (String, LocalDate) -> List<ReportWidget>?)? = null,
    savedReports: List<SavedReportRow> = emptyList(),
    ruleEditorData: RuleEditorData = RuleEditorData(),
    onComputePreview: (SavedReportRow) -> ReportWidget? = { null },
    onSaveCustomReport: (SavedReportRow) -> Unit = {},
    onDeleteCustomReport: (String) -> Unit = {},
    onAddWidgetToDashboard: (pageId: String, type: String, metaJson: String?) -> Unit = { _, _, _ -> },
    onDeleteWidgetFromDashboard: (widgetId: String) -> Unit = {},
    onReorderDashboardWidgets: (pageId: String, widgetIds: List<String>) -> Unit = { _, _ -> },
    onCreateDashboardPage: (name: String) -> Unit = {},
    onRenameDashboardPage: (pageId: String, name: String) -> Unit = { _, _ -> },
    onDeleteDashboardPage: (pageId: String) -> Unit = {},
    onExportReportCsv: ((ReportDataTable, android.net.Uri) -> Unit)? = null,
    onExportDashboard: ((String, android.net.Uri) -> Unit)? = null,
    onImportDashboard: ((android.net.Uri) -> Unit)? = null,
    onMonthlyClose: (() -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    var exportPageId by rememberSaveable { mutableStateOf<String?>(null) }
    val exportDashboard = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val pageId = exportPageId
        exportPageId = null
        if (uri != null && pageId != null) onExportDashboard?.invoke(pageId, uri)
    }
    val importDashboard = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportDashboard?.invoke(uri)
    }
    var datePreset by rememberSaveable { mutableStateOf<String?>(null) }
    var accountIds by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var groupIds by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var includeOffBudget by rememberSaveable { mutableStateOf(false) }
    var showAddWidgetSheet by rememberSaveable { mutableStateOf(false) }
    var showReorderSheet by rememberSaveable { mutableStateOf(false) }
    var showCreatePageDialog by rememberSaveable { mutableStateOf(false) }
    var showRenamePageDialog by rememberSaveable { mutableStateOf(false) }
    var showDeletePageDialog by rememberSaveable { mutableStateOf(false) }
    var reportToAddToDashboard by remember { mutableStateOf<SavedReportRow?>(null) }
    var reportToDelete by remember { mutableStateOf<String?>(null) }
    var isCreatingReport by rememberSaveable { mutableStateOf(false) }
    var editingReport by remember { mutableStateOf<SavedReportRow?>(null) }
    var describingReport by remember { mutableStateOf(false) }
    var createMenuOpen by remember { mutableStateOf(false) }
    val aiContext = androidx.compose.ui.platform.LocalContext.current
    val reportAiEnabled = remember(aiContext) { com.azimulkabir.actua.data.security.CredentialStore(aiContext) }.receiptAiEnabled
    val view = ReportViewFilter(datePreset, accountIds.toSet(), groupIds.toSet(), includeOffBudget)
    var internalDrill by remember { mutableStateOf<Pair<ReportCategory, String>?>(null) }
    val currentDrill = activeDrillDown ?: internalDrill
    fun updateDrill(target: Pair<ReportCategory, String>?) {
        if (onDrillDownChange != null) {
            onDrillDownChange(target)
        } else {
            internalDrill = target
        }
    }
    var selectedPageId by rememberSaveable { mutableStateOf<String?>(null) }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    val selected = snapshot.dashboards.firstOrNull { it.id == selectedPageId }
        ?: snapshot.dashboards.firstOrNull()
    var periodMonth by rememberSaveable { mutableStateOf<String?>(null) }
    var periodYearly by rememberSaveable { mutableStateOf(false) }
    var periodPickerOpen by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    val period = periodMonth?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
        ?.let { DashboardPeriod(it, periodYearly) } ?: DashboardPeriod.current(today, periodYearly)
    // Saved reports have their own date filter.
    val showDashboardPeriod = selected != null && selected.id != SAVED_PAGE_ID && loadDashboardPeriod != null
    val periodEnd = period.periodEnd(today).takeIf { showDashboardPeriod }
    var attempt by remember { mutableStateOf(0) }
    val filteredSaved = reportRead(view, snapshot.dashboards, attempt, loadSavedReports,
        enabled = selected?.id == SAVED_PAGE_ID && !view.isDefault) { loadSavedReports(view) }
    val periodWidgets = reportRead(selected?.id, periodEnd, snapshot.dashboards, attempt, loadDashboardPeriod,
        enabled = periodEnd != null && selected != null) {
        if (selected != null && periodEnd != null) loadDashboardPeriod?.invoke(selected.id, periodEnd) else null
    }
    LaunchedEffect(snapshot.dashboards.map { it.id }) {
        // Dashboards load asynchronously and start empty, including right after process/config
        // recreation restores selectedPageId; skip the reset until there's something to check
        // against, or it would immediately discard the restored (or just-requested) selection.
        if (snapshot.dashboards.isNotEmpty() && snapshot.dashboards.none { it.id == selectedPageId }) {
            selectedPageId = snapshot.dashboards.firstOrNull()?.id
        }
    }
    LaunchedEffect(initialPageRequest) {
        if (initialPageRequest > 0) selectedPageId = initialPageId
    }
    RootRequestEffect(scrollToTopRequest) { listState.animateScrollToItem(0) }

    var expandedWidgetId by rememberSaveable { mutableStateOf<String?>(null) }
    var expandedRange by rememberSaveable { mutableStateOf<String?>(null) }
    var expandedTab by rememberSaveable { mutableStateOf(0) }
    var expandedWidget by remember { mutableStateOf<ReportWidget?>(null) }
    Box(modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        // While the full-screen view covers the dashboard, hide it from accessibility services.
        modifier = if (expandedWidgetId != null || isCreatingReport || editingReport != null) Modifier.fillMaxSize().clearAndSetSemantics {} else Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            Spacing.screenHorizontal, Spacing.screenHorizontal, Spacing.screenHorizontal,
            bottomContentInset(hasFab),
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item {
            val showManage = selected != null && selected.widgets.any { it.kind != ReportWidgetKind.UNSUPPORTED }
            val isSavedPage = selected?.id == SAVED_PAGE_ID
            val manageButton: @Composable () -> Unit = {
                IconButton(
                    onClick = { showReorderSheet = true },
                    modifier = Modifier.testTag("dashboardReorderCardsButton"),
                ) {
                    Icon(
                        Icons.Outlined.DashboardCustomize,
                        contentDescription = if (isSavedPage) "Manage reports" else "Manage cards",
                    )
                }
            }
            // Until the first dashboard loads, a title and + would stand in for a page that isn't there yet.
            if (isLoading && selected == null) {
                Spacer(Modifier.fillMaxWidth().height(48.dp).testTag("reportsToolbarPlaceholder"))
                return@item
            }
            Row(
                Modifier.fillMaxWidth().testTag("reportsToolbar"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showDashboardPeriod) {
                    // Match the Add button's width even on an empty dashboard.
                    Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                        if (showManage) manageButton()
                    }
                    PeriodNavigator(
                        period = period,
                        isCurrent = period.isCurrent(today),
                        onPrevious = { periodMonth = period.shifted(-1, today).month.toString() },
                        onNext = { periodMonth = period.shifted(1, today).month.toString() },
                        onOpenPicker = { periodPickerOpen = true },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Text(stringResource(R.string.ui_reports), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    if (showManage) manageButton()
                }
                Box {
                    IconButton(
                        onClick = {
                            when {
                                !isSavedPage -> showAddWidgetSheet = true
                                reportAiEnabled -> createMenuOpen = true
                                else -> isCreatingReport = true
                            }
                        },
                        modifier = Modifier.testTag("reportsAddButton"),
                    ) {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = if (isSavedPage) "Create custom report" else "Add card to dashboard",
                        )
                    }
                    androidx.compose.material3.DropdownMenu(expanded = createMenuOpen, onDismissRequest = { createMenuOpen = false }) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(stringResource(R.string.ui_create_custom_report)) },
                            leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                            onClick = { createMenuOpen = false; isCreatingReport = true },
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(androidx.compose.ui.res.stringResource(R.string.report_ai_action)) },
                            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                            onClick = { createMenuOpen = false; describingReport = true },
                            modifier = Modifier.testTag("reportsDescribeWithAi"),
                        )
                    }
                }
            }
        }
        if (onMonthlyClose != null) item {
            TextButton(onClick = onMonthlyClose, modifier = Modifier.testTag("reportsMonthlyClose")) {
                Text(stringResource(R.string.g090_close_title))
            }
        }
        if (isLoading && selected == null) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(Modifier.testTag("reportsLoadingIndicator"))
                }
            }
        } else if (selected == null) {
            item {
                EmptyReports(
                    isSavedReportsPage = false,
                    onCreateReport = { isCreatingReport = true },
                    onAddWidget = { showAddWidgetSheet = true },
                )
            }
        } else {
            item {
                DashboardPicker(
                    selected = selected,
                    pages = snapshot.dashboards,
                    expanded = pickerOpen,
                    favorite = selected.id in favoriteReportIds,
                    onFavoriteChange = { onFavoriteReportChange(selected.id, it) },
                    onOpenChange = { pickerOpen = it },
                    onSelect = { selectedPageId = it; pickerOpen = false },
                    onCreatePage = { showCreatePageDialog = true },
                    onRenamePage = { showRenamePageDialog = true },
                    onDeletePage = { showDeletePageDialog = true },
                    onExportPage = if (onExportDashboard != null && selected.id != SAVED_PAGE_ID) ({
                        exportPageId = selected.id
                        exportDashboard.launch("Groschen dashboard.json")
                    }) else null,
                    onImportPage = if (onImportDashboard != null) ({
                        importDashboard.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    }) else null,
                )
            }
            if (showDashboardPeriod && !period.isCurrent(today)) item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(onClick = { periodMonth = null }, modifier = Modifier.testTag("dashboardPeriodCurrent")) {
                        Text(stringResource(if (period.yearly) R.string.g080_reports_this_year else R.string.g080_reports_this_month))
                    }
                }
            }
            val unsupported = selected.widgets.filter { it.kind == ReportWidgetKind.UNSUPPORTED }
            if (unsupported.isNotEmpty()) item {
                ActuaFormCard {
                    Text(
                        "${unsupported.size} dashboard widget${if (unsupported.size == 1) " is" else "s are"} not available in Groschen yet: " +
                            unsupported.joinToString { it.name },
                        Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (selected.id == SAVED_PAGE_ID) item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ViewFilterBar(view, snapshot.accountOptions, snapshot.groupOptions,
                        onPreset = { datePreset = it }, onAccounts = { accountIds = it.toList() },
                        onGroups = { groupIds = it.toList() }, onOffBudget = { includeOffBudget = it })
                }
            }
            val read = when {
                selected.id == SAVED_PAGE_ID && !view.isDefault -> filteredSaved
                periodEnd != null -> periodWidgets
                else -> ReportRead.Ready(selected.widgets)
            }
            val shownWidgets = (read as? ReportRead.Ready<List<ReportWidget>>)?.value
            if (read == ReportRead.Unavailable) item { ReportUnavailable { attempt++ } }
            if (read == ReportRead.Loading) item {
                Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.testTag("reportsPeriodLoadingIndicator"))
                }
            }
            val visible = shownWidgets.orEmpty().filterNot { it.kind == ReportWidgetKind.UNSUPPORTED }
            if (shownWidgets != null && visible.isEmpty()) item {
                EmptyReports(
                    isSavedReportsPage = selected.id == SAVED_PAGE_ID,
                    onCreateReport = { isCreatingReport = true },
                    onAddWidget = { showAddWidgetSheet = true },
                )
            }
            items(visible, key = { it.id }) { widget ->
                if (widget.id == expandedWidgetId) expandedWidget = widget
                WidgetCard(
                    widget = widget,
                    hideDecimals = hideDecimalPlaces,
                    showSummary = showReportSummary,
                    onShowSummaryChange = onShowReportSummaryChange,
                    onDrillDown = { updateDrill(it to widget.name) },
                    onOpenSchedule = onOpenSchedule,
                    onExpand = if (canExpand(widget.kind)) ({ expandedWidgetId = widget.id; expandedRange = null; expandedTab = 0 }) else null,
                )
            }
        }
        item { Spacer(Modifier.height(20.dp).testTag("reportsBottomSpacer")) }
    }
    expandedWidgetId?.let { id ->
        val base = expandedWidget?.takeIf { it.id == id }
        if (base != null) {
            val range = expandedRange?.let { name -> ReportRange.entries.firstOrNull { it.name == name } }
            val onSavedPage = selected?.id == SAVED_PAGE_ID
            var rangeAttempt by remember { mutableStateOf(0) }
            val ranged = reportRead(id, range, view, base, rangeAttempt, loadSavedReports, loadWidgetForRange,
                enabled = range != null) {
                if (range == null) null
                else if (onSavedPage) loadSavedReports(view.copy(datePreset = range.preset)).firstOrNull { it.id == id }
                else loadWidgetForRange?.invoke(id, range)
            }
            FullScreenWidget(
                widget = (ranged as? ReportRead.Ready<ReportWidget>)?.value ?: base,
                hideDecimals = hideDecimalPlaces,
                showSummary = showReportSummary,
                onShowSummaryChange = onShowReportSummaryChange,
                range = range,
                onRangeChange = { expandedRange = it?.name },
                rangeAvailable = isRangeable(base.kind) && (onSavedPage || (periodEnd == null && loadWidgetForRange != null)),
                loading = range != null && ranged == ReportRead.Loading,
                unavailable = range != null && ranged == ReportRead.Unavailable,
                onRetry = { rangeAttempt++ },
                tab = expandedTab,
                onTabChange = { expandedTab = it },
                onDrillDown = { updateDrill(it to base.name) },
                onBack = { expandedWidgetId = null },
                backEnabled = currentDrill == null,
                onExportCsv = onExportReportCsv,
            )
        }
    }
    if (describingReport) {
        ReportAiDialog(
            data = ruleEditorData,
            onDraft = { draft ->
                describingReport = false
                editingReport = draft
            },
            onDismiss = { describingReport = false },
        )
    }
    if (isCreatingReport || editingReport != null) {
        androidx.activity.compose.BackHandler {
            isCreatingReport = false
            editingReport = null
        }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            CustomReportBuilderScreen(
                initialReport = editingReport,
                editorData = ruleEditorData,
                onPreview = onComputePreview,
                onSave = { draft ->
                    onSaveCustomReport(draft)
                    isCreatingReport = false
                    editingReport = null
                },
                onDelete = editingReport?.id?.takeIf { it.isNotBlank() }?.let { id ->
                    {
                        onDeleteCustomReport(id)
                        isCreatingReport = false
                        editingReport = null
                    }
                },
                onBack = {
                    isCreatingReport = false
                    editingReport = null
                },
                // The builder's bottom action bar stays above the floating tab bar.
                modifier = Modifier.fillMaxSize().padding(bottom = floatingBarClearance()),
            )
        }
    }
    }
    if (currentDrill != null) {
        androidx.activity.compose.BackHandler {
            updateDrill(null)
        }
    }
    currentDrill?.takeUnless { BalanceVisibility.hidden }?.let { (segment, reportName) ->
        DrillDownSheet(
            segment = segment,
            reportName = reportName,
            hideDecimals = hideDecimalPlaces,
            load = loadTransactions,
            loadDrillDown = loadDrillDownTransactions,
            onEditTransaction = onEditTransaction,
            onOpenInTransactions = onOpenInTransactions,
            onDismiss = { updateDrill(null) },
        )
    }
    if (periodPickerOpen) {
        PeriodPickerDialog(
            period = period,
            today = today,
            onPick = { picked -> periodMonth = picked.month.toString(); periodYearly = picked.yearly; periodPickerOpen = false },
            onDismiss = { periodPickerOpen = false },
        )
    }
    if (showAddWidgetSheet && selected != null) {
        AddWidgetSheet(
            selectedPage = selected,
            savedReports = savedReports,
            onDismiss = { showAddWidgetSheet = false },
            onAddWidget = { type, metaJson ->
                onAddWidgetToDashboard(selected.id, type, metaJson)
                showAddWidgetSheet = false
            },
            onCreateCustomReport = {
                showAddWidgetSheet = false
                isCreatingReport = true
            },
            onDescribeReport = if (reportAiEnabled) {
                {
                    showAddWidgetSheet = false
                    describingReport = true
                }
            } else null,
        )
    }

    if (showReorderSheet && selected != null) {
        ReorderWidgetsSheet(
            page = selected,
            savedReports = savedReports,
            onDismiss = { showReorderSheet = false },
            onReorder = { newOrder ->
                onReorderDashboardWidgets(selected.id, newOrder)
            },
            onRemoveFromDashboard = { widgetId ->
                onDeleteWidgetFromDashboard(widgetId)
            },
            onEditCustomReport = { report ->
                editingReport = report
            },
            onDeleteCustomReport = { reportId ->
                reportToDelete = reportId
            },
            onAddToDashboard = { report ->
                reportToAddToDashboard = report
            },
        )
    }

    if (showCreatePageDialog) {
        var newPageName by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePageDialog = false },
            title = { Text(stringResource(R.string.ui_new_dashboard_page)) },
            text = {
                OutlinedTextField(
                    value = newPageName,
                    onValueChange = { newPageName = it },
                    label = { Text(stringResource(R.string.ui_page_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("createPageNameField"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newPageName.trim()
                        if (trimmed.isNotBlank()) {
                            onCreateDashboardPage(trimmed)
                            showCreatePageDialog = false
                        }
                    },
                    enabled = newPageName.isNotBlank(),
                    modifier = Modifier.testTag("confirmCreatePageButton"),
                ) {
                    Text(stringResource(R.string.ui_create))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePageDialog = false }) {
                    Text(stringResource(R.string.ui_cancel))
                }
            },
        )
    }

    if (showRenamePageDialog && selected != null) {
        var renameValue by rememberSaveable(selected.id) { mutableStateOf(selected.name) }
        AlertDialog(
            onDismissRequest = { showRenamePageDialog = false },
            title = { Text(stringResource(R.string.ui_rename_dashboard_page)) },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    label = { Text(stringResource(R.string.ui_page_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("renamePageField"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = renameValue.trim()
                        if (trimmed.isNotBlank()) {
                            onRenameDashboardPage(selected.id, trimmed)
                            showRenamePageDialog = false
                        }
                    },
                    enabled = renameValue.isNotBlank(),
                    modifier = Modifier.testTag("confirmRenamePageButton"),
                ) {
                    Text(stringResource(R.string.ui_rename))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenamePageDialog = false }) {
                    Text(stringResource(R.string.ui_cancel))
                }
            },
        )
    }

    if (showDeletePageDialog && selected != null) {
        AlertDialog(
            onDismissRequest = { showDeletePageDialog = false },
            title = { Text(stringResource(R.string.ui_delete_page)) },
            text = { Text("Are you sure you want to delete \"${selected.name}\"? All cards on this page will be removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteDashboardPage(selected.id)
                        showDeletePageDialog = false
                    },
                    modifier = Modifier.testTag("confirmDeletePageButton"),
                ) {
                    Text(stringResource(R.string.ui_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePageDialog = false }) {
                    Text(stringResource(R.string.ui_cancel))
                }
            },
        )
    }

    reportToAddToDashboard?.let { report ->
        val eligiblePages = snapshot.dashboards.filterNot { it.id == SAVED_PAGE_ID }
        AlertDialog(
            onDismissRequest = { reportToAddToDashboard = null },
            title = { Text(stringResource(R.string.ui_add_to_dashboard)) },
            text = {
                if (eligiblePages.isEmpty()) {
                    Text(stringResource(R.string.ui_no_dashboard_pages_found_create_a_dash))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text("Select a page to add \"${report.name}\":", style = MaterialTheme.typography.bodyMedium)
                        eligiblePages.forEach { page ->
                            ActuaFormRow(
                                icon = Icons.Outlined.SpaceDashboard,
                                label = page.name,
                                value = null,
                                onClick = {
                                    val meta = JSONObject().put("id", report.id).toString()
                                    onAddWidgetToDashboard(page.id, "custom-report", meta)
                                    reportToAddToDashboard = null
                                },
                                modifier = Modifier.testTag("addReportToPage_${page.id}"),
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { reportToAddToDashboard = null }) {
                    Text(stringResource(R.string.ui_cancel))
                }
            },
        )
    }

    reportToDelete?.let { reportId ->
        val reportName = savedReports.firstOrNull { it.id == reportId }?.name ?: "this custom report"
        AlertDialog(
            onDismissRequest = { reportToDelete = null },
            title = { Text(stringResource(R.string.ui_delete_custom_report)) },
            text = { Text("Are you sure you want to delete \"$reportName\"? Any dashboard widgets linked to it will also be removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCustomReport(reportId)
                        reportToDelete = null
                    },
                    modifier = Modifier.testTag("confirmDeleteReportButton"),
                ) {
                    Text(stringResource(R.string.ui_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { reportToDelete = null }) {
                    Text(stringResource(R.string.ui_cancel))
                }
            },
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DrillDownSheet(
    segment: ReportCategory,
    reportName: String,
    hideDecimals: Boolean,
    load: suspend (List<String>) -> List<Transaction>,
    loadDrillDown: (suspend (DrillDownQuery) -> List<Transaction>)? = null,
    onEditTransaction: ((Transaction) -> Unit)? = null,
    onOpenInTransactions: ((DrillDownQuery?, ReportCategory) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sortOrder by rememberSaveable { mutableStateOf(DrillDownSortOrder.DATE_DESC) }

    val rows by produceState<List<Transaction>?>(null, segment) {
        value = if (segment.drillDownQuery != null && loadDrillDown != null) {
            loadDrillDown(segment.drillDownQuery)
        } else {
            val limit = 200
            load(segment.transactionIds.take(limit))
        }
    }

    val filteredRows = remember(rows, searchQuery, sortOrder) {
        val base = rows.orEmpty().filter { tx ->
            if (searchQuery.isBlank()) true
            else {
                val q = searchQuery.trim().lowercase()
                tx.payee.lowercase().contains(q) ||
                    tx.category.lowercase().contains(q) ||
                    tx.notes.orEmpty().lowercase().contains(q) ||
                    tx.account.lowercase().contains(q) ||
                    formatMoneyCents(tx.amountCents, hideDecimals).lowercase().contains(q) ||
                    tx.amountCents.toString().contains(q)
            }
        }
        when (sortOrder) {
            DrillDownSortOrder.DATE_DESC -> base.sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.id })
            DrillDownSortOrder.DATE_ASC -> base.sortedWith(compareBy<Transaction> { it.date }.thenBy { it.id })
            DrillDownSortOrder.AMOUNT_DESC -> base.sortedWith(compareByDescending<Transaction> { it.amountCents }.thenByDescending { it.date })
            DrillDownSortOrder.AMOUNT_ASC -> base.sortedWith(compareBy<Transaction> { it.amountCents }.thenByDescending { it.date })
        }
    }

    val totalAmountCents = remember(rows) {
        rows?.sumOf { it.amountCents } ?: segment.spentCents
    }

    val title = segment.drillDownQuery?.categoryName ?: segment.name
    val totalCount = rows?.size ?: segment.transactionIds.size

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("drillDownSheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screenHorizontal),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    val breakdown = if (segment.incomeCents != null && segment.expenseCents != null) {
                        "In ${formatMoneyCents(segment.incomeCents, hideDecimals)} · Out ${formatMoneyCents(segment.expenseCents, hideDecimals)} (${formatMoneyCents(totalAmountCents, hideDecimals)} net)"
                    } else {
                        formatMoneyCents(totalAmountCents, hideDecimals)
                    }
                    Text(
                        "$reportName · $totalCount transaction${if (totalCount == 1) "" else "s"} · $breakdown",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onOpenInTransactions != null) {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            onOpenInTransactions(segment.drillDownQuery, segment)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("openInTransactionsButton"),
                    ) {
                        Icon(
                            Icons.Outlined.OpenInFull,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.ui_open_in_transactions))
                    }
                }
            }

            Spacer(Modifier.height(Spacing.sm))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.ui_search_transactions)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search") },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear")
                        }
                    }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drillDownSearchField"),
            )

            Spacer(Modifier.height(Spacing.xs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.ui_sort),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val isDate = sortOrder == DrillDownSortOrder.DATE_DESC || sortOrder == DrillDownSortOrder.DATE_ASC
                FilterChip(
                    selected = isDate,
                    onClick = {
                        sortOrder = if (sortOrder == DrillDownSortOrder.DATE_DESC) {
                            DrillDownSortOrder.DATE_ASC
                        } else {
                            DrillDownSortOrder.DATE_DESC
                        }
                    },
                    label = {
                        Text(if (sortOrder == DrillDownSortOrder.DATE_ASC) "Date ↑" else "Date ↓")
                    },
                    modifier = Modifier.testTag("sortDateChip"),
                )
                val isAmount = sortOrder == DrillDownSortOrder.AMOUNT_DESC || sortOrder == DrillDownSortOrder.AMOUNT_ASC
                FilterChip(
                    selected = isAmount,
                    onClick = {
                        sortOrder = if (sortOrder == DrillDownSortOrder.AMOUNT_DESC) {
                            DrillDownSortOrder.AMOUNT_ASC
                        } else {
                            DrillDownSortOrder.AMOUNT_DESC
                        }
                    },
                    label = {
                        Text(if (sortOrder == DrillDownSortOrder.AMOUNT_ASC) "Amount ↑" else "Amount ↓")
                    },
                    modifier = Modifier.testTag("sortAmountChip"),
                )
            }

            if (segment.drillDownQuery == null && segment.transactionIds.size > 200) {
                Text(
                    stringResource(R.string.ui_showing_the_first_200),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(Spacing.xs))

        val loaded = rows
        if (loaded == null) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (filteredRows.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (searchQuery.isNotBlank()) "No transactions matching \"$searchQuery\"" else "No transactions",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drillDownTransactionList"),
            ) {
                items(filteredRows, key = { it.id }) { tx ->
                    TransactionRow(
                        tx,
                        hideDecimals,
                        showDate = true,
                        showAccount = true,
                        onClick = { onEditTransaction?.invoke(tx) },
                        onLongClick = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun IncomeExpense(widget: ReportWidget, hideDecimals: Boolean, onDrillDown: (ReportCategory) -> Unit) {
    val palette = rememberChartPalette()
    val income = palette.semantic.income
    val expense = palette.semantic.expense
    val points = widget.points
    widget.subtitle?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    widget.valueCents?.let { value ->
        Text(stringResource(R.string.home_net) + " " + formatMoneyCents(value, hideDecimals),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    }
    if (points.isEmpty() || (points.all { it.primaryCents == 0L && it.secondaryCents == 0L } && (widget.categories.isEmpty() || widget.categories.all { it.spentCents == 0L }))) {
        Text(stringResource(R.string.ui_no_income_or_expenses_in_this_period), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    GroupedBarChart(
        points = widget.points,
        hideDecimals = hideDecimals,
        onDrillDown = onDrillDown,
        primaryLabel = stringResource(R.string.transaction_type_income),
        secondaryLabel = stringResource(R.string.transaction_type_expense),
        chartContentDescription = "Income and expenses by month, ${points.size} months. Tap a month for details.",
    )
    widget.categories.forEach { category ->
        Row(Modifier.fillMaxWidth().clickable(enabled = category.drillDownQuery != null || category.transactionIds.isNotEmpty(),
            onClickLabel = "View transactions") { onDrillDown(category) }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(10.dp).background(if (category.name == "Income") income else expense,
                androidx.compose.foundation.shape.CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(category.name, modifier = Modifier.weight(1f))
            Text(formatMoneyCents(category.spentCents, hideDecimals), fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Magnitude bars in lists and cards are tinted, not full strength; the figures next to them carry the colour. */
private const val SoftBarAlpha = 0.45f

private const val SAVED_PAGE_ID = "saved-reports"

@Composable
private fun PeriodNavigator(
    period: DashboardPeriod,
    isCurrent: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    Row(
        modifier.testTag("dashboardPeriodNavigator"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.testTag("dashboardPeriodPrevious")) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = stringResource(if (period.yearly) R.string.budget_previous_year else R.string.budget_previous_month))
        }
        TextButton(
            onClick = onOpenPicker,
            modifier = Modifier.weight(1f, fill = false).testTag("dashboardPeriodPicker"),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Spacing.xs),
        ) {
            Text(
                period.label(locale),
                modifier = Modifier.monthPickerUnderline(MaterialTheme.colorScheme.onSurface),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
        IconButton(onClick = onNext, enabled = !isCurrent, modifier = Modifier.testTag("dashboardPeriodNext")) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = stringResource(if (period.yearly) R.string.budget_next_year else R.string.budget_next_month))
        }
    }
}

@Composable
private fun PeriodPickerDialog(
    period: DashboardPeriod,
    today: LocalDate,
    onPick: (DashboardPeriod) -> Unit,
    onDismiss: () -> Unit,
) {
    var yearly by remember { mutableStateOf(period.yearly) }
    var year by remember { mutableStateOf(period.month.year) }
    val latest = YearMonth.from(today)
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ui_choose_period)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !yearly, onClick = { yearly = false }, label = { Text(stringResource(R.string.ui_month)) })
                    FilterChip(selected = yearly, onClick = { yearly = true }, label = { Text(stringResource(R.string.ui_year)) })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    IconButton(onClick = { year -= 1 }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = stringResource(R.string.budget_previous_year))
                    }
                    Text(year.toString(), style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { year += 1 }, enabled = year < latest.year) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = stringResource(R.string.budget_next_year))
                    }
                }
                if (!yearly) {
                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..12).forEach { m ->
                            val candidate = YearMonth.of(year, m)
                            FilterChip(
                                selected = candidate == period.month && !period.yearly,
                                enabled = !candidate.isAfter(latest),
                                onClick = { onPick(DashboardPeriod(candidate, false)) },
                                label = { Text(candidate.month.getDisplayName(java.time.format.TextStyle.SHORT_STANDALONE, locale)) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (yearly) TextButton(onClick = { onPick(DashboardPeriod(YearMonth.of(year, 12).let { if (it.isAfter(latest)) latest else it }, true)) }) {
                Text(stringResource(R.string.g080_reports_show_year, year))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_cancel)) } },
    )
}

/** Display labels only: the canonical English presets remain the Actual query keys. */
@Composable
private fun reportPeriodLabel(preset: String?): String = when (preset) {
    null -> stringResource(R.string.ui_as_saved)
    "This month" -> stringResource(R.string.ui_this_month)
    "Last month" -> stringResource(R.string.ui_last_month)
    "3 months" -> stringResource(R.string.pot_range_quarter)
    "6 months" -> stringResource(R.string.pot_range_half)
    "12 months" -> stringResource(R.string.pot_range_year)
    "Last 3 months" -> stringResource(R.string.g080_reports_last_n_months, 3)
    "Last 6 months" -> stringResource(R.string.g080_reports_last_n_months, 6)
    "Last 12 months" -> stringResource(R.string.g080_reports_last_n_months, 12)
    "Year to date" -> stringResource(R.string.g080_reports_ytd)
    "Prior YTD" -> stringResource(R.string.g080_reports_prior_ytd)
    "Last year" -> stringResource(R.string.g080_reports_last_year)
    "All time" -> stringResource(R.string.g080_reports_all_time)
    else -> preset
}

@Composable
private fun ViewFilterBar(
    view: ReportViewFilter,
    accounts: List<ReportAccountOption>,
    groups: List<ReportAccountOption>,
    onPreset: (String?) -> Unit,
    onAccounts: (Set<String>) -> Unit,
    onGroups: (Set<String>) -> Unit,
    onOffBudget: (Boolean) -> Unit,
) {
    var dateOpen by remember { mutableStateOf(false) }
    var accountOpen by remember { mutableStateOf(false) }
    var groupOpen by remember { mutableStateOf(false) }
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            androidx.compose.material3.FilterChip(
                selected = view.datePreset != null, onClick = { dateOpen = true },
                label = { Text(reportPeriodLabel(view.datePreset)) },
            )
            DropdownMenu(dateOpen, { dateOpen = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.ui_as_saved)) }, onClick = { onPreset(null); dateOpen = false })
                ReportViewFilter.datePresets.forEach { preset ->
                    DropdownMenuItem(text = { Text(reportPeriodLabel(preset)) }, onClick = { onPreset(preset); dateOpen = false })
                }
            }
        }
        Box {
            androidx.compose.material3.FilterChip(
                selected = view.accountIds.isNotEmpty(), onClick = { accountOpen = true },
                label = { Text(if (view.accountIds.isEmpty()) stringResource(R.string.ui_all_accounts) else stringResource(R.string.g080_reports_selected_accounts, view.accountIds.size)) },
            )
            DropdownMenu(accountOpen, { accountOpen = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.ui_all_accounts)) }, onClick = { onAccounts(emptySet()); accountOpen = false })
                accounts.forEach { account ->
                    val checked = account.id in view.accountIds
                    DropdownMenuItem(
                        text = { Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Checkbox(checked, null)
                            Text(account.name)
                        } },
                        onClick = { onAccounts(if (checked) view.accountIds - account.id else view.accountIds + account.id) },
                    )
                }
            }
        }
        Box {
            androidx.compose.material3.FilterChip(
                selected = view.categoryGroupIds.isNotEmpty(), onClick = { groupOpen = true },
                label = { Text(if (view.categoryGroupIds.isEmpty()) stringResource(R.string.ui_all_groups) else stringResource(R.string.g080_reports_selected_groups, view.categoryGroupIds.size)) },
            )
            DropdownMenu(groupOpen, { groupOpen = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.ui_all_groups)) }, onClick = { onGroups(emptySet()); groupOpen = false })
                groups.forEach { group ->
                    val checked = group.id in view.categoryGroupIds
                    DropdownMenuItem(
                        text = { Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Checkbox(checked, null)
                            Text(group.name)
                        } },
                        onClick = { onGroups(if (checked) view.categoryGroupIds - group.id else view.categoryGroupIds + group.id) },
                    )
                }
            }
        }
        androidx.compose.material3.FilterChip(
            selected = view.includeOffBudget, onClick = { onOffBudget(!view.includeOffBudget) },
            label = { Text(stringResource(R.string.ui_off_budget)) },
            modifier = Modifier.semantics { contentDescription = "Include off-budget accounts" },
        )
        if (!view.isDefault) TextButton(onClick = {
            onPreset(null); onAccounts(emptySet()); onGroups(emptySet()); onOffBudget(false)
        }) { Text(stringResource(R.string.g080_reports_reset)) }
    }
}

@Composable
private fun DashboardPicker(
    selected: ReportDashboardPage,
    pages: List<ReportDashboardPage>,
    expanded: Boolean,
    favorite: Boolean,
    onFavoriteChange: (Boolean) -> Unit,
    onOpenChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit,
    onCreatePage: (() -> Unit)? = null,
    onRenamePage: (() -> Unit)? = null,
    onDeletePage: (() -> Unit)? = null,
    onExportPage: (() -> Unit)? = null,
    onImportPage: (() -> Unit)? = null,
) {
    var anchorWidth by remember { mutableStateOf(0) }
    val anchorWidthDp = with(LocalDensity.current) { anchorWidth.toDp() }
    Box {
        ActuaFormCard(Modifier.onSizeChanged { anchorWidth = it.width }) {
            ActuaFormRow(
                icon = Icons.Outlined.SpaceDashboard,
                label = stringResource(R.string.report_dashboard),
                value = selected.name,
                trailing = {
                    IconButton(onClick = { onFavoriteChange(!favorite) }) {
                        Icon(if (favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (favorite) "Remove ${selected.name} from favorites" else "Add ${selected.name} to favorites")
                    }
                    if (pages.size > 1 || onCreatePage != null) Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = stringResource(R.string.g080_reports_switch_dashboard),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                onClick = if (pages.size > 1 || onCreatePage != null) ({ onOpenChange(true) }) else null,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onOpenChange(false) },
            modifier = Modifier.width(anchorWidthDp),
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            pages.forEach { page ->
                DropdownMenuItem(
                    text = {
                        Text(page.name, style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (page.id == selected.id) FontWeight.SemiBold else FontWeight.Normal)
                    },
                    onClick = { onSelect(page.id) },
                )
            }
            if (onCreatePage != null || onRenamePage != null || onDeletePage != null) {
                HorizontalDivider()
                if (onCreatePage != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ui_new_dashboard_page_2)) },
                        leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                        onClick = { onOpenChange(false); onCreatePage() },
                    )
                }
                if (onRenamePage != null && selected.id != SAVED_PAGE_ID) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ui_rename_page)) },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = { onOpenChange(false); onRenamePage() },
                    )
                }
                if (onExportPage != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.report_export_dashboard)) },
                        onClick = { onOpenChange(false); onExportPage() },
                    )
                }
                if (onImportPage != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.report_import_dashboard)) },
                        onClick = { onOpenChange(false); onImportPage() },
                    )
                }
                if (onDeletePage != null && selected.id != SAVED_PAGE_ID && pages.count { it.id != SAVED_PAGE_ID } > 1) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ui_delete_page_2), color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { onOpenChange(false); onDeletePage() },
                    )
                }
            }
        }
    }
}

internal data class WidgetHeaderData(
    val headlineValue: String? = null,
    val caption: String? = null,
    val trend: ChartTrend? = null,
)

internal fun calculateWidgetHeader(widget: ReportWidget, hideDecimals: Boolean): WidgetHeaderData {
    if (BalanceVisibility.hidden) return WidgetHeaderData()
    return when (widget.kind) {
        ReportWidgetKind.NET_WORTH -> WidgetHeaderData(
            headlineValue = widget.valueCents?.let { formatMoneyCents(it, hideDecimals) },
        )
        ReportWidgetKind.AGE_OF_MONEY -> {
            val headlineValue = widget.valueCents?.let { "$it days" } ?: "No age available"
            val trend = if (widget.points.size >= 2) {
                val latest = widget.points.last().primaryCents
                val previous = widget.points[widget.points.size - 2].primaryCents
                when {
                    latest > previous -> ChartTrend(ChartTrendDirection.UP, isPositiveGood = true)
                    latest < previous -> ChartTrend(ChartTrendDirection.DOWN, isPositiveGood = true)
                    else -> ChartTrend(ChartTrendDirection.NEUTRAL, isPositiveGood = true)
                }
            } else null
            WidgetHeaderData(
                headlineValue = headlineValue,
                trend = trend,
            )
        }
        ReportWidgetKind.CROSSOVER -> {
            val months = widget.valueCents
            val headlineValue = if (months == null) "Not reached" else "${"%.1f".format(months / 12.0)} years"
            WidgetHeaderData(
                headlineValue = headlineValue,
                caption = "Years to retire",
            )
        }
        // Compared lines each carry their own ending and low balance, shown under the chart.
        ReportWidgetKind.BALANCE_FORECAST -> if (widget.lines.isNotEmpty()) WidgetHeaderData() else {
            val headlineValue = widget.valueCents?.let { formatMoneyCents(it, hideDecimals) }
            val caption = if (widget.comparisonCents != null && widget.comparisonCents != widget.valueCents) {
                "Low: ${formatMoneyCents(widget.comparisonCents, hideDecimals)}"
            } else null
            WidgetHeaderData(
                headlineValue = headlineValue,
                caption = caption,
            )
        }
        ReportWidgetKind.MONTE_CARLO -> {
            val headlineValue = widget.percentage?.let { "${"%.1f".format(it)}%" }
            WidgetHeaderData(
                headlineValue = headlineValue,
                caption = widget.subtitle,
            )
        }
        else -> WidgetHeaderData()
    }
}

@Composable
private fun WidgetCard(
    widget: ReportWidget,
    hideDecimals: Boolean,
    showSummary: Boolean,
    onShowSummaryChange: (Boolean) -> Unit,
    onDrillDown: (ReportCategory) -> Unit,
    onOpenSchedule: ((String) -> Unit)? = null,
    onExpand: (() -> Unit)? = null,
) {
    val header = calculateWidgetHeader(widget, hideDecimals)
    ChartCard(
        title = widget.name,
        headlineValue = header.headlineValue,
        caption = header.caption,
        trend = header.trend,
        onExpand = onExpand,
    ) {
        WidgetBody(widget, hideDecimals, showSummary, onShowSummaryChange, onDrillDown, onOpenSchedule)
    }
}

@Composable
internal fun WidgetBody(
    widget: ReportWidget,
    hideDecimals: Boolean,
    showSummary: Boolean,
    onShowSummaryChange: (Boolean) -> Unit,
    onDrillDown: (ReportCategory) -> Unit,
    onOpenSchedule: ((String) -> Unit)? = null,
) {
    if (BalanceVisibility.hidden) {
        ReportPrivacyNotice()
        return
    }
    run {
        when (widget.kind) {
            ReportWidgetKind.SUMMARY -> ActuaHeroAmount(
                amount = widget.percentage?.let { "${"%.2f".format(it)}%" }
                    ?: widget.valueCents?.let { formatMoneyCents(it, hideDecimals) } ?: stringResource(R.string.ui_no_data),
                size = ActuaHeroSize.Medium,
            )
            ReportWidgetKind.NET_WORTH -> {
                TrendChart(widget.points, hideDecimals, onDrillDown = onDrillDown)
            }
            ReportWidgetKind.CASH_FLOW -> CashFlow(widget.points, hideDecimals, onDrillDown)
            ReportWidgetKind.INCOME_EXPENSE -> IncomeExpense(widget, hideDecimals, onDrillDown)
            ReportWidgetKind.SPENDING -> Spending(widget, hideDecimals, onDrillDown)
            ReportWidgetKind.MARKDOWN -> MarkdownWidget(widget.markdown.orEmpty(), widget.textAlign)
            ReportWidgetKind.AGE_OF_MONEY -> AgeOfMoney(widget)
            ReportWidgetKind.FORMULA -> Formula(widget, hideDecimals)
            ReportWidgetKind.CUSTOM_REPORT -> {
                // The summary and its show/hide control (Actual's device-local `reportsViewSummary`
                // setting) sit at the top, under the subtitle, where they are seen before a long legend.
                CustomReport(widget, hideDecimals, onDrillDown, summary = {
                    widget.summary?.let { CustomReportSummary(it, hideDecimals, showSummary, onShowSummaryChange) }
                })
            }
            ReportWidgetKind.CALENDAR -> CalendarReport(widget, hideDecimals, onDrillDown)
            ReportWidgetKind.CROSSOVER -> Crossover(widget, hideDecimals)
            ReportWidgetKind.BUDGET_ANALYSIS -> BudgetAnalysis(widget, hideDecimals, onDrillDown)
            ReportWidgetKind.SANKEY -> Sankey(widget, hideDecimals, onDrillDown = onDrillDown)
            ReportWidgetKind.BALANCE_FORECAST -> if (widget.lines.isNotEmpty()) {
                ForecastLines(widget, hideDecimals)
            } else {
                TrendChart(
                    widget.points, hideDecimals, onDrillDown = onDrillDown,
                    lowValue = widget.comparisonCents,
                    description = "Balance forecast with ${widget.points.size} months. The dashed part is a forecast.",
                    zeroBased = widget.zeroBasedAxis,
                )
                widget.subtitle?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                widget.forecastBreakdown?.let { ForecastBreakdownSection(it, hideDecimals, onOpenSchedule) }
            }
            ReportWidgetKind.MONTE_CARLO -> {
                MonteCarlo(widget.points, hideDecimals)
            }
            ReportWidgetKind.MISSING_REPORT -> Text(widget.markdown.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            ReportWidgetKind.UNSUPPORTED -> Unit
        }
    }
}

/** What drives a Balance Forecast: the balance bridge, then the largest scheduled inflows and outflows. */
@Composable
private fun ForecastBreakdownSection(breakdown: ForecastBreakdown, hideDecimals: Boolean, onOpenSchedule: ((String) -> Unit)?) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(stringResource(R.string.ui_what_drives_this_forecast), style = MaterialTheme.typography.titleSmall)
        listOf(
            "Opening balance" to breakdown.openingCents,
            "Recorded transactions (net)" to breakdown.recordedNetCents,
            "Scheduled changes (net)" to breakdown.scheduledNetCents,
            "Ending balance" to breakdown.endingCents,
        ).forEach { (label, cents) ->
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatMoneyCents(cents, hideDecimals), style = MaterialTheme.typography.bodyMedium)
            }
        }
        ForecastContributorList("Scheduled inflows", breakdown.inflows, hideDecimals, onOpenSchedule)
        ForecastContributorList("Scheduled outflows", breakdown.outflows, hideDecimals, onOpenSchedule)
        if (breakdown.internalTransferCount > 0) {
            Text(
                "${breakdown.internalTransferCount} internal transfer occurrences have no net effect.",
                Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The five largest schedules in one direction, with the rest rolled into one row and a total. */
@Composable
private fun ForecastContributorList(
    title: String, contributors: List<ForecastContributor>, hideDecimals: Boolean, onOpenSchedule: ((String) -> Unit)?,
) {
    var showAll by rememberSaveable(title) { mutableStateOf(false) }
    val visible = if (showAll) contributors else contributors.take(5)
    val rest = contributors.drop(visible.size)
    Text(title, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelLarge)
    if (contributors.isEmpty()) {
        Text(stringResource(R.string.ui_no_scheduled_contributions_in_this_dir), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    visible.forEach { contributor ->
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    contributor.scheduleName.ifBlank { "Unnamed schedule" },
                    modifier = if (onOpenSchedule == null) Modifier else Modifier.clickable(
                        onClickLabel = "Open schedule", role = Role.Button,
                    ) { onOpenSchedule(contributor.scheduleId) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (onOpenSchedule == null) Color.Unspecified else MaterialTheme.colorScheme.primary,
                )
                val notes = listOfNotNull(
                    "${contributor.count} occurrence${if (contributor.count == 1) "" else "s"}",
                    "Transfer".takeIf { contributor.isTransfer },
                    "No account assigned".takeIf { contributor.isAccountless },
                )
                Text(notes.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(formatMoneyCents(contributor.amountCents, hideDecimals), style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (rest.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text("Other ${rest.size} schedules", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatMoneyCents(rest.sumOf { it.amountCents }, hideDecimals), style = MaterialTheme.typography.bodySmall)
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(stringResource(R.string.ui_total), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        Text(formatMoneyCents(contributors.sumOf { it.amountCents }, hideDecimals), style = MaterialTheme.typography.labelMedium)
    }
    if (contributors.size > 5) {
        TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Show top five" else "Show all") }
    }
}

/** Balance Forecast's compared lines: one coloured line per named forecast, with its ending and low balance. */
@Composable
private fun ForecastLines(widget: ReportWidget, hideDecimals: Boolean) {
    val palette = rememberChartPalette()
    val periods = widget.lines.flatMap { line -> line.points.map { it.period } }.distinct().sorted()
    val series = widget.lines.mapIndexed { index, line ->
        val byPeriod = line.points.associateBy { it.period }
        var last = 0L
        LineChartSeries(
            label = line.name.ifBlank { "Line ${index + 1}" },
            color = palette.categorical[index % palette.categorical.size],
            // An empty period carries the previous balance, so a line never dips to zero between samples.
            values = periods.map { period -> byPeriod[period]?.primaryCents?.also { last = it } ?: last },
            forecastFromIndex = periods.indexOfFirst { period -> byPeriod[period]?.isForecast == true }.takeIf { it >= 0 },
        )
    }
    LineChart(
        periods = periods,
        series = series,
        formatValue = { formatMoneyCents(it, hideDecimals) },
        formatAxis = { formatCompactMoney(it, hideDecimals = true) },
        contentDescription = "Balance forecast comparing ${widget.lines.size} lines. The dashed part is a forecast.",
        includeZero = widget.zeroBasedAxis,
    )
    widget.lines.forEachIndexed { index, line ->
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(series[index].color, CircleShape))
            Text(
                series[index].label, Modifier.padding(start = 8.dp).weight(1f),
                style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                "End ${formatMoneyCents(line.endingCents, hideDecimals)}" +
                    if (line.lowCents != line.endingCents) " · Low ${formatMoneyCents(line.lowCents, hideDecimals)}" else "",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TrendChart(
    points: List<ReportPoint>,
    hideDecimals: Boolean = false,
    isMoney: Boolean = true,
    onDrillDown: ((ReportCategory) -> Unit)? = null,
    lowValue: Long? = null,
    description: String = "Trend chart with ${points.size} points. Touch to read a value.",
    zeroBased: Boolean = false,
    trendLine: Boolean = false,
) {
    if (points.isEmpty()) {
        Text(stringResource(R.string.ui_no_data), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val palette = rememberChartPalette()
    val forecastFrom = points.indexOfFirst { it.isForecast }.takeIf { it >= 0 }
    fun drillable(point: ReportPoint) = point.drillDownQuery != null || point.transactionIds.isNotEmpty()
    LineChart(
        periods = points.map { it.period },
        series = listOf(
            LineChartSeries(
                label = "Value",
                // Green while the latest value is non-negative, red below zero: the same income/expense
                // language as the bar charts. A forecast keeps its colour; its dashed part says it's projected.
                color = if (points.last().primaryCents < 0) palette.semantic.expense else palette.semantic.income,
                values = points.map { it.primaryCents },
                fill = true,
                forecastFromIndex = forecastFrom,
                trendLine = trendLine,
            ),
        ),
        formatValue = { if (isMoney) formatMoneyCents(it, hideDecimals) else "$it days" },
        formatAxis = { if (isMoney) formatCompactMoney(it, hideDecimals = true) else "$it d" },
        contentDescription = description,
        lowValue = lowValue,
        includeZero = zeroBased,
        canDrill = { drillable(points[it]) },
        onDrillDown = onDrillDown?.let { drill ->
            { i ->
                val point = points[i]
                drill(ReportCategory(point.period.take(10), point.primaryCents, point.transactionIds, drillDownQuery = point.drillDownQuery))
            }
        },
    )
}

@Composable
private fun CashFlow(points: List<ReportPoint>, hideDecimals: Boolean, onDrillDown: (ReportCategory) -> Unit) {
    if (points.isEmpty()) { Text(stringResource(R.string.ui_no_data), color = MaterialTheme.colorScheme.onSurfaceVariant); return }
    GroupedBarChart(
        points = points,
        hideDecimals = hideDecimals,
        onDrillDown = onDrillDown,
        primaryLabel = stringResource(R.string.transaction_type_income),
        secondaryLabel = stringResource(R.string.transaction_type_expense),
        chartContentDescription = "Cash flow chart with ${points.size} periods. Tap a period to read income and expense.",
    )
}

@Composable
private fun Spending(widget: ReportWidget, hideDecimals: Boolean, onDrillDown: (ReportCategory) -> Unit) {
    val current = widget.valueCents
    val comparison = widget.comparisonCents
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(
            Modifier.weight(1f).clickable(enabled = current != null && (widget.valueDrillDownQuery != null || widget.valueTransactionIds.isNotEmpty()), onClickLabel = "View transactions") {
                current?.let { onDrillDown(ReportCategory("This month", it, widget.valueTransactionIds, drillDownQuery = widget.valueDrillDownQuery)) }
            },
        ) {
            Text(stringResource(R.string.ui_this_month), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(current?.let { formatMoneyCents(it, hideDecimals) } ?: stringResource(R.string.ui_no_data), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.clickable(enabled = comparison != null && (widget.comparisonDrillDownQuery != null || widget.comparisonTransactionIds.isNotEmpty()), onClickLabel = "View transactions") {
                comparison?.let { onDrillDown(ReportCategory("Comparison", it, widget.comparisonTransactionIds, drillDownQuery = widget.comparisonDrillDownQuery)) }
            },
        ) {
            Text(stringResource(R.string.ui_vs_comparison), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(comparison?.let { formatMoneyCents(it, hideDecimals) } ?: stringResource(R.string.ui_no_data), style = MaterialTheme.typography.titleMedium)
        }
    }
    if (current == null || comparison == null) return
    val maximum = max(current.coerceAtLeast(0), comparison.coerceAtLeast(0)).coerceAtLeast(1)
    val delta = current - comparison
    if (delta != 0L) Text(
        (if (delta > 0) "↑ " else "↓ ") + "${formatMoneyCents(delta.absoluteValue, hideDecimals)} " +
            if (delta > 0) "more spent" else "less spent",
        color = if (delta > 0) rememberChartPalette().semantic.expense else rememberChartPalette().semantic.income,
        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        val currentFraction = (current.toFloat() / maximum).coerceIn(0.02f, 0.98f)
        Spacer(Modifier.weight(currentFraction).height(9.dp)
            .background(rememberChartPalette().semantic.expense.copy(alpha = SoftBarAlpha), actuaPillShape()))
        Spacer(Modifier.weight(1f - currentFraction).height(9.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, actuaPillShape()))
    }
    SpendingExplanationAction(widget, onDrillDown)
}

@Composable
private fun AgeOfMoney(widget: ReportWidget) {
    TrendChart(widget.points, isMoney = false, description = "Age of money over ${widget.points.size} periods. Touch to read the age.")
}

@Composable
private fun Formula(widget: ReportWidget, hideDecimals: Boolean) {
    widget.valueCents?.let {
        Text(formatMoneyCents(it, hideDecimals), style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold)
    } ?: Text(widget.markdown ?: "Formula unavailable", color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun IntervalBars(points: List<ReportPoint>, hideDecimals: Boolean) {
    val palette = rememberChartPalette()
    val incomeColor = palette.semantic.income
    val expenseColor = palette.semantic.expense
    var selected by rememberSaveable(points.size) { mutableStateOf<Int?>(null) }
    val active = selected?.takeIf { it in points.indices }
    val maximum = points.maxOf { it.primaryCents.absoluteValue }.coerceAtLeast(1)
    Text(
        active?.let { "${points[it].period} · ${formatMoneyCents(points[it].primaryCents, hideDecimals)}" }
            ?: "Tap a bar for details",
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Canvas(
        Modifier.fillMaxWidth().height(140.dp)
            .semantics { contentDescription = "Bar chart with ${points.size} periods. Tap a bar to read its value." }
            .pointerInput(points) {
                detectTapGestures { tap ->
                    val i = (tap.x / size.width * points.size).toInt().coerceIn(0, points.size - 1)
                    selected = i.takeIf { it != selected }
                }
            },
    ) {
        val slot = size.width / points.size
        val barWidth = (slot * 0.7f).coerceAtLeast(1f)
        points.forEachIndexed { i, p ->
            val h = p.primaryCents.absoluteValue.toFloat() / maximum * size.height
            val color = if (p.primaryCents < 0) expenseColor else incomeColor
            drawRect(if (i == active) color else color.copy(alpha = 0.6f),
                Offset(slot * i + (slot - barWidth) / 2, size.height - h),
                androidx.compose.ui.geometry.Size(barWidth, h))
        }
    }
    Row(Modifier.fillMaxWidth()) {
        Text(points.first().period, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(points.last().period, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Vertical extent of a stacked interval chart. Positive segments stack up from a zero line and
 * negative ones stack down from it, so a bar mixing income and expenses stays inside the chart.
 */
internal data class StackedBarScale(val positiveMax: Long, val negativeMax: Long) {
    private val span get() = (positiveMax + negativeMax).coerceAtLeast(1L)

    /** Distance of the zero line from the top, as a fraction of the chart height. */
    val zeroFraction: Float get() = if (positiveMax == 0L) 1f else positiveMax.toFloat() / span

    /** Whether a segment stacks up from the zero line; an all-negative report grows up from the bottom, as before. */
    fun growsUp(cents: Long): Boolean = cents >= 0 || positiveMax == 0L

    /** Height of [cents] as a fraction of the chart height. */
    fun fraction(cents: Long): Float = cents.absoluteValue.toFloat() / span

    companion object {
        fun of(points: List<ReportPoint>) = StackedBarScale(
            positiveMax = points.maxOfOrNull { p -> p.segments.sumOf { it.spentCents.coerceAtLeast(0L) } } ?: 0L,
            negativeMax = points.maxOfOrNull { p -> p.segments.sumOf { (-it.spentCents).coerceAtLeast(0L) } } ?: 0L,
        )
    }
}

@Composable
private fun StackedIntervalBars(points: List<ReportPoint>, hideDecimals: Boolean, onDrillDown: (ReportCategory) -> Unit) {
    val palette = rememberChartPalette()
    val names = points.firstOrNull { it.segments.isNotEmpty() }?.segments?.map { it.name }.orEmpty()
    val colorByName = names.withIndex().associate { (i, name) -> name to palette.categorical[i % palette.categorical.size] }
    val fallbackColor = MaterialTheme.colorScheme.outlineVariant
    var selected by rememberSaveable(points.size) { mutableStateOf<Int?>(null) }
    val active = selected?.takeIf { it in points.indices }
    val scale = remember(points) { StackedBarScale.of(points) }

    active?.let { i ->
        val point = points[i]
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.small) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text(point.period, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                point.segments.filter { it.spentCents != 0L }.forEach { segment ->
                    Text("${segment.name}: ${formatMoneyCents(segment.spentCents, hideDecimals)}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    } ?: Text(stringResource(R.string.ui_tap_a_bar_for_details_or_a_segment_to),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

    Canvas(
        Modifier.fillMaxWidth().height(160.dp).clipToBounds()
            .semantics { contentDescription = "Stacked bar chart with ${points.size} periods. Tap a bar for its breakdown, or a segment to view its transactions." }
            .pointerInput(points) {
                detectTapGestures { tap ->
                    val i = (tap.x / size.width * points.size).toInt().coerceIn(0, points.size - 1)
                    val point = points[i]
                    val zeroY = size.height * scale.zeroFraction
                    var up = zeroY
                    var down = zeroY
                    var hit: ReportCategory? = null
                    for (segment in point.segments) {
                        val h = scale.fraction(segment.spentCents) * size.height
                        if (scale.growsUp(segment.spentCents)) {
                            if (tap.y in (up - h)..up) { hit = segment; break }
                            up -= h
                        } else {
                            if (tap.y in down..(down + h)) { hit = segment; break }
                            down += h
                        }
                    }
                    if (hit != null && (hit.drillDownQuery != null || hit.transactionIds.isNotEmpty())) onDrillDown(hit) else selected = i.takeIf { it != selected }
                }
            },
    ) {
        val slot = size.width / points.size
        val barWidth = (slot * 0.7f).coerceAtLeast(1f)
        points.forEachIndexed { i, point ->
            val alpha = if (active == null || active == i) 1f else 0.45f
            var up = size.height * scale.zeroFraction
            var down = up
            point.segments.forEach { segment ->
                val h = scale.fraction(segment.spentCents) * size.height
                val top = if (scale.growsUp(segment.spentCents)) up - h else down
                if (h > 0f) {
                    val color = colorByName[segment.name] ?: fallbackColor
                    drawRect(color.copy(alpha = alpha), Offset(slot * i + (slot - barWidth) / 2, top),
                        androidx.compose.ui.geometry.Size(barWidth, h))
                }
                if (scale.growsUp(segment.spentCents)) up -= h else down += h
            }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        Text(points.first().period, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(points.last().period, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    // Side by side, wrapping onto another row when the line is full.
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        names.forEach { name ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.size(10.dp).background(colorByName[name] ?: fallbackColor,
                    androidx.compose.foundation.shape.CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(name, maxLines = 1, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Upstream's custom-report Summary panel (`ReportSummary.tsx`): the range total and its average
 * per interval, behind the same device-local show/hide preference as the PWA's summary toggle.
 */
@Composable
private fun CustomReportSummary(
    summary: ReportSummary,
    hideDecimals: Boolean,
    visible: Boolean,
    onVisibleChange: (Boolean) -> Unit,
) {
    if (visible) {
        val (totalLabel, averageLabel) = when (summary.kind) {
            ReportSummaryKind.SPENDING -> "Total spending" to "Average spending"
            ReportSummaryKind.DEPOSITS -> "Total deposits" to "Average deposit"
            ReportSummaryKind.BUDGETED -> "Total budgeted" to "Average budgeted"
            ReportSummaryKind.NET_PAYMENT -> "Net payment" to "Average net"
            ReportSummaryKind.NET_DEPOSIT -> "Net deposit" to "Average net"
        }
        val per = when (summary.interval) {
            "Daily" -> "Per day"
            "Weekly" -> "Per week"
            "Quarterly" -> "Per quarter"
            "Yearly" -> "Per year"
            else -> "Per month"
        }
        val palette = rememberChartPalette()
        fun figureColor(cents: Long) = when (summary.kind) {
            ReportSummaryKind.SPENDING -> palette.semantic.expense
            ReportSummaryKind.DEPOSITS -> palette.semantic.income
            ReportSummaryKind.BUDGETED -> androidx.compose.ui.graphics.Color.Unspecified
            ReportSummaryKind.NET_PAYMENT, ReportSummaryKind.NET_DEPOSIT ->
                if (cents < 0) palette.semantic.expense else palette.semantic.income
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
            Row(
                Modifier.padding(12.dp).testTag("customReportSummary"),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummaryFigure(totalLabel, formatMoneyCents(summary.totalCents, hideDecimals), null, figureColor(summary.totalCents), Modifier.weight(1f))
                SummaryFigure(averageLabel, formatMoneyCents(summary.averageCents, hideDecimals), per, figureColor(summary.averageCents), Modifier.weight(1f))
            }
        }
    }
    // A quiet control rather than the theme's accent colour, so it doesn't compete with the chart.
    androidx.compose.material3.TextButton(
        onClick = { onVisibleChange(!visible) },
        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
        // No side padding, so the label lines up with the subtitle and the panel above it.
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 8.dp),
    ) {
        Text(if (visible) "Hide summary" else "Show summary")
    }
}

@Composable
private fun SummaryFigure(label: String, amount: String, caption: String?, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(amount, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = color)
        caption?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CustomReport(
    widget: ReportWidget,
    hideDecimals: Boolean,
    onDrillDown: (ReportCategory) -> Unit,
    summary: @Composable () -> Unit = {},
) {
    widget.subtitle?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    summary()
    val segments = widget.categories.filter { it.spentCents != 0L }
    if (segments.isEmpty() && widget.points.all { it.primaryCents == 0L && it.segments.all { segment -> segment.spentCents == 0L } }) {
        // Zero flow is not proof that nothing matched; refunds and purchases can cancel out.
        val hasEntries = widget.categories.any { it.transactionIds.isNotEmpty() } ||
            widget.points.any { it.transactionIds.isNotEmpty() || it.segments.any { segment -> segment.transactionIds.isNotEmpty() } }
        val message = if (hasEntries) R.string.g080_reports_zero_activity else R.string.ui_no_data
        Text(stringResource(message), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    when {
        widget.graphType == "DonutGraph" && segments.any { it.children.isNotEmpty() } -> GroupDonutChart(segments, hideDecimals, onDrillDown)
        widget.graphType == "DonutGraph" && segments.isNotEmpty() -> DonutChart(segments, hideDecimals, onDrillDown)
        widget.timeMode && widget.graphType == "StackedBarGraph" && widget.points.any { it.segments.isNotEmpty() } ->
            StackedIntervalBars(widget.points, hideDecimals, onDrillDown)
        widget.timeMode && (widget.graphType == "BarGraph" || widget.graphType == "StackedBarGraph") &&
            widget.points.isNotEmpty() -> IntervalBars(widget.points, hideDecimals)
        (widget.graphType == "LineGraph" || widget.graphType == "AreaGraph") && widget.points.size > 1 -> {
            TrendChart(widget.points, hideDecimals, trendLine = widget.showTrendLines && widget.graphType == "LineGraph")
        }
        else -> CategoryBars(widget, hideDecimals, onDrillDown)
    }
}

@Composable
private fun CategoryBars(widget: ReportWidget, hideDecimals: Boolean, onDrillDown: ((ReportCategory) -> Unit)? = null) {
    if (widget.categories.isEmpty()) {
        Text(stringResource(R.string.ui_no_data), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val maximum = widget.categories.maxOf { it.spentCents.absoluteValue }.coerceAtLeast(1)
    val palette = rememberChartPalette()
    widget.categories.take(10).forEach { category ->
        Column(Modifier.clickable(enabled = onDrillDown != null && (category.drillDownQuery != null || category.transactionIds.isNotEmpty()),
            onClickLabel = "View transactions") { onDrillDown?.invoke(category) }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text(category.name, maxLines = 1, modifier = Modifier.weight(1f))
                Text(formatMoneyCents(category.spentCents, hideDecimals), fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.fillMaxWidth((category.spentCents.absoluteValue.toFloat() / maximum).coerceIn(0f, 1f))
                .height(7.dp).background((if (category.spentCents < 0) palette.semantic.expense else palette.semantic.income).copy(alpha = SoftBarAlpha), actuaPillShape()))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CalendarReport(widget: ReportWidget, hideDecimals: Boolean, onDrillDown: (ReportCategory) -> Unit) {
    val dated = remember(widget.points) {
        widget.points.mapNotNull { point -> runCatching { LocalDate.parse(point.period) }.getOrNull()?.let { it to point } }
    }
    if (dated.isEmpty()) {
        Text(stringResource(R.string.ui_no_data), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val palette = rememberChartPalette()
    val months = remember(dated) { dated.map { YearMonth.from(it.first) }.distinct().sorted() }
    var monthIndex by rememberSaveable(months) { mutableStateOf(months.lastIndex) }
    val month = months[monthIndex.coerceIn(months.indices)]
    val values = remember(dated, month) {
        dated.filter { YearMonth.from(it.first) == month }.associate { it.first.dayOfMonth to it.second }
    }
    val monthIncome = values.values.sumOf { it.primaryCents }
    val monthExpense = values.values.sumOf { it.secondaryCents }
    var selectedDay by rememberSaveable(month) { mutableStateOf<Int?>(null) }
    var breakdownDay by rememberSaveable(month) { mutableStateOf<Int?>(null) }
    val today = remember { LocalDate.now() }
    fun stepMonth(step: Int) {
        monthIndex = clampMonthIndex(monthIndex, step, months.lastIndex)
        selectedDay = null
        breakdownDay = null
    }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val monthName = remember(month, locale) {
        month.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, locale)
    }
    fun dayCategory(day: Int, point: ReportPoint) = ReportCategory(
        "$monthName $day", point.primaryCents - point.secondaryCents, point.transactionIds,
        incomeCents = point.primaryCents, expenseCents = point.secondaryCents, drillDownQuery = point.drillDownQuery,
    )

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { stepMonth(-1) }, enabled = monthIndex > 0) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = stringResource(R.string.budget_previous_month))
        }
        Text(monthName + " ${month.year}",
            fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        IconButton(onClick = { stepMonth(1) }, enabled = monthIndex < months.lastIndex) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = stringResource(R.string.budget_next_month))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Text("▲ ${formatMoneyCents(monthIncome, hideDecimals)}", color = palette.semantic.income, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(12.dp))
        Text("▼ ${formatMoneyCents(monthExpense, hideDecimals)}", color = palette.semantic.expense, fontWeight = FontWeight.SemiBold)
    }
    selectedDay?.let { day ->
        val point = values[day]
        val dayLabel = "$monthName $day"
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.small,
            modifier = Modifier.clickable(
                enabled = point != null && (point.drillDownQuery != null || point.transactionIds.isNotEmpty()),
                onClickLabel = "see transactions",
            ) { point?.let { onDrillDown(dayCategory(day, it)) } },
        ) {
            Text(
                "$dayLabel · In ${formatMoneyCents(point?.primaryCents ?: 0, hideDecimals)} · Out ${formatMoneyCents(point?.secondaryCents ?: 0, hideDecimals)}",
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
    breakdownDay?.let { day ->
        val point = values[day]
        if (point != null) DayBreakdown(
            title = "$monthName $day", point = point, hideDecimals = hideDecimals,
            incomeColor = palette.semantic.income, expenseColor = palette.semantic.expense,
            onViewTransactions = { onDrillDown(dayCategory(day, point)) },
            onDismiss = { breakdownDay = null },
        )
    }
    Row(Modifier.fillMaxWidth()) {
        (0 until 7).forEach { offset ->
            val day = java.time.DayOfWeek.SUNDAY.plus((offset + widget.weekStart).toLong())
            Text(day.getDisplayName(java.time.format.TextStyle.NARROW_STANDALONE, locale), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
    val dayMax = values.values.maxOfOrNull { max(it.primaryCents, it.secondaryCents) } ?: 0L
    val leading = (month.atDay(1).dayOfWeek.value % 7 - widget.weekStart + 7) % 7
    val cells = List(leading) { null } + (1..month.lengthOfMonth()).map { it }
    val swipeThreshold = with(androidx.compose.ui.platform.LocalDensity.current) { 64.dp.toPx() }
    Column(
        Modifier.fillMaxWidth()
            .semantics { contentDescription = "Calendar for $monthName ${month.year}. Swipe left or right to change month." }
            .pointerInput(months) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { stepMonth(calendarSwipeStep(total, swipeThreshold)) },
                    onDragCancel = { total = 0f },
                ) { _, delta -> total += delta }
            },
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                (week + List(7 - week.size) { null }).forEach { day ->
                    val point = day?.let(values::get)
                    val hasTransactions = point != null && (point.drillDownQuery != null || point.transactionIds.isNotEmpty())
                    val inFormatted = formatMoneyCents(point?.primaryCents ?: 0, hideDecimals)
                    val outFormatted = formatMoneyCents(point?.secondaryCents ?: 0, hideDecimals)
                    val isToday = day != null && month.atDay(day) == today
                    val dayContentDescription = if (day != null) {
                        "$monthName $day, in $inFormatted, out $outFormatted" + if (isToday) ", today" else ""
                    } else null
                    val clickModifier = if (day != null) {
                        Modifier.combinedClickable(
                            onClickLabel = if (hasTransactions) "see transactions" else null,
                            onLongClickLabel = if (point != null) "Show breakdown" else null,
                            onLongClick = { if (point != null) { selectedDay = day; breakdownDay = day } },
                        ) {
                            if (point != null && hasTransactions) {
                                selectedDay = day
                                onDrillDown(dayCategory(day, point))
                            } else {
                                selectedDay = day.takeIf { it != selectedDay }
                            }
                        }
                    } else Modifier
                    val semanticsModifier = if (dayContentDescription != null) {
                        Modifier.semantics { contentDescription = dayContentDescription }
                    } else Modifier
                    Column(
                        Modifier.weight(1f).height(46.dp)
                            .background(
                                if (day != null && selectedDay == day) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                MaterialTheme.shapes.small,
                            )
                            .then(if (isToday) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small) else Modifier)
                            .then(clickModifier)
                            .then(semanticsModifier)
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            day?.toString().orEmpty(), style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        )
                        Row(
                            Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            val incomeFraction = calendarBarFraction(point?.primaryCents ?: 0, dayMax)
                            val expenseFraction = calendarBarFraction(point?.secondaryCents ?: 0, dayMax)
                            if (incomeFraction > 0f) Spacer(Modifier.width(6.dp).fillMaxHeight(incomeFraction)
                                .background(palette.semantic.income, RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)))
                            if (expenseFraction > 0f) Spacer(Modifier.width(6.dp).fillMaxHeight(expenseFraction)
                                .background(palette.semantic.expense, RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayBreakdown(
    title: String, point: ReportPoint, hideDecimals: Boolean,
    incomeColor: androidx.compose.ui.graphics.Color, expenseColor: androidx.compose.ui.graphics.Color,
    onViewTransactions: () -> Unit, onDismiss: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("$title breakdown", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            val incomes = point.segments.mapNotNull { c -> c.incomeCents?.takeIf { it > 0 }?.let { c.name to it } }
            val expenses = point.segments.mapNotNull { c -> c.expenseCents?.takeIf { it > 0 }?.let { c.name to it } }
            if (incomes.isNotEmpty()) breakdownSection("Income", incomeColor, point.primaryCents, incomes, hideDecimals)
            if (expenses.isNotEmpty()) breakdownSection("Expense", expenseColor, point.secondaryCents, expenses, hideDecimals)
            if (point.segments.isEmpty()) Text(
                "In ${formatMoneyCents(point.primaryCents, hideDecimals)} · Out ${formatMoneyCents(point.secondaryCents, hideDecimals)}",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_close)) }
                androidx.compose.material3.TextButton(
                    onClick = onViewTransactions,
                    enabled = point.drillDownQuery != null || point.transactionIds.isNotEmpty(),
                ) { Text(stringResource(R.string.ui_view_transactions)) }
            }
        }
    }
}

@Composable
private fun breakdownSection(
    label: String, color: androidx.compose.ui.graphics.Color, total: Long,
    amounts: List<Pair<String, Long>>, hideDecimals: Boolean,
) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, color = color, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(formatMoneyCents(total, hideDecimals), color = color, fontWeight = FontWeight.SemiBold)
    }
    amounts.forEach { (name, cents) ->
        Row(Modifier.fillMaxWidth().padding(start = 8.dp)) {
            Text(name, style = MaterialTheme.typography.bodySmall, maxLines = 1, modifier = Modifier.weight(1f))
            Text(formatMoneyCents(cents, hideDecimals), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Crossover(widget: ReportWidget, hideDecimals: Boolean) {
    val points = widget.points
    val palette = rememberChartPalette()
    val incomes = points.map { it.primaryCents }
    val expenses = points.map { it.secondaryCents }
    val crossing = findCrossoverPosition(incomes, expenses)
    LineChart(
        periods = points.map { it.period },
        series = listOf(
            LineChartSeries("Investment income", palette.semantic.income, incomes),
            LineChartSeries("Monthly expenses", palette.semantic.expense, expenses),
        ),
        formatValue = { formatMoneyCents(it, hideDecimals) },
        formatAxis = { formatCompactMoney(it, hideDecimals = true) },
        contentDescription = "Crossover chart with ${points.size} points" +
            (crossing?.let { ", lines meet around ${points[it.roundToInt().coerceIn(0, points.lastIndex)].period.take(7)}" } ?: ""),
        crossoverPosition = crossing,
        crossoverLabel = crossing?.let { "Crossover ${points[it.roundToInt().coerceIn(0, points.lastIndex)].period.take(7)}" },
    )
    Text("Investment income vs ${formatMoneyCents(widget.comparisonCents ?: 0, hideDecimals)} monthly expenses",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun BudgetAnalysis(widget: ReportWidget, hideDecimals: Boolean, onDrillDown: (ReportCategory) -> Unit) {
    BudgetAnalysisChart(widget.points, hideDecimals, onDrillDown)
    widget.balanceCents?.let {
        Text(
            "Balance: ${formatMoneyCents(it, hideDecimals)}",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Sankey(
    widget: ReportWidget,
    hideDecimals: Boolean,
    onDrillDown: ((ReportCategory) -> Unit)? = null,
) {
    val diagram = widget.sankey
    if (diagram == null) {
        Text(stringResource(R.string.ui_no_transactions_match_this_report_s_fi), color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        SankeyChart(
            diagram = diagram,
            subtitle = widget.subtitle,
            hideDecimals = hideDecimals,
            onDrillDown = onDrillDown,
            incomeAndSpending = if (widget.sourceType == IncomeBreakdown.SOURCE_TYPE && widget.valueCents != null && widget.comparisonCents != null) {
                widget.valueCents to widget.comparisonCents
            } else null,
        )
    }
}

@Composable
private fun MonteCarlo(points: List<ReportPoint>, hideDecimals: Boolean) {
    if (points.isEmpty() || points.any { it.percentileCents.size != 5 }) {
        Text(stringResource(R.string.ui_no_data), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val palette = rememberChartPalette()
    fun band(index: Int) = points.map { it.percentileCents[index] }
    LineChart(
        periods = points.map { it.period },
        series = listOf(LineChartSeries("Median", palette.semantic.balance, band(2))),
        bands = listOf(
            LineChartBand(band(0), band(4), palette.semantic.balance, alpha = 0.14f),
            LineChartBand(band(1), band(3), palette.semantic.balance, alpha = 0.26f),
        ),
        formatValue = { formatMoneyCents(it, hideDecimals) },
        formatAxis = { formatCompactMoney(it, hideDecimals = true) },
        detail = { i ->
            val p = points[i].percentileCents
            "Likely range ${formatMoneyCents(p[1], hideDecimals)} – ${formatMoneyCents(p[3], hideDecimals)} · " +
                "10–90%: ${formatMoneyCents(p[0], hideDecimals)} – ${formatMoneyCents(p[4], hideDecimals)}"
        },
        contentDescription = "Monte Carlo projection over ${points.size} years: median with shaded 25 to 75 and 10 to 90 percent ranges.",
    )
    Text(
        stringResource(R.string.ui_median_line_darker_band_25_75_of_outco),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun FullScreenWidget(
    widget: ReportWidget,
    hideDecimals: Boolean,
    showSummary: Boolean,
    onShowSummaryChange: (Boolean) -> Unit,
    range: ReportRange?,
    onRangeChange: (ReportRange?) -> Unit,
    rangeAvailable: Boolean,
    loading: Boolean,
    unavailable: Boolean,
    onRetry: () -> Unit,
    tab: Int,
    onTabChange: (Int) -> Unit,
    onDrillDown: (ReportCategory) -> Unit,
    onBack: () -> Unit,
    backEnabled: Boolean,
    onExportCsv: ((ReportDataTable, android.net.Uri) -> Unit)? = null,
) {
    androidx.activity.compose.BackHandler(enabled = backEnabled, onBack = onBack)
    val isIncomeBreakdown = widget.sourceType == IncomeBreakdown.SOURCE_TYPE
    val rangeOptions = if (isIncomeBreakdown) ReportRange.incomeBreakdownOptions else ReportRange.dashboardOptions

    // The file always carries exact amounts, whatever the display (privacy, hidden decimals) shows.
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            reportDataTable(widget, com.azimulkabir.actua.data.export.TransactionCsv::amount, csv = true)
                ?.let { onExportCsv?.invoke(it, uri) }
        }
    }
    val exportFileName = "${widget.name.replace(Regex("[\\\\/:*?\"<>|]"), "-").trim().ifEmpty { "Report" }}.csv"
    Surface(Modifier.fillMaxSize().testTag("fullScreenWidget"), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to dashboard")
                }
                Text(
                    widget.name, style = MaterialTheme.typography.titleLarge, maxLines = 1,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (loading) CircularProgressIndicator(Modifier.size(20.dp).padding(end = 4.dp), strokeWidth = 2.dp)
            }
            if (rangeAvailable) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.screenHorizontal),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    androidx.compose.material3.FilterChip(
                        selected = range == null, onClick = { onRangeChange(null) }, label = { Text(reportPeriodLabel(if (isIncomeBreakdown) "This month" else null)) },
                    )
                    rangeOptions.forEach { option ->
                        androidx.compose.material3.FilterChip(
                            selected = range == option, onClick = { onRangeChange(option) }, label = { Text(reportPeriodLabel(option.label)) },
                        )
                    }
                }
            }
            androidx.compose.material3.TabRow(selectedTabIndex = tab) {
                androidx.compose.material3.Tab(selected = tab == 0, onClick = { onTabChange(0) }, text = { Text(stringResource(R.string.ui_chart)) })
                androidx.compose.material3.Tab(selected = tab == 1, onClick = { onTabChange(1) }, text = { Text(stringResource(R.string.ui_data_table)) })
            }
            if (BalanceVisibility.hidden || unavailable || loading) {
                Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal)) {
                    when {
                        BalanceVisibility.hidden -> ReportPrivacyNotice()
                        unavailable -> ReportUnavailable(onRetry)
                        else -> Unit // The loading indicator is beside the report title.
                    }
                }
            } else if (tab == 0) {
                val header = calculateWidgetHeader(widget, hideDecimals)
                Column(
                    // The chart scrolls under the floating tab bar and ends above it.
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(Spacing.screenHorizontal).padding(bottom = floatingBarClearance()),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    header.headlineValue?.let {
                        Text(it, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    }
                    header.caption?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    androidx.compose.runtime.CompositionLocalProvider(LocalChartScale provides 1.8f) {
                        WidgetBody(widget, hideDecimals, showSummary, onShowSummaryChange, onDrillDown)
                    }
                }
            } else {
                val table = remember(widget, hideDecimals) { reportDataTable(widget, { formatMoneyCents(it, hideDecimals) }) }
                DataTableTab(
                    table, widget.name, onDrillDown,
                    onExport = if (onExportCsv != null) ({ exportLauncher.launch(exportFileName) }) else null,
                )
            }
        }
    }
}

@Composable
private fun DataTableTab(
    table: ReportDataTable?,
    name: String,
    onDrillDown: (ReportCategory) -> Unit,
    onExport: (() -> Unit)? = null,
) {
    if (table == null || table.rows.isEmpty()) {
        Text(
            "No figures to tabulate for $name.", Modifier.padding(Spacing.screenHorizontal),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = Spacing.screenHorizontal),
        // The last rows scroll clear of the floating tab bar.
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = floatingBarClearance()),
    ) {
        if (onExport != null) item {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.ui_the_file_has_exact_unmasked_amounts),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                androidx.compose.material3.TextButton(onClick = onExport) { Text(stringResource(R.string.ui_export_to_csv)) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                table.headers.forEachIndexed { i, header ->
                    Text(
                        header, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        textAlign = if (i == 0) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.End,
                    )
                }
            }
            androidx.compose.material3.HorizontalDivider()
        }
        items(table.rows.size) { index ->
            val row = table.rows[index]
            Column {
                Row(
                    Modifier.fillMaxWidth()
                        .then(
                            if (row.canDrill) Modifier.clickable(onClickLabel = "View transactions") { onDrillDown(row.drill!!) } else Modifier,
                        )
                        .padding(vertical = 12.dp)
                        .semantics(mergeDescendants = true) {},
                ) {
                    row.cells.forEachIndexed { i, cell ->
                        Text(
                            cell, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
                            fontWeight = if (i == 0) FontWeight.Medium else FontWeight.Normal,
                            textAlign = if (i == 0) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.End,
                        )
                    }
                }
                androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

private data class BuiltInWidgetOption(
    val type: String,
    val title: String,
    val description: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val defaultMetaJson: String? = null,
)

private val BuiltInWidgets = listOf(
    BuiltInWidgetOption("net-worth-card", "Net Worth", "Assets, liabilities, and total net worth over time", Icons.Outlined.ShowChart),
    BuiltInWidgetOption("cash-flow-card", "Cash Flow", "Income, expenses, and net cash flow per interval", Icons.Outlined.BarChart),
    BuiltInWidgetOption("spending-card", "Spending", "Expense breakdown by category or group", Icons.Outlined.PieChart),
    BuiltInWidgetOption("summary-card", "Summary", "High-level balance or budget summary metric", Icons.Outlined.Paid),
    BuiltInWidgetOption("calendar-card", "Calendar", "Monthly transaction and balance activity heatmap", Icons.Outlined.CalendarMonth),
    BuiltInWidgetOption("budget-analysis-card", "Budget Analysis", "Budget versus actual spending distribution", Icons.Outlined.ShowChart),
    BuiltInWidgetOption("sankey-card", "Sankey Diagram", "Visual cash flow from income through categories", Icons.Outlined.BarChart),
)

@Composable
private fun EmptyReports(
    isSavedReportsPage: Boolean = false,
    onCreateReport: () -> Unit = {},
    onAddWidget: () -> Unit = {},
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = Spacing.screenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(
            if (isSavedReportsPage) "No custom reports yet" else "No dashboard widgets",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            if (isSavedReportsPage) "Create a custom report to visualize your income, expenses, and net worth."
            else "Add cards to your dashboard to track your financial metrics.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.xs))
        ActuaSecondaryButton(
            text = if (isSavedReportsPage) "Create Custom Report" else "Add Card",
            icon = Icons.Outlined.Add,
            onClick = if (isSavedReportsPage) onCreateReport else onAddWidget,
            modifier = Modifier.testTag("emptyReportsActionButton"),
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AddWidgetSheet(
    selectedPage: ReportDashboardPage,
    savedReports: List<SavedReportRow>,
    onDismiss: () -> Unit,
    onAddWidget: (type: String, metaJson: String?) -> Unit,
    onCreateCustomReport: () -> Unit,
    onDescribeReport: (() -> Unit)? = null,
) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("addWidgetSheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenHorizontal)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                "Add Card to ${selectedPage.name}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )

            ActuaGroupLabel("Built-in Cards")
            ActuaFormCard {
                BuiltInWidgets.forEachIndexed { index, option ->
                    ActuaFormRow(
                        icon = option.icon,
                        label = option.title,
                        value = null,
                        caption = option.description,
                        onClick = { onAddWidget(option.type, option.defaultMetaJson) },
                        modifier = Modifier.testTag("addBuiltInWidget_${option.type}"),
                    )
                    if (index < BuiltInWidgets.size - 1) ActuaCardDivider()
                }
            }

            ActuaGroupLabel("Custom Reports")
            if (onDescribeReport != null) {
                ActuaFormCard {
                    ActuaFormRow(
                        icon = Icons.Outlined.AutoAwesome,
                        label = androidx.compose.ui.res.stringResource(R.string.report_ai_action),
                        value = null,
                        onClick = onDescribeReport,
                        modifier = Modifier.testTag("addSheetDescribeReport"),
                    )
                }
            }
            if (savedReports.isEmpty()) {
                ActuaFormCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Spacing.lg),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        Text(
                            stringResource(R.string.ui_no_custom_reports_created_yet),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ActuaSecondaryButton(
                            text = "Create Custom Report",
                            icon = Icons.Outlined.Add,
                            onClick = onCreateCustomReport,
                            modifier = Modifier.testTag("addSheetCreateReportButton"),
                        )
                    }
                }
            } else {
                ActuaFormCard {
                    savedReports.forEachIndexed { index, report ->
                        val icon = when (report.graphType) {
                            "DonutGraph" -> Icons.Outlined.PieChart
                            "LineGraph", "AreaGraph" -> Icons.Outlined.ShowChart
                            else -> Icons.Outlined.BarChart
                        }
                        ActuaFormRow(
                            icon = icon,
                            label = report.name,
                            value = null,
                            caption = "${report.graphType.removeSuffix("Graph")} · ${report.balanceType}",
                            onClick = {
                                val meta = JSONObject().put("id", report.id).toString()
                                onAddWidget("custom-report", meta)
                            },
                            modifier = Modifier.testTag("addCustomReportWidget_${report.id}"),
                        )
                        if (index < savedReports.size - 1) ActuaCardDivider()
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ReorderWidgetsSheet(
    page: ReportDashboardPage,
    savedReports: List<SavedReportRow>,
    onDismiss: () -> Unit,
    onReorder: (List<String>) -> Unit,
    onRemoveFromDashboard: ((String) -> Unit)? = null,
    onEditCustomReport: ((SavedReportRow) -> Unit)? = null,
    onDeleteCustomReport: ((String) -> Unit)? = null,
    onAddToDashboard: ((SavedReportRow) -> Unit)? = null,
) {
    val isSavedPage = page.id == SAVED_PAGE_ID
    val nonUnsupported = remember(page.widgets) {
        page.widgets.filterNot { it.kind == ReportWidgetKind.UNSUPPORTED }
    }
    var items by remember(nonUnsupported) { mutableStateOf(nonUnsupported) }

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("reorderWidgetsSheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenHorizontal)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (isSavedPage) "Manage Reports" else "Manage Cards",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("reorderWidgetsDoneButton"),
                ) {
                    Text(stringResource(R.string.ui_done))
                }
            }

            ActuaFormCard {
                items.forEachIndexed { index, widget ->
                    val customReport = (widget.customReportId ?: widget.id).let { id ->
                        savedReports.firstOrNull { it.id == id }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = widget.name,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSavedPage) {
                            if (customReport != null && onAddToDashboard != null) {
                                IconButton(
                                    onClick = {
                                        onDismiss()
                                        onAddToDashboard(customReport)
                                    },
                                    modifier = Modifier.testTag("addWidgetToDashboard_${widget.id}"),
                                ) {
                                    Icon(
                                        Icons.Outlined.AddToPhotos,
                                        contentDescription = "Add ${widget.name} to dashboard",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (customReport != null && onEditCustomReport != null) {
                                IconButton(
                                    onClick = {
                                        onDismiss()
                                        onEditCustomReport(customReport)
                                    },
                                    modifier = Modifier.testTag("editWidget_${widget.id}"),
                                ) {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = "Edit ${widget.name}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (customReport != null && onDeleteCustomReport != null) {
                                IconButton(
                                    onClick = {
                                        onDismiss()
                                        onDeleteCustomReport(customReport.id)
                                    },
                                    modifier = Modifier.testTag("deleteWidget_${widget.id}"),
                                ) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = "Delete ${widget.name}",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        } else {
                            if (customReport != null && onEditCustomReport != null) {
                                IconButton(
                                    onClick = {
                                        onDismiss()
                                        onEditCustomReport(customReport)
                                    },
                                    modifier = Modifier.testTag("editWidget_${widget.id}"),
                                ) {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = "Edit ${widget.name}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    if (index > 0) {
                                        val mutable = items.toMutableList()
                                        val temp = mutable[index]
                                        mutable[index] = mutable[index - 1]
                                        mutable[index - 1] = temp
                                        items = mutable
                                        onReorder(mutable.map { it.id })
                                    }
                                },
                                enabled = index > 0,
                                modifier = Modifier.testTag("moveUpWidget_${widget.id}"),
                            ) {
                                Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move ${widget.name} up")
                            }
                            IconButton(
                                onClick = {
                                    if (index < items.size - 1) {
                                        val mutable = items.toMutableList()
                                        val temp = mutable[index]
                                        mutable[index] = mutable[index + 1]
                                        mutable[index + 1] = temp
                                        items = mutable
                                        onReorder(mutable.map { it.id })
                                    }
                                },
                                enabled = index < items.size - 1,
                                modifier = Modifier.testTag("moveDownWidget_${widget.id}"),
                            ) {
                                Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move ${widget.name} down")
                            }
                            if (onRemoveFromDashboard != null) {
                                IconButton(
                                    onClick = {
                                        val mutable = items.toMutableList()
                                        mutable.removeAt(index)
                                        items = mutable
                                        onRemoveFromDashboard(widget.id)
                                    },
                                    modifier = Modifier.testTag("removeWidget_${widget.id}"),
                                ) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = "Remove ${widget.name} from dashboard",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                    if (index < items.size - 1) ActuaCardDivider()
                }
            }
        }
    }
}
