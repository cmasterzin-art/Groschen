package com.azimulkabir.actua.ui.navigation

import com.azimulkabir.actua.data.preferences.AppIcons
import com.azimulkabir.actua.data.preferences.AppIcon
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.DocumentsContract
import android.annotation.SuppressLint
import android.os.Build
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.annotation.StringRes
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.PieChartOutline
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Scaffold
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.material3.FabPosition
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.AlertDialog
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.util.suspendRunCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.BankAuthReturn
import com.azimulkabir.actua.data.diagnostics.DiagnosticsLog
import com.azimulkabir.actua.data.importing.NotificationImportPreferences
import com.azimulkabir.actua.ui.accounts.AccountsScreen
import com.azimulkabir.actua.ui.accounts.pendingCaptureBadge
import com.azimulkabir.actua.ui.accounts.AccountIconEditor
import com.azimulkabir.actua.ui.accounts.LocalAccountIconEditor
import com.azimulkabir.actua.ui.accounts.LocalAccountEmojis
import com.azimulkabir.actua.ui.accounts.CloseAccountOptions
import com.azimulkabir.actua.ui.accounts.CloseCategoryGroup
import com.azimulkabir.actua.ui.automation.BudgetAutomationScreen
import com.azimulkabir.actua.ui.budget.LocalBudgetAddTransaction
import com.azimulkabir.actua.ui.budget.BudgetScreen
import com.azimulkabir.actua.ui.budget.CategoryBudgetAction
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.azimulkabir.actua.ui.settings.SettingsScreen
import com.azimulkabir.actua.ui.settings.ConnectionScreen
import com.azimulkabir.actua.ui.settings.CreditCardsScreen
import com.azimulkabir.actua.ui.settings.LoansScreen
import com.azimulkabir.actua.ui.settings.RulesScreen
import com.azimulkabir.actua.ui.settings.SchedulesScreen
import com.azimulkabir.actua.ui.settings.FindSchedulesScreen
import com.azimulkabir.actua.ui.settings.BillsCalendarScreen
import com.azimulkabir.actua.ui.settings.ImportTransactionsScreen
import com.azimulkabir.actua.ui.settings.ManagePayeesScreen
import com.azimulkabir.actua.ui.settings.PayeeLocationsScreen
import com.azimulkabir.actua.ui.accounts.ReorderAccountsScreen
import com.azimulkabir.actua.ui.home.CustomizeHomeScreen
import com.azimulkabir.actua.ui.transactions.AddTransactionScreen
import com.azimulkabir.actua.ui.transactions.NearbyPayeeOption
import com.azimulkabir.actua.ui.transactions.NearbyPayeeSearchResult
import com.azimulkabir.actua.ui.transactions.PayeeLocationSaveResult
import com.azimulkabir.actua.ui.transactions.DefaultSwipeLeftAction
import com.azimulkabir.actua.ui.transactions.DefaultSwipeRightAction
import com.azimulkabir.actua.ui.transactions.TransactionSwipeAction
import com.azimulkabir.actua.ui.transactions.TransactionsScreen
import com.azimulkabir.actua.ui.transactions.rememberCategorySuggestionAction
import com.azimulkabir.actua.ui.transactions.rememberRuleDraftAction
import com.azimulkabir.actua.ui.transactions.recurringScheduleIds
import com.azimulkabir.actua.ui.transactions.UpcomingTransactionAction
import com.azimulkabir.actua.data.export.ReportCsv
import com.azimulkabir.actua.ui.reports.ReportDataTable
import com.azimulkabir.actua.ui.transactions.OneTimeScheduleInfo
import com.azimulkabir.actua.ui.reports.MonthlyCloseScreen
import com.azimulkabir.actua.ui.reports.ReportsScreen
import com.azimulkabir.actua.ui.search.GlobalSearchScreen
import com.azimulkabir.actua.ui.home.GreetingStrip
import com.azimulkabir.actua.ui.home.HomeScreen
import com.azimulkabir.actua.ui.home.HomeDashboardProjection
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.categoryKey
import com.azimulkabir.actua.model.findCategory
import com.azimulkabir.actua.model.sameCategory
import com.azimulkabir.actua.model.CreditCardStatus
import com.azimulkabir.actua.model.PickerChoices
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.TransactionStatusFilter
import com.azimulkabir.actua.model.DrillDownQuery
import com.azimulkabir.actua.model.ReportCategory
import com.azimulkabir.actua.model.ReportSnapshot
import com.azimulkabir.actua.model.ReportViewFilter
import com.azimulkabir.actua.model.ReportWidget
import com.azimulkabir.actua.model.asDuplicate
import com.azimulkabir.actua.model.asTransferDraft
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.budget.ActualBudgetDatabase
import com.azimulkabir.actua.data.location.AndroidLocationProvider
import com.azimulkabir.actua.data.location.CurrentLocationResult
import com.azimulkabir.actua.data.location.LocationUtils
import com.azimulkabir.actua.data.bank.BankSyncOnOpenPreferences
import com.azimulkabir.actua.data.sync.ActualSyncRunner
import com.azimulkabir.actua.data.sync.ActualSyncScheduler
import com.azimulkabir.actua.data.sync.SYNC_TRIGGER_AFTER_CHANGE
import com.azimulkabir.actua.data.sync.SYNC_TRIGGER_PULL_REFRESH
import com.azimulkabir.actua.data.sync.SyncRunResult
import com.azimulkabir.actua.data.sync.SyncSignals
import com.azimulkabir.actua.data.sync.SyncStatus
import com.azimulkabir.actua.data.sync.SyncStatusStore
import com.azimulkabir.actua.data.home.HomeLayoutPlanner
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.data.home.Holiday
import com.azimulkabir.actua.data.home.HolidayCodec
import com.azimulkabir.actua.data.home.MonthStartRule
import com.azimulkabir.actua.data.navigation.TabBarLayout
import com.azimulkabir.actua.data.navigation.TabItem
import com.azimulkabir.actua.data.schedules.ScheduleListItem
import com.azimulkabir.actua.data.schedules.SchedulePrefill
import com.azimulkabir.actua.data.preferences.BudgetDisplayFormats
import com.azimulkabir.actua.data.preferences.BudgetDisplayOptions
import com.azimulkabir.actua.data.rules.RuleEditorData
import com.azimulkabir.actua.data.preferences.DisplayPreferences
import com.azimulkabir.actua.data.preferences.EffectiveDisplayFormats
import com.azimulkabir.actua.data.preferences.FavoritePreferences
import com.azimulkabir.actua.data.preferences.RememberedEntryDate
import com.azimulkabir.actua.data.receipts.ReceiptKeepResult
import com.azimulkabir.actua.data.receipts.ReceiptPhotoFolder
import com.azimulkabir.actua.data.receipts.createReceiptScanner
import com.azimulkabir.actua.data.preferences.HomePreferences
import com.azimulkabir.actua.data.preferences.TabBarPreferences
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.budget.ActiveTagRepository
import com.azimulkabir.actua.data.navigation.DeepLink
import com.azimulkabir.actua.data.budget.BudgetMetadata
import com.azimulkabir.actua.data.bank.NewBankTransactions
import com.azimulkabir.actua.data.budget.BudgetFileManager
import com.azimulkabir.actua.data.preferences.LocationPreferences
import com.azimulkabir.actua.data.preferences.IconPreferences
import com.azimulkabir.actua.data.preferences.displayedIconToken
import com.azimulkabir.actua.ui.components.lucideIconNames
import com.azimulkabir.actua.data.notifications.CapturedTransactionNotifications
import com.azimulkabir.actua.data.notifications.CreditCardDueLaunch
import com.azimulkabir.actua.data.notifications.CreditCardDueNotificationScheduler
import com.azimulkabir.actua.data.notifications.CreditCardNotificationSettings
import com.azimulkabir.actua.data.notifications.ScheduleReminderLaunch
import com.azimulkabir.actua.data.notifications.ScheduleReminderScheduler
import com.azimulkabir.actua.data.notifications.ScheduleReminderSettings
import com.azimulkabir.actua.ui.components.ActuaSnackbarHost
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.CurrencyDisplay
import com.azimulkabir.actua.ui.components.parseStoredDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.components.TransactionImpactCue
import com.azimulkabir.actua.ui.components.TransactionImpactPopup
import com.azimulkabir.actua.ui.components.findTagOccurrences
import com.azimulkabir.actua.ui.components.applyDisplayFormats
import com.azimulkabir.actua.ui.components.CategoryIconEditor
import com.azimulkabir.actua.ui.components.LocalCategoryEmojis
import com.azimulkabir.actua.ui.components.LocalCategoryIconEditor
import com.azimulkabir.actua.AppLaunchRequest
import com.azimulkabir.actua.SHARED_IMPORT_ACTION
import com.azimulkabir.actua.SHARED_IMPORT_FILE_ACTION
import com.azimulkabir.actua.SHARED_RECEIPT_IMAGE_ACTION
import com.azimulkabir.actua.data.receipts.MatchableAccount
import com.azimulkabir.actua.data.receipts.ReceiptAccountMappings
import com.azimulkabir.actua.data.search.SavedGlobalSearch
import com.azimulkabir.actua.data.search.SavedGlobalSearches
import com.azimulkabir.actua.data.transactions.SavedTransactionFilter
import com.azimulkabir.actua.data.transactions.SavedTransactionFilters
import com.azimulkabir.actua.ui.settings.ReceiptAccountMappingsScreen
import com.azimulkabir.actua.widget.WidgetActions
import com.azimulkabir.actua.widget.WidgetUpdater
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import com.azimulkabir.actua.data.importing.StatementFormatDetector
import com.azimulkabir.actua.data.security.CredentialStore

/**
 * Localized label of a bottom tab. [TabItem.label] is the stable English name (used in
 * preferences and planner logic); screens render [labelRes] instead so the tab bar
 * localizes.
 */
@StringRes
internal fun TabItem.labelRes(): Int = when (this) {
    TabItem.HOME -> R.string.navigation_home
    TabItem.BUDGET -> R.string.navigation_budget
    TabItem.TRANSACTIONS -> R.string.navigation_transactions
    TabItem.ACCOUNTS -> R.string.navigation_accounts
    TabItem.REPORTS -> R.string.navigation_reports
    TabItem.BILLS -> R.string.fs_bills
    TabItem.ADD -> R.string.navigation_add
    TabItem.MANAGE -> R.string.navigation_manage
}

/**
 * The bottom destinations. [label] is the persisted start-page value (compared against
 * `DisplayPreferences.startPage`), so it stays English; [labelRes] localizes what is shown.
 */
internal enum class MainDestination(
    val label: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    Home("Home", R.string.navigation_home, Icons.Outlined.Home),
    Budget("Budget", R.string.navigation_budget, Icons.Outlined.PieChartOutline),
    Transactions("Transactions", R.string.navigation_transactions, Icons.Outlined.ReceiptLong),
    Accounts("Accounts", R.string.navigation_accounts, Icons.Outlined.AccountBalanceWallet),
    Reports("Reports", R.string.navigation_reports, Icons.Outlined.BarChart),
    Bills("Bills", R.string.fs_bills, Icons.Outlined.CalendarMonth),
    Manage("Manage", R.string.navigation_manage, Icons.Outlined.Tune),
}

/**
 * The localized label resource for a persisted start-page value, matched against
 * [MainDestination.label] (which stays English). Null when no destination matches, so callers
 * fall back to the raw stored value.
 */
internal fun mainDestinationLabelRes(startPage: String): Int? =
    MainDestination.entries.firstOrNull { it.label == startPage }?.labelRes

/**
 * Maps a configured [TabItem] to the root destination it drives. [TabItem.ADD] is a pseudo-tab
 * (an action shortcut to the add-transaction flow, wired in a later slice) and never resolves to a
 * navigable [MainDestination].
 */
private fun TabItem.toMainDestination(): MainDestination? = when (this) {
    TabItem.HOME -> MainDestination.Home
    TabItem.BUDGET -> MainDestination.Budget
    TabItem.TRANSACTIONS -> MainDestination.Transactions
    TabItem.ACCOUNTS -> MainDestination.Accounts
    TabItem.REPORTS -> MainDestination.Reports
    TabItem.BILLS -> MainDestination.Bills
    TabItem.MANAGE -> MainDestination.Manage
    TabItem.ADD -> null
}

/**
 * Detail screens whose lists scroll under the floating tab bar (so the bar can blur them) and clear it with their
 * own bottom padding. Every other detail screen still ends above the bar.
 */
private val DetailsBehindTabBar = setOf(
    DetailDestination.Transactions, DetailDestination.Reports, DetailDestination.Connection,
    DetailDestination.CreditCards, DetailDestination.CreditCardStatements, DetailDestination.Loans,
    DetailDestination.Rules, DetailDestination.Schedules, DetailDestination.ManagePayees,
    DetailDestination.PayeeLocations, DetailDestination.BankSync,
    DetailDestination.ImportTransactions, DetailDestination.ReviewCaptured, DetailDestination.NewSchedule,
    DetailDestination.EditSchedule, DetailDestination.FindSchedules,
    DetailDestination.ReorderAccounts, DetailDestination.BudgetAutomation, DetailDestination.CustomizeHome,
    DetailDestination.CustomizeTabBar, DetailDestination.BillsCalendar, DetailDestination.ReceiptAccountMappings,
    DetailDestination.BankCategories, DetailDestination.CategoryReview, DetailDestination.Cofrinhos, DetailDestination.BankPanel, DetailDestination.BankDiagnostics,
    DetailDestination.ForecastCalculation, DetailDestination.ForecastCalendar, DetailDestination.BankReviewCalendar,
    DetailDestination.ActionCategories, DetailDestination.MonthlyCloseCategories,
)

// ManageCategories and ReorderGroups remain saved-state values for upgrades back to Budget.
internal enum class DetailDestination { Main, Reports, Transactions, EditTransaction, Search, Connection, CreditCards, CreditCardStatements, CreditCardStatementDetail, Loans, Rules, Schedules, ImportTransactions, ReviewCaptured, PayeeLocations, ManagePayees, BillsCalendar, FindSchedules, NewSchedule, EditSchedule, ManageCategories, ReorderGroups, ReorderAccounts, BudgetAutomation, CustomizeHome, CustomizeTabBar, BankSync, ReceiptAccountMappings, BankCategories, CategoryReview, Cofrinhos, BankPanel, BankDiagnostics, ForecastCalculation, ForecastCalendar, BankReviewCalendar, ActionCategories, MonthlyClose, MonthlyCloseCategories }

private data class TabSnapshot(
    val detail: DetailDestination = DetailDestination.Main,
    val transactionAccount: String? = null,
    val transactionAccountId: String? = null,
    val bankPanelAccountId: String? = null,
    val transactionCategory: String? = null,
    val transactionMonth: String? = null,
    val transactionSearch: String = "",
    val activeBudgetCategory: String? = null,
    val transactionsReturnCategory: String? = null,
    val fixedReviewMonth: String? = null,
    val closeBillsOrigin: MainDestination? = null,
    val bankReviewOwner: String? = null,
    val bankReviewFocus: String? = null,
)

internal fun shouldRequestForegroundSync(foregroundGeneration: Int): Boolean =
    foregroundGeneration > 0

/**
 * An "After change" sync only uploads a local edit already reflected on screen, so it never
 * needs the banner; "App open"/"Background" syncs can bring in data the screen doesn't have yet.
 */
internal fun shouldShowSyncBanner(status: SyncStatus): Boolean =
    status.running && status.activeTrigger != SYNC_TRIGGER_AFTER_CHANGE

/**
 * Shown only when the server rejected the saved session and the open budget is server-backed.
 * Standalone budgets and the demo budget do not sync with a server and should never show this banner.
 */
internal fun shouldShowSessionExpiredBanner(
    sessionExpired: Boolean,
    isServerBackedBudget: Boolean,
    detail: DetailDestination,
): Boolean = sessionExpired && isServerBackedBudget && detail != DetailDestination.Connection

/** Shown when the server rejected the saved session, so nothing syncs until the user signs in again. */
@Composable
internal fun SessionExpiredBanner(onSignIn: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = modifier
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .clickable(onClickLabel = stringResource(R.string.navigation_sign_in_again), role = Role.Button, onClick = onSignIn),
    ) {
        Text(
            stringResource(R.string.navigation_signed_out_message),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
                .testTag("sessionExpiredBanner"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

@Composable
internal fun SyncStatusBanner(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
                .testTag("syncStatusBannerContent"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier
                    .size(16.dp)
                    .testTag("syncStatusBannerIndicator"),
            )
            Text(
                stringResource(R.string.navigation_syncing_budget),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun BudgetSwitchDialog() {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                CircularProgressIndicator()
                Text(stringResource(R.string.navigation_loading_budget), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** Where "Go to other side" came from, so Back can return to that register and row. */
private data class TransferOrigin(val account: String?, val accountId: String?, val panelId: String?, val category: String?, val month: String?, val transactionId: String)

/** As the category to reopen after the editor: none, so leaving it returns to the Budget list itself. */
private const val RETURN_TO_BUDGET_LIST = ""

@Composable
fun AppNavigation(
    modifier: Modifier = Modifier,
    foregroundGeneration: Int = 0,
    launchRequest: AppLaunchRequest? = null,
    onLaunchRequestConsumed: () -> Unit = {},
    onAppearanceChange: (String) -> Unit = {},
    onUseDynamicColorChange: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val coroutineScope = rememberCoroutineScope()
    val locationPreferences = remember { LocationPreferences(context) }
    val displayPreferences = remember { DisplayPreferences(context) }
    // The full tag (not just the language) so pt-BR keeps its region; empty means "follow system".
    val languageTag = AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag().orEmpty()
    val favoritePreferences = remember { FavoritePreferences(context) }
    val homePreferences = remember { HomePreferences(context) }

    val tabBarPreferences = remember { TabBarPreferences(context) }
    var tabBarLayout by remember { mutableStateOf(tabBarPreferences.layout()) }
    // The bottom bar's rendered destinations, in configured order. The "+ Add" pseudo-tab isn't a
    // navigable destination (its tap behavior is wired in a later slice), so it's excluded here.
    val visibleMainDestinations = remember(tabBarLayout) {
        tabBarLayout.visibleTabs.mapNotNull { it.toMainDestination() }
    }
    val creditCardNotificationSettings = remember { CreditCardNotificationSettings(context) }
    var creditCardNotificationsEnabled by remember {
        mutableStateOf(creditCardNotificationSettings.isEnabled)
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        creditCardNotificationSettings.isEnabled = granted
        creditCardNotificationsEnabled = granted
        CreditCardDueNotificationScheduler.refreshAsync(context)
    }
    val scheduleReminderSettings = remember { ScheduleReminderSettings(context) }
    var scheduleRemindersEnabled by remember { mutableStateOf(scheduleReminderSettings.isEnabled) }
    var scheduleReminderLeadDays by remember { mutableStateOf(scheduleReminderSettings.leadDays) }
    val scheduleReminderPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        scheduleReminderSettings.isEnabled = granted
        scheduleRemindersEnabled = granted
    }
    var repositoryVersion by remember { mutableStateOf(0) }
    var budgetReplacementInProgress by remember { mutableStateOf(false) }
    var budgetReplacementCompleted by remember { mutableStateOf(false) }
    var dataVersion by remember { mutableStateOf(0) }
    val repositoryState = rememberRepository(appContext, repositoryVersion) { dataVersion += 1 }
    if (repositoryState == null) {
        BudgetSwitchDialog()
        return
    }
    val repositoryLoading = repositoryState.version != repositoryVersion
    val repository = repositoryState.repository
    val activeBudgetId = repository.activeMetadata?.id
    val favoriteBudgetId = activeBudgetId ?: "no-budget"
    val homeBudgetPreferencesState = rememberHomeBudgetPreferencesState(homePreferences, favoritePreferences, favoriteBudgetId)
    var homeMonthStart by homeBudgetPreferencesState.homeMonthStart
    var homeHolidays by homeBudgetPreferencesState.homeHolidays
    // Kept out of the screen lambdas below: AppNavigation's content lambda is close to the JVM's
    // 64 KB method limit, and inline handlers here pushed it over.
    val onMonthStartChange: (MonthStartRule) -> Unit = homeBudgetPreferencesState::setMonthStart
    val onHolidaysChange: (List<Holiday>) -> Unit = homeBudgetPreferencesState::setHolidays
    val availableBudgetOptions = repositoryState.budgets
    val importNavigationState = rememberImportNavigationState()
    var sharedImportText by importNavigationState.sharedImportText
    var sharedImportFile by importNavigationState.sharedImportFile
    // Each request reloads the capture queue, even when Review captured is already open.
    var capturedReviewRequest by importNavigationState.capturedReviewRequest
    var capturedReviewReturnsToImport by importNavigationState.capturedReviewReturnsToImport
    val captureQueue = remember { NotificationImportPreferences(context) }
    var pendingCaptureCount by importNavigationState.pendingCaptureCount
    DisposableEffect(captureQueue) {
        pendingCaptureCount = captureQueue.queued().size
        onDispose(captureQueue.observeQueue { pendingCaptureCount = captureQueue.queued().size })
    }
    val syncStatusStore = remember { SyncStatusStore(context) }
    val syncStatusGeneration by SyncSignals.statusGeneration.collectAsState()
    val syncDataGeneration by SyncSignals.dataGeneration.collectAsState()
    var syncStatus by remember { mutableStateOf(syncStatusStore.read()) }
    val budgetSelectionState = rememberBudgetSelectionState()
    var homeToday by remember { mutableStateOf(java.time.LocalDate.now()) }
    DayChangeEffect { homeToday = it }
    var budgetMonth by budgetSelectionState.budgetMonth
    // The selected month's data loads off the main thread. The previous month stays on screen
    // until the new one arrives, and the screen reads its month from the data it shows so an edit
    // never lands on a month other than the one displayed.
    val budgetReadVersion = dataVersion
    val readMonth = budgetMonth
    val budgetRead = rememberLoaded<Pair<Int, BudgetMonthData>?>(repository, budgetReadVersion, readMonth, initial = null) {
        budgetReadVersion to BudgetMonthData.load(repository, readMonth)
    }
    val loadedBudgetMonth = budgetRead?.second
    val budgetData = loadedBudgetMonth ?: remember(budgetMonth) { BudgetMonthData.empty(budgetMonth) }
    val shownBudgetMonth = budgetData.month
    val budgetMonthRange = budgetData.monthRange
    // Actual has no budget outside its range, so keep the selected month inside it.
    LaunchedEffect(budgetMonthRange) {
        val range = budgetMonthRange ?: return@LaunchedEffect
        val selected = java.time.YearMonth.parse(budgetMonth)
        if (selected !in range) budgetMonth = selected.coerceIn(range.start, range.endInclusive).toString()
    }
    val budgetGroups = budgetData.groups
    // Marks the first frame where the landing (Budget) screen has real data to show, so
    // Macrobenchmark's StartupTimingMetric can capture time-to-full-display instead of only
    // time-to-initial-display (which fires on the first empty/placeholder frame).
    var reportedFullyDrawn by remember { mutableStateOf(false) }
    LaunchedEffect(repository.isUsingActualBudget, loadedBudgetMonth) {
        if (!reportedFullyDrawn && repository.isUsingActualBudget && loadedBudgetMonth != null) {
            reportedFullyDrawn = true
            (context as? Activity)?.reportFullyDrawn()
        }
    }
    val budgetScheduleFunding = budgetData.scheduleFunding
    val budgetOverview = budgetData.overview
    val budgetMonthNote = budgetData.note
    val loadedBudgetSettings = rememberLoaded<BudgetSettings?>(repository, dataVersion, initial = null) { BudgetSettings.load(repository) }
    val budgetSettings = loadedBudgetSettings ?: BudgetSettings.Default
    val budgetHidesFraction = budgetSettings.hidesFraction
    val budgetType = budgetSettings.type
    val homeTracking = budgetType == ActualBudgetDatabase.BUDGET_TYPE_TRACKING
    val homeLayoutState = rememberHomeLayoutState(homePreferences, homeTracking)
    var homeLayout by homeLayoutState.homeLayout
    val homeCollapsed by homeLayoutState.homeCollapsed
    val homeMode by homeLayoutState.displayMode
    val homeSections = remember(homeLayout, homeMode, homeTracking) { homeLayout.sectionsFor(homeMode, homeTracking) }
    // Set during composition, before any amount below is formatted or parsed.
    CurrencyDisplay.decimalPlaces = budgetSettings.decimalPlaces
    // The shared account, category, payee, credit card and loan lists load together off the main
    // thread and keep their last value while reloading.
    val rootLists = rememberLoaded(repository, dataVersion, initial = RootListData.Empty) {
        RootListData.load(repository)
    }
    val accounts = rootLists.accounts
    val settingsPreferenceState = rememberSettingsPreferenceState(displayPreferences, activeBudgetId)
    var greetingEnabled by settingsPreferenceState.greetingEnabled
    var greetingNickname by settingsPreferenceState.greetingNickname
    DisposableEffect(displayPreferences) {
        onDispose(displayPreferences.observeGreeting {
            greetingEnabled = displayPreferences.greetingEnabled
            greetingNickname = displayPreferences.greetingNickname
        })
    }
    // Bumped on every user scroll so the start-page greeting strip can go away when the page scrolls.
    var greetingScrollCount by remember { mutableIntStateOf(0) }
    // Transactions bank sync added that haven't been looked at yet, by account id (#1066).
    val newBankTransactionStore = remember { NewBankTransactions(context) }
    var newBankTransactions by remember(activeBudgetId) {
        mutableStateOf(activeBudgetId?.let(newBankTransactionStore::all).orEmpty())
    }
    DisposableEffect(newBankTransactionStore, activeBudgetId) {
        onDispose(newBankTransactionStore.observe {
            newBankTransactions = activeBudgetId?.let(newBankTransactionStore::all).orEmpty()
        })
    }
    val newBankTransactionCounts = remember(newBankTransactions) { newBankTransactions.mapValues { it.value.size } }
    // Actual's synced per-account `hide-reconciled-<accountId>` preference, shared with the PWA.
    val hideReconciledAccountIds = rootLists.hideReconciledAccountIds
    var showUpcomingTransactions by settingsPreferenceState.showUpcomingTransactions
    var registerLaunchNonce by remember { mutableLongStateOf(0L) }
    // "Go to other side" of a transfer: the row to highlight in the register it opens, and where Back returns to.
    var transferFocusId by remember { mutableStateOf<String?>(null) }
    var transferOrigin by remember { mutableStateOf<TransferOrigin?>(null) }
    var transactionStatusFilter by rememberSaveable { mutableStateOf(TransactionStatusFilter.ALL) }
    // The full history is loaded off the main thread, once per data change; the filtered list
    // below reuses it unless a status filter narrows it.
    val transactions = rememberLoaded(repository, dataVersion, initial = emptyList()) {
        repository.transactions()
    }
    // Hiding reconciled rows is per account, so it's applied by TransactionsScreen for the open
    // account rather than here, where the list backs every account and the Transactions tab.
    val narrowedTransactions = rememberLoaded(
        repository, dataVersion, transactionStatusFilter,
        initial = emptyList(),
        enabled = transactionStatusFilter != TransactionStatusFilter.ALL,
    ) { repository.transactions(statusFilter = transactionStatusFilter) }
    val filteredTransactions = transactionsForStatusFilter(transactionStatusFilter, transactions, narrowedTransactions)
    val searchTransactions: suspend (String) -> List<Transaction> = remember(repository, transactionStatusFilter, dataVersion) {
        { query -> repository.withBackgroundOperation {
            repository.transactions(query, statusFilter = transactionStatusFilter)
        } }
    }
    val categoryNames = rootLists.categoryNames
    // Transaction pickers show these labels and save the ids behind them (#747).
    val categoryChoices = rootLists.categoryChoices
    val accountChoices = remember(accounts) {
        PickerChoices.accounts(accounts.filterNot { it.closed }.map { it.id to it.name })
    }
    val payeeNames = rootLists.payeeNames
    val suggestedPayees = rootLists.suggestedPayees
    val creditCards = rootLists.creditCards
    val loans = rootLists.loans
    val loanSnoozedMonths = rootLists.loanSnoozedMonths
    // reportSnapshot, rules/rulesSupported/scheduleOwnedRuleIds/ruleEditorData, and
    // reorder data are read on demand by their screens, unlike the values above. Per
    // #325 ("small mutations should produce correspondingly small UI/data work"), they're
    // remember()ed at their point of use instead of unconditionally here, so e.g. marking a
    // transaction cleared while on the Budget tab no longer also recomputes Reports' aggregation
    // or refetches rule-editor data (accounts/categories/payees) that nothing is currently
    // showing — matching the existing pattern `payeeLocations` already used below.
    val loadedSchedules = rememberLoaded<ScheduleNavigationData?>(
        repository, dataVersion, homeMonthStart.nonWorkingDays, initial = null,
    ) {
        ScheduleNavigationData.load(repository, homeMonthStart.nonWorkingDays)
    }
    val schedules = loadedSchedules?.schedules.orEmpty()
    // Replan schedule reminders after any local write, sync or budget switch, so posted, skipped,
    // matched, edited and deleted occurrences stop notifying. Rapid successive writes replan once.
    LaunchedEffect(dataVersion, repositoryVersion, scheduleRemindersEnabled, scheduleReminderLeadDays, homeMonthStart.nonWorkingDays) {
        delay(1_000)
        withContext(Dispatchers.IO) { ScheduleReminderScheduler.refresh(appContext) }
    }
    val greeting = rememberGreetingState(repository, dataVersion, budgetGroups, schedules, transactions)
    val upcomingTransactions = loadedSchedules?.upcomingTransactions.orEmpty()
    val upcomingRecurringScheduleIds = remember(schedules) { recurringScheduleIds(schedules) }
    val linkableSchedules = remember(schedules) {
        schedules.filterNot { it.schedule.completed }.map {
            com.azimulkabir.actua.ui.transactions.ScheduleOption(it.schedule.id, it.title)
        }
    }
    val scheduleNavigationState = rememberScheduleNavigationState()
    var editingScheduleId by scheduleNavigationState.editingScheduleId
    var editingAutomationCategory by budgetSelectionState.editingAutomationCategory
    var destination by rememberSaveable {
        mutableStateOf(
            visibleMainDestinations.firstOrNull { it.label == displayPreferences.startPage }
                ?: visibleMainDestinations.firstOrNull()
                ?: MainDestination.Accounts,
        )
    }
    // Bottom navigation selection is deliberately separate from the displayed destination. A
    // tap can then draw its selected state before the next destination starts composing. This is
    // particularly important for destinations whose local cached data still needs preparation.
    var selectedTab by rememberSaveable { mutableStateOf(destination) }
    var tabSwitchJob by remember { mutableStateOf<Job?>(null) }
    var detail by rememberSaveable { mutableStateOf(DetailDestination.Main) }
    // Return markers belong only to this opened budget. They carry no account labels or monetary data.
    var fixedCategoryMonth by rememberSaveable(activeBudgetId) { mutableStateOf<String?>(null) }
    var closeBillsOriginTab by rememberSaveable(activeBudgetId) { mutableStateOf<MainDestination?>(null) }
    var budgetReviewOriginTab by rememberSaveable(activeBudgetId) { mutableStateOf<MainDestination?>(null) }
    var budgetReviewOriginDetail by rememberSaveable(activeBudgetId) { mutableStateOf(DetailDestination.Main) }
    var previousBudgetMonth by rememberSaveable(activeBudgetId) { mutableStateOf<String?>(null) }
    var bankReviewFocus by rememberSaveable(activeBudgetId) { mutableStateOf<String?>(null) }
    var bankReviewOwner by rememberSaveable(activeBudgetId) { mutableStateOf<String?>(null) }
    var bankReviewRequest by rememberSaveable(activeBudgetId) { mutableIntStateOf(0) }
    fun closeParent(): DetailDestination = if (destination == MainDestination.Reports) DetailDestination.Main else DetailDestination.Reports
    LaunchedEffect(detail) {
        if (detail == DetailDestination.ManageCategories || detail == DetailDestination.ReorderGroups) {
            selectedTab = MainDestination.Budget
            destination = MainDestination.Budget
            detail = DetailDestination.Main
        }
    }
    // Set by the support prompt's "See options"; Settings opens its Support page and clears it.
    // Set by an groschen://tag/<name> link; Settings opens that tag's transactions and clears it.
    var openTagRequest by rememberSaveable { mutableStateOf<String?>(null) }
    fun openCapturedReview(fromImport: Boolean = false) {
        importNavigationState.openReview(fromImport) { detail = it }
    }
    fun returnFromCapturedReview() {
        importNavigationState.returnFromReview { detail = it }
    }
    // Diagnostics: which tab or detail screen the user was on before a problem (#225).
    LaunchedEffect(selectedTab, detail) {
        DiagnosticsLog.screen(if (detail == DetailDestination.Main) "Tab $selectedTab" else "Screen $detail")
    }
    // Re-read after sync status changes (a sync can expire the session) and after leaving Connection.
    val sessionExpired = remember(syncStatusGeneration, detail) { CredentialStore(context).sessionExpired }
    val transactionNavigationState = rememberTransactionNavigationState()
    var transactionAccount by transactionNavigationState.transactionAccount
    var transactionAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    // Groschen only: the account whose bank panel is open, or whose register was opened from it.
    var bankPanelAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    // Explicit IDs never fall back to namesakes. Old widgets/saved routes resolve only unique names.
    val registerAccount = remember(accounts, transactionAccountId, transactionAccount) {
        resolveRegisterAccount(accounts, transactionAccountId, transactionAccount)
    }
    fun selectRegister(name: String?, id: String? = null, panelId: String? = null) {
        transactionAccount = name
        transactionAccountId = id
        bankPanelAccountId = panelId
    }
    LaunchedEffect(detail, rootLists.budgetId, accounts, transactionAccountId, transactionAccount) {
        if (detail == DetailDestination.Transactions && rootLists.budgetId != null &&
            rootLists.budgetId == activeBudgetId && (transactionAccount != null || transactionAccountId != null)) {
            if (registerAccount == null) {
                selectRegister(null)
                destination = MainDestination.Accounts
                detail = DetailDestination.Main
            } else if (transactionAccountId == null || transactionAccount != registerAccount.name) {
                selectRegister(registerAccount.name, registerAccount.id, bankPanelAccountId)
            }
        }
    }
    // Editing one of the register's transactions doesn't leave the account.
    val openAccountId = if (detail == DetailDestination.Transactions || detail == DetailDestination.EditTransaction) {
        registerAccount?.id ?: transactionAccountId
    } else null
    // Leaving an account's register marks its new transactions seen, as Actual's `markAccountRead`.
    var lastOpenAccountId by transactionNavigationState.lastOpenAccountId
    LaunchedEffect(openAccountId) {
        val left = lastOpenAccountId
        if (left != null && left != openAccountId) activeBudgetId?.let { newBankTransactionStore.clear(it, left) }
        lastOpenAccountId = openAccountId
    }
    var transactionCategory by transactionNavigationState.transactionCategory
    var transactionMonth by transactionNavigationState.transactionMonth
    var transactionSearch by transactionNavigationState.transactionSearch
    var searchReturnsToReports by transactionNavigationState.searchReturnsToReports
    // Search may be entered from Reports, but a tab switch must not leave that return target
    // behind for a later search started elsewhere.
    LaunchedEffect(selectedTab, destination, detail) {
        if (detail != DetailDestination.Search || selectedTab != destination) {
            searchReturnsToReports = false
        }
    }
    var editingTransaction by transactionNavigationState.editingTransaction
    var newTransactionType by transactionNavigationState.newTransactionType
    // Starting values for a new transfer opened from "Pay statement"; cleared whenever the editor closes.
    var transactionPrefill by transactionNavigationState.transactionPrefill
    var editorReturnsToTransactions by transactionNavigationState.editorReturnsToTransactions
    var editorReturnsToCategory by transactionNavigationState.editorReturnsToCategory
    // The key of the category whose details the editor was opened from, so closing it reopens that category
    // even when its name repeats in another group (transactionCategory is only its name, for the transaction list).
    var editorReturnCategory by transactionNavigationState.editorReturnCategory
    var editorReturnsToReports by transactionNavigationState.editorReturnsToReports
    var editorReturnsToReportsDetail by transactionNavigationState.editorReturnsToReportsDetail
    var activeDrillDown by remember { mutableStateOf<Pair<ReportCategory, String>?>(null) }
    var activeBudgetCategory by budgetSelectionState.activeBudgetCategory
    var reopenBudgetCategory by budgetSelectionState.reopenBudgetCategory
    var transactionsReturnCategory by budgetSelectionState.transactionsReturnCategory
    val tabSnapshots = remember(activeBudgetId) { mutableStateMapOf<MainDestination, TabSnapshot>() }
    val rootRequests = remember { mutableStateMapOf<MainDestination, Int>() }
    val tabStateHolder = rememberSaveableStateHolder()
    var reportSnapshot by remember(repository) { mutableStateOf<ReportSnapshot?>(null) }
    var reportSnapshotVersion by remember(repository) { mutableStateOf(-1) }
    var reportSnapshotMonthStart by remember(repository) { mutableStateOf<MonthStartRule?>(null) }
    var addOrigin by transactionNavigationState.addOrigin
    var transactionsRefreshing by transactionNavigationState.transactionsRefreshing
    var accountsRefreshing by transactionNavigationState.accountsRefreshing
    var budgetRefreshing by remember { mutableStateOf(false) }
    val bankSyncProviderState = key(repository) { rememberBankSyncProviderState() }
    var syncBanksOnOpenEnabled by remember { mutableStateOf(BankSyncOnOpenPreferences(appContext).enabled) }
    var simpleFinConfigured by bankSyncProviderState.simpleFinConfigured
    var goCardlessConfigured by bankSyncProviderState.goCardlessConfigured
    var simpleFinDiscovery by bankSyncProviderState.simpleFinDiscovery
    var goCardlessDiscovery by bankSyncProviderState.goCardlessDiscovery
    var goCardlessInstitutions by bankSyncProviderState.goCardlessInstitutions
    var goCardlessInstitutionsLoading by bankSyncProviderState.goCardlessInstitutionsLoading
    var goCardlessRequisitionId by bankSyncProviderState.goCardlessRequisitionId
    var enableBankingConfigured by bankSyncProviderState.enableBankingConfigured
    var pluggyAiConfigured by bankSyncProviderState.pluggyAiConfigured
    var akahuConfigured by bankSyncProviderState.akahuConfigured
    var pluggyAiDiscovery by bankSyncProviderState.pluggyAiDiscovery
    var akahuDiscovery by bankSyncProviderState.akahuDiscovery
    var reconcileOpen by transactionNavigationState.reconcileOpen
    var scheduleReturnsToBills by scheduleNavigationState.scheduleReturnsToBills
    var schedulePrefill by rememberSaveable(stateSaver = SchedulePrefillSaver) { mutableStateOf<SchedulePrefill?>(null) }
    var scheduleReturnsToTransactions by scheduleNavigationState.scheduleReturnsToTransactions
    var scheduleReturnsToTransactionsTab by scheduleNavigationState.scheduleReturnsToTransactionsTab
    var scheduleReturnsToReports by scheduleNavigationState.scheduleReturnsToReports
    var billsCalendarReturnsToSchedules by scheduleNavigationState.billsCalendarReturnsToSchedules
    // Set while Rules is open on a schedule's own rule via "Edit as rule"; closing it returns to the schedule.
    var scheduleRuleId by scheduleNavigationState.scheduleRuleId
    // Set while Rules is open from a payee's rule count in Manage payees; Back returns there.
    var rulesPayeeFilter by rememberSaveable { mutableStateOf<String?>(null) }
    // An AI-drafted rule waiting to open in the Rules editor for review; never saved until the user saves it.
    var draftRule by remember { mutableStateOf<com.azimulkabir.actua.data.rules.Rule?>(null) }
    val accountDetailNavigationState = rememberAccountDetailNavigationState()
    var creditCardsReturnToBills by accountDetailNavigationState.creditCardsReturnToBills
    var statementsAccountId by accountDetailNavigationState.statementsAccountId
    var statementsReturnToTransactions by accountDetailNavigationState.statementsReturnToTransactions
    var selectedStatement by accountDetailNavigationState.selectedStatement
    var editorReturnsToStatementDetail by transactionNavigationState.editorReturnsToStatementDetail
    var decimalPlacesMode by settingsPreferenceState.decimalPlacesMode
    var currencyCode by settingsPreferenceState.currencyCode
    var currencySymbolOnly by settingsPreferenceState.currencySymbolOnly
    var currencySymbolPosition by settingsPreferenceState.currencySymbolPosition
    var currencySymbolSpacing by settingsPreferenceState.currencySymbolSpacing
    var dateFormat by settingsPreferenceState.dateFormat
    var numberFormat by settingsPreferenceState.numberFormat
    var budgetView by settingsPreferenceState.budgetView
    var trackingBudgetView by remember { mutableStateOf(displayPreferences.trackingBudgetView) }
    var budgetDisplay by settingsPreferenceState.budgetDisplay
    val iconPreferences = remember(context) { IconPreferences(context) }
    // The Budget menu button shows the launcher icon the user chose; re-read on navigation.
    val budgetAppIcon = remember(destination, detail) { AppIcons(context).current() }
    var categoryIconKeys by remember(activeBudgetId) {
        mutableStateOf(activeBudgetId?.let(iconPreferences::categories).orEmpty())
    }
    val categoryEmojis = remember(activeBudgetId, rootLists.budgetId, categoryChoices, categoryIconKeys) {
        if (rootLists.budgetId != activeBudgetId || categoryIconKeys.isEmpty()) emptyMap()
        else categoryChoices.choices.mapNotNull { category ->
            // The live category snapshot filters out deleted entries without discarding
            // preferences during a temporary read failure or a budget switch.
            displayedIconToken(categoryIconKeys[category.id], lucideIconNames)?.let { category.id to it }
        }.toMap()
    }
    val categoryIconEditor = remember(activeBudgetId, categoryEmojis, iconPreferences, budgetDisplay.showCategoryIcons) {
        activeBudgetId?.let { budgetId ->
            CategoryIconEditor(
                emojis = categoryEmojis,
                set = { id, key ->
                    iconPreferences.setCategory(budgetId, id, key)
                    categoryIconKeys = iconPreferences.categories(budgetId)
                },
                showIcons = budgetDisplay.showCategoryIcons,
            )
        }
    }
    val onBudgetDisplayChange: (BudgetDisplayOptions) -> Unit = {
        displayPreferences.budgetDisplayOptions = it
        budgetDisplay = it
    }
    var budgetCategoryView by settingsPreferenceState.budgetCategoryView
    var favoritesOnly by settingsPreferenceState.favoritesOnly
    var favoriteCategoryIds by homeBudgetPreferencesState.favoriteCategoryIds
    var favoriteAccountIds by homeBudgetPreferencesState.favoriteAccountIds
    var favoriteReportIds by homeBudgetPreferencesState.favoriteReportIds
    var requestedReportPageId by remember { mutableStateOf<String?>(null) }
    var requestedReportPageRequest by remember { mutableStateOf(0) }
    var privacyMode by settingsPreferenceState.privacyMode
    var appearance by settingsPreferenceState.appearance
    var useDynamicColor by settingsPreferenceState.useDynamicColor
    var startPage by settingsPreferenceState.startPage
    var defaultAccount by settingsPreferenceState.defaultAccount
    var groupTransactionsByDate by settingsPreferenceState.groupTransactionsByDate
    var transactionSwipeRight by settingsPreferenceState.transactionSwipeRight
    var transactionSwipeLeft by settingsPreferenceState.transactionSwipeLeft
    var showAccountsMonthlySummary by settingsPreferenceState.showAccountsMonthlySummary
    var showAccountTypeLabels by settingsPreferenceState.showAccountTypeLabels
    var showAccountTypeIcons by settingsPreferenceState.showAccountTypeIcons
    var accountIconKeys by remember(activeBudgetId) {
        mutableStateOf(activeBudgetId?.let(iconPreferences::accounts).orEmpty())
    }
    val accountEmojis = remember(activeBudgetId, rootLists.budgetId, accounts, accountIconKeys) {
        if (rootLists.budgetId != activeBudgetId || accountIconKeys.isEmpty()) emptyMap()
        else accounts.filterNot { it.closed }.mapNotNull { account ->
            displayedIconToken(accountIconKeys[account.id], lucideIconNames)?.let { account.id to it }
        }.toMap()
    }
    val accountIconEditor = remember(activeBudgetId, rootLists.budgetId, accountEmojis, iconPreferences) {
        activeBudgetId?.takeIf { it == rootLists.budgetId }?.let { budgetId ->
            AccountIconEditor(
                budgetId = budgetId,
                emojis = accountEmojis,
                set = { id, key ->
                    iconPreferences.setAccount(budgetId, id, key)
                    accountIconKeys = iconPreferences.accounts(budgetId)
                },
            )
        }
    }
    var conventionalAmountEntry by settingsPreferenceState.conventionalAmountEntry
    val receiptScanner = remember { createReceiptScanner(context) }
    // A receipt or payment screenshot shared from another app, read when the new transaction form opens (#1861).
    var sharedReceiptImage by remember { mutableStateOf<Uri?>(null) }
    var sharedImageChoice by rememberSaveable { mutableStateOf<Uri?>(null) }
    val savedTransactionFilterStore = remember(context) { SavedTransactionFilters(context) }
    var savedTransactionFilters by remember(activeBudgetId) {
        mutableStateOf(activeBudgetId?.let(savedTransactionFilterStore::list).orEmpty())
    }
    fun updateSavedFilters(budgetId: String, filters: List<SavedTransactionFilter>) {
        savedTransactionFilterStore.save(budgetId, filters)
        savedTransactionFilters = filters
    }
    val savedGlobalSearchStore = remember(context) { SavedGlobalSearches(context) }
    var savedGlobalSearches by remember(activeBudgetId) {
        mutableStateOf(activeBudgetId?.let(savedGlobalSearchStore::list).orEmpty())
    }
    fun updateSavedSearches(budgetId: String, searches: List<SavedGlobalSearch>) {
        savedGlobalSearchStore.save(budgetId, searches)
        savedGlobalSearches = searches
    }
    val receiptAccountMappingStore = remember(context) { ReceiptAccountMappings(context) }
    var receiptAccountMappings by remember(activeBudgetId) {
        mutableStateOf(activeBudgetId?.let(receiptAccountMappingStore::list).orEmpty())
    }
    // The scanned receipt photo the user chose to keep with the transaction being added. It stays a cache
    // file until the transaction is saved, then moves into this device's receipt photo folder.
    var keptReceiptPhoto by transactionNavigationState.keptReceiptPhoto
    var receiptPhotoVersion by transactionNavigationState.receiptPhotoVersion
    var receiptPhotoFolderVersion by remember { mutableIntStateOf(0) }
    val receiptPhotoFolder = remember(receiptPhotoFolderVersion) { ReceiptPhotoFolder(context).state() }
    val selectedFolderLabel = stringResource(R.string.selected_folder)
    val receiptFolderUnavailableNotice = stringResource(R.string.receipt_photo_folder_unavailable_kept_private)
    val receiptNotKeptNotice = stringResource(R.string.receipt_photo_not_kept)
    var keepLastTransactionDate by settingsPreferenceState.keepLastTransactionDate
    val tabBarScroll = remember { TabBarScrollState(displayPreferences) }
    val showBottomNavigationLabels = tabBarScroll.showLabels
    var showCurrentBalanceSummary by settingsPreferenceState.showCurrentBalanceSummary
    var showRunningBalance by settingsPreferenceState.showRunningBalance
    var showNotes by settingsPreferenceState.showNotes
    var hideIncomeGroupInBudget by settingsPreferenceState.hideIncomeGroupInBudget
    var showReportSummary by settingsPreferenceState.showReportSummary
    val budgetDisplayFormats = rememberLoaded(repository, dataVersion, initial = BudgetDisplayFormats()) {
        repository.budgetDisplayFormats()
    }
    // Device choices, or the budget's synced preferences where the device is set to "Same as budget".
    val displayFormats = EffectiveDisplayFormats.resolve(
        currencyCode, currencySymbolOnly, currencySymbolPosition, currencySymbolSpacing,
        dateFormat, numberFormat, decimalPlacesMode, privacyMode, budgetDisplayFormats,
    )
    val hideDecimalPlaces = displayFormats.hideDecimals
    val hideBalances = displayFormats.hideBalances
    BalanceVisibility.hidden = hideBalances
    applyDisplayFormats(displayFormats)
    val snackbarHostState = remember { SnackbarHostState() }
    val mutationFeedback = remember { NavigationMutationFeedback() }
    var errorMessage by mutationFeedback.error
    var transactionImpactCues by mutationFeedback.impactCues

    fun budgetCategoriesOf(transaction: Transaction): Set<String> {
        if (transaction.type == com.azimulkabir.actua.model.Type.TRANSFER) return emptySet()
        return buildSet {
            if (transaction.category.isNotBlank() && transaction.category != "Uncategorized") add(transaction.category)
            transaction.splits.forEach {
                if (it.category.isNotBlank() && it.category != "Uncategorized") add(it.category)
            }
        }
    }

    fun withTagAppended(transaction: Transaction, tag: String): Transaction? {
        if (findTagOccurrences(transaction.notes).any { it.name == tag }) return null
        val notes = if (transaction.notes.isBlank()) "#$tag" else "${transaction.notes} #$tag"
        return transaction.copy(notes = notes)
    }

    fun categoryAvailableCents(names: Set<String>): Map<String, Long> {
        if (names.isEmpty()) return emptyMap()
        return repository.budgetGroups()
            .asSequence()
            .flatMap { it.categories.asSequence() }
            .filter { it.name in names }
            .associate { it.name to it.balanceCents }
    }


    // All strings used by the mutation/refresh helpers below, resolved once at composition
    // (configuration-aware) and bundled into a single holder so the content switch below
    // captures one object instead of one parameter per string.
    val navStrings = navigationStrings()
    val openBudgetToAddMessage = stringResource(R.string.navigation_open_budget_to_add)
    val resources = LocalResources.current
    val mutations = NavigationMutationRunner(
        scope = coroutineScope,
        feedback = mutationFeedback,
        labelFor = context::getString,
        incompleteFormat = navStrings.mutationIncompleteFormat,
        failedFormat = navStrings.mutationFailedFormat,
        onInvalidated = { dataVersion += 1 },
        categoryAvailableCents = ::categoryAvailableCents,
        repository = repository,
    )

    // The (disk I/O) mutation runs off the main thread; [onChanged] fires afterwards on the
    // main thread once the local write has durably completed, so callers that need to react to
    // success (closing a dialog, navigating away) do so there instead of on a return value.
    // labelRes is a runtime @StringRes parameter, so only Context.getString can resolve it here.
    @SuppressLint("LocalContextGetResourceValueCall")
    fun mutate(@StringRes labelRes: Int, onChanged: () -> Unit = {}, action: () -> Boolean) { mutations.mutate(labelRes, onChanged, action) }

    // Writes a CSV to the document the user picked, off the main thread. A failed export removes
    // the empty or truncated file it created at that location.
    fun exportCsvTo(
        uri: Uri,
        successMessage: String,
        failureMessage: String = navStrings.accountCsvExportFailed,
        write: (Appendable) -> Int,
    ) {
        coroutineScope.launch {
            suspendRunCatching {
                repository.withBackgroundOperation {
                    context.contentResolver.openOutputStream(uri, "w")!!.bufferedWriter(Charsets.UTF_8).use(write)
                }
            }.onSuccess {
                snackbarHostState.showSnackbar(successMessage)
            }.onFailure { error ->
                if (error is CancellationException) throw error
                DiagnosticsLog.actionFailed("Export CSV", error)
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                snackbarHostState.showSnackbar(failureMessage)
            }
        }
    }

    var undoJob by remember(repository) { mutableStateOf<Job?>(null) }
    DisposableEffect(repository) {
        onDispose { undoJob?.cancel() }
    }

    fun <T : Any> mutateWithUndo(
        @StringRes labelRes: Int,
        message: (T) -> String,
        categories: Set<String> = emptySet(),
        onChanged: () -> Unit = {},
        finalize: ((T) -> Unit)? = null,
        undo: (T) -> Boolean,
        action: () -> T?,
    ) {
        val label = resources.getString(labelRes)
        val previousUndo = undoJob
        undoJob = coroutineScope.launch {
            previousUndo?.cancel()
            var pending: T? = null
            var restored = false
            var actionLabel = label
            try {
                val before = repository.withBackgroundOperation { categoryAvailableCents(categories) }
                val change = repository.withBackgroundOperation { action().also { pending = it } }
                if (change == null) {
                    mutationFeedback.error.value = navStrings.mutationIncompleteFormat.format(label)
                    return@launch
                }
                dataVersion += 1
                onChanged()
                val after = repository.withBackgroundOperation { categoryAvailableCents(categories) }
                if (categories.isNotEmpty()) mutationFeedback.impactCues.value = mutations.impactCues(before, after)
                snackbarHostState.currentSnackbarData?.dismiss()
                val undoLabel = resources.getString(R.string.account_order_undo)
                val result = snackbarHostState.showSnackbar(
                    message(change),
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    actionLabel = undoLabel
                    repository.withBackgroundOperation { restored = undo(change) }
                    if (restored) {
                        dataVersion += 1
                        if (categories.isNotEmpty()) mutationFeedback.impactCues.value = mutations.impactCues(after, before)
                    } else {
                        snackbarHostState.showSnackbar(resources.getString(R.string.undo_conflict))
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                DiagnosticsLog.actionFailed(actionLabel, error)
                mutationFeedback.error.value = navStrings.mutationFailedFormat.format(actionLabel)
            } finally {
                val change = pending
                if (change != null && !restored && finalize != null) withContext(NonCancellable + Dispatchers.IO) {
                    runCatching { finalize(change) }.onFailure { DiagnosticsLog.actionFailed(label, it) }
                }
            }
        }
    }

    fun deleteTransactionsWithUndo(transactions: List<Transaction>, onDeleted: () -> Unit = {}) {
        val categories = transactions.flatMapTo(mutableSetOf(), ::budgetCategoriesOf)
        val ids = transactions.map { it.id }
        mutateWithUndo(
            labelRes = if (ids.size == 1) R.string.navigation_deleting_transaction else R.string.navigation_deleting_transactions,
            message = { resources.getQuantityString(R.plurals.transactions_deleted, it.count, it.count) },
            categories = categories,
            onChanged = onDeleted,
            finalize = repository::finalizeTransactionDeletion,
            undo = repository::undoTransactionDeletion,
        ) { repository.deleteTransactionsWithUndo(ids) }
    }

    fun mutateEntityWithUndo(
        @StringRes labelRes: Int,
        @StringRes successRes: Int,
        onChanged: () -> Unit = {},
        action: () -> ActualBudgetDatabase.Undo?,
    ) = mutateWithUndo(
        labelRes = labelRes,
        message = { resources.getString(successRes) },
        onChanged = onChanged,
        undo = repository::undoEntityChange,
        action = action,
    )

    val transactionLoanAccount = registerAccount
    val transactionLoanActions = remember(repository, transactionLoanAccount) {
        LoanScreenActions(repository, transactionLoanAccount) { res, action -> mutate(res, action = action) }
    }

    val reorders = rememberNavigationReorders(repository, mutations) { dataVersion += 1 }
    // Account quick sorts (#1969): save through the reorder queue, then offer Undo, which saves the previous order.
    val sortAccounts: (List<String>, List<String>, String) -> Boolean = { orderedIds, previousIds, message ->
        reorders.accounts(orderedIds).also { accepted ->
            if (accepted) coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message,
                    actionLabel = resources.getString(R.string.account_order_undo),
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) reorders.accounts(previousIds)
            }
        }
    }

    /** Like [mutate], but also shows [transactionImpactCues] for every budget category [categories] touches. */
    fun onUpcomingAction(transaction: Transaction, action: UpcomingTransactionAction) {
        val id = transaction.scheduleId ?: return
        when (action) {
            UpcomingTransactionAction.POST ->
                mutate(R.string.navigation_posting_schedule) {
                    repository.postScheduleTransaction(id, today = false, nonWorkingDays = homeMonthStart.nonWorkingDays)
                }
            UpcomingTransactionAction.POST_TODAY ->
                mutate(R.string.navigation_posting_schedule_today) {
                    repository.postScheduleTransaction(id, today = true, nonWorkingDays = homeMonthStart.nonWorkingDays)
                }
            UpcomingTransactionAction.SKIP ->
                mutate(R.string.navigation_skipping_next_date) { repository.skipScheduleNextDate(id) }
            UpcomingTransactionAction.COMPLETE ->
                mutate(R.string.navigation_completing_schedule) { repository.setScheduleCompleted(id, true) }
        }
    }

    // labelRes is a runtime @StringRes parameter (see [mutate]).
    @SuppressLint("LocalContextGetResourceValueCall")
    fun mutateWithImpactCue(@StringRes labelRes: Int, categories: Set<String>, onChanged: () -> Unit = {}, action: () -> Boolean) { mutations.mutateWithImpactCue(labelRes, categories, onChanged, action) }

    fun refreshTransactions() {
        if (transactionsRefreshing) return
        transactionsRefreshing = true
        coroutineScope.launch {
            try {
                val linkedAccount = registerAccount?.takeIf { it.bankSyncSource != null }
                if (linkedAccount != null) {
                    val bankResult = repository.withBackgroundOperation { repository.syncBanks(linkedAccount.id) }
                    snackbarHostState.showSnackbar(bankResult.summary)
                }
                when (withContext(Dispatchers.IO) {
                    ActualSyncRunner.run(appContext, trigger = SYNC_TRIGGER_PULL_REFRESH)
                }) {
                    is SyncRunResult.Success -> Unit
                    SyncRunResult.NotConfigured -> dataVersion += 1
                    SyncRunResult.EncryptionKeyUnavailable -> {
                        errorMessage = navStrings.unlockBudgetBeforeSync
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                DiagnosticsLog.actionFailed("Pull to refresh", error)
                errorMessage = error.message?.takeIf(String::isNotBlank)
                    ?: navStrings.syncFailed
            } finally {
                transactionsRefreshing = false
            }
        }
    }

    fun refreshBudget() {
        if (budgetRefreshing) return
        budgetRefreshing = true
        coroutineScope.launch {
            try {
                when (withContext(Dispatchers.IO) {
                    ActualSyncRunner.run(appContext, trigger = SYNC_TRIGGER_PULL_REFRESH)
                }) {
                    is SyncRunResult.Success -> Unit
                    SyncRunResult.NotConfigured -> dataVersion += 1
                    SyncRunResult.EncryptionKeyUnavailable -> {
                        errorMessage = navStrings.unlockBudgetBeforeSync
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                DiagnosticsLog.actionFailed("Pull to refresh", error)
                errorMessage = error.message?.takeIf(String::isNotBlank)
                    ?: navStrings.syncFailed
            } finally {
                budgetRefreshing = false
            }
        }
    }

    fun refreshAccounts() {
        if (accountsRefreshing) return
        accountsRefreshing = true
        coroutineScope.launch {
            try {
                if (accounts.any { it.bankSyncSource != null }) {
                    val bankResult = repository.withBackgroundOperation { repository.syncBanks() }
                    // One account with new rows can be opened from the message (#1066).
                    val viewAccount = bankResult.added.keys.singleOrNull()?.let { id -> accounts.firstOrNull { it.id == id } }
                    launch {
                        val action = snackbarHostState.showSnackbar(
                            bankResult.summary,
                            actionLabel = viewAccount?.let { navStrings.view },
                            duration = if (viewAccount != null) SnackbarDuration.Long else SnackbarDuration.Short,
                        )
                        if (action == SnackbarResult.ActionPerformed && viewAccount != null) {
                            selectRegister(viewAccount.name, viewAccount.id); transactionCategory = null; transactionMonth = null
                            transactionSearch = ""
                            destination = MainDestination.Accounts; detail = DetailDestination.Transactions
                        }
                    }
                }
                when (withContext(Dispatchers.IO) {
                    ActualSyncRunner.run(appContext, trigger = SYNC_TRIGGER_PULL_REFRESH)
                }) {
                    is SyncRunResult.Success -> Unit
                    SyncRunResult.NotConfigured -> dataVersion += 1
                    SyncRunResult.EncryptionKeyUnavailable -> {
                        errorMessage = navStrings.unlockBudgetBeforeSync
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                DiagnosticsLog.actionFailed("Pull to refresh", error)
                errorMessage = error.message?.takeIf(String::isNotBlank)
                    ?: navStrings.syncFailed
            } finally {
                accountsRefreshing = false
            }
        }
    }

    val bankSyncActions = bankSyncNavigationActions(
        context, repository, coroutineScope, bankSyncProviderState, mutationFeedback,
        snackbarHostState, navStrings,
        onMutate = { label, onChanged, action -> mutate(label, onChanged, action) },
    )
    val enableBankingFlow = bankSyncActions.enableBankingFlow
    fun saveEnableBankingCredentials(applicationId: String, secretKey: String) { bankSyncActions.saveEnableBankingCredentials(applicationId, secretKey) }
    fun savePluggyAiCredentials(clientId: String, clientSecret: String, itemIds: String, perBudget: Boolean) { bankSyncActions.savePluggyAiCredentials(clientId, clientSecret, itemIds, perBudget) }
    fun saveAkahuCredentials(userToken: String, appToken: String) { bankSyncActions.saveAkahuCredentials(userToken, appToken) }
    fun discoverPluggyAiAccounts() { bankSyncActions.discoverPluggyAiAccounts() }
    fun discoverAkahuAccounts() { bankSyncActions.discoverAkahuAccounts() }
    fun saveSimpleFinToken(token: String) { bankSyncActions.saveSimpleFinToken(token) }
    fun saveGoCardlessCredentials(secretId: String, secretKey: String) { bankSyncActions.saveGoCardlessCredentials(secretId, secretKey) }
    fun discoverSimpleFinAccounts() { bankSyncActions.discoverSimpleFinAccounts() }
    fun loadGoCardlessInstitutions(country: String) { bankSyncActions.loadGoCardlessInstitutions(country) }
    fun startGoCardlessAuthorization(institutionId: String) { bankSyncActions.startGoCardlessAuthorization(institutionId) }
    fun checkGoCardlessAccounts() { bankSyncActions.checkGoCardlessAccounts() }
    fun linkBankAccount(discovered: com.azimulkabir.actua.ui.banksync.DiscoveredBankAccount, account: Account, source: String) { bankSyncActions.linkBankAccount(discovered, account, source) }
    fun createAndLinkBankAccount(discovered: com.azimulkabir.actua.ui.banksync.DiscoveredBankAccount, name: String, offBudget: Boolean, source: String) { bankSyncActions.createAndLinkBankAccount(discovered, name, offBudget, source) }
    fun unlinkBankAccount(account: Account) { bankSyncActions.unlinkBankAccount(account) }

    // Same contract as [mutate], but the (disk I/O) mutation runs off the main thread and
    // [onChanged] fires afterwards on the main thread once the local write has durably
    // completed. Use this for mutations on interaction-critical paths (e.g. dismissing an
    // editor) so local DB work never blocks the UI thread. labelRes is a runtime @StringRes
    // parameter (see [mutate]).
    @SuppressLint("LocalContextGetResourceValueCall")
    fun mutateAsync(@StringRes labelRes: Int, action: () -> Boolean, onChanged: () -> Unit) { mutations.mutateAsync(labelRes, action, onChanged) }

    /** Like [mutateAsync], but also shows [transactionImpactCues] for every budget category [categories] touches. */
    // labelRes is a runtime @StringRes parameter (see [mutate]).
    @SuppressLint("LocalContextGetResourceValueCall")
    fun mutateAsyncWithImpactCue(@StringRes labelRes: Int, categories: Set<String>, action: () -> Boolean, onChanged: () -> Unit) { mutations.mutateAsyncWithImpactCue(labelRes, categories, action, onChanged) }

    fun returnFromScheduleRule() {
        scheduleNavigationState.returnFromRule { detail = it }
    }

    fun returnFromEditSchedule() {
        scheduleNavigationState.returnFromEditor(destination, { destination = it }, { detail = it })
    }

    /** Opens only the selected account, including when two Pluggy profiles use the same label. */
    fun openAccount(account: Account) {
        val panel = account.takeIf(::hasBankPanel)
        selectRegister(account.name, account.id, panel?.id)
        transactionCategory = null; transactionMonth = null; transactionSearch = ""
        detail = if (panel != null) DetailDestination.BankPanel else DetailDestination.Transactions
    }

    fun openRegisterAccount(account: Account) {
        selectRegister(account.name, account.id)
        transactionCategory = null; transactionMonth = null; transactionSearch = ""
        detail = DetailDestination.Transactions
    }

    // Older entry points still carry a display name. An ambiguous one opens the picker.
    fun openNamedAccount(name: String, registerOnly: Boolean = false) {
        val account = resolveRegisterAccount(accounts, null, name)
        if (account == null) {
            selectRegister(null)
            destination = MainDestination.Accounts
            detail = DetailDestination.Main
        } else if (registerOnly) openRegisterAccount(account) else openAccount(account)
    }

    /** A panel can open a sibling account within its verified scope: keep the explicit origin. */
    fun returnToBankPanel(): Boolean {
        val panelId = bankPanelAccountId ?: return false
        if (accounts.none { it.id == panelId && hasBankPanel(it) }) {
            bankPanelAccountId = null
            return false
        }
        detail = DetailDestination.BankPanel
        return true
    }

    fun openAddTransaction() {
        addOrigin = destination
        editingTransaction = null
        newTransactionType = com.azimulkabir.actua.model.Type.EXPENSE
        editorReturnsToTransactions = false
        editorReturnsToCategory = false
        detail = DetailDestination.EditTransaction
    }

    fun openAddTransactionForAccount() {
        editingTransaction = null
        newTransactionType = com.azimulkabir.actua.model.Type.EXPENSE
        editorReturnsToTransactions = true
        editorReturnsToCategory = false
        detail = DetailDestination.EditTransaction
    }

    fun openAddTransactionForCategory() {
        editorReturnCategory = activeBudgetCategory
        transactionCategory = activeBudgetCategory?.let { findCategory(budgetGroups, it)?.second?.name } ?: activeBudgetCategory
        editingTransaction = null
        newTransactionType = com.azimulkabir.actua.model.Type.EXPENSE
        editorReturnsToTransactions = false
        editorReturnsToCategory = true
        detail = DetailDestination.EditTransaction
    }

    // A Budget row swipe: the category is filled in, and leaving the editor returns to the list, not to a category.
    fun openAddTransactionFromBudgetRow(category: BudgetCategory) {
        addOrigin = MainDestination.Budget
        transactionCategory = categoryChoices.labelOf(category.id, category.name)
        editorReturnCategory = RETURN_TO_BUDGET_LIST
        editingTransaction = null
        newTransactionType = com.azimulkabir.actua.model.Type.EXPENSE
        editorReturnsToTransactions = false
        editorReturnsToCategory = true
        detail = DetailDestination.EditTransaction
    }

    val fabScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (kotlin.math.abs(available.y) > 2f) greetingScrollCount += 1
                tabBarScroll.onScroll(available.y)
                return Offset.Zero
            }
        }
    }

    // Every tab or screen change starts with the bar showing.
    LaunchedEffect(destination, detail) { tabBarScroll.show() }

    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            errorMessage = null
        }
    }

    LaunchedEffect(syncStatusGeneration) {
        syncStatus = syncStatusStore.read()
    }

    LaunchedEffect(syncDataGeneration) {
        if (syncDataGeneration > 0) dataVersion += 1
    }

    LaunchedEffect(budgetReplacementCompleted, repositoryLoading) {
        if (budgetReplacementCompleted && !repositoryLoading) {
            // repositoryVersion has already rebuilt the repository and all screen projections.
            // Keep the blocker through the first frame that can display those new values.
            withFrameNanos { }
            budgetReplacementInProgress = false
            budgetReplacementCompleted = false
        }
    }

    LaunchedEffect(destination) {
        if (tabSwitchJob?.isActive != true) selectedTab = destination
    }

    LaunchedEffect(detail) {
        // Otherwise a later plain visit to Reports (bottom tab, Manage) would replay this stale
        // request and force the view back to whatever favorite was last opened from Home.
        if (detail != DetailDestination.Reports) {
            requestedReportPageId = null
            requestedReportPageRequest = 0
        }
    }

    LaunchedEffect(destination, detail, dataVersion, repository, homeMonthStart) {
        repository.reportMonthStart = homeMonthStart
        val needsReportSnapshot = detail == DetailDestination.Reports ||
            (detail == DetailDestination.Main && destination in setOf(MainDestination.Home, MainDestination.Reports))
        if (needsReportSnapshot && (reportSnapshotVersion != dataVersion || reportSnapshotMonthStart != homeMonthStart)) {
            try {
                val loaded = repository.withBackgroundOperation { repository.reports(dataVersion) }
                reportSnapshot = loaded
                reportSnapshotVersion = dataVersion
                reportSnapshotMonthStart = homeMonthStart
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                DiagnosticsLog.actionFailed("Loading reports", e)
                errorMessage = navStrings.reportsLoadFailedFormat.format(e.localizedMessage)
            }
        }
    }

    /**
     * Optional "Sync banks when opening the app" (#1763): once the budget file has synced, downloads
     * bank transactions for linked accounts not synced within [BankSyncOnOpen.COOLDOWN_MILLIS].
     * Quiet unless rows changed or a bank reported a problem; failures never interrupt app open.
     */
    suspend fun syncBanksOnOpen() {
        if (!BankSyncOnOpenPreferences(appContext).enabled) return
        try {
            val result = withContext(Dispatchers.IO) {
                val due = repository.bankSyncDueAccountIds()
                if (due.isEmpty()) null
                else repository.withBackgroundOperation { repository.syncBanks(onlyAccountIds = due, trigger = com.azimulkabir.actua.data.bank.institution.SyncTrigger.APP_OPEN) }
            } ?: return
            val changed = result.imported + result.matched + result.updated > 0
            if (changed) {
                dataVersion += 1
                withContext(Dispatchers.IO) {
                    ActualSyncRunner.run(appContext, trigger = SYNC_TRIGGER_AFTER_CHANGE)
                }
            }
            if (changed || result.problems.isNotEmpty()) {
                val viewAccount = result.added.keys.singleOrNull()?.let { id -> accounts.firstOrNull { it.id == id } }
                coroutineScope.launch {
                    val action = snackbarHostState.showSnackbar(
                        result.summary,
                        actionLabel = viewAccount?.let { navStrings.view },
                        duration = if (viewAccount != null) SnackbarDuration.Long else SnackbarDuration.Short,
                    )
                    if (action == SnackbarResult.ActionPerformed && viewAccount != null) {
                        selectRegister(viewAccount.name, viewAccount.id); transactionCategory = null; transactionMonth = null
                        transactionSearch = ""
                        destination = MainDestination.Accounts; detail = DetailDestination.Transactions
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            DiagnosticsLog.actionFailed("Bank sync on open", error)
        }
    }

    LaunchedEffect(foregroundGeneration) {
        if (!shouldRequestForegroundSync(foregroundGeneration)) return@LaunchedEffect
        val result = try {
            withContext(Dispatchers.IO) {
                ActualSyncRunner.run(context, allowRecentSuccess = true, trigger = "App open")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // This automatic app-open sync is opportunistic: a cold launch can race the
            // network coming up (e.g. via a launcher shortcut straight into the editor),
            // and ActualSyncRunner.run already records the failure in SyncStatusStore for
            // the Connection screen. Surfacing every transient failure here as a Snackbar
            // would alarm the user over something that resolves on the next sync attempt.
            null
        }
        when (result) {
            is SyncRunResult.Success -> {
                // Reminder planning opens the selected budget and widget discovery crosses
                // Binder; the successful sync has already refreshed visible data, so defer
                // this non-critical maintenance work from the main thread.
                withContext(Dispatchers.IO) {
                    CreditCardDueNotificationScheduler.refresh(appContext)
                    WidgetUpdater.requestAll(appContext)
                }
                syncBanksOnOpen()
            }
            // A local budget has no Actual server; Pluggy can still sync from the device.
            SyncRunResult.NotConfigured -> syncBanksOnOpen()
            SyncRunResult.EncryptionKeyUnavailable -> {
                errorMessage = navStrings.unlockBeforeSyncing
            }
            null -> Unit
        }
    }

    fun openSharedReceipt(uri: Uri) {
        destination = MainDestination.Transactions
        addOrigin = MainDestination.Transactions
        editingTransaction = null
        transactionPrefill = null
        editorReturnsToTransactions = false
        editorReturnsToCategory = false
        newTransactionType = com.azimulkabir.actua.model.Type.EXPENSE
        sharedReceiptImage = uri
        detail = DetailDestination.EditTransaction
    }

    LaunchedEffect(launchRequest?.nonce) {
        val request = launchRequest ?: return@LaunchedEffect
        sharedImageChoice = null
        if (!repository.isUsingActualBudget) {
            destination = MainDestination.Manage
            detail = DetailDestination.Connection
            // The Quick Settings tile, widget and shortcut land here with no budget open: say why (#1362).
            if (request.action in AddTransactionActions || request.action == SHARED_RECEIPT_IMAGE_ACTION) {
                errorMessage = openBudgetToAddMessage
            }
            onLaunchRequestConsumed()
            return@LaunchedEffect
        }
        when (request.action) {
            SHARED_IMPORT_ACTION -> {
                sharedImportText = request.target
                destination = MainDestination.Manage
                detail = DetailDestination.ImportTransactions
            }
            SHARED_IMPORT_FILE_ACTION -> {
                sharedImportFile = request.target?.let(Uri::parse)
                destination = MainDestination.Manage
                detail = DetailDestination.ImportTransactions
            }
            CapturedTransactionNotifications.ACTION_REVIEW -> {
                destination = MainDestination.Accounts
                openCapturedReview()
            }
            BankAuthReturn.ACTION -> {
                // The bank's page reopened the app: carry on where linking was started. The "Check accounts" button
                // stays as the fallback when there is nothing pending (or the app was restarted meanwhile).
                if (goCardlessRequisitionId != null) bankSyncActions.checkGoCardlessAccounts()
            }
            CapturedTransactionNotifications.ACTION_VIEW_TRANSACTIONS -> {
                destination = MainDestination.Accounts
                selectRegister(null)
                transactionCategory = null
                transactionMonth = null
                transactionSearch = ""
                transactionsReturnCategory = null
                transactionStatusFilter = TransactionStatusFilter.ALL
                registerLaunchNonce = request.nonce
                detail = DetailDestination.Transactions
            }
            DeepLink.ACTION -> when (val link = DeepLink.parse(request.target)) {
                DeepLink.Target.Uncategorized -> {
                    destination = MainDestination.Accounts
                    selectRegister(null)
                    transactionCategory = null
                    transactionMonth = null
                    transactionSearch = ""
                    transactionsReturnCategory = null
                    transactionStatusFilter = TransactionStatusFilter.UNCATEGORIZED
                    registerLaunchNonce = request.nonce
                    detail = DetailDestination.Transactions
                }
                is DeepLink.Target.Tag -> {
                    // An unknown tag changes nothing, so a link that finds no match never replaces what is open.
                    val stored = withContext(Dispatchers.IO) {
                        runCatching { ActiveTagRepository(appContext).tags().map { it.tag } }.getOrDefault(emptyList())
                    }
                    DeepLink.resolveTag(link.name, stored)?.let { tag ->
                        destination = MainDestination.Manage
                        detail = DetailDestination.Main
                        openTagRequest = tag
                    }
                }
                null -> Unit
            }
            WidgetActions.BUDGET -> {
                destination = MainDestination.Budget
                detail = DetailDestination.Main
            }
            WidgetActions.CATEGORY -> {
                destination = MainDestination.Budget
                activeBudgetCategory = null
                reopenBudgetCategory = request.target
                detail = DetailDestination.Main
            }
            WidgetActions.ACCOUNTS -> {
                destination = MainDestination.Accounts
                selectRegister(request.target)
                transactionCategory = null; transactionMonth = null; transactionSearch = ""
                detail = if (request.target == null) DetailDestination.Main else DetailDestination.Transactions
            }
            CreditCardDueLaunch.ACTION -> {
                // A card deleted since the reminder was posted opens the Accounts list instead.
                destination = MainDestination.Accounts
                // Root lists may still be loading on a cold start. Keep the ID.
                selectRegister(null, request.target)
                transactionCategory = null; transactionMonth = null; transactionSearch = ""
                detail = if (request.target == null) DetailDestination.Main else DetailDestination.Transactions
            }
            ScheduleReminderLaunch.ACTION -> {
                // A schedule deleted (or in another budget) since the reminder opens the schedule list.
                val scheduleId = ScheduleReminderLaunch.scheduleId(schedules, request.target)
                destination = MainDestination.Manage
                if (scheduleId == null) {
                    detail = DetailDestination.Schedules
                } else {
                    editingScheduleId = scheduleId
                    scheduleReturnsToBills = false
                    scheduleReturnsToTransactions = false
                    scheduleReturnsToTransactionsTab = false
                    detail = DetailDestination.EditSchedule
                }
            }
            WidgetActions.SEARCH -> {
                destination = MainDestination.Transactions
                detail = DetailDestination.Search
            }
            WidgetActions.SCHEDULES -> {
                destination = MainDestination.Manage
                detail = DetailDestination.Schedules
            }
            WidgetActions.REPORTS -> {
                destination = MainDestination.Reports
                detail = DetailDestination.Main
            }
            SHARED_RECEIPT_IMAGE_ACTION -> {
                val uri = request.target?.let(Uri::parse)
                if (uri != null) {
                    val offerStatement = CredentialStore(context).receiptAiEnabled && withContext(Dispatchers.IO) {
                        val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                        StatementFormatDetector.isStatementImageMime(mimeType) ||
                            mimeType in listOf(null, "application/octet-stream", "image/*")
                    }
                    if (offerStatement) sharedImageChoice = uri else openSharedReceipt(uri)
                }
            }
            WidgetActions.ADD_EXPENSE, WidgetActions.ADD_INCOME, WidgetActions.ADD_TRANSFER -> {
                destination = MainDestination.Transactions
                addOrigin = MainDestination.Transactions
                editingTransaction = null
                editorReturnsToTransactions = false
                editorReturnsToCategory = false
                newTransactionType = when (request.action) {
                    WidgetActions.ADD_INCOME -> com.azimulkabir.actua.model.Type.INCOME
                    WidgetActions.ADD_TRANSFER -> com.azimulkabir.actua.model.Type.TRANSFER
                    else -> com.azimulkabir.actua.model.Type.EXPENSE
                }
                detail = DetailDestination.EditTransaction
            }
        }
        onLaunchRequestConsumed()
    }

    sharedImageChoice?.let { uri ->
        AlertDialog(
            onDismissRequest = { sharedImageChoice = null },
            title = { Text(stringResource(R.string.import_ai_shared_image_title)) },
            confirmButton = {
                TextButton(onClick = {
                    sharedImageChoice = null
                    openSharedReceipt(uri)
                }) { Text(stringResource(R.string.scan_receipt_title)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    sharedImageChoice = null
                    sharedImportFile = uri
                    destination = MainDestination.Manage
                    detail = DetailDestination.ImportTransactions
                }) { Text(stringResource(R.string.import_ai_shared_image_statement)) }
            },
        )
    }

    // Tabs can be hidden/reordered, so the exit tab for the back gesture follows the
    // user's configured start page rather than being hardcoded to Home.
    val backGestureHomeDestination = visibleMainDestinations.firstOrNull { it.label == startPage }
        ?: visibleMainDestinations.firstOrNull()
        ?: MainDestination.Accounts

    // Back from the other side of a transfer returns to the register it came from, at the row it left.
    val returnFromTransferPartner: () -> Boolean = {
        val origin = transferOrigin
        if (origin == null) false else {
            transferOrigin = null
            selectRegister(origin.account, origin.accountId, origin.panelId)
            transactionCategory = origin.category
            transactionMonth = origin.month
            transferFocusId = origin.transactionId
            registerLaunchNonce += 1
            true
        }
    }
    // Leaving the register any other way forgets the transfer trail.
    LaunchedEffect(detail) {
        if (detail != DetailDestination.Transactions && detail != DetailDestination.EditTransaction) {
            transferOrigin = null
            transferFocusId = null
        }
    }
    // The on-screen arrow and the back gesture both leave these screens through here, so they can't disagree.
    val leaveEditor: () -> Unit = {
        transactionPrefill = null
        if (editorReturnsToCategory) {
            reopenBudgetCategory = editorReturnCategory ?: transactionCategory
            editorReturnCategory = null
            destination = MainDestination.Budget
        }
        if (editorReturnsToReports) {
            destination = MainDestination.Reports
        }
        detail = when {
            editorReturnsToStatementDetail -> DetailDestination.CreditCardStatementDetail
            editorReturnsToTransactions -> DetailDestination.Transactions
            editorReturnsToReports -> editorReturnsToReportsDetail ?: DetailDestination.Main
            else -> DetailDestination.Main
        }
        editingTransaction = null
        if (!editorReturnsToTransactions && !editorReturnsToCategory && !editorReturnsToStatementDetail && !editorReturnsToReports) destination = addOrigin
        editorReturnsToCategory = false
        editorReturnsToStatementDetail = false
        editorReturnsToReports = false
        editorReturnsToReportsDetail = null
    }
    val leaveCreditCards: () -> Unit = {
        detail = if (creditCardsReturnToBills && destination != MainDestination.Bills) DetailDestination.BillsCalendar else DetailDestination.Main
        creditCardsReturnToBills = false
    }

    fun openReviewBudget(month: String, origin: DetailDestination) {
        // Only an actual Budget month is a valid destination: never silently open an adjacent month.
        val period = java.time.YearMonth.parse(month)
        if (budgetMonthRange == null || period !in budgetMonthRange) {
            errorMessage = context.getString(R.string.home_open_budget) + ": " + context.getString(R.string.panel_state_unavailable)
            return
        }
        previousBudgetMonth = budgetMonth
        budgetReviewOriginTab = destination
        budgetReviewOriginDetail = origin
        activeBudgetCategory = null
        reopenBudgetCategory = null
        budgetMonth = month
        destination = MainDestination.Budget
        detail = DetailDestination.Main
    }
    fun leaveBankReview() {
        val account = bankPanelAccountId?.takeIf { it == bankReviewOwner }
        bankReviewFocus = null
        if (account != null && accounts.any { it.id == account && hasBankPanel(it) }) detail = DetailDestination.BankPanel
        else { selectRegister(null); destination = MainDestination.Accounts; detail = DetailDestination.Main }
    }
    val inBudgetCategory = detail == DetailDestination.Main &&
        destination == MainDestination.Budget && activeBudgetCategory != null
    BackHandler(enabled = !inBudgetCategory && (detail != DetailDestination.Main || destination != backGestureHomeDestination || budgetReviewOriginTab != null)) {
        when {
            detail == DetailDestination.MonthlyClose -> detail = closeParent()
            detail == DetailDestination.MonthlyCloseCategories -> detail = DetailDestination.MonthlyClose
            detail == DetailDestination.BankReviewCalendar -> leaveBankReview()
            detail == DetailDestination.BillsCalendar && closeBillsOriginTab == destination -> {
                closeBillsOriginTab = null
                detail = DetailDestination.MonthlyClose
            }
            detail == DetailDestination.Main && destination == MainDestination.Budget && budgetReviewOriginTab != null -> {
                destination = budgetReviewOriginTab ?: backGestureHomeDestination
                detail = budgetReviewOriginDetail
                previousBudgetMonth?.let { budgetMonth = it }
                budgetReviewOriginTab = null
                previousBudgetMonth = null
            }
            detail == DetailDestination.EditTransaction -> leaveEditor()
            detail == DetailDestination.CreditCards -> leaveCreditCards()
            detail == DetailDestination.Rules && scheduleRuleId != null -> returnFromScheduleRule()
            detail == DetailDestination.Rules && rulesPayeeFilter != null -> {
                rulesPayeeFilter = null
                detail = DetailDestination.ManagePayees
            }
            detail == DetailDestination.BillsCalendar && billsCalendarReturnsToSchedules -> {
                billsCalendarReturnsToSchedules = false
                detail = DetailDestination.Schedules
            }
            detail == DetailDestination.CreditCardStatementDetail -> {
                detail = DetailDestination.CreditCardStatements
            }
            detail == DetailDestination.CreditCardStatements -> {
                detail = if (statementsReturnToTransactions) DetailDestination.Transactions else DetailDestination.CreditCards
                statementsReturnToTransactions = false
            }
            detail == DetailDestination.ReviewCaptured -> returnFromCapturedReview()
            detail == DetailDestination.CustomizeHome -> {
                detail = DetailDestination.Main
            }
            detail == DetailDestination.CustomizeTabBar -> {
                detail = DetailDestination.Main
            }
            detail == DetailDestination.BudgetAutomation -> {
                reopenBudgetCategory = editingAutomationCategory
                editingAutomationCategory = null
                detail = DetailDestination.Main
            }
            detail == DetailDestination.Search && searchReturnsToReports -> {
                searchReturnsToReports = false
                detail = DetailDestination.Reports
            }
            detail == DetailDestination.Transactions && returnFromTransferPartner() -> Unit
            detail == DetailDestination.Transactions && returnToBankPanel() -> Unit
            detail == DetailDestination.BankPanel -> { bankPanelAccountId = null; detail = DetailDestination.Main }
            detail == DetailDestination.BankDiagnostics -> {
                detail = if (bankPanelAccountId != null) DetailDestination.BankPanel else DetailDestination.BankSync
            }
            detail != DetailDestination.Main -> {
                if (detail == DetailDestination.Transactions && transactionsReturnCategory != null) {
                    reopenBudgetCategory = transactionsReturnCategory
                    transactionsReturnCategory = null
                    destination = MainDestination.Budget
                }
                detail = DetailDestination.Main
                editingTransaction = null
            }
            else -> destination = backGestureHomeDestination
        }
    }


    val onMainTab = detail == DetailDestination.Main && destination in setOf(
        MainDestination.Home,
        MainDestination.Budget,
        MainDestination.Accounts,
        MainDestination.Transactions,
        MainDestination.Reports,
    )
    val inAccount = detail == DetailDestination.Transactions && registerAccount?.closed == false
    // When the configured tab bar includes the "+ Add" pseudo-tab, it replaces the floating
    // Transaction button entirely (see Slice 3, #481): no FAB on any screen, and the bottom
    // scroll padding each screen otherwise reserves to clear the FAB collapses to zero.
    val showAddTab = TabItem.ADD in tabBarLayout.visibleTabs
    // Reports is for reading, so it has no floating Transaction button and reserves no space for one.
    val hasFab = repository.isUsingActualBudget && !reconcileOpen &&
        ((onMainTab && destination != MainDestination.Reports) || inAccount) && !showAddTab

    // A local budget that couldn't be opened is kept on disk; the banner offers recovery (#1509).
    val unopenedBudget = repository.unopenedBudgets.firstOrNull()
    var unopenedBudgetDialog by remember(repositoryVersion) { mutableStateOf<BudgetMetadata?>(null) }
    val reopenAfterRecovery: (BudgetMetadata, Boolean) -> Unit = { budget, selectBudget ->
        repository.close()
        if (selectBudget) {
            ActiveBudgetStore(context).budgetId = budget.id
            // Account, category and month filters hold ids from the previous budget.
            selectRegister(null)
            transactionCategory = null
            transactionMonth = null
            transactionSearch = ""
        }
        repositoryVersion += 1
        WidgetUpdater.requestAll(context)
        ActualSyncScheduler.scheduleMutation(context)
    }

    Box(modifier = modifier.fillMaxSize()) {
    unopenedBudgetDialog?.let { budget ->
        UnopenedBudgetRecoveryDialog(
            budget = budget,
            onDismiss = { unopenedBudgetDialog = null },
            onReopen = { selectBudget -> reopenAfterRecovery(budget, selectBudget) },
            onMessage = { message -> coroutineScope.launch { snackbarHostState.showSnackbar(message) } },
        )
    }
    val tabBarBackdrop = rememberTabBarBackdrop()
    // A setting (on by default): with the blur off nothing records the content for it, so it costs nothing per frame.
    val onboarding = detail == DetailDestination.Main && !repository.isUsingActualBudget && destination != MainDestination.Manage
    val regularTabBar = tabBarScroll.useRegularBar
    val blurTabBar = !onboarding && !regularTabBar && tabBarScroll.blur && BackdropBlurSupported
    // Left and right are physical, so the position flips with the layout direction.
    val fabAtStart = tabBarScroll.buttonOnLeft == (LocalLayoutDirection.current == LayoutDirection.Ltr)
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        floatingActionButtonPosition = if (fabAtStart) FabPosition.Start else FabPosition.End,
        snackbarHost = { ActuaSnackbarHost(snackbarHostState) },
        topBar = {
            if (shouldShowSessionExpiredBanner(sessionExpired, repository.isServerBacked, detail)) {
                SessionExpiredBanner(onSignIn = { detail = DetailDestination.Connection })
            } else if (unopenedBudget != null) {
                UnopenedBudgetBanner(
                    budgetName = unopenedBudget.budgetName ?: unopenedBudget.id,
                    onOpen = { unopenedBudgetDialog = unopenedBudget },
                )
            } else if (shouldShowSyncBanner(syncStatus) && repository.isUsingActualBudget) {
                SyncStatusBanner()
            } else {
                // Supporter extra: a slim once-a-day hello on the start page, part of the content, never an overlay.
                val greetingStart = backGestureHomeDestination ?: visibleMainDestinations.firstOrNull()
                GreetingStrip(
                    eligible = greeting.show && greetingEnabled && repository.isUsingActualBudget &&
                        detail == DetailDestination.Main && destination == greetingStart &&
                        destination != MainDestination.Home && unopenedBudgetDialog == null && !budgetReplacementInProgress,
                    figures = greeting.figures,
                    nickname = greetingNickname,
                    budgetId = activeBudgetId,
                    scrollCount = greetingScrollCount,
                    onOpenHome = { destination = MainDestination.Home },
                )
            }
        },
        floatingActionButton = {
            if (hasFab) {
                TransactionFab(
                    onClick = when {
                        inBudgetCategory -> ::openAddTransactionForCategory
                        inAccount -> ::openAddTransactionForAccount
                        else -> ::openAddTransaction
                    },
                    contentDescription = stringResource(R.string.transaction_add),
                    backdrop = tabBarBackdrop.takeIf { blurTabBar },
                    modifier = Modifier.testTag("transactionFab"),
                )
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = !onboarding && tabBarScroll.visible && detail != DetailDestination.EditTransaction,
                enter = slideInVertically { it } + expandVertically(),
                // Opening the editor covers the screen, so the bar goes at once instead of sliding down behind it.
                exit = if (detail == DetailDestination.EditTransaction) ExitTransition.None
                else slideOutVertically { it } + shrinkVertically(),
            ) { BottomTabBar(
                regular = regularTabBar,
                showLabels = showBottomNavigationLabels,
                backdrop = tabBarBackdrop.takeIf { blurTabBar },
            ) {
                tabBarLayout.visibleTabs.forEach { tabItem ->
                    if (tabItem == TabItem.ADD) {
                        BottomTabBarItem(
                            regular = regularTabBar,
                            selected = false,
                            onClick = {
                                if (inAccount) openAddTransactionForAccount() else openAddTransaction()
                            },
                            icon = {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ) {
                                    Icon(
                                        Icons.Outlined.Add,
                                        contentDescription = stringResource(tabItem.labelRes()),
                                        modifier = Modifier.padding(6.dp).size(28.dp),
                                    )
                                }
                            },
                            // Just the big +, with no text even when tab labels are on; its content
                            // description above stays the accessibility name.
                            label = null,
                            framed = false,
                        )
                        return@forEach
                    }
                    val item = tabItem.toMainDestination() ?: return@forEach
                    BottomTabBarItem(
                        regular = regularTabBar,
                        selected = selectedTab == item,
                        onClick = {
                            // Explicitly selecting a tab finishes cross-tab Budget review; do not resurrect an old flow.
                            budgetReviewOriginTab = null
                            previousBudgetMonth = null
                            if (item == destination) closeBillsOriginTab = null
                            if (item != MainDestination.Manage && !repository.isUsingActualBudget) {
                                tabSwitchJob?.cancel()
                                selectedTab = MainDestination.Manage
                                destination = MainDestination.Manage
                                detail = DetailDestination.Connection
                                return@BottomTabBarItem
                            }
                            if (item == destination) {
                                tabSwitchJob?.cancel()
                                selectedTab = destination
                                if (detail != DetailDestination.Main) {
                                    searchReturnsToReports = false
                                    detail = DetailDestination.Main
                                    editingTransaction = null
                                    selectRegister(null)
                                    transactionCategory = null
                                    transactionMonth = null
                                    transactionSearch = ""
                                    transactionsReturnCategory = null
                                } else {
                                    rootRequests[item] = (rootRequests[item] ?: 0) + 1
                                }
                            } else {
                                tabSwitchJob?.cancel()
                                tabSnapshots[destination] = TabSnapshot(
                                    detail = detail.takeUnless {
                                        it == DetailDestination.Search || it == DetailDestination.EditTransaction
                                    } ?: DetailDestination.Main,
                                    transactionAccount = transactionAccount,
                                    transactionAccountId = transactionAccountId,
                                    bankPanelAccountId = bankPanelAccountId,
                                    transactionCategory = transactionCategory,
                                    transactionMonth = transactionMonth,
                                    transactionSearch = transactionSearch,
                                    activeBudgetCategory = activeBudgetCategory,
                                    transactionsReturnCategory = transactionsReturnCategory,
                                    fixedReviewMonth = fixedCategoryMonth,
                                    closeBillsOrigin = closeBillsOriginTab,
                                    bankReviewOwner = bankReviewOwner,
                                    bankReviewFocus = bankReviewFocus,
                                )
                                val restored = tabSnapshots[item] ?: TabSnapshot()
                                selectedTab = item
                                tabSwitchJob = coroutineScope.launch {
                                    // Let the navigation indicator render before composing the
                                    // target. No artificial delay is introduced: this resumes on
                                    // the very next frame.
                                    withFrameNanos { }
                                    destination = item
                                    detail = restored.detail
                                    selectRegister(restored.transactionAccount, restored.transactionAccountId, restored.bankPanelAccountId)
                                    transactionCategory = restored.transactionCategory
                                    transactionMonth = restored.transactionMonth
                                    transactionSearch = restored.transactionSearch
                                    activeBudgetCategory = restored.activeBudgetCategory
                                    reopenBudgetCategory = restored.activeBudgetCategory
                                    transactionsReturnCategory = restored.transactionsReturnCategory
                                    fixedCategoryMonth = restored.fixedReviewMonth
                                    closeBillsOriginTab = restored.closeBillsOrigin
                                    bankReviewOwner = restored.bankReviewOwner
                                    bankReviewFocus = restored.bankReviewFocus
                                }
                            }
                        },
                        icon = {
                            // Waiting captures show on the Accounts tab from any tab (#1065).
                            val captures = if (item == MainDestination.Accounts) pendingCaptureCount else 0
                            if (captures > 0) {
                                BadgedBox(badge = { Badge(Modifier.clearAndSetSemantics {}) { Text(pendingCaptureBadge(captures)) } }) {
                                    Icon(
                                        item.icon,
                                        contentDescription = pluralStringResource(
                                            R.plurals.navigation_tab_captures_waiting,
                                            captures,
                                            stringResource(item.labelRes),
                                            captures,
                                        ),
                                    )
                                }
                            } else {
                                Icon(item.icon, contentDescription = stringResource(item.labelRes))
                            }
                        },
                        label = if (showBottomNavigationLabels) {
                            {
                                Text(
                                    text = stringResource(item.labelRes),
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        } else null,
                    )
                }
            } }
        },
    ) { innerPadding ->
        CompositionLocalProvider(
            LocalFloatingTabBar provides (!onboarding && !regularTabBar),
            LocalBudgetAddTransaction provides ::openAddTransactionFromBudgetRow,
            LocalScaffoldBottomInset provides innerPadding.calculateBottomPadding(),
            LocalCategoryEmojis provides if (budgetDisplay.showCategoryIcons) categoryEmojis else emptyMap(),
            LocalCategoryIconEditor provides categoryIconEditor,
            LocalAccountEmojis provides if (showAccountTypeIcons) accountEmojis else emptyMap(),
            LocalAccountIconEditor provides accountIconEditor,
        ) {
        Box(Modifier.fillMaxSize().then(if (blurTabBar) Modifier.recordsBackdrop(tabBarBackdrop, MaterialTheme.colorScheme.background) else Modifier)) {
        // Root list screens run behind the transparent area around the floating pill and clear it
        // with their own bottom padding; every other screen still ends above the bar.
        val drawsBehindTabBar = !onboarding && !regularTabBar && (detail == DetailDestination.Main || detail in DetailsBehindTabBar)
        val contentModifier = when {
            drawsBehindTabBar -> Modifier.padding(top = innerPadding.calculateTopPadding())
            regularTabBar -> Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
            else -> Modifier.padding(innerPadding)
        }
            .nestedScroll(fabScrollConnection)
        val loadReportWidgets: suspend (ReportViewFilter) -> List<ReportWidget> = remember(repository, dataVersion, homeMonthStart) {
            { view -> repository.withBackgroundOperation { repository.savedReportWidgets(view, dataVersion) } }
        }
        val loadReportWidgetForRange: suspend (String, com.azimulkabir.actua.model.ReportRange) -> ReportWidget? = remember(repository, dataVersion, homeMonthStart) {
            { widgetId, range -> repository.withBackgroundOperation { repository.reportWidgetForRange(widgetId, range, dataVersion) } }
        }
        val loadReportDashboardPeriod: suspend (String, java.time.LocalDate) -> List<ReportWidget>? = remember(repository, dataVersion, homeMonthStart) {
            { pageId, periodEnd -> repository.withBackgroundOperation { repository.reportDashboardForPeriod(pageId, periodEnd, dataVersion) } }
        }
        val loadReportTransactions: suspend (List<String>) -> List<Transaction> = remember(repository) {
            { ids -> repository.withBackgroundOperation { repository.reportTransactions(ids) } }
        }
        val loadDrillDownTransactions: suspend (DrillDownQuery) -> List<Transaction> = remember(repository) {
            { query -> repository.withBackgroundOperation { repository.drillDownTransactions(query) } }
        }
        val onEditReportTransaction: (Transaction) -> Unit = { tx ->
            editingTransaction = tx
            editorReturnsToReports = true
            editorReturnsToReportsDetail = detail
            detail = DetailDestination.EditTransaction
        }
        val onOpenReportSchedule: (String) -> Unit = { scheduleId ->
            editingScheduleId = scheduleId
            scheduleReturnsToBills = false
            scheduleReturnsToTransactions = false
            scheduleReturnsToTransactionsTab = false
            scheduleReturnsToReports = detail.name
            detail = DetailDestination.EditSchedule
        }
        val onOpenReportInTransactions: (DrillDownQuery?, ReportCategory) -> Unit = { query, segment ->
            selectRegister(null)
            transactionCategory = query?.categoryName ?: segment.name.takeUnless { it in setOf("Income", "Expenses", "Remaining", "This month", "Comparison", "Total") || it.matches(Regex("\\d{4}-\\d{2}|\\d{4}-\\d{2}-\\d{2}")) }
            transactionMonth = query?.month ?: segment.name.takeIf { it.matches(Regex("\\d{4}-\\d{2}")) }
            transactionSearch = ""
            detail = DetailDestination.Transactions
        }
        // Settings callbacks live here, not inline in the AnimatedContent lambda below, which is at the
        // JVM's 64 KB method limit.
        val settingsDecimalPlacesModeChange: (String) -> Unit = { value ->
            displayPreferences.decimalPlacesMode = value
            decimalPlacesMode = value
            WidgetUpdater.requestAll(context)
        }
        val settingsShowNotesChange: (Boolean) -> Unit = { value ->
            displayPreferences.showNotes = value
            showNotes = value
        }
        val settingsHideIncomeGroupInBudgetChange: (Boolean) -> Unit = { value ->
            displayPreferences.hideIncomeGroupInBudget = value
            hideIncomeGroupInBudget = value
        }
        val settingsBudgetTypeChange: (String) -> Unit = { newType ->
            mutate(R.string.navigation_change_budget_type) {
                repository.setBudgetType(newType)
            }
        }
        val settingsCurrencyCodeChange: (String) -> Unit = { value ->
            displayPreferences.currencyCode = value
            currencyCode = value
            WidgetUpdater.requestAll(context)
        }
        val settingsCurrencySymbolOnlyChange: (Boolean) -> Unit = { value ->
            displayPreferences.currencySymbolOnly = value
            currencySymbolOnly = value
            WidgetUpdater.requestAll(context)
        }
        val settingsCurrencySymbolPositionChange: (String) -> Unit = { value ->
            displayPreferences.currencySymbolPosition = value
            currencySymbolPosition = value
            WidgetUpdater.requestAll(context)
        }
        val settingsCurrencySymbolSpacingChange: (String) -> Unit = { value ->
            displayPreferences.currencySymbolSpacing = value
            currencySymbolSpacing = value
            WidgetUpdater.requestAll(context)
        }
        val settingsLanguageChange: (String) -> Unit = { tag ->
            val locales = if (tag.isBlank()) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(tag)
            }
            AppCompatDelegate.setApplicationLocales(locales)
            WidgetUpdater.requestAll(context)
            CreditCardDueNotificationScheduler.refreshAsync(context)
        }
        val settingsDateFormatChange: (String) -> Unit = { value ->
            displayPreferences.dateFormat = value
            dateFormat = value
        }
        val settingsNumberFormatChange: (String) -> Unit = { value ->
            displayPreferences.numberFormat = value
            numberFormat = value
            WidgetUpdater.requestAll(context)
        }
        val settingsPrivacyModeChange: (String) -> Unit = { value ->
            displayPreferences.privacyMode = value
            privacyMode = value
            WidgetUpdater.requestAll(context)
        }
        val settingsStartPageChange: (String) -> Unit = { value ->
            displayPreferences.startPage = value
            startPage = value
        }
        val settingsDefaultAccountChange: (String?) -> Unit = { value ->
            displayPreferences.defaultAccount = value
            defaultAccount = value
        }
        val settingsGroupTransactionsByDateChange: (Boolean) -> Unit = { value ->
            displayPreferences.groupTransactionsByDate = value
            groupTransactionsByDate = value
        }
        val settingsTransactionSwipeRightChange: (String) -> Unit = { value ->
            displayPreferences.transactionSwipeRight = value
            transactionSwipeRight = value
        }
        val settingsTransactionSwipeLeftChange: (String) -> Unit = { value ->
            displayPreferences.transactionSwipeLeft = value
            transactionSwipeLeft = value
        }
        val settingsShowAccountsMonthlySummaryChange: (Boolean) -> Unit = { value ->
            displayPreferences.showAccountsMonthlySummary = value
            showAccountsMonthlySummary = value
        }
        val settingsBillsCalendarClick: () -> Unit = {                        billsCalendarReturnsToSchedules = false
            detail = DetailDestination.BillsCalendar
        }
        val settingsCreditCardsClick: () -> Unit = {                        creditCardsReturnToBills = false
            detail = DetailDestination.CreditCards
        }
        val settingsBankSyncClick: () -> Unit = { detail = DetailDestination.BankSync }
        val settingsRulesClick: () -> Unit = {                        scheduleRuleId = null
            rulesPayeeFilter = null
            detail = DetailDestination.Rules
        }
        val settingsHomeClick: () -> Unit = {                        detail = DetailDestination.Main
            destination = MainDestination.Home
        }
        val settingsKeepLastTransactionDateChange: (Boolean) -> Unit = { value ->
            displayPreferences.keepLastTransactionDate = value
            keepLastTransactionDate = value
            if (!value) RememberedEntryDate.shared.reset()
        }
        val settingsConventionalAmountEntryChange: (Boolean) -> Unit = { value ->
            displayPreferences.conventionalAmountEntry = value
            conventionalAmountEntry = value
        }
        val settingsShowCurrentBalanceSummaryChange: (Boolean) -> Unit = { value ->
            displayPreferences.showCurrentBalanceSummary = value
            showCurrentBalanceSummary = value
        }
        val settingsBudgetChange: (String) -> Unit = { budgetId ->
            if (budgetId != activeBudgetId &&
                availableBudgetOptions.any { it.id == budgetId } &&
                !budgetReplacementInProgress
            ) {
                budgetReplacementInProgress = true
                budgetReplacementCompleted = false
                ActiveBudgetStore(context).budgetId = budgetId
                // Account, category and month filters hold ids from the previous budget.
                selectRegister(null)
                transactionCategory = null
                transactionMonth = null
                transactionSearch = ""
                repositoryVersion += 1
                budgetReplacementCompleted = true
                CreditCardDueNotificationScheduler.refreshAsync(context)
                WidgetUpdater.requestAll(context)
                // Catch up with the server and send any edits made before switching away.
                ActualSyncScheduler.scheduleMutation(context)
            }
        }
        AnimatedContent(
            // Keep the category key with the displayed route while the Goals screen slides out.
            targetState = Triple(detail, destination, editingAutomationCategory.takeIf { detail == DetailDestination.BudgetAutomation }),
            contentKey = { it.first to it.second },
            transitionSpec = {
                val openingDetail = initialState.first == DetailDestination.Main &&
                    targetState.first != DetailDestination.Main
                val closingDetail = initialState.first != DetailDestination.Main &&
                    targetState.first == DetailDestination.Main
                when {
                    openingDetail -> detailNavigationMotion(opening = true)
                    closingDetail -> detailNavigationMotion(opening = false)
                    else -> (fadeIn(tween(220)) + scaleIn(tween(260), initialScale = 0.985f)) togetherWith
                        (fadeOut(tween(140)) + scaleOut(tween(180), targetScale = 1.015f))
                // Detail destinations can differ radically in height. Animating their bounds
                // repeatedly measures both full-screen trees; keep the motion on layers instead.
                }.using(SizeTransform(sizeAnimationSpec = { _, _ -> snap() }, clip = false))
            },
            label = "Main navigation motion",
        ) { (shownDetail, shownDestination, shownAutomationCategory) ->
        tabStateHolder.SaveableStateProvider("${activeBudgetId.orEmpty()}:${shownDestination.name}:${shownDetail.name}") {
        when (shownDetail) {
            DetailDestination.Reports -> NavigationBranch { NavigationReportsScreen(
                onMonthlyClose = { detail = DetailDestination.MonthlyClose },
                snapshot = reportSnapshot,
                snapshotVersion = reportSnapshotVersion,
                dataVersion = dataVersion,
                hideDecimalPlaces = hideDecimalPlaces,
                modifier = contentModifier,
                favoriteBudgetId = favoriteBudgetId,
                favoritePreferences = favoritePreferences,
                favoriteReportIds = favoriteReportIds,
                onFavoriteReportChange = { id, favorite ->
                    favoritePreferences.set(favoriteBudgetId, FavoritePreferences.Type.REPORT, id, favorite)
                    favoriteReportIds = favoritePreferences.ids(favoriteBudgetId, FavoritePreferences.Type.REPORT)
                },
                loadSavedReports = loadReportWidgets,
                loadWidgetForRange = loadReportWidgetForRange,
                loadDashboardPeriod = loadReportDashboardPeriod,
                loadTransactions = loadReportTransactions,
                loadDrillDownTransactions = loadDrillDownTransactions,
                onEditTransaction = onEditReportTransaction,
                onOpenInTransactions = onOpenReportInTransactions,
                onOpenSchedule = onOpenReportSchedule,
                activeDrillDown = activeDrillDown,
                onDrillDownChange = { activeDrillDown = it },
                showReportSummary = showReportSummary,
                onShowReportSummaryChange = {
                    displayPreferences.showReportSummary = it
                    showReportSummary = it
                },
                scrollToTopRequest = 0,
                initialPageId = requestedReportPageId,
                initialPageRequest = requestedReportPageRequest,
                hasFab = hasFab,
                repository = repository,
                onMutate = { labelRes, action -> mutate(labelRes, action = action) },
                onExportReportCsv = { table, uri ->
                    exportCsvTo(uri, navStrings.reportCsvExported, navStrings.reportCsvExportFailed) {
                        ReportCsv.write(table.headers, table.rows.map { it.cells }, it)
                    }
                },
            ) }
            DetailDestination.Transactions -> NavigationBranch { key(registerLaunchNonce, transactionAccountId) { TransactionsScreen(
                focusTransactionId = transferFocusId,
                onGoToTransferPartner = { from, partner ->
                    transferOrigin = TransferOrigin(transactionAccount, transactionAccountId, bankPanelAccountId, transactionCategory, transactionMonth, from.id)
                    selectRegister(partner.account, partner.accountId)
                    transactionCategory = null
                    transactionMonth = null
                    transactionSearch = ""
                    transactionStatusFilter = TransactionStatusFilter.ALL
                    transferFocusId = partner.id
                    registerLaunchNonce += 1
                },
                accountName = registerAccount?.name ?: transactionAccount,
                registerAccountId = registerAccount?.id ?: transactionAccountId,
                allowNameOnlyRows = registerAccount != null && accounts.count { it.name == registerAccount.name } == 1,
                newTransactionIds = openAccountId?.let { newBankTransactions[it] }.orEmpty(),
                categoryName = transactionCategory,
                month = transactionMonth,
                // Account registers (one account or All accounts) get the category, amount and AI filters.
                showRefFilters = transactionCategory == null && transactionMonth == null,
                onBack = {
                    if (returnFromTransferPartner()) return@TransactionsScreen
                    if (returnToBankPanel()) return@TransactionsScreen
                    transactionsReturnCategory?.let {
                        reopenBudgetCategory = it
                        transactionsReturnCategory = null
                        destination = MainDestination.Budget
                    }
                    detail = DetailDestination.Main
                },
                onEdit = {
                    editingTransaction = it
                    editorReturnsToTransactions = true
                    detail = DetailDestination.EditTransaction
                },
                modifier = contentModifier,
                transactions = filteredTransactions,
                allTransactions = transactions,
                searchTransactions = searchTransactions,
                transactionStatusFilter = transactionStatusFilter,
                onSuggestCategories = if (transactionStatusFilter == TransactionStatusFilter.UNCATEGORIZED && !repositoryLoading) {
                    rememberCategorySuggestionAction(repository, hideDecimalPlaces) { dataVersion += 1 }
                } else null,
                onDraftRule = if (!repositoryLoading) {
                    rememberRuleDraftAction(repository) { draftRule = it; scheduleRuleId = null; rulesPayeeFilter = null; detail = DetailDestination.Rules }
                } else null,
                onTransactionStatusFilterChange = { transactionStatusFilter = it },
                hideDecimalPlaces = hideDecimalPlaces,
                conventionalAmountEntry = conventionalAmountEntry,
                swipeRightAction = TransactionSwipeAction.fromKey(transactionSwipeRight, DefaultSwipeRightAction),
                swipeLeftAction = TransactionSwipeAction.fromKey(transactionSwipeLeft, DefaultSwipeLeftAction),
                groupTransactionsByDate = groupTransactionsByDate,
                onGroupTransactionsByDateChange = {
                    displayPreferences.groupTransactionsByDate = it
                    groupTransactionsByDate = it
                },
                hideReconciledTransactions = if (transactionAccountId == null && transactionAccount == null && transactionCategory == null && transactionMonth == null) {
                    // The All Accounts list uses Actual 26.11's synced `hide-reconciled-all` preference.
                    com.azimulkabir.actua.data.budget.ActualBudgetDatabase.ALL_ACCOUNTS_VIEW_ID in hideReconciledAccountIds
                } else registerAccount
                    ?.let { it.id in hideReconciledAccountIds } == true,
                onHideReconciledTransactionsChange = { hide ->
                    val viewId = if (transactionAccountId == null && transactionAccount == null && transactionCategory == null && transactionMonth == null) {
                        com.azimulkabir.actua.data.budget.ActualBudgetDatabase.ALL_ACCOUNTS_VIEW_ID
                    } else registerAccount?.id
                    viewId?.let { id ->
                        mutate(R.string.navigation_updating_account_view) { repository.setHideReconciled(id, hide) }
                    }
                },
                onSetCleared = { transaction, cleared ->
                    mutate(R.string.navigation_updating_transaction) { repository.setTransactionCleared(transaction.id, cleared) }
                },
                onUnlockTransaction = { transaction ->
                    mutate(R.string.navigation_unlocking_transaction) { repository.unlockTransaction(transaction.id) }
                },
                onReconcileAccount = { account, onReconciled ->
                    mutate(R.string.navigation_reconciling_account, onChanged = onReconciled) { repository.reconcileAccount(account.id) }
                },
                onExportCsv = { account, uri ->
                    exportCsvTo(uri, navStrings.accountCsvExportedFormat.format(account.name)) {
                        repository.exportAccountTransactionsCsv(account.id, it)
                    }
                },
                onExportShownCsv = { ids, uri ->
                    exportCsvTo(uri, navStrings.transactionsCsvExported) { repository.exportTransactionsCsv(ids, it) }
                },
                onCreateReconciliationAdjustment = { account, difference, onCreated ->
                    mutate(R.string.navigation_creating_reconciliation_adjustment, onChanged = onCreated) {
                        repository.createReconciliationAdjustment(account.id, difference)
                    }
                },
                onDelete = { transaction ->
                    deleteTransactionsWithUndo(listOf(transaction))
                },
                onDeleteMultiple = { transactionsToDelete ->
                    deleteTransactionsWithUndo(transactionsToDelete)
                },
                onDuplicate = { transaction ->
                    val duplicate = transaction.asDuplicate().asTransferDraft()
                    mutateWithImpactCue(R.string.navigation_duplicating_transaction, budgetCategoriesOf(duplicate)) {
                        repository.saveTransaction(duplicate); true
                    }
                },
                onDuplicateMultiple = { transactionsToDuplicate ->
                    val duplicates = transactionsToDuplicate.map { it.asDuplicate().asTransferDraft() }
                    val categories = duplicates.flatMapTo(mutableSetOf()) { budgetCategoriesOf(it) }
                    mutateWithImpactCue(R.string.navigation_duplicating_transactions, categories) {
                        repository.saveTransactions(duplicates)
                        duplicates.isNotEmpty()
                    }
                },
                onLinkSchedule = { transactionsToLink, scheduleId ->
                    mutate(R.string.navigation_linking_schedule) {
                        repository.linkScheduleTransactions(scheduleId, transactionsToLink.map { it.id }) > 0
                    }
                },
                onUnlinkSchedule = { transactionsToUnlink ->
                    mutate(R.string.navigation_unlinking_schedule) {
                        repository.unlinkScheduleFromTransactions(transactionsToUnlink.map { it.id }) > 0
                    }
                },
                onViewSchedule = { scheduleId ->
                    editingScheduleId = scheduleId
                    scheduleReturnsToBills = false
                    scheduleReturnsToTransactions = true
                    scheduleReturnsToTransactionsTab = false
                    detail = DetailDestination.EditSchedule
                },
                onCreateSchedule = { transaction ->
                    SchedulePrefill.from(transaction)?.let {
                        schedulePrefill = it
                        scheduleReturnsToBills = false
                        scheduleReturnsToTransactions = true
                        scheduleReturnsToTransactionsTab = false
                        detail = DetailDestination.NewSchedule
                    }
                },
                categoryOptions = categoryChoices.labels,
                categorizeChoices = categoryChoices,
                onCategorizeMultiple = { transactionsToCategorize, category ->
                    val picked = categoryChoices.choice(category)
                    val updated = transactionsToCategorize.map {
                        it.copy(
                            category = picked?.name ?: category,
                            categoryId = picked?.id,
                            categoryIsExplicit = true,
                        ).asTransferDraft()
                    }
                    val categories = (transactionsToCategorize + updated).flatMapTo(mutableSetOf()) { budgetCategoriesOf(it) }
                    mutateWithImpactCue(R.string.navigation_categorizing_transactions, categories) {
                        repository.saveTransactions(updated)
                        updated.isNotEmpty()
                    }
                },
                accountOptions = accountChoices.labels,
                accountChoices = accountChoices,
                onMoveMultiple = { transactionsToMove, accountName ->
                    val picked = accountChoices.choice(accountName)
                    val updated = transactionsToMove.map {
                        it.copy(account = picked?.name ?: accountName, accountId = picked?.id).asTransferDraft()
                    }
                    val categories = transactionsToMove.flatMapTo(mutableSetOf()) { budgetCategoriesOf(it) }
                    mutateWithImpactCue(R.string.navigation_moving_transactions, categories) {
                        repository.saveTransactions(updated)
                        updated.isNotEmpty()
                    }
                },
                onLabelMultiple = { transactionsToLabel, tag ->
                    val updated = transactionsToLabel.mapNotNull { withTagAppended(it, tag)?.asTransferDraft() }
                    mutate(R.string.navigation_labeling_transactions) {
                        repository.saveTransactions(updated)
                        true
                    }
                },
                onMergeTransactions = { first, second ->
                    val categories = budgetCategoriesOf(first) + budgetCategoriesOf(second)
                    mutateWithImpactCue(R.string.navigation_merging_transactions, categories) {
                        repository.mergeTransactions(first.id, second.id)
                    }
                },
                onMakeTransfer = { first, second ->
                    val categories = budgetCategoriesOf(first) + budgetCategoriesOf(second)
                    mutateWithImpactCue(R.string.navigation_making_transfer, categories) {
                        repository.linkAsTransfer(first.id, second.id)
                    }
                },
                linkableSchedules = linkableSchedules,
                account = registerAccount,
                creditCard = creditCards.firstOrNull { card ->
                    card.accountId == registerAccount?.id
                },
                loan = loans.firstOrNull { loan -> loan.accountId == transactionLoanAccount?.id },
                loanTarget = rememberLoanTarget(repository, loans, transactionLoanAccount, dataVersion),
                onSnoozeLoanTarget = transactionLoanActions::snooze,
                loanFundingAccounts = accounts,
                onRecordLoanPayment = transactionLoanActions::record,
                onSaveAccountNote = { note ->
                    registerAccount?.let { account ->
                        mutate(R.string.navigation_saving_account_note) { repository.setAccountNote(account.id, note) }
                    }
                },
                onPayStatement = { remainingDueCents ->
                    registerAccount?.let { account ->
                        com.azimulkabir.actua.ui.transactions.payStatementPrefill(
                            accountChoices.labelOf(account.id, account.name), remainingDueCents,
                        )?.let { prefill ->
                            transactionPrefill = prefill
                            editingTransaction = null
                            newTransactionType = com.azimulkabir.actua.model.Type.EXPENSE
                            editorReturnsToTransactions = true
                            editorReturnsToCategory = false
                            detail = DetailDestination.EditTransaction
                        }
                    }
                },
                onViewStatements = {
                    registerAccount?.let { account ->
                        statementsAccountId = account.id
                        statementsReturnToTransactions = true
                        detail = DetailDestination.CreditCardStatements
                    }
                },
                initialSearch = transactionSearch,
                showCurrentBalanceSummary = showCurrentBalanceSummary,
                onShowCurrentBalanceSummaryChange = {
                    displayPreferences.showCurrentBalanceSummary = it
                    showCurrentBalanceSummary = it
                },
                showRunningBalance = showRunningBalance,
                onShowRunningBalanceChange = {
                    displayPreferences.showRunningBalance = it
                    showRunningBalance = it
                },
                showNotes = showNotes,
                onReconcileVisibilityChange = { reconcileOpen = it },
                isRefreshing = transactionsRefreshing,
                onRefresh = ::refreshTransactions,
                upcomingTransactions = upcomingTransactions,
                showUpcomingTransactions = showUpcomingTransactions,
                onShowUpcomingTransactionsChange = {
                    displayPreferences.showUpcomingTransactions = it
                    showUpcomingTransactions = it
                },
                recurringScheduleIds = upcomingRecurringScheduleIds,
                onUpcomingAction = ::onUpcomingAction,
                hasFab = hasFab,
            ) } }
            DetailDestination.EditTransaction -> NavigationBranch {
            // Otherwise these are rebuilt from the whole account/payee lists on every
            // recomposition of this (very broad) composable while the editor is open, e.g. on
            // every keystroke/amount-entry change, instead of only when the underlying data or
            // display toggles actually change.
            val nonClosedAccounts = remember(accounts) { accounts.filterNot { it.closed } }
            // Options, off-budget flags and balances are keyed by picker label, not name (#747).
            val accountOptions = accountChoices.labels
            val offBudgetAccountOptions = remember(nonClosedAccounts, accountChoices) {
                nonClosedAccounts.filter { it.offBudget }.mapTo(mutableSetOf()) { accountChoices.labelOf(it.id, it.name) }
            }
            val accountBalanceLabels = remember(nonClosedAccounts, accountChoices, hideBalances, hideDecimalPlaces) {
                if (hideBalances) emptyMap() else nonClosedAccounts
                    .associate { accountChoices.labelOf(it.id, it.name) to formatMoneyCents(it.balanceCents, hideDecimalPlaces) }
            }
            val categoryBalanceLabels = remember(budgetGroups, categoryChoices, hideBalances, hideDecimalPlaces) {
                if (hideBalances) emptyMap() else budgetGroups
                    .asSequence()
                    .flatMap { it.categories.asSequence() }
                    .associate { categoryChoices.labelOf(it.id, it.name) to formatMoneyCents(it.balanceCents, hideDecimalPlaces) }
            }
            // Localization for the editor's non-composable callbacks below, resolved at composition
            // by a single helper call so this branch stays lean inside the content switch.
            val editorStrings = transactionEditorStrings()
            val payeeOptions = remember(payeeNames, accountOptions) {
                payeeNames + accountOptions.map { editorStrings.transferPayeeFormat.format(it) }
            }
            val leaveEditorAfterRemoval: () -> Unit = {
                editingTransaction = null
                detail = when {
                    editorReturnsToStatementDetail -> {
                        editorReturnsToStatementDetail = false
                        DetailDestination.CreditCardStatementDetail
                    }
                    editorReturnsToTransactions -> DetailDestination.Transactions
                    editorReturnsToReports -> {
                        destination = MainDestination.Reports
                        val target = editorReturnsToReportsDetail ?: DetailDestination.Main
                        editorReturnsToReports = false
                        editorReturnsToReportsDetail = null
                        target
                    }
                    else -> {
                        destination = addOrigin
                        DetailDestination.Main
                    }
                }
            }
            AddTransactionScreen(
                editing = editingTransaction,
                prefill = transactionPrefill,
                sharedReceiptImage = sharedReceiptImage,
                onSharedReceiptImageRead = { sharedReceiptImage = null },
                receiptAccountMappings = receiptAccountMappings,
                defaultType = newTransactionType,
                onBack = leaveEditor,
                onSave = { savedTransaction ->
                    val wasEditing = editingTransaction != null
                    val editedId = editingTransaction?.id?.takeIf(String::isNotBlank)
                    val wasPlainNewEntry = transactionPrefill == null
                    val impactCategories = budgetCategoriesOf(savedTransaction) +
                        (editingTransaction?.let { budgetCategoriesOf(it) } ?: emptySet())
                    coroutineScope.launch {
                        val categoryBalancesBefore = repository.withBackgroundOperation { categoryAvailableCents(impactCategories) }
                        // The local CRDT write is disk I/O; keep it off the main thread so the
                        // editor dismisses as soon as the transaction is durably saved locally,
                        // without waiting on anything network-related (sync is scheduled
                        // separately and runs fully asynchronously).
                        val result = repository.withBackgroundOperation {
                            runCatching { repository.saveTransaction(savedTransaction) }
                        }
                        result.onFailure { error ->
                            errorMessage = error.message?.takeIf(String::isNotBlank)
                            ?: editorStrings.savingTransactionFailed
                        }
                        if (result.isSuccess) {
                            dataVersion += 1
                            if (impactCategories.isNotEmpty()) {
                                val categoryBalancesAfter = repository.withBackgroundOperation { categoryAvailableCents(impactCategories) }
                                transactionImpactCues = mutations.impactCues(categoryBalancesBefore, categoryBalancesAfter)
                            }
                            WidgetUpdater.requestAll(context)
                            keptReceiptPhoto?.let { photo ->
                                val createdId = result.getOrNull()
                                val outcome = repository.withBackgroundOperation {
                                    // A transfer has no single id to attach a photo to; the cache file goes away.
                                    val photoTargetId = if (wasEditing) editedId else createdId
                                    val kept = if (photoTargetId != null) repository.keepReceiptPhoto(photoTargetId, photo) else null
                                    photo.delete()
                                    kept
                                }
                                keptReceiptPhoto = null
                                receiptPhotoVersion += 1
                                val notice = when (outcome) {
                                    ReceiptKeepResult.PRIVATE_FOLDER_UNAVAILABLE -> receiptFolderUnavailableNotice
                                    ReceiptKeepResult.FAILED -> receiptNotKeptNotice
                                    else -> null
                                }
                                if (notice != null) coroutineScope.launch { snackbarHostState.showSnackbar(notice) }
                            }
                            if (!wasEditing && wasPlainNewEntry) {
                                parseStoredDate(savedTransaction.date)?.let {
                                    RememberedEntryDate.shared.saved(keepLastTransactionDate, it)
                                }
                            }
                            editingTransaction = null
                            transactionPrefill = null
                            if (editorReturnsToCategory) {
                                reopenBudgetCategory = editorReturnCategory ?: transactionCategory
                                editorReturnCategory = null
                                destination = MainDestination.Budget
                                detail = DetailDestination.Main
                                editorReturnsToCategory = false
                            } else if (editorReturnsToStatementDetail) {
                                detail = DetailDestination.CreditCardStatementDetail
                                editorReturnsToStatementDetail = false
                            } else if (editorReturnsToReports) {
                                destination = MainDestination.Reports
                                detail = editorReturnsToReportsDetail ?: DetailDestination.Main
                                editorReturnsToReports = false
                                editorReturnsToReportsDetail = null
                            } else if (editorReturnsToTransactions) {
                                detail = DetailDestination.Transactions
                            } else if (wasEditing) {
                                detail = DetailDestination.Main
                            } else {
                                destination = MainDestination.Transactions
                                selectRegister(null)
                                transactionCategory = null
                                transactionMonth = null
                                transactionSearch = ""
                                detail = DetailDestination.Main
                            }
                            // Leave the editor first: finding a location fix can take many seconds and must not keep the form open.
                            if (!wasEditing && locationPreferences.recordPayeeLocations) {
                                recordSavedPayeeLocation(context, repository, savedTransaction)
                            }
                        }
                    }
                },
                onDelete = { transaction ->
                    deleteTransactionsWithUndo(listOf(transaction), onDeleted = leaveEditorAfterRemoval)
                },
                oneTimeScheduleInfo = { transaction ->
                    OneTimeScheduleInfo(
                        problem = repository.oneTimeScheduleProblem(transaction.id),
                        window = repository.oneTimeScheduleWindow(transaction.id),
                    )
                },
                onMakeOneTimeSchedule = { transaction ->
                    mutateAsyncWithImpactCue(
                        R.string.navigation_creating_one_time_schedule,
                        budgetCategoriesOf(transaction),
                        { repository.convertTransactionToOneTimeSchedule(transaction.id); true },
                        onChanged = {
                            leaveEditorAfterRemoval()
                            coroutineScope.launch { snackbarHostState.showSnackbar(navStrings.oneTimeScheduleCreated) }
                        },
                    )
                },
                modifier = contentModifier,
                    accountOptions = accountOptions,
                    offBudgetAccountOptions = offBudgetAccountOptions,
                    accountBalanceLabels = accountBalanceLabels,
                    categoryBalanceLabels = categoryBalanceLabels,
                    budgetedCentsByCategory = { month ->
                        repository.budgetedCentsByCategoryId(month).entries.mapNotNull { (id, cents) ->
                            categoryChoices.choiceById(id)?.let { it.label to cents }
                        }.toMap()
                    },
                    categoryOptions = categoryChoices.labels,
                    accountChoices = accountChoices,
                    categoryChoices = categoryChoices,
                    payeeOptions = payeeOptions,
                    suggestedPayees = suggestedPayees,
                    defaultAccount = if (editingTransaction == null && editorReturnsToTransactions) {
                        registerAccount?.let { accountChoices.labelOf(it.id, it.name) } ?: defaultAccount
                    } else {
                        defaultAccount
                    },
                    accountFromContext = editingTransaction == null && editorReturnsToTransactions && registerAccount != null,
                    defaultCategory = if (editingTransaction == null && editorReturnsToCategory) {
                        transactionCategory
                    } else {
                        null
                    },
                    hideDecimalPlaces = hideDecimalPlaces,
                    conventionalAmountEntry = conventionalAmountEntry,
                    newTransactionDate = { RememberedEntryDate.shared.startDate(keepLastTransactionDate) },
                    receiptScanner = receiptScanner,
                    receiptPhotoFolderName = receiptPhotoFolder.takeIf { it.usable }
                        ?.let { it.name ?: selectedFolderLabel },
                    receiptPhoto = remember(editingTransaction?.id, receiptPhotoVersion, dataVersion, receiptPhotoFolderVersion) {
                        editingTransaction?.id?.takeIf(String::isNotBlank)?.let(repository::receiptPhoto)
                    },
                    onKeptReceiptPhotoChange = { keptReceiptPhoto = it },
                    onDeleteReceiptPhoto = {
                        editingTransaction?.id?.let { id ->
                            coroutineScope.launch {
                                repository.withBackgroundOperation { repository.deleteReceiptPhoto(id) }
                                receiptPhotoVersion += 1
                            }
                        }
                    },
                    onPreviewRules = repository::previewRules,
                    onFindUsualAccount = { payee ->
                        repository.withBackgroundOperation { repository.usualAccountIdForPayee(payee) }
                    },
                    onPreviewDraftPayee = { draft, fields ->
                        repository.withBackgroundOperation { repository.previewDraftPayee(draft, fields) }
                    },
                    onFindNearbyPayees = {
                        when (val location = AndroidLocationProvider(context).currentCoordinates()) {
                            is CurrentLocationResult.Success -> {
                                val nearby = repository.withBackgroundOperation {
                                    repository.nearbyPayees(location.coordinates)
                                }
                                NearbyPayeeSearchResult(
                                    options = nearby.map {
                                        NearbyPayeeOption(
                                            payee = it.payeeName,
                                            distance = LocationUtils.formatDistance(it.distanceMeters),
                                            locationId = it.locationId,
                                        )
                                    },
                                    message = if (nearby.isEmpty()) {
                                        editorStrings.noNearbyPayeeLocations
                                    } else {
                                        null
                                    },
                                )
                            }
                            CurrentLocationResult.PermissionDenied -> NearbyPayeeSearchResult(
                                message = editorStrings.locationPermissionSearch,
                            )
                            CurrentLocationResult.ServicesDisabled -> NearbyPayeeSearchResult(
                                message = editorStrings.locationDisabledSearch,
                            )
                            CurrentLocationResult.Timeout -> NearbyPayeeSearchResult(
                                message = editorStrings.locationTimeoutSearch,
                            )
                            CurrentLocationResult.Unavailable -> NearbyPayeeSearchResult(
                                message = editorStrings.locationUnavailableSearch,
                            )
                            is CurrentLocationResult.Inaccurate -> NearbyPayeeSearchResult(
                                message = editorStrings.locationInaccurateSearch,
                            )
                        }
                    },
                    onSavePayeeLocation = if (repository.payeeLocationWritesSupported()) {
                        { payeeName ->
                            when (val location = AndroidLocationProvider(context).currentCoordinates()) {
                                is CurrentLocationResult.Success -> {
                                    val recorded = repository.withBackgroundOperation {
                                        repository.recordPayeeLocation(payeeName, location.coordinates)
                                    }
                                    if (recorded) dataVersion += 1
                                    PayeeLocationSaveResult(
                                        nowNearby = true,
                                        message = if (recorded) {
                                            editorStrings.locationSavedFormat.format(payeeName)
                                        } else {
                                            editorStrings.locationAlreadySavedFormat.format(payeeName)
                                        },
                                    )
                                }
                                CurrentLocationResult.PermissionDenied -> PayeeLocationSaveResult(
                                    false, editorStrings.locationPermissionSave,
                                )
                                CurrentLocationResult.ServicesDisabled -> PayeeLocationSaveResult(
                                    false, editorStrings.locationDisabledSave,
                                )
                                CurrentLocationResult.Timeout -> PayeeLocationSaveResult(
                                    false, editorStrings.locationTimeoutSave,
                                )
                                CurrentLocationResult.Unavailable -> PayeeLocationSaveResult(
                                    false, editorStrings.locationUnavailableSave,
                                )
                                is CurrentLocationResult.Inaccurate -> PayeeLocationSaveResult(
                                    false, editorStrings.locationInaccurateSave,
                                )
                            }
                        }
                    } else {
                        null
                    },
                    onForgetPayeeLocation = if (repository.payeeLocationWritesSupported()) {
                        { locationId ->
                            repository.withBackgroundOperation {
                                repository.deletePayeeLocation(locationId)
                            }.also { deleted ->
                                if (deleted) dataVersion += 1
                            }
                        }
                    } else {
                        null
                    },
            )
            }
            DetailDestination.Search -> NavigationBranch { GlobalSearchScreen(
                transactions = filteredTransactions,
                searchTransactions = remember(repository, transactionStatusFilter) {
                    { query, limit, offset ->
                        repository.withBackgroundOperation {
                            repository.transactions(query, limit, offset,
                                statusFilter = transactionStatusFilter)
                        }
                    }
                },
                accounts = accounts,
                payees = payeeNames,
                categories = categoryNames,
                hideDecimalPlaces = hideDecimalPlaces,
                savedSearches = savedGlobalSearches,
                onSaveSearch = activeBudgetId?.let { id ->
                    { name, query, scope ->
                        updateSavedSearches(id, savedGlobalSearches + SavedGlobalSearch(java.util.UUID.randomUUID().toString(), name, query, scope))
                    }
                },
                onRenameSearch = { search, name ->
                    activeBudgetId?.let { id -> updateSavedSearches(id, savedGlobalSearches.map { if (it.id == search.id) it.copy(name = name) else it }) }
                },
                onDeleteSearch = { search ->
                    activeBudgetId?.let { id -> updateSavedSearches(id, savedGlobalSearches.filterNot { it.id == search.id }) }
                },
                onBack = {
                    detail = if (searchReturnsToReports) DetailDestination.Reports else DetailDestination.Main
                    searchReturnsToReports = false
                },
                onExportCsv = { term, uri ->
                    exportCsvTo(uri, navStrings.transactionsCsvExported) {
                        repository.exportSearchTransactionsCsv(term, transactionStatusFilter, it)
                    }
                },
                onTransactionEdit = {
                    addOrigin = destination
                    editingTransaction = it
                    editorReturnsToTransactions = false
                    detail = DetailDestination.EditTransaction
                },
                onTransactionDelete = { transaction ->
                    deleteTransactionsWithUndo(listOf(transaction))
                },
                onTransactionClearedChange = { transaction, cleared ->
                    mutate(R.string.navigation_updating_transaction) { repository.setTransactionCleared(transaction.id, cleared) }
                },
                onTransactionUnlock = { transaction ->
                    mutate(R.string.navigation_unlocking_transaction) { repository.unlockTransaction(transaction.id) }
                },
                onAccountClick = {
                    destination = MainDestination.Accounts
                    openNamedAccount(it, registerOnly = true)
                },
                onAccountSelected = {
                    destination = MainDestination.Accounts
                    openRegisterAccount(it)
                },
                onCategoryClick = {
                    selectRegister(null); transactionCategory = it; transactionMonth = null; transactionSearch = ""
                    destination = MainDestination.Budget; detail = DetailDestination.Transactions
                },
                onPayeeClick = {
                    selectRegister(null); transactionCategory = null; transactionMonth = null; transactionSearch = it
                    destination = MainDestination.Accounts; detail = DetailDestination.Transactions
                },
                modifier = contentModifier,
            ) }
            DetailDestination.Connection -> ConnectionScreen(
                onBack = { detail = DetailDestination.Main },
                onBeforeBudgetReplacement = {
                    if (!budgetReplacementInProgress) {
                        budgetReplacementInProgress = true
                        budgetReplacementCompleted = false
                        repository.close()
                    }
                },
                onBudgetInstalled = {
                    repositoryVersion += 1
                    if (budgetReplacementInProgress) budgetReplacementCompleted = true
                    CreditCardDueNotificationScheduler.refreshAsync(context)
                },
                modifier = contentModifier,
            )
            DetailDestination.Loans -> LoansScreen(
                loans = loans,
                accounts = accounts,
                categoryChoices = categoryChoices,
                hideDecimalPlaces = hideDecimalPlaces,
                onBack = { detail = DetailDestination.Main },
                onSave = { accountId, config ->
                    mutate(R.string.navigation_saving_loan) { repository.setLoan(accountId, config) }
                },
                onRemove = { accountId ->
                    mutate(R.string.navigation_removing_loan) { repository.setLoan(accountId, null) }
                },
                modifier = contentModifier,
            )
            DetailDestination.CreditCards -> CreditCardsScreen(
                cards = creditCards,
                accounts = accounts,
                hideDecimalPlaces = hideDecimalPlaces,
                onBack = leaveCreditCards,
                onSave = { accountId, day, paymentDue, limit ->
                    mutate(
                        R.string.navigation_saving_credit_card,
                        onChanged = { CreditCardDueNotificationScheduler.refreshAsync(context) },
                    ) { repository.setCreditCard(accountId, day, paymentDue, limit) }
                },
                onRemove = { accountId ->
                    mutate(
                        R.string.navigation_removing_credit_card,
                        onChanged = { CreditCardDueNotificationScheduler.refreshAsync(context) },
                    ) { repository.setCreditCard(accountId, null) }
                },
                notificationsEnabled = creditCardNotificationsEnabled,
                onNotificationsEnabledChange = { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        creditCardNotificationSettings.isEnabled = enabled
                        creditCardNotificationsEnabled = enabled
                        CreditCardDueNotificationScheduler.refreshAsync(context)
                    }
                },
                onViewStatements = { card ->
                    statementsAccountId = card.accountId
                    detail = DetailDestination.CreditCardStatements
                },
                modifier = contentModifier,
            )
            DetailDestination.CreditCardStatements -> {
                val accountId = statementsAccountId
                val card = creditCards.firstOrNull { it.accountId == accountId }
                val statements = rememberLoaded<List<com.azimulkabir.actua.model.CreditCardCycle.StatementRecord>?>(
                    repository, dataVersion, initial = null, selectionKey = accountId,
                ) { accountId?.let { repository.fetchRecentStatements(it) }.orEmpty() }
                com.azimulkabir.actua.ui.settings.CreditCardStatementsScreen(
                    accountName = card?.accountName ?: "",
                    statements = statements.orEmpty(),
                    isLoading = statements == null,
                    hideDecimalPlaces = hideDecimalPlaces,
                    onBack = {
                        detail = if (statementsReturnToTransactions) DetailDestination.Transactions else DetailDestination.CreditCards
                        statementsReturnToTransactions = false
                    },
                    onSelectStatement = { statement ->
                        selectedStatement = statement
                        detail = DetailDestination.CreditCardStatementDetail
                    },
                    modifier = contentModifier,
                )
            }
            DetailDestination.CreditCardStatementDetail -> {
                val statement = selectedStatement
                val accountId = statementsAccountId
                if (statement == null || accountId == null) {
                    detail = DetailDestination.CreditCardStatements
                } else {
                    val statementTransactions = rememberLoaded<List<Transaction>?>(
                        repository, dataVersion, initial = null,
                        selectionKey = accountId to (statement.startDate to statement.endDate),
                    ) {
                        repository.fetchStatementTransactions(
                            accountId, statement.startDate.yyyymmdd, statement.endDate.yyyymmdd,
                        )
                    }
                    com.azimulkabir.actua.ui.settings.CreditCardStatementDetailScreen(
                        statement = statement,
                        transactions = statementTransactions ?: emptyList(),
                        isLoading = statementTransactions == null,
                        hideDecimalPlaces = hideDecimalPlaces,
                        onBack = { detail = DetailDestination.CreditCardStatements },
                        onSelectTransaction = { tx ->
                            editingTransaction = tx
                            editorReturnsToStatementDetail = true
                            detail = DetailDestination.EditTransaction
                        },
                        modifier = contentModifier,
                    )
                }
            }
            DetailDestination.BankSync -> BankSyncRoute(
                modifier = contentModifier,
                onBack = { detail = DetailDestination.Main },
                repository = repository,
                state = bankSyncProviderState,
                actions = bankSyncActions,
                accounts = accounts,
                syncOnOpen = syncBanksOnOpenEnabled,
                onSyncOnOpenChange = { syncBanksOnOpenEnabled = it; BankSyncOnOpenPreferences(appContext).enabled = it },
                onDiagnostics = { bankPanelAccountId = null; detail = DetailDestination.BankDiagnostics },
                mutate = { label, action -> mutate(label) { action() } },
            )
            DetailDestination.Rules -> NavigationBranch {
            val rulesData = rememberLoaded(repository, dataVersion, initial = RulesData.Initial) { RulesData.load(repository) }
            RulesScreen(
                rules = rulesData.rules,
                supported = rulesData.supported,
                scheduleOwnedRuleIds = rulesData.scheduleOwnedRuleIds,
                editorData = rulesData.editorData,
                onBack = {
                    when {
                        scheduleRuleId != null -> returnFromScheduleRule()
                        rulesPayeeFilter != null -> {
                            rulesPayeeFilter = null
                            detail = DetailDestination.ManagePayees
                        }
                        else -> detail = DetailDestination.Main
                    }
                },
                onSave = { rule, onSaved -> mutate(R.string.navigation_saving_rule, onChanged = onSaved) { repository.saveRule(rule) } },
                onDelete = { ruleId, onDeleted -> mutate(R.string.navigation_deleting_rule, onChanged = onDeleted) { repository.deleteRule(ruleId) } },
                onApplyRule = { rule, onApplied ->
                    mutate(R.string.navigation_applying_rule) {
                        val count = repository.applyRuleNow(rule)
                        onApplied(count)
                        count > 0
                    }
                },
                onPreviewRuleMatches = { rule -> repository.matchingTransactions(rule) },
                modifier = contentModifier,
                initialRuleId = scheduleRuleId,
                onInitialRuleClosed = ::returnFromScheduleRule,
                draftRule = draftRule,
                onDraftRuleClosed = { draftRule = null },
                payeeFilterId = rulesPayeeFilter,
                onClearPayeeFilter = { rulesPayeeFilter = null },
            )
            }
            DetailDestination.ManageCategories, DetailDestination.ReorderGroups -> Unit
            DetailDestination.ReorderAccounts -> NavigationReorderAccountsScreen(
                repository = repository,
                dataVersion = dataVersion,
                contentModifier = contentModifier,
                onBack = { detail = DetailDestination.Main },
                onMutate = { labelRes, action -> mutate(labelRes, action = action) },
                reorders = reorders,
                onSortAccounts = sortAccounts,
            )
            DetailDestination.CustomizeHome -> CustomizeHomeScreen(
                tracking = homeTracking,
                layout = HomeLayoutPlanner.restrict(homeLayout, homeTracking),
                displayMode = homeMode,
                onDisplayModeChange = homeLayoutState::selectMode,
                onBack = { detail = DetailDestination.Main },
                onLayoutChange = { edited ->
                    val updated = HomeLayoutPlanner.restore(homeLayout, edited, homeTracking)
                    homePreferences.save(updated)
                    homeLayout = updated
                },
                modifier = contentModifier,
            )
            DetailDestination.BankCategories -> BankCategoriesRoute(
                modifier = contentModifier,
                repository = repository,
                dataVersion = dataVersion,
                onBack = { detail = DetailDestination.Main },
                mutate = { label, action -> mutate(label) { action() } },
            )
            DetailDestination.MonthlyClose -> NavigationBranch { MonthlyCloseScreen(
                repository = repository, dataVersion = dataVersion, hideDecimals = hideDecimalPlaces,
                onBack = { detail = closeParent() },
                onCategories = { month -> fixedCategoryMonth = month; detail = DetailDestination.MonthlyCloseCategories },
                onBills = { closeBillsOriginTab = destination; billsCalendarReturnsToSchedules = false; detail = DetailDestination.BillsCalendar },
                onBudget = { month -> openReviewBudget(month, DetailDestination.MonthlyClose) },
                modifier = contentModifier,
            ) }
            DetailDestination.MonthlyCloseCategories, DetailDestination.ActionCategories -> NavigationBranch {
                val month = fixedCategoryMonth
                val parent = if (shownDetail == DetailDestination.ActionCategories) DetailDestination.Main else DetailDestination.MonthlyClose
                if (month != null) key(month) { CategoryReviewRoute(
                    modifier = contentModifier, repository = repository, dataVersion = dataVersion, month = month,
                    hideDecimals = hideDecimalPlaces, onBack = { detail = parent },
                    mutate = { label, action -> mutate(label) { action() } },
                ) } else LaunchedEffect(Unit) { detail = parent }
            }
            DetailDestination.CategoryReview -> CategoryReviewRoute(
                modifier = contentModifier, repository = repository, dataVersion = dataVersion, month = shownBudgetMonth,
                hideDecimals = hideDecimalPlaces, onBack = { detail = DetailDestination.Main },
                mutate = { label, action -> mutate(label) { action() } },
            )
            DetailDestination.Cofrinhos -> CofrinhosRoute(
                modifier = contentModifier,
                repository = repository,
                dataVersion = dataVersion,
                accounts = accounts,
                transactions = transactions,
                hideDecimals = hideDecimalPlaces,
                onOpenAccount = { account ->
                    destination = MainDestination.Accounts
                    openAccount(account)
                },
                onBack = { detail = DetailDestination.Main },
                mutate = { label, action -> mutate(label) { action() } },
            )
            DetailDestination.ForecastCalculation, DetailDestination.ForecastCalendar, DetailDestination.BankReviewCalendar -> NavigationBranch {
                val bankReview = shownDetail == DetailDestination.BankReviewCalendar
                key(if (bankReview) bankReviewRequest else 0) { ForecastRoute(
                modifier = contentModifier, repository = repository, dataVersion = dataVersion, today = homeToday, nonWorkingDays = homeMonthStart.nonWorkingDays,
                initialFocusKey = bankReviewFocus.takeIf { bankReview && bankReviewOwner == bankPanelAccountId },
                calendar = shownDetail != DetailDestination.ForecastCalculation, hideDecimals = hideDecimalPlaces, conventionalAmountEntry = conventionalAmountEntry,
                onOpenBank = { id ->
                    val panel = accounts.firstOrNull { it.id == id && hasBankPanel(it) }
                    bankPanelAccountId = panel?.id
                    if (panel != null) detail = DetailDestination.BankPanel
                    else { selectRegister(null); destination = MainDestination.Accounts; detail = DetailDestination.Main }
                },
                onOpenCards = { detail = DetailDestination.CreditCards },
                onOpenLoans = { detail = DetailDestination.Loans },
                onBack = { if (bankReview) leaveBankReview() else detail = DetailDestination.Main },
                mutate = { label, action -> mutate(label) { action() } },
            ) } }
            DetailDestination.BankPanel -> NavigationBranch { BankPanelRoute(
                modifier = contentModifier,
                repository = repository,
                dataVersion = dataVersion,
                accountId = bankPanelAccountId,
                today = homeToday, nonWorkingDays = homeMonthStart.nonWorkingDays,
                onOpenForecastReview = { focus ->
                    bankReviewOwner = bankPanelAccountId
                    bankReviewFocus = focus
                    bankReviewRequest++
                    detail = DetailDestination.BankReviewCalendar
                },
                hideDecimals = hideDecimalPlaces,
                onChanged = { dataVersion += 1 },
                onMessage = { message -> coroutineScope.launch { snackbarHostState.showSnackbar(message) } },
                onOpenRegister = { id ->
                    accounts.firstOrNull { it.id == id }?.let { account ->
                        selectRegister(account.name, account.id, bankPanelAccountId); transactionCategory = null; transactionMonth = null
                        transactionSearch = ""
                        detail = DetailDestination.Transactions
                    }
                },
                onEditTransaction = { id ->
                    transactions.firstOrNull { it.id == id }?.let { row ->
                        selectRegister(row.account, row.accountId, bankPanelAccountId); transactionCategory = null; transactionMonth = null
                        editingTransaction = row
                        editorReturnsToTransactions = true
                        detail = DetailDestination.EditTransaction
                    }
                },
                onDiagnostics = { detail = DetailDestination.BankDiagnostics },
                onBack = { bankPanelAccountId = null; detail = DetailDestination.Main },
                mutate = { label, action -> mutate(label) { action() } },
            ) }
            DetailDestination.BankDiagnostics -> BankDiagnosticsRoute(
                modifier = contentModifier,
                repository = repository,
                dataVersion = dataVersion,
                accounts = accounts,
                hideDecimals = hideDecimalPlaces,
                onMessage = { message -> coroutineScope.launch { snackbarHostState.showSnackbar(message) } },
                onBack = { detail = if (bankPanelAccountId != null) DetailDestination.BankPanel else DetailDestination.BankSync },
            )
            DetailDestination.ReceiptAccountMappings -> ReceiptAccountMappingsScreen(
                mappings = receiptAccountMappings,
                accounts = remember(accounts) {
                    accounts.filterNot { it.closed }.map { MatchableAccount(it.id, it.name) }
                },
                onChange = { updated ->
                    activeBudgetId?.let { receiptAccountMappingStore.save(it, updated) }
                    receiptAccountMappings = updated
                },
                onBack = { detail = DetailDestination.Main },
                modifier = contentModifier,
            )
            DetailDestination.CustomizeTabBar -> CustomizeTabBarScreen(
                layout = tabBarLayout,
                onBack = { detail = DetailDestination.Main },
                onLayoutChange = { updated ->
                    tabBarPreferences.save(updated)
                    tabBarLayout = updated
                },
                modifier = contentModifier,
            )
            DetailDestination.BudgetAutomation -> shownAutomationCategory?.let { findCategory(budgetGroups, it) }?.let { (group, category) ->
                BudgetAutomationScreen(
                    group = group,
                    category = category,
                    month = shownBudgetMonth,
                    hideDecimalPlaces = hideDecimalPlaces,
                    scheduleFunding = budgetScheduleFunding,
                    incomeCategories = budgetGroups.filter { it.isIncome }.flatMap { it.categories }
                        .filter { it.name.isNotBlank() }.groupBy { it.name }
                        .mapValues { (_, categories) -> categories.singleOrNull()?.id },
                    conventionalAmountEntry = conventionalAmountEntry,
                    active = detail == DetailDestination.BudgetAutomation,
                    onBack = {
                        reopenBudgetCategory = shownAutomationCategory
                        editingAutomationCategory = null
                        detail = DetailDestination.Main
                    },
                    onSave = { automations ->
                        mutate(R.string.navigation_saving_automations) { repository.setCategoryAutomations(category.id.orEmpty(), automations) }
                    },
                    modifier = contentModifier,
                )
            } ?: run { if (detail == DetailDestination.BudgetAutomation) detail = DetailDestination.Main }
            DetailDestination.Schedules,
            DetailDestination.PayeeLocations,
            DetailDestination.ManagePayees,
            DetailDestination.ImportTransactions,
            DetailDestination.ReviewCaptured,
            DetailDestination.BillsCalendar,
            DetailDestination.FindSchedules,
            DetailDestination.NewSchedule,
            DetailDestination.EditSchedule,
            -> NavigationBranch { NavigationScheduleScreens(
                repository = repository,
                dataVersion = dataVersion,
                schedules = schedules,
                schedulesLoaded = loadedSchedules != null,
                nonWorkingDays = homeMonthStart.nonWorkingDays,
                accounts = accounts,
                payeeNames = payeeNames,
                hideDecimalPlaces = hideDecimalPlaces,
                conventionalAmountEntry = conventionalAmountEntry,
                context = context,
                scheduleReminderSettings = scheduleReminderSettings,
                scheduleReminderPermissionLauncher = scheduleReminderPermissionLauncher,
                contentModifier = contentModifier,
                onMutate = { labelRes, onChanged, action -> mutate(labelRes, onChanged = onChanged, action = action) },
                onDeletePayees = { ids ->
                    mutateEntityWithUndo(R.string.navigation_deleting_payees, R.string.payees_deleted) {
                        repository.deletePayeesWithUndo(ids)
                    }
                },
                onMergePayees = { target, ids ->
                    mutateEntityWithUndo(R.string.navigation_merging_payees, R.string.payees_merged) {
                        repository.mergePayeesWithUndo(target, ids)
                    }
                },
                onCleanupPayees = { plan ->
                    // A rename alone has no undo (same as the manual rename); anything that merges is undoable.
                    if (plan.merged.isEmpty()) mutate(R.string.navigation_renaming_payee) {
                        repository.renamePayee(plan.target.id, plan.newName.orEmpty())
                    } else mutateEntityWithUndo(R.string.navigation_merging_payees, R.string.payees_merged) {
                        repository.applyPayeeCleanup(plan)
                    }
                },
                detail = shownDetail,
                onDetailChange = { next ->
                    if (shownDetail == DetailDestination.BillsCalendar && closeBillsOriginTab == destination && next == DetailDestination.Main) {
                        closeBillsOriginTab = null; detail = DetailDestination.MonthlyClose
                    } else detail = next
                },
                editingScheduleId = editingScheduleId,
                onEditingScheduleIdChange = { editingScheduleId = it },
                scheduleReturnsToBills = scheduleReturnsToBills,
                onScheduleReturnsToBillsChange = { scheduleReturnsToBills = it },
                scheduleReturnsToTransactions = scheduleReturnsToTransactions,
                onScheduleReturnsToTransactionsChange = { scheduleReturnsToTransactions = it },
                scheduleReturnsToTransactionsTab = scheduleReturnsToTransactionsTab,
                onScheduleReturnsToTransactionsTabChange = { scheduleReturnsToTransactionsTab = it },
                billsCalendarReturnsToSchedules = billsCalendarReturnsToSchedules,
                onBillsCalendarReturnsToSchedulesChange = { billsCalendarReturnsToSchedules = it },
                creditCardsReturnToBills = creditCardsReturnToBills,
                onCreditCardsReturnToBillsChange = { creditCardsReturnToBills = it },
                scheduleRuleId = scheduleRuleId,
                onScheduleRuleIdChange = { scheduleRuleId = it },
                onOpenPayeeRules = { payeeId ->
                    scheduleRuleId = null
                    rulesPayeeFilter = payeeId
                    detail = DetailDestination.Rules
                },
                sharedImportText = sharedImportText,
                onSharedTextConsumed = { sharedImportText = null },
                sharedImportFile = sharedImportFile,
                onSharedFileConsumed = { sharedImportFile = null },
                capturedReviewRequest = capturedReviewRequest,
                onReturnFromCapturedReview = ::returnFromCapturedReview,
                onOpenCapturedReview = ::openCapturedReview,
                onReturnFromEditSchedule = ::returnFromEditSchedule,
                schedulePrefill = schedulePrefill,
                onSchedulePrefillChange = { schedulePrefill = it },
                billsReturnDetail = if (destination == MainDestination.Bills) DetailDestination.Main else DetailDestination.BillsCalendar,
                scheduleRemindersEnabled = scheduleRemindersEnabled,
                onScheduleRemindersEnabledChange = { scheduleRemindersEnabled = it },
                scheduleReminderLeadDays = scheduleReminderLeadDays,
                onScheduleReminderLeadDaysChange = { scheduleReminderLeadDays = it },
            ) }
            DetailDestination.Main -> if (onboarding) {
                OnboardingScreen(
                    onManage = {
                        selectedTab = MainDestination.Manage
                        destination = MainDestination.Manage
                    },
                    onLocalCreated = {
                        if (!tabBarPreferences.hasSavedLayout && !displayPreferences.hasSavedStartPage) {
                            val layout = TabBarLayout.localStart()
                            tabBarPreferences.save(layout)
                            tabBarLayout = layout
                            settingsStartPageChange(MainDestination.Home.label)
                            destination = MainDestination.Home
                            selectedTab = MainDestination.Home
                        }
                    },
                    onBeforeBudgetReplacement = {
                        if (!budgetReplacementInProgress) {
                            budgetReplacementInProgress = true
                            budgetReplacementCompleted = false
                            repository.close()
                        }
                    },
                    onBudgetInstalled = {
                        repositoryVersion += 1
                        if (budgetReplacementInProgress) budgetReplacementCompleted = true
                        CreditCardDueNotificationScheduler.refreshAsync(context)
                    },
                    modifier = contentModifier,
                )
            } else when (shownDestination) {
                MainDestination.Home -> NavigationBranch {
                    val actions = rememberHomeActionData(repository, dataVersion, homeToday, homeSections, budgetMonth,
                        budgetRead?.takeIf { it.first == dataVersion }?.second,
                        loadedBudgetSettings?.let { it.type == ActualBudgetDatabase.BUDGET_TYPE_TRACKING })
                    HomeScreen(
                    firstAccount = if (accounts.isEmpty() && repository.activeMetadata?.isUserLocalOnly == true) {
                        {
                            FirstLocalAccount(
                                onPluggy = settingsBankSyncClick,
                                onCreate = { name, offBudget, balance, type, group ->
                                    mutate(R.string.navigation_creating_account) {
                                        repository.createAccount(name, offBudget, balance, type, group)
                                    }
                                },
                            )
                        }
                    } else null,
                    modifier = contentModifier,
                    creditCardAccountIds = rememberCreditCardAccountIds(creditCards),
                    projection = rememberHomeProjection(
                        budgetData, accounts, schedules, transactions,
                        favoriteCategoryIds, favoriteAccountIds, favoriteReportIds,
                        reportSnapshot, homeToday, homeMonthStart, budgetDisplay, hideIncomeGroupInBudget, creditCards,
                    ),
                    budgetDisplay = budgetDisplay,
                    showAccountTypeLabels = showAccountTypeLabels,
                    showAccountTypeIcons = showAccountTypeIcons,
                    scheduleFunding = budgetScheduleFunding,
                    collapsedSections = homeCollapsed,
                    onToggleCollapsed = homeLayoutState::toggle,
                    sections = homeSections.filter {
                        it != HomeSection.GREETING || (greeting.show && greetingEnabled)
                    },
                    greetingFigures = greeting.figures,
                    greetingNickname = greetingNickname,
                    hideDecimalPlaces = hideDecimalPlaces,
                    onBudgetClick = { destination = MainDestination.Budget },
                    onCategoryClick = { category ->
                        reopenBudgetCategory = category
                        destination = MainDestination.Budget
                    },
                    onAccountsClick = { destination = MainDestination.Accounts },
                    onCofrinhosClick = { detail = DetailDestination.Cofrinhos },
                    bank = actions.banks?.home,
                    actionToday = homeToday, actionBankPanels = actions.banks?.panels,
                    actionUncategorizedCount = actions.uncategorized, actionOverLimitCount = actions.overLimit,
                    onActionCategories = { fixedCategoryMonth = java.time.YearMonth.from(homeToday).toString(); detail = DetailDestination.ActionCategories },
                    onActionBudget = { openReviewBudget(java.time.YearMonth.from(homeToday).toString(), DetailDestination.Main) },
                    forecast = rememberDailyForecast(repository, dataVersion, homeToday, homeMonthStart.nonWorkingDays, needsHomeForecast(homeSections)),
                    onForecastCalculationClick = { detail = DetailDestination.ForecastCalculation },
                    onForecastCalendarClick = { detail = DetailDestination.ForecastCalendar },
                    onBankClick = {
                        val panels = accounts.filter(::hasBankPanel)
                        when (panels.size) {
                            0 -> detail = DetailDestination.Cofrinhos
                            1 -> openAccount(panels.single())
                            // The home shortcut refers to no particular account or profile.
                            else -> { selectRegister(null); destination = MainDestination.Accounts; detail = DetailDestination.Main }
                        }
                    },
                    onAccountClick = { account ->
                        destination = MainDestination.Accounts
                        openNamedAccount(account)
                    },
                    onAccountIdClick = { id ->
                        destination = MainDestination.Accounts
                        val account = resolveRegisterAccount(accounts, id, null)
                        if (account != null) openAccount(account) else {
                            selectRegister(null)
                            detail = DetailDestination.Main
                        }
                    },
                    onSchedulesClick = {
                        destination = MainDestination.Manage
                        detail = DetailDestination.Schedules
                    },
                    onTransactionsClick = { destination = MainDestination.Transactions },
                    onUncategorizedClick = { detail = DetailDestination.CategoryReview },
                    onReservedRelation = { id, relation -> mutate(R.string.panel_saving) { repository.setReservedRelation(id, relation) } },
                    onReportsClick = { detail = DetailDestination.Reports },
                    onReportClick = { id ->
                        requestedReportPageId = id
                        requestedReportPageRequest += 1
                        detail = DetailDestination.Reports
                    },
                    onCustomizeClick = { detail = DetailDestination.CustomizeHome },
                    returnToRootRequest = rootRequests[MainDestination.Home] ?: 0,
                    hasFab = hasFab,
                ) }
                MainDestination.Budget -> NavigationBranch {
                    // A directed review must not briefly expose an editable month belonging to the previous visit.
                    if (budgetReviewOriginTab != null && loadedBudgetMonth?.month != budgetMonth) {
                        Box(contentModifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    } else BudgetScreen(
                    contentModifier,
                    groups = budgetGroups,
                    overview = budgetOverview,
                    month = shownBudgetMonth,
                    monthRange = budgetMonthRange,
                    onMonthChange = { budgetMonth = it },
                    hideDecimalPlaces = hideDecimalPlaces,
                    displayOptions = budgetDisplay,
                    onDisplayOptionsChange = onBudgetDisplayChange,
                    budgetOptions = availableBudgetOptions,
                    activeBudgetId = activeBudgetId,
                    onBudgetChange = settingsBudgetChange,
                    appIcon = budgetAppIcon,
                    budgetType = budgetType,
                    onBudgetTypeChange = settingsBudgetTypeChange,
                    onHideIncomeGroupChange = settingsHideIncomeGroupInBudgetChange,
                    budgetView = if (budgetOverview.toBudgetCents == null) trackingBudgetView else budgetView,
                    onBudgetViewChange = {
                        if (budgetOverview.toBudgetCents == null) {
                            displayPreferences.trackingBudgetView = it
                            trackingBudgetView = it
                        } else {
                            displayPreferences.budgetView = it
                            budgetView = it
                        }
                    },
                    trackingSummary = true,
                    categoryMigration = rememberCategoryMigration(repository, dataVersion),
                    onUseBrazilianCategories = { mutate(R.string.navigation_saving_bank_categories) { repository.useBrazilianCategories() } },
                    onReviewCategories = { detail = DetailDestination.CategoryReview },
                    categoryView = budgetCategoryView,
                    onCategoryViewChange = {
                        displayPreferences.budgetCategoryView = it
                        budgetCategoryView = it
                    },
                    favoritesOnly = favoritesOnly,
                    onFavoritesOnlyChange = {
                        displayPreferences.favoritesOnly = it
                        favoritesOnly = it
                    },
                    favoriteCategoryIds = favoriteCategoryIds,
                    onFavoriteCategoryChange = { id, favorite ->
                        favoritePreferences.set(favoriteBudgetId, FavoritePreferences.Type.CATEGORY, id, favorite)
                        favoriteCategoryIds = favoritePreferences.ids(favoriteBudgetId, FavoritePreferences.Type.CATEGORY)
                        WidgetUpdater.requestAll(context)
                    },
                    onFavoriteFeedback = { name, favorite ->
                        coroutineScope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                resources.getString(
                                    if (favorite) R.string.budget_favorite_added else R.string.budget_favorite_removed,
                                    name,
                                ),
                            )
                        }
                    },
                    onSetCategoryHidden = { group, category, hidden, onChanged ->
                        mutate(if (hidden) R.string.navigation_hiding_category else R.string.navigation_showing_category, onChanged = onChanged) {
                            repository.setCategoryHidden(group, category, hidden)
                        }
                    },
                    onSetGroupHidden = { group, hidden, onChanged ->
                        mutate(if (hidden) R.string.navigation_hiding_group else R.string.navigation_showing_group, onChanged = onChanged) {
                            repository.setCategoryGroupHidden(group, hidden)
                        }
                    },
                    onRenameCategory = { group, category, name ->
                        mutate(R.string.navigation_renaming_category) { repository.renameCategory(group, category, name) }
                    },
                    onCreateCategory = { group, name ->
                        mutate(R.string.navigation_creating_category) { repository.createCategory(group, name) }
                    },
                    onRenameGroup = { group, name ->
                        mutate(R.string.navigation_renaming_group) { repository.renameCategoryGroup(group, name) }
                    },
                    onSortCategories = { group, descending ->
                        mutate(R.string.navigation_sorting_categories) {
                            val id = repository.categoryGroupsForReorder().firstOrNull { it.name == group }?.id
                            id != null && repository.sortCategories(id, descending)
                        }
                    },
                    loadCategoryGroupsForDelete = {
                        repository.withBackgroundOperation {
                            runCatching { repository.categoryGroupsForReorder() }.getOrDefault(emptyList())
                        }
                    },
                    onDeleteGroup = { groupId, targetId ->
                        mutate(R.string.navigation_deleting_group) { repository.deleteCategoryGroup(groupId, targetId) }
                    },
                    onShowCategoryTransactions = { category, thisMonth, returnToDetails ->
                        activeBudgetCategory = null
                        transactionsReturnCategory = category.categoryKey.takeIf { returnToDetails }
                        selectRegister(null)
                        transactionCategory = category.name
                        transactionMonth = if (thisMonth) shownBudgetMonth else null
                        transactionSearch = ""
                        detail = DetailDestination.Transactions
                    },
                    onTransferBudget = { fromGroup, fromCategory, toGroup, toCategory, amount ->
                        mutate(R.string.navigation_moving_budget) {
                            repository.transferBudget(fromGroup, fromCategory, toGroup, toCategory, amount, shownBudgetMonth)
                        }
                    },
                    onSummaryMove = { group, category, amount, covering ->
                        mutate(R.string.navigation_moving_budget) {
                            if (covering) {
                                repository.transferBudget(group, category, null, null, amount, shownBudgetMonth,
                                    ActuaRepository.BudgetMoveKind.COVER_OVERBUDGETED)
                            } else {
                                repository.transferBudget(null, null, group, category, amount, shownBudgetMonth,
                                    ActuaRepository.BudgetMoveKind.FROM_TO_BUDGET)
                            }
                        }
                    },
                    onSetBudgetAmount = { group, category, amount ->
                        mutate(R.string.navigation_updating_budget) { repository.setBudgetAmount(group, category, amount, shownBudgetMonth) }
                    },
                    monthNote = budgetMonthNote,
                    onSetMonthNote = { note ->
                        mutate(R.string.navigation_saving_month_note) { repository.setMonthNote(shownBudgetMonth, note) }
                    },
                    onSetCategoryNote = { categoryId, note ->
                        mutate(R.string.navigation_saving_category_note) { repository.setCategoryNote(categoryId, note) }
                    },
                    onSetCategoryCarryover = { categoryId, enabled ->
                        mutate(R.string.navigation_updating_rollover) { repository.setCategoryCarryover(categoryId, enabled, shownBudgetMonth) }
                    },
                    onHoldForNextMonth = { amount ->
                        mutate(R.string.navigation_holding_for_next_month) { repository.setBufferedAmount(shownBudgetMonth, amount) }
                    },
                    onResetNextMonthBuffer = {
                        mutate(R.string.navigation_resetting_next_month_buffer) { repository.resetNextMonthBuffer(shownBudgetMonth) }
                    },
                    onCopyPreviousMonth = {
                        mutate(R.string.navigation_copying_previous_month_budget) { repository.copyPreviousMonthBudget(shownBudgetMonth) }
                    },
                    onCategoryBudgetAction = { categoryId, action ->
                        mutate(R.string.navigation_updating_budget) {
                            when (action) {
                                CategoryBudgetAction.COPY_LAST_MONTH -> repository.copyCategoryFromPreviousMonth(categoryId, shownBudgetMonth)
                                CategoryBudgetAction.AVERAGE_3 -> repository.setCategoryAverage(categoryId, shownBudgetMonth, 3)
                                CategoryBudgetAction.AVERAGE_6 -> repository.setCategoryAverage(categoryId, shownBudgetMonth, 6)
                                CategoryBudgetAction.AVERAGE_12 -> repository.setCategoryAverage(categoryId, shownBudgetMonth, 12)
                                CategoryBudgetAction.COPY_TO_YEAR_END -> repository.copyCategoryToYearEnd(categoryId, shownBudgetMonth)
                            }
                        }
                    },
                    onPreviewAverageBudget = { months -> repository.averageBudgetPreview(shownBudgetMonth, months) },
                    onResetIncomeHold = {
                        mutate(R.string.navigation_updating_automatic_holds) { repository.resetIncomeHold(shownBudgetMonth) }
                    },
                    onEditAutomations = { _, category ->
                        editingAutomationCategory = category.categoryKey
                        detail = DetailDestination.BudgetAutomation
                    },
                    onApplyBudgetTemplate = { preview ->
                        mutate(R.string.navigation_applying_budget_template) { repository.applyBudgetTemplate(preview) }
                    },
                    scheduleFunding = budgetScheduleFunding,
                    templateHideFraction = budgetHidesFraction,
                    loanSnoozedMonths = loanSnoozedMonths,
                    onPreviewCleanup = { repository.previewCleanup(shownBudgetMonth) },
                    isRefreshing = budgetRefreshing,
                    onRefresh = ::refreshBudget,
                    onRefreshNoteTemplates = {
                        mutate(R.string.navigation_reading_template_notes) { repository.refreshNoteTemplates() }
                    },
                    onApplyCleanup = { preview ->
                        mutate(R.string.navigation_applying_month_end_cleanup) { repository.applyCleanup(preview) }
                    },
                    onSearch = { detail = DetailDestination.Search },
                    onCreateGroup = { name ->
                        mutate(R.string.navigation_creating_group) { repository.createCategoryGroup(name) }
                    },
                    categoryOrderContent = { onDone ->
                        NavigationBudgetCategoryOrder(
                            repository, dataVersion, contentModifier, hasFab, onDone,
                            reorders = reorders,
                        )
                    },
                    transactions = filteredTransactions,
                    allTransactions = transactions,
                    onShowUncategorizedTransactions = {
                        selectRegister(null)
                        transactionCategory = null
                        transactionMonth = shownBudgetMonth
                        transactionSearch = ""
                        transactionStatusFilter = TransactionStatusFilter.UNCATEGORIZED
                        detail = DetailDestination.Transactions
                    },
                    onDeleteCategory = { group, category, transferToId, onChanged ->
                        mutateEntityWithUndo(R.string.navigation_deleting_category, R.string.category_deleted, onChanged) {
                            repository.deleteCategoryWithUndo(group, category, transferToId)
                        }
                    },
                    loadCategoryDeletePlan = { group, category ->
                        repository.withBackgroundOperation { runCatching { repository.categoryDeletePlan(group, category) }.getOrNull() }
                    },
                    onEditTransaction = { transaction ->
                        activeBudgetCategory = null
                        editingTransaction = transaction
                        editorReturnsToTransactions = true
                        selectRegister(null)
                        transactionCategory = transaction.category
                        transactionMonth = null
                        transactionSearch = ""
                        detail = DetailDestination.EditTransaction
                    },
                    onDeleteTransaction = { transaction ->
                        deleteTransactionsWithUndo(listOf(transaction))
                    },
                    requestedCategoryDetails = reopenBudgetCategory,
                    onCategoryDetailsChange = { category ->
                        activeBudgetCategory = category
                        // The request may be a name saved before keys while the screen reports an id: the same category.
                        if (sameCategory(budgetGroups, category, reopenBudgetCategory)) reopenBudgetCategory = null
                    },
                    returnToRootRequest = rootRequests[MainDestination.Budget] ?: 0,
                    showNotes = showNotes,
                    hideIncomeGroup = hideIncomeGroupInBudget,
                    hasFab = hasFab,
                    conventionalAmountEntry = conventionalAmountEntry,
                ) }
                MainDestination.Accounts -> NavigationAccountsScreen(
                    repository = repository,
                    dataVersion = dataVersion,
                    contentModifier = contentModifier,
                    accounts = accounts,
                    transactions = transactions,
                    hideDecimalPlaces = hideDecimalPlaces,
                    showMonthlySummary = showAccountsMonthlySummary,
                    onShowMonthlySummaryChange = {
                        displayPreferences.showAccountsMonthlySummary = it
                        showAccountsMonthlySummary = it
                    },
                    showAccountTypeLabels = showAccountTypeLabels,
                    showAccountTypeIcons = showAccountTypeIcons,
                    onShowAccountTypeLabelsChange = {
                        displayPreferences.showAccountTypeLabels = it
                        showAccountTypeLabels = it
                    },
                    onShowAccountTypeIconsChange = {
                        displayPreferences.showAccountTypeIcons = it
                        showAccountTypeIcons = it
                    },
                    creditCards = creditCards,
                    onAccountSelected = ::openAccount,
                    onAllAccountsClick = {
                        selectRegister(null)
                        transactionCategory = null; transactionMonth = null
                        transactionSearch = ""
                        detail = DetailDestination.Transactions
                    },
                    onMutate = { labelRes, action -> mutate(labelRes, action = action) },
                    reorders = reorders,
                    pendingCaptureCount = pendingCaptureCount,
                    onReviewCaptures = { openCapturedReview() },
                    newTransactionCounts = newBankTransactionCounts,
                    onSearch = { detail = DetailDestination.Search },
                    onSetUpBankSync = { detail = DetailDestination.BankSync },
                    onCofrinhosClick = { detail = DetailDestination.Cofrinhos },
                    isRefreshing = accountsRefreshing,
                    onRefresh = ::refreshAccounts,
                    favoriteAccountIds = favoriteAccountIds,
                    onFavoriteAccountChange = { id, favorite ->
                        favoritePreferences.set(favoriteBudgetId, FavoritePreferences.Type.ACCOUNT, id, favorite)
                        favoriteAccountIds = favoritePreferences.ids(favoriteBudgetId, FavoritePreferences.Type.ACCOUNT)
                    },
                    onFavoriteFeedback = { name, favorite ->
                        coroutineScope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                resources.getString(
                                    if (favorite) R.string.accounts_favorite_added else R.string.accounts_favorite_removed,
                                    name,
                                ),
                            )
                        }
                    },
                    scrollToTopRequest = rootRequests[MainDestination.Accounts] ?: 0,
                    hasFab = hasFab,
                    monthStart = homeMonthStart,
                    onSortAccounts = sortAccounts,
                )
                MainDestination.Transactions -> NavigationBranch { TransactionsScreen(
                    accountName = null,
                    categoryName = null,
                    month = null,
                    onBack = {},
                    onEdit = {
                        addOrigin = MainDestination.Transactions
                        editingTransaction = it
                        editorReturnsToTransactions = false
                        detail = DetailDestination.EditTransaction
                    },
                    modifier = contentModifier,
                    transactions = filteredTransactions,
                    transactionStatusFilter = transactionStatusFilter,
                    onSuggestCategories = if (transactionStatusFilter == TransactionStatusFilter.UNCATEGORIZED && !repositoryLoading) {
                        rememberCategorySuggestionAction(repository, hideDecimalPlaces) { dataVersion += 1 }
                    } else null,
                    onDraftRule = if (!repositoryLoading) {
                        rememberRuleDraftAction(repository) { draftRule = it; scheduleRuleId = null; rulesPayeeFilter = null; detail = DetailDestination.Rules }
                    } else null,
                    onTransactionStatusFilterChange = { transactionStatusFilter = it },
                    savedFilters = savedTransactionFilters,
                    onSaveFilter = activeBudgetId?.let { id ->
                        { name, search, status, dateRange, refs, amount ->
                            updateSavedFilters(id, savedTransactionFilters + SavedTransactionFilter(java.util.UUID.randomUUID().toString(), name, search, status, dateRange, refs, amount))
                        }
                    },
                    onRenameFilter = { filter, name ->
                        activeBudgetId?.let { id -> updateSavedFilters(id, savedTransactionFilters.map { if (it.id == filter.id) it.copy(name = name) else it }) }
                    },
                    onDeleteFilter = { filter ->
                        activeBudgetId?.let { id -> updateSavedFilters(id, savedTransactionFilters.filterNot { it.id == filter.id }) }
                    },
                    hideDecimalPlaces = hideDecimalPlaces,
                    conventionalAmountEntry = conventionalAmountEntry,
                    swipeRightAction = TransactionSwipeAction.fromKey(transactionSwipeRight, DefaultSwipeRightAction),
                    swipeLeftAction = TransactionSwipeAction.fromKey(transactionSwipeLeft, DefaultSwipeLeftAction),
                    groupTransactionsByDate = groupTransactionsByDate,
                    onGroupTransactionsByDateChange = {
                        displayPreferences.groupTransactionsByDate = it
                        groupTransactionsByDate = it
                    },
                    hideReconciledTransactions =
                        com.azimulkabir.actua.data.budget.ActualBudgetDatabase.ALL_ACCOUNTS_VIEW_ID in hideReconciledAccountIds,
                    onHideReconciledTransactionsChange = { hide ->
                        mutate(R.string.navigation_updating_account_view) {
                            repository.setHideReconciled(com.azimulkabir.actua.data.budget.ActualBudgetDatabase.ALL_ACCOUNTS_VIEW_ID, hide)
                        }
                    },
                    onSetCleared = { transaction, cleared ->
                        mutate(R.string.navigation_updating_transaction) { repository.setTransactionCleared(transaction.id, cleared) }
                    },
                    onUnlockTransaction = { transaction ->
                        mutate(R.string.navigation_unlocking_transaction) { repository.unlockTransaction(transaction.id) }
                    },
                    onReconcileAccount = { account, onReconciled ->
                        mutate(R.string.navigation_reconciling_account, onChanged = onReconciled) { repository.reconcileAccount(account.id) }
                    },
                    onExportShownCsv = { ids, uri ->
                        exportCsvTo(uri, navStrings.transactionsCsvExported) { repository.exportTransactionsCsv(ids, it) }
                    },
                    onCreateReconciliationAdjustment = { account, difference, onCreated ->
                        mutate(R.string.navigation_creating_reconciliation_adjustment, onChanged = onCreated) {
                            repository.createReconciliationAdjustment(account.id, difference)
                        }
                    },
                    onDelete = { transaction ->
                        deleteTransactionsWithUndo(listOf(transaction))
                    },
                    onDeleteMultiple = { transactionsToDelete ->
                        deleteTransactionsWithUndo(transactionsToDelete)
                    },
                    onDuplicate = { transaction ->
                        val duplicate = transaction.asDuplicate().asTransferDraft()
                        mutateWithImpactCue(R.string.navigation_duplicating_transaction, budgetCategoriesOf(duplicate)) {
                            repository.saveTransaction(duplicate); true
                        }
                    },
                    onDuplicateMultiple = { transactionsToDuplicate ->
                        val duplicates = transactionsToDuplicate.map { it.asDuplicate().asTransferDraft() }
                        val categories = duplicates.flatMapTo(mutableSetOf()) { budgetCategoriesOf(it) }
                        mutateWithImpactCue(R.string.navigation_duplicating_transactions, categories) {
                            repository.saveTransactions(duplicates)
                            duplicates.isNotEmpty()
                        }
                    },
                    onLinkSchedule = { transactionsToLink, scheduleId ->
                        mutate(R.string.navigation_linking_schedule) {
                            repository.linkScheduleTransactions(scheduleId, transactionsToLink.map { it.id }) > 0
                        }
                    },
                    onUnlinkSchedule = { transactionsToUnlink ->
                        mutate(R.string.navigation_unlinking_schedule) {
                            repository.unlinkScheduleFromTransactions(transactionsToUnlink.map { it.id }) > 0
                        }
                    },
                    onViewSchedule = { scheduleId ->
                        editingScheduleId = scheduleId
                        scheduleReturnsToBills = false
                        scheduleReturnsToTransactions = false
                        scheduleReturnsToTransactionsTab = true
                        detail = DetailDestination.EditSchedule
                    },
                    onCreateSchedule = { transaction ->
                        SchedulePrefill.from(transaction)?.let {
                            schedulePrefill = it
                            scheduleReturnsToBills = false
                            scheduleReturnsToTransactions = false
                            scheduleReturnsToTransactionsTab = true
                            detail = DetailDestination.NewSchedule
                        }
                    },
                    categoryOptions = categoryChoices.labels,
                    categorizeChoices = categoryChoices,
                    onCategorizeMultiple = { transactionsToCategorize, category ->
                        val picked = categoryChoices.choice(category)
                        val updated = transactionsToCategorize.map {
                            it.copy(
                                category = picked?.name ?: category,
                                categoryId = picked?.id,
                                categoryIsExplicit = true,
                            ).asTransferDraft()
                        }
                        val categories = (transactionsToCategorize + updated).flatMapTo(mutableSetOf()) { budgetCategoriesOf(it) }
                        mutateWithImpactCue(R.string.navigation_categorizing_transactions, categories) {
                            repository.saveTransactions(updated)
                            updated.isNotEmpty()
                        }
                    },
                    accountOptions = accountChoices.labels,
                    accountChoices = accountChoices,
                    onMoveMultiple = { transactionsToMove, accountName ->
                        val picked = accountChoices.choice(accountName)
                        val updated = transactionsToMove.map {
                            it.copy(account = picked?.name ?: accountName, accountId = picked?.id).asTransferDraft()
                        }
                        val categories = transactionsToMove.flatMapTo(mutableSetOf()) { budgetCategoriesOf(it) }
                        mutateWithImpactCue(R.string.navigation_moving_transactions, categories) {
                            repository.saveTransactions(updated)
                            updated.isNotEmpty()
                        }
                    },
                    onLabelMultiple = { transactionsToLabel, tag ->
                        val updated = transactionsToLabel.mapNotNull { withTagAppended(it, tag)?.asTransferDraft() }
                        mutate(R.string.navigation_labeling_transactions) {
                            repository.saveTransactions(updated)
                            true
                        }
                    },
                    onMergeTransactions = { first, second ->
                        val categories = budgetCategoriesOf(first) + budgetCategoriesOf(second)
                        mutateWithImpactCue(R.string.navigation_merging_transactions, categories) {
                            repository.mergeTransactions(first.id, second.id)
                        }
                    },
                    onMakeTransfer = { first, second ->
                        val categories = budgetCategoriesOf(first) + budgetCategoriesOf(second)
                        mutateWithImpactCue(R.string.navigation_making_transfer, categories) {
                            repository.linkAsTransfer(first.id, second.id)
                        }
                    },
                    linkableSchedules = linkableSchedules,
                    showBackButton = false,
                    returnToRootRequest = rootRequests[MainDestination.Transactions] ?: 0,
                    isRefreshing = transactionsRefreshing,
                    onRefresh = ::refreshTransactions,
                    upcomingTransactions = upcomingTransactions,
                    showUpcomingTransactions = showUpcomingTransactions,
                    onShowUpcomingTransactionsChange = {
                        displayPreferences.showUpcomingTransactions = it
                        showUpcomingTransactions = it
                    },
                    recurringScheduleIds = upcomingRecurringScheduleIds,
                    onUpcomingAction = ::onUpcomingAction,
                    hasFab = hasFab,
                ) }
                MainDestination.Bills -> BillsCalendarScreen(
                    loadItems = { year, month, cardBills ->
                        repository.billCalendarItems(year, month, cardBills, homeMonthStart.nonWorkingDays)
                    },
                    refreshKey = dataVersion,
                    hideDecimalPlaces = hideDecimalPlaces,
                    onBack = null,
                    onAddSchedule = {
                        scheduleReturnsToBills = true
                        detail = DetailDestination.NewSchedule
                    },
                    onConfigureCards = {
                        creditCardsReturnToBills = true
                        detail = DetailDestination.CreditCards
                    },
                    onEditSchedule = { id ->
                        editingScheduleId = id
                        scheduleReturnsToBills = true
                        scheduleReturnsToTransactions = false
                        scheduleReturnsToTransactionsTab = false
                        detail = DetailDestination.EditSchedule
                    },
                    onPost = { id, today ->
                        mutate(if (today) R.string.navigation_posting_schedule_today else R.string.navigation_posting_schedule) {
                            repository.postScheduleTransaction(id, today, homeMonthStart.nonWorkingDays)
                        }
                    },
                    onSkip = { id -> mutate(R.string.navigation_skipping_occurrence) { repository.skipScheduleNextDate(id) } },
                    onDelete = { id -> mutate(R.string.navigation_deleting_schedule) { repository.deleteSchedule(id) } },
                    modifier = contentModifier,
                )
                MainDestination.Reports -> NavigationReportsScreen(
                    onMonthlyClose = { detail = DetailDestination.MonthlyClose },
                    snapshot = reportSnapshot,
                    snapshotVersion = reportSnapshotVersion,
                    dataVersion = dataVersion,
                    hideDecimalPlaces = hideDecimalPlaces,
                    modifier = contentModifier,
                    favoriteBudgetId = favoriteBudgetId,
                    favoritePreferences = favoritePreferences,
                    favoriteReportIds = favoriteReportIds,
                    onFavoriteReportChange = { id, favorite ->
                        favoritePreferences.set(favoriteBudgetId, FavoritePreferences.Type.REPORT, id, favorite)
                        favoriteReportIds = favoritePreferences.ids(favoriteBudgetId, FavoritePreferences.Type.REPORT)
                    },
                    loadSavedReports = loadReportWidgets,
                    loadWidgetForRange = loadReportWidgetForRange,
                loadDashboardPeriod = loadReportDashboardPeriod,
                    loadTransactions = loadReportTransactions,
                    loadDrillDownTransactions = loadDrillDownTransactions,
                    onEditTransaction = onEditReportTransaction,
                    onOpenInTransactions = onOpenReportInTransactions,
                    onOpenSchedule = onOpenReportSchedule,
                    activeDrillDown = activeDrillDown,
                    onDrillDownChange = { activeDrillDown = it },
                    showReportSummary = showReportSummary,
                    onShowReportSummaryChange = {
                        displayPreferences.showReportSummary = it
                        showReportSummary = it
                    },
                    scrollToTopRequest = rootRequests[MainDestination.Reports] ?: 0,
                    initialPageId = null,
                    initialPageRequest = 0,
                    hasFab = hasFab,
                    repository = repository,
                    onMutate = { labelRes, action -> mutate(labelRes, action = action) },
                    onExportReportCsv = { table, uri ->
                        exportCsvTo(uri, navStrings.reportCsvExported, navStrings.reportCsvExportFailed) {
                            ReportCsv.write(table.headers, table.rows.map { it.cells }, it)
                        }
                    },
                )
                MainDestination.Manage -> NavigationBranch { SettingsScreen(
                    modifier = contentModifier,
                    monthStart = homeMonthStart,
                    onMonthStartChange = onMonthStartChange,
                    holidays = homeHolidays,
                    onHolidaysChange = onHolidaysChange,
                    greetingFigures = greeting.figures,
                    greetingVisible = greeting.show,
                    greetingNickname = greetingNickname,
                    onConnectionClick = { detail = DetailDestination.Connection },
                    decimalPlacesMode = decimalPlacesMode,
                    onDecimalPlacesModeChange = settingsDecimalPlacesModeChange,
                    showNotes = showNotes,
                    onShowNotesChange = settingsShowNotesChange,
                    currencyCode = currencyCode,
                    onCurrencyCodeChange = settingsCurrencyCodeChange,
                    currencySymbolOnly = currencySymbolOnly,
                    onCurrencySymbolOnlyChange = settingsCurrencySymbolOnlyChange,
                    currencySymbolPosition = currencySymbolPosition,
                    onCurrencySymbolPositionChange = settingsCurrencySymbolPositionChange,
                    currencySymbolSpacing = currencySymbolSpacing,
                    onCurrencySymbolSpacingChange = settingsCurrencySymbolSpacingChange,
                    languageTag = languageTag,
                    onLanguageChange = settingsLanguageChange,
                    dateFormat = dateFormat,
                    onDateFormatChange = settingsDateFormatChange,
                    numberFormat = numberFormat,
                    onNumberFormatChange = settingsNumberFormatChange,
                    privacyMode = privacyMode,
                    onPrivacyModeChange = settingsPrivacyModeChange,
                    budgetDisplayFormats = budgetDisplayFormats,
                    appearance = appearance,
                    onAppearanceChange = {
                        displayPreferences.appearance = it
                        appearance = it
                        onAppearanceChange(it)
                    },
                    useDynamicColor = useDynamicColor,
                    onUseDynamicColorChange = {
                        displayPreferences.useDynamicColor = it
                        useDynamicColor = it
                        onUseDynamicColorChange(it)
                    },
                    startPage = startPage,
                    onStartPageChange = settingsStartPageChange,
                    startPageOptions = visibleMainDestinations.map { it.label },
                    accountOptions = accounts.filterNot { it.closed }.map { it.name },
                    defaultAccount = defaultAccount,
                    onDefaultAccountChange = settingsDefaultAccountChange,
                    groupTransactionsByDate = groupTransactionsByDate,
                    onGroupTransactionsByDateChange = settingsGroupTransactionsByDateChange,
                    transactionSwipeRight = transactionSwipeRight,
                    onTransactionSwipeRightChange = settingsTransactionSwipeRightChange,
                    transactionSwipeLeft = transactionSwipeLeft,
                    onTransactionSwipeLeftChange = settingsTransactionSwipeLeftChange,
                    showAccountsMonthlySummary = showAccountsMonthlySummary,
                    onShowAccountsMonthlySummaryChange = settingsShowAccountsMonthlySummaryChange,
                    onBillsCalendarClick = settingsBillsCalendarClick,
                    onCreditCardsClick = settingsCreditCardsClick,
                    onLoansClick = { detail = DetailDestination.Loans },
                    onBankSyncClick = settingsBankSyncClick,
                    onBankCategoriesClick = { detail = DetailDestination.BankCategories },
                    onRulesClick = settingsRulesClick,
                    onSchedulesClick = { detail = DetailDestination.Schedules },
                    onImportTransactionsClick = { detail = DetailDestination.ImportTransactions },
                    onPayeeLocationsClick = { detail = DetailDestination.PayeeLocations },
                    onReceiptAccountMappingsClick = { detail = DetailDestination.ReceiptAccountMappings },
                    onManagePayeesClick = { detail = DetailDestination.ManagePayees },
                    onReportsClick = { detail = DetailDestination.Reports },
                    showReportsShortcut = TabItem.REPORTS !in tabBarLayout.visibleTabs,
                    showHomeShortcut = TabItem.HOME !in tabBarLayout.visibleTabs,
                    onHomeClick = settingsHomeClick,
                    onCustomizeTabBarClick = { detail = DetailDestination.CustomizeTabBar },
                    conventionalAmountEntry = conventionalAmountEntry,
                    onConventionalAmountEntryChange = settingsConventionalAmountEntryChange,
                    receiptPhotoFolder = receiptPhotoFolder.takeIf { receiptScanner != null },
                    onReceiptPhotoFolderChanged = { receiptPhotoFolderVersion += 1 },
                    keepLastTransactionDate = keepLastTransactionDate,
                    onKeepLastTransactionDateChange = settingsKeepLastTransactionDateChange,
                    tabBarDisplay = tabBarScroll,
                    showCurrentBalanceSummary = showCurrentBalanceSummary,
                    onShowCurrentBalanceSummaryChange = settingsShowCurrentBalanceSummaryChange,
                    returnToRootRequest = rootRequests[MainDestination.Manage] ?: 0,
                    openTagRequest = openTagRequest,
                    onTagRequestHandled = { openTagRequest = null },
                ) }
            }
        }
        }
        }
        }
        }
    }
    if (budgetReplacementInProgress || repositoryLoading) BudgetSwitchDialog()
    TransactionImpactPopup(
        cues = transactionImpactCues,
        displayPreferences = displayPreferences,
        hideDecimalPlaces = hideDecimalPlaces,
        onDismiss = { transactionImpactCues = emptyList() },
        modifier = Modifier.fillMaxSize(),
    )
    }
}

/**
 * Hosts one of the size-critical detail or main destinations. The call inside [content] is compiled into its
 * own method, which keeps its many arguments out of the AnimatedContent content lambda that sits at
 * the JVM's 64 KB method limit.
 */
@Composable
private fun NavigationBranch(content: @Composable () -> Unit) {
    content()
}

@Composable
private fun NavigationReportsScreen(
    onMonthlyClose: () -> Unit,
    snapshot: ReportSnapshot?,
    snapshotVersion: Int,
    dataVersion: Int,
    hideDecimalPlaces: Boolean,
    modifier: Modifier,
    favoriteBudgetId: String,
    favoritePreferences: FavoritePreferences,
    favoriteReportIds: Set<String>,
    onFavoriteReportChange: (String, Boolean) -> Unit,
    loadSavedReports: suspend (ReportViewFilter) -> List<ReportWidget>,
    loadWidgetForRange: suspend (String, com.azimulkabir.actua.model.ReportRange) -> ReportWidget?,
    loadDashboardPeriod: suspend (String, java.time.LocalDate) -> List<ReportWidget>?,
    loadTransactions: suspend (List<String>) -> List<Transaction>,
    loadDrillDownTransactions: suspend (DrillDownQuery) -> List<Transaction>,
    onEditTransaction: (Transaction) -> Unit,
    onOpenInTransactions: (DrillDownQuery?, ReportCategory) -> Unit,
    onOpenSchedule: (String) -> Unit,
    activeDrillDown: Pair<ReportCategory, String>?,
    onDrillDownChange: (Pair<ReportCategory, String>?) -> Unit,
    showReportSummary: Boolean,
    onShowReportSummaryChange: (Boolean) -> Unit,
    scrollToTopRequest: Int,
    initialPageId: String?,
    initialPageRequest: Int,
    hasFab: Boolean,
    repository: ActuaRepository,
    onMutate: (labelRes: Int, action: () -> Boolean) -> Unit,
    onExportReportCsv: (ReportDataTable, Uri) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val dashboardExported = stringResource(R.string.report_dashboard_exported)
    val dashboardExportFailed = stringResource(R.string.report_dashboard_export_failed)
    val dashboardImported = stringResource(R.string.report_dashboard_imported)
    val dashboardImportFailed = stringResource(R.string.report_dashboard_import_failed)
    val scope = rememberCoroutineScope()
    val savedReports = rememberLoaded(repository, dataVersion, initial = emptyList()) { repository.savedReports() }
    val reportEditorData = rememberLoaded(repository, dataVersion, initial = RuleEditorData()) { repository.ruleEditorData() }
    ReportsScreen(
        onMonthlyClose = onMonthlyClose,
        snapshot = snapshot ?: ReportSnapshot(emptyList(), emptyList(), 0),
        hideDecimalPlaces = hideDecimalPlaces,
        modifier = modifier,
        isLoading = snapshot == null || snapshotVersion != dataVersion,
        favoriteReportIds = favoriteReportIds,
        onFavoriteReportChange = onFavoriteReportChange,
        loadSavedReports = loadSavedReports,
        loadWidgetForRange = loadWidgetForRange,
        loadDashboardPeriod = loadDashboardPeriod,
        loadTransactions = loadTransactions,
        loadDrillDownTransactions = loadDrillDownTransactions,
        onEditTransaction = onEditTransaction,
        onOpenInTransactions = onOpenInTransactions,
        onOpenSchedule = onOpenSchedule,
        activeDrillDown = activeDrillDown,
        onDrillDownChange = onDrillDownChange,
        showReportSummary = showReportSummary,
        onShowReportSummaryChange = onShowReportSummaryChange,
        scrollToTopRequest = scrollToTopRequest,
        initialPageId = initialPageId,
        initialPageRequest = initialPageRequest,
        hasFab = hasFab,
        savedReports = savedReports,
        ruleEditorData = reportEditorData,
        onComputePreview = { draft -> repository.computeCustomReportPreview(draft) },
        onSaveCustomReport = { draft ->
            onMutate(if (draft.id.isBlank()) R.string.navigation_creating_custom_report else R.string.navigation_updating_custom_report) {
                repository.saveCustomReport(draft)
                true
            }
        },
        onDeleteCustomReport = { id ->
            onMutate(R.string.navigation_deleting_custom_report) {
                repository.deleteCustomReport(id)
            }
        },
        onAddWidgetToDashboard = { pageId, type, metaJson ->
            onMutate(R.string.navigation_adding_dashboard_card) {
                repository.addDashboardWidget(pageId, type, metaJson)
                true
            }
        },
        onDeleteWidgetFromDashboard = { widgetId ->
            onMutate(R.string.navigation_removing_dashboard_card) {
                repository.deleteDashboardWidget(widgetId)
            }
        },
        onReorderDashboardWidgets = { pageId, widgetIds ->
            onMutate(R.string.navigation_reordering_cards) {
                repository.reorderDashboardWidgets(pageId, widgetIds)
            }
        },
        onCreateDashboardPage = { name ->
            onMutate(R.string.navigation_creating_dashboard_page) {
                repository.createDashboardPage(name)
                true
            }
        },
        onRenameDashboardPage = { pageId, name ->
            onMutate(R.string.navigation_renaming_dashboard_page) {
                repository.renameDashboardPage(pageId, name)
            }
        },
        onDeleteDashboardPage = { pageId ->
            onMutate(R.string.navigation_deleting_dashboard_page) {
                repository.deleteDashboardPage(pageId)
            }
        },
        onExportDashboard = { pageId, uri ->
            scope.launch {
                val exported = repository.withBackgroundOperation {
                    runCatching {
                        val template = repository.exportDashboardTemplate(pageId)
                        val output = checkNotNull(context.contentResolver.openOutputStream(uri, "wt"))
                        output.bufferedWriter().use { it.write(template) }
                    }.isSuccess
                }
                android.widget.Toast.makeText(context,
                    if (exported) dashboardExported else dashboardExportFailed,
                    android.widget.Toast.LENGTH_SHORT).show()
            }
        },
        onImportDashboard = { uri ->
            onMutate(R.string.report_importing_dashboard) {
                val unmatched = try {
                    checkNotNull(context.contentResolver.openInputStream(uri)).use(repository::importDashboardTemplate)
                } catch (error: org.json.JSONException) {
                    throw IllegalArgumentException(dashboardImportFailed, error)
                } catch (error: IllegalArgumentException) {
                    throw IllegalArgumentException(dashboardImportFailed, error)
                }
                scope.launch {
                    val message = if (unmatched == 0) dashboardImported
                    else resources.getQuantityString(R.plurals.report_dashboard_unmatched, unmatched, unmatched)
                    android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
                }
                true
            }
        },
        onExportReportCsv = onExportReportCsv,
    )
}

/**
 * Strings used by [AppNavigation]'s mutation/refresh helper functions and launch effects,
 * resolved once at composition. Bundled in one class so the (size-critical) AnimatedContent
 * content lambda captures a single object rather than one parameter per string.
 */
/** Launch actions that open the add-transaction screen: the Quick Settings tile, widget buttons and shortcuts. */
internal val AddTransactionActions = setOf(WidgetActions.ADD_EXPENSE, WidgetActions.ADD_INCOME, WidgetActions.ADD_TRANSFER)

internal data class NavigationStrings(
    val mutationIncompleteFormat: String,
    val mutationFailedFormat: String,
    val unlockBudgetBeforeSync: String,
    val syncFailed: String,
    val view: String,
    val enableBankingSaved: String,
    val enableBankingSaveFailed: String,
    val simplefinSaved: String,
    val simplefinSaveFailed: String,
    val gocardlessSaved: String,
    val gocardlessSaveFailed: String,
    val simplefinAccountsLoadFailed: String,
    val banksLoadFailedFormat: String,
    val gocardlessAuthorizationStartFailed: String,
    val chooseBankFirst: String,
    val gocardlessAuthorizationPendingFormat: String,
    val gocardlessAccountsCheckFailed: String,
    val reportsLoadFailedFormat: String,
    val unlockBeforeSyncing: String,
    val accountCsvExportedFormat: String,
    val accountCsvExportFailed: String,
    val transactionsCsvExported: String,
    val oneTimeScheduleCreated: String,
    val reportCsvExported: String,
    val reportCsvExportFailed: String,
)

@Composable
private fun navigationStrings(): NavigationStrings = NavigationStrings(
    mutationIncompleteFormat = stringResource(R.string.navigation_mutation_incomplete),
    mutationFailedFormat = stringResource(R.string.navigation_mutation_failed),
    unlockBudgetBeforeSync = stringResource(R.string.navigation_unlock_budget_before_sync),
    syncFailed = stringResource(R.string.navigation_sync_failed),
    view = stringResource(R.string.navigation_view),
    enableBankingSaved = stringResource(R.string.navigation_enable_banking_credentials_saved),
    enableBankingSaveFailed = stringResource(R.string.navigation_enable_banking_credentials_save_failed),
    simplefinSaved = stringResource(R.string.navigation_simplefin_token_saved),
    simplefinSaveFailed = stringResource(R.string.navigation_simplefin_token_save_failed),
    gocardlessSaved = stringResource(R.string.navigation_gocardless_credentials_saved),
    gocardlessSaveFailed = stringResource(R.string.navigation_gocardless_credentials_save_failed),
    simplefinAccountsLoadFailed = stringResource(R.string.navigation_simplefin_accounts_load_failed),
    banksLoadFailedFormat = stringResource(R.string.navigation_banks_load_failed),
    gocardlessAuthorizationStartFailed = stringResource(R.string.navigation_gocardless_authorization_start_failed),
    chooseBankFirst = stringResource(R.string.navigation_choose_bank_first),
    gocardlessAuthorizationPendingFormat = stringResource(R.string.navigation_gocardless_authorization_pending),
    gocardlessAccountsCheckFailed = stringResource(R.string.navigation_gocardless_accounts_check_failed),
    reportsLoadFailedFormat = stringResource(R.string.navigation_reports_load_failed_with_reason),
    unlockBeforeSyncing = stringResource(R.string.navigation_unlock_before_syncing),
    accountCsvExportedFormat = stringResource(R.string.navigation_account_csv_exported),
    accountCsvExportFailed = stringResource(R.string.navigation_account_csv_export_failed),
    transactionsCsvExported = stringResource(R.string.navigation_transactions_csv_exported),
    oneTimeScheduleCreated = stringResource(R.string.navigation_one_time_schedule_created),
    reportCsvExported = stringResource(R.string.navigation_report_csv_exported),
    reportCsvExportFailed = stringResource(R.string.navigation_report_csv_export_failed),
)

/**
 * Callback strings for the transaction editor, resolved once at composition so the
 * non-composable [AddTransactionScreen] callbacks stay configuration-aware without
 * bloating [AppNavigation]'s content switch (a single composable call instead of fifteen).
 */
private data class TransactionEditorStrings(
    val transferPayeeFormat: String,
    val savingTransactionFailed: String,
    val noNearbyPayeeLocations: String,
    val locationPermissionSearch: String,
    val locationDisabledSearch: String,
    val locationTimeoutSearch: String,
    val locationUnavailableSearch: String,
    val locationInaccurateSearch: String,
    val locationSavedFormat: String,
    val locationAlreadySavedFormat: String,
    val locationPermissionSave: String,
    val locationDisabledSave: String,
    val locationTimeoutSave: String,
    val locationUnavailableSave: String,
    val locationInaccurateSave: String,
)

@Composable
private fun transactionEditorStrings(): TransactionEditorStrings = TransactionEditorStrings(
    transferPayeeFormat = stringResource(R.string.navigation_transfer_payee),
    savingTransactionFailed = stringResource(R.string.navigation_saving_transaction_failed),
    noNearbyPayeeLocations = stringResource(R.string.navigation_no_nearby_payee_locations),
    locationPermissionSearch = stringResource(R.string.navigation_location_permission_search),
    locationDisabledSearch = stringResource(R.string.navigation_location_disabled_search),
    locationTimeoutSearch = stringResource(R.string.navigation_location_timeout_search),
    locationUnavailableSearch = stringResource(R.string.navigation_location_unavailable_search),
    locationInaccurateSearch = stringResource(R.string.navigation_location_inaccurate_search),
    locationSavedFormat = stringResource(R.string.navigation_location_saved),
    locationAlreadySavedFormat = stringResource(R.string.navigation_location_already_saved),
    locationPermissionSave = stringResource(R.string.navigation_location_permission_save),
    locationDisabledSave = stringResource(R.string.navigation_location_disabled_save),
    locationTimeoutSave = stringResource(R.string.navigation_location_timeout_save),
    locationUnavailableSave = stringResource(R.string.navigation_location_unavailable_save),
    locationInaccurateSave = stringResource(R.string.navigation_location_inaccurate_save),
)

/**
 * The schedule/payee/import cluster of detail screens. Extracted from [AppNavigation]'s
 * content switch so the (already huge) AnimatedContent content lambda stays under the JVM
 * method-size limit while strings localize — mirroring [NavigationAccountsScreen] and
 * [NavigationBudgetCategoryOrder].
 */

/** Records where a new transaction's payee was, after the editor has closed; a slow location fix can't hold the form open. */
private suspend fun recordSavedPayeeLocation(context: Context, repository: ActuaRepository, saved: Transaction) {
    if (saved.type == com.azimulkabir.actua.model.Type.TRANSFER || saved.payee.isBlank() ||
        !repository.payeeLocationWritesSupported()
    ) return
    val location = AndroidLocationProvider(context).currentCoordinates()
    if (location is CurrentLocationResult.Success) {
        repository.withBackgroundOperation { repository.recordPayeeLocation(saved.payee, location.coordinates) }
    }
}

/** The Home dashboard projection, rebuilt only when one of its inputs changes. */
@Composable
private fun rememberHomeProjection(
    budgetData: BudgetMonthData,
    accounts: List<Account>,
    schedules: List<ScheduleListItem>,
    transactions: List<Transaction>,
    favoriteCategoryIds: Set<String>,
    favoriteAccountIds: Set<String>,
    favoriteReportIds: Set<String>,
    reportSnapshot: ReportSnapshot?,
    today: java.time.LocalDate,
    monthStart: MonthStartRule,
    budgetDisplay: BudgetDisplayOptions,
    hideIncomeGroup: Boolean,
    creditCards: List<CreditCardStatus>,
): HomeDashboardProjection = remember(
    budgetData, accounts, schedules, transactions, favoriteCategoryIds, favoriteAccountIds, favoriteReportIds,
    reportSnapshot, today, monthStart, budgetDisplay.showHidden, budgetDisplay.hideFullySpent, hideIncomeGroup, creditCards,
) {
    HomeDashboardProjection.from(
        budgetOverview = budgetData.overview,
        budgetGroups = budgetData.groups,
        accounts = accounts,
        reportDashboards = reportSnapshot?.dashboards.orEmpty(),
        schedules = schedules,
        transactions = transactions,
        favoriteCategoryIds = favoriteCategoryIds,
        favoriteAccountIds = favoriteAccountIds,
        favoriteReportIds = favoriteReportIds,
        month = budgetData.month,
        monthStart = monthStart,
        today = today,
        showHiddenCategories = budgetDisplay.showHidden,
        hideFullySpentCategories = budgetDisplay.hideFullySpent,
        hideIncomeGroup = hideIncomeGroup,
        creditCards = creditCards,
    )
}

@Composable
private fun rememberCreditCardAccountIds(cards: List<CreditCardStatus>): Set<String> =
    remember(cards) { cards.mapTo(HashSet()) { it.accountId } }
