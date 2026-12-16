package com.azimulkabir.actua.ui.settings

import com.azimulkabir.actua.ui.budget.BudgetSwipeAction
import com.azimulkabir.actua.ui.budget.DefaultBudgetSwipeLeft
import com.azimulkabir.actua.ui.budget.DefaultBudgetSwipeRight
import com.azimulkabir.actua.ui.budget.LocalBudgetSwipeState
import com.azimulkabir.actua.ui.transactions.TransactionSwipeAction
import com.azimulkabir.actua.ui.theme.actuaButtonShape
import com.azimulkabir.actua.ui.theme.LocalLayoutStyleState
import com.azimulkabir.actua.ui.navigation.RootRequestEffect
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.BuildConfig
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.components.KeypadLayout
import com.azimulkabir.actua.review.appReviewAvailable
import com.azimulkabir.actua.review.launchAppReview
import com.azimulkabir.actua.data.home.Holiday
import com.azimulkabir.actua.data.home.MonthStartRule
import com.azimulkabir.actua.billing.SupportOption
import com.azimulkabir.actua.billing.SupportProduct
import com.azimulkabir.actua.billing.SupportProductKind
import com.azimulkabir.actua.billing.SupportPurchaseState
import com.azimulkabir.actua.billing.createSupportBillingManager
import com.azimulkabir.actua.data.budget.ActiveTagRepository
import com.azimulkabir.actua.data.location.ForegroundLocationPermission
import com.azimulkabir.actua.data.preferences.BudgetDisplayFormats
import com.azimulkabir.actua.data.preferences.DisplayPreferences
import com.azimulkabir.actua.data.preferences.EffectiveDisplayFormats
import com.azimulkabir.actua.data.preferences.LocationPreferences
import com.azimulkabir.actua.data.preferences.ScreenPrivacyPreferences
import com.azimulkabir.actua.data.preferences.SupporterPerks
import com.azimulkabir.actua.ui.home.GreetingCard
import com.azimulkabir.actua.ui.home.GreetingFigure
import com.azimulkabir.actua.ui.home.GreetingNickname
import com.azimulkabir.actua.data.security.AppLockPreferences
import com.azimulkabir.actua.widget.WidgetUpdater
import com.azimulkabir.actua.data.security.AppLockTimeout
import com.azimulkabir.actua.ui.lock.AppLock
import kotlinx.coroutines.launch
import com.azimulkabir.actua.ui.lock.AppLockAuthenticator
import com.azimulkabir.actua.ui.lock.findFragmentActivity
import com.azimulkabir.actua.ui.components.ActuaCardDivider
import com.azimulkabir.actua.ui.components.ActuaSectionCard
import com.azimulkabir.actua.ui.components.ActuaFormRow
import com.azimulkabir.actua.ui.components.ActuaListRow
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.components.ActuaSectionHeader
import com.azimulkabir.actua.ui.components.MonthStartDayRow
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.navigation.mainDestinationLabelRes
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.ui.theme.LocalCategoryStatusColors
import com.azimulkabir.actua.ui.theme.Spacing
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Language

internal enum class SettingsPage(@StringRes val titleRes: Int, val depth: Int) {
    Manage(R.string.settings_page_manage, 0),
    Tags(R.string.settings_page_tags, 1),
    // Keep legacy names so Android can deserialize saved destinations after an upgrade.
    General(R.string.settings_page_manage, 0),
    Transactions(R.string.settings_page_transactions_accounts, 1),
    ReceiptAi(R.string.receipt_ai_title, 1),
    Display(R.string.settings_appearance, 1),
    LanguageFormats(R.string.settings_page_language_formats, 1),
    HomeStartup(R.string.settings_appearance, 1),
    CreditCardsLoans(R.string.settings_credit_cards_loans, 1),
    CategoryColors(R.string.settings_page_category_colors, 3),
    Privacy(R.string.settings_page_privacy_security, 1),
    Dates(R.string.settings_page_dates, 1),
    Holidays(R.string.settings_page_holidays, 3),
    // Deeper than the pickers that link to it, so opening it from one slides forward and Back slides back.
    Support(R.string.settings_page_support, 4),
    SupporterExtras(R.string.settings_supporter_extras_section, 2),
    AppIconPicker(R.string.settings_app_icon, 3),
    AccentPicker(R.string.settings_accent_color, 3),
    WidgetStylePicker(R.string.settings_widget_style, 3),
    About(R.string.settings_about_actua, 1),
    Diagnostics(R.string.settings_page_diagnostics, 3),
}

internal fun isForwardSettingsNavigation(from: SettingsPage, to: SettingsPage): Boolean =
    to.depth > from.depth

internal fun SettingsPage.restoredDestination(): SettingsPage = when (this) {
    SettingsPage.General -> SettingsPage.Manage
    SettingsPage.SupporterExtras, SettingsPage.HomeStartup, SettingsPage.CategoryColors -> SettingsPage.Display
    else -> this
}

internal fun settingsParent(page: SettingsPage, supportReturn: SettingsPage): SettingsPage =
    when (page.restoredDestination()) {
        SettingsPage.Support -> supportReturn.restoredDestination()
        SettingsPage.Holidays -> SettingsPage.Dates
        SettingsPage.AppIconPicker, SettingsPage.AccentPicker, SettingsPage.WidgetStylePicker -> SettingsPage.Display
        SettingsPage.Diagnostics -> SettingsPage.About
        else -> SettingsPage.Manage
    }

data class BudgetSelectionItem(
    val id: String,
    val name: String,
)

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    onConnectionClick: () -> Unit = {},
    decimalPlacesMode: String = EffectiveDisplayFormats.FOLLOW_BUDGET,
    onDecimalPlacesModeChange: (String) -> Unit = {},
    showNotes: Boolean = true,
    onShowNotesChange: (Boolean) -> Unit = {},
    monthStart: MonthStartRule = MonthStartRule.CALENDAR_MONTH,
    onMonthStartChange: (MonthStartRule) -> Unit = {},
    holidays: List<Holiday> = emptyList(),
    onHolidaysChange: (List<Holiday>) -> Unit = {},
    greetingFigures: List<GreetingFigure> = emptyList(),
    greetingVisible: Boolean = false,
    greetingNickname: String = "",
    currencyCode: String = EffectiveDisplayFormats.FOLLOW_BUDGET,
    onCurrencyCodeChange: (String) -> Unit = {},
    currencySymbolOnly: Boolean = false,
    onCurrencySymbolOnlyChange: (Boolean) -> Unit = {},
    currencySymbolPosition: String = EffectiveDisplayFormats.FOLLOW_BUDGET,
    onCurrencySymbolPositionChange: (String) -> Unit = {},
    currencySymbolSpacing: String = EffectiveDisplayFormats.FOLLOW_BUDGET,
    onCurrencySymbolSpacingChange: (String) -> Unit = {},
    languageTag: String = "",
    onLanguageChange: (String) -> Unit = {},
    dateFormat: String = EffectiveDisplayFormats.FOLLOW_BUDGET,
    onDateFormatChange: (String) -> Unit = {},
    numberFormat: String = EffectiveDisplayFormats.FOLLOW_BUDGET,
    onNumberFormatChange: (String) -> Unit = {},
    privacyMode: String = EffectiveDisplayFormats.FOLLOW_BUDGET,
    onPrivacyModeChange: (String) -> Unit = {},
    /** The open budget's synced formats, which "Same as budget" uses. */
    budgetDisplayFormats: BudgetDisplayFormats = BudgetDisplayFormats(),
    appearance: String = "System",
    onAppearanceChange: (String) -> Unit = {},
    useDynamicColor: Boolean = false,
    onUseDynamicColorChange: (Boolean) -> Unit = {},
    startPage: String = "Budget",
    onStartPageChange: (String) -> Unit = {},
    startPageOptions: List<String> = listOf("Home", "Budget", "Transactions", "Accounts", "Manage"),
    accountOptions: List<String> = emptyList(),
    defaultAccount: String? = null,
    onDefaultAccountChange: (String?) -> Unit = {},
    groupTransactionsByDate: Boolean = true,
    onGroupTransactionsByDateChange: (Boolean) -> Unit = {},
    transactionSwipeRight: String = TransactionSwipeAction.EDIT.key,
    onTransactionSwipeRightChange: (String) -> Unit = {},
    transactionSwipeLeft: String = TransactionSwipeAction.DELETE.key,
    onTransactionSwipeLeftChange: (String) -> Unit = {},
    showAccountsMonthlySummary: Boolean = true,
    onShowAccountsMonthlySummaryChange: (Boolean) -> Unit = {},
    onCreditCardsClick: () -> Unit = {},
    onLoansClick: () -> Unit = {},
    onBankSyncClick: () -> Unit = {},
    onBillsCalendarClick: () -> Unit = {},
    onRulesClick: () -> Unit = {},
    onSchedulesClick: () -> Unit = {},
    onImportTransactionsClick: () -> Unit = {},
    onPayeeLocationsClick: () -> Unit = {},
    onReceiptAccountMappingsClick: () -> Unit = {},
    onManagePayeesClick: () -> Unit = {},
    onReportsClick: () -> Unit = {},
    /** Reports and Home appear under Insights only while they aren't tabs in the bottom bar. */
    showReportsShortcut: Boolean = true,
    showHomeShortcut: Boolean = true,
    onHomeClick: () -> Unit = {},
    onCustomizeTabBarClick: () -> Unit = {},
    conventionalAmountEntry: Boolean = true,
    onConventionalAmountEntryChange: (Boolean) -> Unit = {},
    /** The receipt photo folder, or null where receipt scanning does not exist (the row is hidden). */
    receiptPhotoFolder: com.azimulkabir.actua.data.receipts.ReceiptPhotoFolderState? = null,
    onReceiptPhotoFolderChanged: () -> Unit = {},
    keepLastTransactionDate: Boolean = false,
    onKeepLastTransactionDateChange: (Boolean) -> Unit = {},
    /** Tab bar display options (labels, hide while scrolling); null hides those rows. */
    tabBarDisplay: com.azimulkabir.actua.ui.navigation.TabBarScrollState? = null,
    showCurrentBalanceSummary: Boolean = true,
    onShowCurrentBalanceSummaryChange: (Boolean) -> Unit = {},
    returnToRootRequest: Int = 0,
    /** True asks Settings to open its Support page (e.g. from the support prompt); [onSupportPageOpened] clears it. */
    openSupportPage: Boolean = false,
    onSupportPageOpened: () -> Unit = {},
    /** A tag name from an `groschen://tag/<name>` link: Settings opens that tag's transactions, then calls [onTagRequestHandled]. */
    openTagRequest: String? = null,
    onTagRequestHandled: () -> Unit = {},
) {
    val context = LocalContext.current
    val balanceImpactPreferences = remember { DisplayPreferences(context) }
    var showBalanceImpact by remember { mutableStateOf(balanceImpactPreferences.showBalanceImpact) }
    val uriHandler = LocalUriHandler.current
    val ratingScope = rememberCoroutineScope()
    // The manager reports isAvailable only once Play answers, so the Support row stays hidden until then.
    val supportBillingManager = remember { createSupportBillingManager(context) }
    val supportPurchaseState by supportBillingManager.state.collectAsState()
    DisposableEffect(supportBillingManager) {
        supportBillingManager.start()
        onDispose { supportBillingManager.stop() }
    }
    val supporterPerks = remember { SupporterPerks(context) }
    LaunchedEffect(supportPurchaseState.purchasesRestored, supportPurchaseState.isSupporter) {
        supporterPerks.record(supportPurchaseState)
    }
    val locationPreferences = remember { LocationPreferences(context) }
    val screenPrivacyPreferences = remember { ScreenPrivacyPreferences(context) }
    var hideInRecents by remember { mutableStateOf(screenPrivacyPreferences.hideInRecents) }
    val appLockPreferences = remember { AppLockPreferences(context) }
    var appLockEnabled by remember { mutableStateOf(appLockPreferences.enabled) }
    var appLockTimeout by remember { mutableStateOf(appLockPreferences.timeout) }
    var hideWidgetAmounts by remember { mutableStateOf(appLockPreferences.hideWidgetAmounts) }
    var appLockMessage by remember { mutableStateOf<String?>(null) }
    val appLockEnableTitle = stringResource(R.string.app_lock_prompt_enable_title)
    val appLockDisableTitle = stringResource(R.string.app_lock_prompt_disable_title)
    val appLockPromptSubtitle = stringResource(R.string.app_lock_prompt_subtitle)
    val appLockUnavailableMessage = stringResource(R.string.settings_app_lock_unavailable)

    // Turning the lock on or off both require authenticating first, so someone holding an unlocked
    // phone can neither switch it off nor enrol it on the owner's behalf.
    fun setAppLockEnabled(enable: Boolean) {
        val activity = context.findFragmentActivity() ?: return
        appLockMessage = null
        val availability = AppLockAuthenticator.availability(context)
        if (availability != AppLockAuthenticator.Availability.AVAILABLE) {
            if (enable) {
                appLockMessage = appLockUnavailableMessage
                return
            }
            // No screen lock left on the device means there is nothing to authenticate with, and
            // nothing the lock was protecting beyond what an open phone already exposes.
            appLockPreferences.enabled = false
            appLockEnabled = false
            AppLock.onSettingChanged()
            WidgetUpdater.requestAllAsync(context)
            return
        }
        AppLockAuthenticator.authenticate(
            activity,
            if (enable) appLockEnableTitle else appLockDisableTitle,
            appLockPromptSubtitle,
        ) { result ->
            when (result) {
                AppLockAuthenticator.Result.Success -> {
                    appLockPreferences.enabled = enable
                    appLockEnabled = enable
                    AppLock.onSettingChanged()
                    // Widget amounts are hidden only while the lock is on, so redraw them either way.
                    WidgetUpdater.requestAllAsync(context)
                }
                is AppLockAuthenticator.Result.Error -> if (!result.cancelled) appLockMessage = result.message
            }
        }
    }
    val tagRepository = remember { ActiveTagRepository(context) }
    var tagVersion by remember { mutableStateOf(0L) }
    val managedTags = remember(tagVersion) { tagRepository.tags(tagVersion) }
    val tagCapabilities = remember(tagVersion) { tagRepository.capabilities(tagVersion) }
    val usesSessionLocation = ForegroundLocationPermission.usesSessionButton
    val initialLocationPermissionGranted = remember {
        ForegroundLocationPermission.isGranted(context)
    }
    var locationPermissionGranted by remember {
        mutableStateOf(initialLocationPermissionGranted)
    }
    var recordPayeeLocations by remember {
        mutableStateOf(
            locationPreferences.recordPayeeLocations && (usesSessionLocation || initialLocationPermissionGranted),
        )
    }
    LaunchedEffect(initialLocationPermissionGranted) {
        if (!usesSessionLocation && !initialLocationPermissionGranted && locationPreferences.recordPayeeLocations) {
            locationPreferences.recordPayeeLocations = false
        }
    }
    val legacyLocationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants.values.any { it } || ForegroundLocationPermission.isGranted(context)
        locationPermissionGranted = granted
        locationPreferences.recordPayeeLocations = granted
        recordPayeeLocations = granted
    }

    fun setRecordPayeeLocations(enabled: Boolean) {
        if (!enabled) {
            locationPreferences.recordPayeeLocations = false
            recordPayeeLocations = false
            return
        }
        if (usesSessionLocation) {
            // Opt in to recording if a usable foreground fix is already authorized.
            // Asking for precise access belongs to the transaction editor, never Settings.
            locationPreferences.recordPayeeLocations = true
            recordPayeeLocations = true
        } else if (ForegroundLocationPermission.isGranted(context)) {
            locationPermissionGranted = true
            locationPreferences.recordPayeeLocations = true
            recordPayeeLocations = true
        } else {
            legacyLocationPermissionLauncher.launch(ForegroundLocationPermission.legacyPermissions)
        }
    }

    var page by rememberSaveable { mutableStateOf(SettingsPage.Manage) }
    var supportReturn by rememberSaveable { mutableStateOf(SettingsPage.Manage) }
    var appearanceFromSupport by rememberSaveable { mutableStateOf(false) }
    val destination = page.restoredDestination()
    LaunchedEffect(destination) {
        if (destination != SettingsPage.Support) supportBillingManager.dismissThanks()
    }
    val scrollStates = SettingsPage.entries.associateWith { entry ->
        androidx.compose.runtime.key(entry.name) { rememberScrollState() }
    }
    fun navigateBack() {
        page = when {
            destination == SettingsPage.Display && appearanceFromSupport -> {
                appearanceFromSupport = false
                SettingsPage.Support
            }
            else -> settingsParent(destination, supportReturn)
        }
    }
    fun openSupport() {
        if (appearanceFromSupport) {
            appearanceFromSupport = false
        } else {
            supportReturn = destination
        }
        page = SettingsPage.Support
    }
    fun openAppearanceFromSupport() {
        appearanceFromSupport = supportReturn.restoredDestination() == SettingsPage.Manage
        page = SettingsPage.Display
    }
    LaunchedEffect(openSupportPage) {
        if (openSupportPage) {
            supportBillingManager.start()
            supportReturn = SettingsPage.Manage
            appearanceFromSupport = false
            page = SettingsPage.Support
            onSupportPageOpened()
        }
    }
    LaunchedEffect(openTagRequest) {
        if (openTagRequest != null) {
            appearanceFromSupport = false
            page = SettingsPage.Tags
        }
    }
    RootRequestEffect(returnToRootRequest) {
        appearanceFromSupport = false
        if (destination != SettingsPage.Manage) page = SettingsPage.Manage
        else scrollStates.getValue(SettingsPage.Manage).animateScrollTo(0)
    }
    BackHandler(enabled = destination != SettingsPage.Manage, onBack = ::navigateBack)
    AnimatedContent(
        targetState = destination,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            val opening = isForwardSettingsNavigation(initialState, targetState)
            if (opening) {
                (fadeIn(tween(220)) + slideInHorizontally(tween(300)) { it / 5 }) togetherWith
                    (fadeOut(tween(140)) + slideOutHorizontally(tween(220)) { -it / 10 })
            } else {
                (fadeIn(tween(220)) + slideInHorizontally(tween(300)) { -it / 5 }) togetherWith
                    (fadeOut(tween(140)) + slideOutHorizontally(tween(220)) { it / 10 })
            // Settings pages may have very different scrollable heights. Preserve directional
            // motion without animating the layout bounds of two complete page trees.
            }.using(SizeTransform(sizeAnimationSpec = { _, _ -> snap() }, clip = false))
        },
        label = "Settings navigation motion",
    ) { shownPage ->
        if (shownPage == SettingsPage.Diagnostics) {
            DiagnosticsScreen(onBack = ::navigateBack, modifier = Modifier.fillMaxSize().padding(bottom = floatingBarClearance()))
        } else if (shownPage == SettingsPage.Tags) {
            ManageTagsScreen(
                tags = managedTags,
                hiddenSupported = tagCapabilities.hidden,
                onBack = ::navigateBack,
                openTag = openTagRequest,
                onOpenTagHandled = onTagRequestHandled,
                onCreate = { name, color, description, hidden ->
                    runCatching { tagRepository.create(name, color, description, hidden) }
                        .onSuccess { tagVersion += 1 }
                },
                onUpdate = { tag, name, color, description, hidden ->
                    runCatching { tagRepository.update(tag, name, color, description, hidden) }
                        .onSuccess { if (it) tagVersion += 1 }
                },
                onDelete = { tag ->
                    runCatching { tagRepository.delete(tag) }
                        .onSuccess { if (it) tagVersion += 1 }
                },
                onDeleteAll = { tags ->
                    runCatching { tagRepository.deleteAll(tags) }
                        .onSuccess { if (it) tagVersion += 1 }
                },
                onSetHidden = { tags, hidden ->
                    runCatching { tagRepository.setHidden(tags, hidden) }
                        .onSuccess { if (it) tagVersion += 1 }
                },
                onFindInNotes = {
                    runCatching { tagRepository.discoverFromNotes() }.getOrNull()
                        ?.also { if (it > 0) tagVersion += 1 }
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else Column(modifier = Modifier.fillMaxSize().verticalScroll(scrollStates.getValue(shownPage))) {
            ActuaScreenHeader(
                title = stringResource(shownPage.titleRes),
                onBack = if (shownPage != SettingsPage.Manage) ::navigateBack else null,
            )
            when (shownPage) {
                SettingsPage.Manage -> {
                    if (showHomeShortcut || showReportsShortcut) SettingsGroup(stringResource(R.string.settings_section_insights)) {
                        if (showHomeShortcut) {
                            SettingsRow(
                                stringResource(R.string.settings_manage_home),
                                stringResource(R.string.settings_manage_home_description),
                                true,
                                Icons.Outlined.Home,
                            ) {
                                onHomeClick()
                            }
                        }
                        if (showHomeShortcut && showReportsShortcut) ActuaCardDivider()
                        if (showReportsShortcut) {
                            SettingsRow(
                                stringResource(R.string.settings_reports),
                                stringResource(R.string.settings_reports_description),
                                true,
                                Icons.Outlined.BarChart,
                            ) {
                                onReportsClick()
                            }
                        }
                    }
                    SettingsGroup(stringResource(R.string.settings_manage_accounts_data)) {
                        SettingsRow(
                            stringResource(R.string.settings_connection_data),
                            stringResource(R.string.settings_connection_data_description),
                            true,
                            Icons.Outlined.Sync,
                        ) { onConnectionClick() }
                        SettingsDivider()
                        SettingsRow(
                            stringResource(R.string.settings_bank_sync),
                            stringResource(R.string.settings_bank_sync_description),
                            true,
                            Icons.Outlined.AccountBalance,
                        ) { onBankSyncClick() }
                        SettingsDivider()
                        SettingsRow(
                            stringResource(R.string.settings_credit_cards_loans),
                            stringResource(R.string.settings_credit_cards_loans_description),
                            true,
                            Icons.Outlined.CreditCard,
                        ) { page = SettingsPage.CreditCardsLoans }
                    }
                    SettingsGroup(stringResource(R.string.settings_section_automation)) {
                        SettingsRow(
                            stringResource(R.string.settings_bills_calendar),
                            stringResource(R.string.settings_bills_calendar_description),
                            true,
                            Icons.Outlined.CalendarMonth,
                        ) {
                            onBillsCalendarClick()
                        }
                        ActuaCardDivider()
                        SettingsRow(
                            stringResource(R.string.settings_scheduled_transactions),
                            stringResource(R.string.settings_scheduled_transactions_description),
                            true,
                            Icons.Outlined.Repeat,
                        ) {
                            onSchedulesClick()
                        }
                        ActuaCardDivider()
                        SettingsRow(
                            stringResource(R.string.settings_rules),
                            stringResource(R.string.settings_rules_description),
                            true,
                            Icons.Outlined.AutoAwesome,
                        ) {
                            onRulesClick()
                        }
                        ActuaCardDivider()
                        SettingsRow(
                            stringResource(R.string.receipt_ai_title),
                            stringResource(R.string.receipt_ai_settings_description),
                            true,
                            Icons.Outlined.Psychology,
                        ) { page = SettingsPage.ReceiptAi }
                    }
                    SettingsGroup(stringResource(R.string.settings_manage_transactions)) {
                        SettingsRow(
                            stringResource(R.string.settings_payees),
                            stringResource(R.string.settings_payees_description),
                            true,
                            Icons.Outlined.Storefront,
                        ) { onManagePayeesClick() }
                        SettingsDivider()
                        SettingsRow(
                            stringResource(R.string.settings_tags),
                            stringResource(R.string.settings_tags_description),
                            true,
                            Icons.Outlined.Sell,
                        ) { page = SettingsPage.Tags }
                        SettingsDivider()
                        SettingsRow(
                            stringResource(R.string.settings_import_transactions),
                            stringResource(R.string.settings_import_transactions_description),
                            true,
                            Icons.AutoMirrored.Outlined.ReceiptLong,
                        ) {
                            onImportTransactionsClick()
                        }
                    }
                    SettingsGroup(stringResource(R.string.settings_section_preferences)) {
                        SettingsRow(
                            stringResource(R.string.settings_appearance),
                            stringResource(R.string.settings_appearance_description),
                            true,
                            Icons.Outlined.Palette,
                        ) { page = SettingsPage.Display }
                        SettingsDivider()
                        SettingsRow(
                            stringResource(R.string.settings_page_language_formats),
                            stringResource(R.string.settings_language_formats_description),
                            true,
                            Icons.Outlined.Language,
                        ) { page = SettingsPage.LanguageFormats }
                        SettingsDivider()
                        SettingsRow(
                            stringResource(R.string.settings_page_transactions_accounts),
                            stringResource(R.string.settings_transactions_accounts_description),
                            true,
                            Icons.Outlined.AccountBalanceWallet,
                        ) { page = SettingsPage.Transactions }
                        SettingsDivider()
                        SettingsRow(
                            stringResource(R.string.settings_page_dates),
                            stringResource(R.string.settings_dates_description),
                            true,
                            Icons.Outlined.Event,
                        ) { page = SettingsPage.Dates }
                        SettingsDivider()
                        SettingsRow(
                            stringResource(R.string.settings_page_privacy_security),
                            stringResource(R.string.settings_privacy_description),
                            true,
                            Icons.Outlined.Lock,
                        ) { page = SettingsPage.Privacy }
                        SettingsDivider()
                        var haptics by remember { mutableStateOf(DisplayPreferences(context).hapticsEnabled) }
                        SettingsToggle(
                            stringResource(R.string.settings_haptics),
                            stringResource(R.string.settings_haptics_description),
                            haptics,
                            {
                                haptics = it
                                DisplayPreferences(context).hapticsEnabled = it
                            },
                        )
                    }
                    SettingsGroup(stringResource(R.string.settings_manage_about_support)) {
                        if (supportPurchaseState.isAvailable) {
                            SettingsRow(
                                stringResource(R.string.settings_support_actua),
                                stringResource(supporterDescriptionRes(supportPurchaseState)),
                                true,
                                Icons.Outlined.FavoriteBorder,
                            ) { openSupport() }
                            SettingsDivider()
                        }
                        SettingsRow(
                            stringResource(R.string.settings_about_actua),
                            stringResource(R.string.settings_about_actua_description),
                            true,
                            Icons.Outlined.Info,
                        ) { page = SettingsPage.About }
                    }
                }
                SettingsPage.Transactions -> {
                    SettingsGroup {
                        SettingsChoice(
                            stringResource(R.string.settings_default_account),
                            defaultAccount ?: DEFAULT_ACCOUNT_NONE,
                            listOf(SettingsChoiceOption(DEFAULT_ACCOUNT_NONE, stringResource(R.string.settings_none))) +
                                accountOptions.map { SettingsChoiceOption(it, it) },
                        ) {
                            onDefaultAccountChange(it.takeUnless { value -> value == DEFAULT_ACCOUNT_NONE })
                        }
                        SettingsDivider()
                        SettingsToggle(
                            stringResource(R.string.settings_group_transactions),
                            stringResource(R.string.settings_group_transactions_description),
                            groupTransactionsByDate,
                            onGroupTransactionsByDateChange,
                        )
                        SettingsDivider()
                        val swipeOptions = TransactionSwipeAction.entries.map {
                            SettingsChoiceOption(it.key, stringResource(it.labelRes))
                        }
                        SettingsChoice(stringResource(R.string.settings_swipe_right), transactionSwipeRight, swipeOptions) {
                            onTransactionSwipeRightChange(it)
                        }
                        SettingsDivider()
                        SettingsChoice(stringResource(R.string.settings_swipe_left), transactionSwipeLeft, swipeOptions) {
                            onTransactionSwipeLeftChange(it)
                        }
                        SettingsDivider()
                        LocalBudgetSwipeState.current?.let { budgetSwipe ->
                            val options = BudgetSwipeAction.entries.map { SettingsChoiceOption(it.key, stringResource(it.labelRes)) }
                            SettingsChoice(
                                stringResource(R.string.settings_swipe_budget_right),
                                budgetSwipe.right.key,
                                options,
                            ) { budgetSwipe.updateRight(BudgetSwipeAction.fromKey(it, DefaultBudgetSwipeRight)) }
                            SettingsDivider()
                            SettingsChoice(
                                stringResource(R.string.settings_swipe_budget_left),
                                budgetSwipe.left.key,
                                options,
                            ) { budgetSwipe.updateLeft(BudgetSwipeAction.fromKey(it, DefaultBudgetSwipeLeft)) }
                            SettingsDivider()
                        }
                        SettingsToggle(
                            stringResource(R.string.settings_conventional_amount_entry),
                            stringResource(R.string.settings_conventional_amount_entry_description),
                            conventionalAmountEntry,
                            onConventionalAmountEntryChange,
                        )
                        SettingsDivider()
                        SettingsToggle(
                            stringResource(R.string.settings_keep_last_transaction_date),
                            stringResource(R.string.settings_keep_last_transaction_date_description),
                            keepLastTransactionDate,
                            onKeepLastTransactionDateChange,
                        )
                        SettingsDivider()
                        SettingsToggle(
                            stringResource(R.string.settings_show_balance_impact),
                            stringResource(R.string.settings_show_balance_impact_description),
                            showBalanceImpact,
                            { showBalanceImpact = it; balanceImpactPreferences.showBalanceImpact = it },
                        )
                        SettingsDivider()
                        SettingsToggle(
                            stringResource(R.string.settings_account_monthly_summary),
                            stringResource(R.string.settings_account_monthly_summary_description),
                            showAccountsMonthlySummary,
                            onShowAccountsMonthlySummaryChange,
                        )
                        SettingsDivider()
                        SettingsToggle(
                            stringResource(R.string.settings_current_balance_summary),
                            stringResource(R.string.settings_current_balance_summary_description),
                            showCurrentBalanceSummary,
                            onShowCurrentBalanceSummaryChange,
                        )
                    }
                    if (receiptPhotoFolder != null) {
                        SettingsGroup(stringResource(R.string.receipt_folder_group)) {
                            ReceiptPhotoFolderSection(receiptPhotoFolder, onReceiptPhotoFolderChanged)
                            SettingsDivider()
                            SettingsRow(
                                stringResource(R.string.receipt_mappings_title),
                                stringResource(R.string.receipt_mappings_settings_description),
                                true,
                                Icons.Outlined.AccountBalanceWallet,
                            ) { onReceiptAccountMappingsClick() }
                        }
                    }
                }
                SettingsPage.ReceiptAi -> ReceiptAiSettings()
                SettingsPage.CreditCardsLoans -> {
                    SettingsGroup {
                        SettingsRow(
                            stringResource(R.string.settings_credit_cards),
                            stringResource(R.string.settings_credit_cards_description),
                            true,
                            Icons.Outlined.CreditCard,
                        ) {
                            onCreditCardsClick()
                        }
                        ActuaCardDivider()
                        SettingsRow(
                            stringResource(R.string.settings_loans),
                            stringResource(R.string.settings_loans_description),
                            true,
                            Icons.Outlined.AccountBalance,
                        ) {
                            onLoansClick()
                        }
                    }
                }
                SettingsPage.LanguageFormats -> {
                    SettingsGroup {
                        SettingsChoice(
                            stringResource(R.string.settings_language),
                            languageTag,
                            listOf(
                                SettingsChoiceOption("", stringResource(R.string.settings_language_system)),
                                SettingsChoiceOption("en", stringResource(R.string.settings_language_english)),
                                SettingsChoiceOption("en-CA", stringResource(R.string.settings_language_english_canada)),
                                SettingsChoiceOption("pt-BR", stringResource(R.string.settings_language_portuguese_brazil)),
                                SettingsChoiceOption("es", stringResource(R.string.settings_language_spanish)),
                                SettingsChoiceOption("fr", stringResource(R.string.settings_language_french)),
                                SettingsChoiceOption("de", stringResource(R.string.settings_language_german)),
                                SettingsChoiceOption("it", stringResource(R.string.settings_language_italian)),
                                SettingsChoiceOption("ja", stringResource(R.string.settings_language_japanese)),
                                SettingsChoiceOption("ru", stringResource(R.string.settings_language_russian)),
                                SettingsChoiceOption("zh-CN", stringResource(R.string.settings_language_chinese_simplified)),
                            ),
                            onChange = onLanguageChange,
                        )
                        SettingsDivider()
                        val noneLabel = stringResource(R.string.settings_none)
                        SettingsChoice(
                            stringResource(R.string.settings_currency),
                            currencyCode,
                            currencyOptions.map { (labelRes, code) ->
                                SettingsChoiceOption(code, if (code.isEmpty()) noneLabel else stringResource(labelRes))
                            },
                            preview = if (currencyCode == EffectiveDisplayFormats.FOLLOW_BUDGET) {
                                stringResource(
                                    R.string.settings_budget_value_preview,
                                    currencyLabel(budgetDisplayFormats.currencyCode, noneLabel),
                                )
                            } else null,
                        ) { selected ->
                            onCurrencyCodeChange(selected)
                        }
                        if (currencyCode.isNotBlank() && currencyCode != EffectiveDisplayFormats.FOLLOW_BUDGET) {
                            SettingsDivider()
                            SettingsToggle(
                                stringResource(R.string.settings_symbol_only),
                                stringResource(R.string.settings_symbol_only_description),
                                currencySymbolOnly,
                                onCurrencySymbolOnlyChange,
                            )
                        }
                        val shownCurrency = if (currencyCode == EffectiveDisplayFormats.FOLLOW_BUDGET) {
                            budgetDisplayFormats.currencyCode
                        } else currencyCode
                        if (shownCurrency.isNotBlank()) {
                            SettingsDivider()
                            SettingsChoice(
                                stringResource(R.string.settings_symbol_position),
                                currencySymbolPosition,
                                listOf(
                                    SettingsChoiceOption(
                                        EffectiveDisplayFormats.FOLLOW_BUDGET,
                                        stringResource(R.string.settings_follow_budget),
                                    ),
                                    SettingsChoiceOption(
                                        EffectiveDisplayFormats.BEFORE_AMOUNT,
                                        stringResource(R.string.settings_symbol_before),
                                    ),
                                    SettingsChoiceOption(
                                        EffectiveDisplayFormats.AFTER_AMOUNT,
                                        stringResource(R.string.settings_symbol_after),
                                    ),
                                ),
                                preview = stringResource(R.string.settings_preview, currencyPlacementPreview()) +
                                    if (currencySymbolPosition == EffectiveDisplayFormats.FOLLOW_BUDGET) {
                                        if (budgetDisplayFormats.symbolAfterAmount) {
                                            stringResource(R.string.settings_symbol_position_after_preview)
                                        } else {
                                            stringResource(R.string.settings_symbol_position_before_preview)
                                        }
                                    } else "",
                                onChange = onCurrencySymbolPositionChange,
                            )
                            SettingsDivider()
                            SettingsChoice(
                                stringResource(R.string.settings_symbol_spacing),
                                currencySymbolSpacing,
                                listOf(
                                    SettingsChoiceOption(
                                        EffectiveDisplayFormats.FOLLOW_BUDGET,
                                        stringResource(R.string.settings_follow_budget),
                                    ),
                                    SettingsChoiceOption(
                                        EffectiveDisplayFormats.SPACE,
                                        stringResource(R.string.settings_space),
                                    ),
                                    SettingsChoiceOption(
                                        EffectiveDisplayFormats.NO_SPACE,
                                        stringResource(R.string.settings_no_space),
                                    ),
                                ),
                                preview = stringResource(R.string.settings_preview, currencyPlacementPreview()) +
                                    if (currencySymbolSpacing == EffectiveDisplayFormats.FOLLOW_BUDGET) {
                                        if (budgetDisplayFormats.spaceBetweenAmountAndSymbol) {
                                            stringResource(R.string.settings_symbol_spacing_space_preview)
                                        } else {
                                            stringResource(R.string.settings_symbol_spacing_no_space_preview)
                                        }
                                    } else "",
                                onChange = onCurrencySymbolSpacingChange,
                            )
                        }
                        SettingsDivider()
                        SettingsChoice(
                            stringResource(R.string.settings_date_format),
                            dateFormat,
                            listOf(
                                SettingsChoiceOption(
                                    EffectiveDisplayFormats.FOLLOW_BUDGET,
                                    stringResource(R.string.settings_follow_budget),
                                ),
                                SettingsChoiceOption("System default", stringResource(R.string.settings_system_default)),
                                SettingsChoiceOption("MM/DD/YYYY", stringResource(R.string.settings_date_mm_dd_yyyy)),
                                SettingsChoiceOption("DD/MM/YYYY", stringResource(R.string.settings_date_dd_mm_yyyy)),
                                SettingsChoiceOption("YYYY-MM-DD", stringResource(R.string.settings_date_yyyy_mm_dd)),
                                SettingsChoiceOption("MM.DD.YYYY", stringResource(R.string.settings_date_mm_dd_yyyy_dot)),
                                SettingsChoiceOption("DD.MM.YYYY", stringResource(R.string.settings_date_dd_mm_yyyy_dot)),
                                SettingsChoiceOption("DD-MM-YYYY", stringResource(R.string.settings_date_dd_mm_yyyy_dash)),
                            ),
                            preview = stringResource(
                                R.string.settings_preview,
                                datePreview(
                                    if (dateFormat == EffectiveDisplayFormats.FOLLOW_BUDGET) budgetDisplayFormats.dateFormat else dateFormat,
                                ),
                            ),
                            onChange = onDateFormatChange,
                        )
                        SettingsDivider()
                        SettingsChoice(
                            stringResource(R.string.settings_number_format),
                            numberFormat,
                            listOf(
                                SettingsChoiceOption(
                                    EffectiveDisplayFormats.FOLLOW_BUDGET,
                                    stringResource(R.string.settings_follow_budget),
                                ),
                                SettingsChoiceOption("System default", stringResource(R.string.settings_system_default)),
                                SettingsChoiceOption("1,234.56", stringResource(R.string.settings_number_comma_decimal)),
                                SettingsChoiceOption("1.234,56", stringResource(R.string.settings_number_period_decimal_comma)),
                                SettingsChoiceOption("1 234,56", stringResource(R.string.settings_number_space_decimal_comma)),
                                SettingsChoiceOption("1’234.56", stringResource(R.string.settings_number_apostrophe_dot)),
                                SettingsChoiceOption("1234.56", stringResource(R.string.settings_number_plain_decimal)),
                                SettingsChoiceOption("1,23,456.78", stringResource(R.string.settings_number_indian_grouping)),
                            ),
                            preview = stringResource(
                                R.string.settings_preview,
                                numberPreview(
                                    if (numberFormat == EffectiveDisplayFormats.FOLLOW_BUDGET) budgetDisplayFormats.numberFormat else numberFormat,
                                ),
                            ),
                            onChange = onNumberFormatChange,
                        )
                        SettingsDivider()
                        SettingsChoice(
                            stringResource(R.string.settings_decimal_places),
                            decimalPlacesMode,
                            listOf(
                                SettingsChoiceOption(
                                    EffectiveDisplayFormats.FOLLOW_BUDGET,
                                    stringResource(R.string.settings_follow_budget),
                                ),
                                SettingsChoiceOption(EffectiveDisplayFormats.SHOW, stringResource(R.string.settings_show)),
                                SettingsChoiceOption(EffectiveDisplayFormats.HIDE, stringResource(R.string.settings_hide)),
                            ),
                            preview = stringResource(R.string.settings_decimal_places_hiding) +
                                if (decimalPlacesMode == EffectiveDisplayFormats.FOLLOW_BUDGET) {
                                    if (budgetDisplayFormats.hideFraction) {
                                        stringResource(R.string.settings_decimal_places_budget_hidden)
                                    } else {
                                        stringResource(R.string.settings_decimal_places_budget_shown)
                                    }
                                } else "",
                            onChange = onDecimalPlacesModeChange,
                        )
                    }
                }
                SettingsPage.Display -> {
                    SettingsGroup(stringResource(R.string.settings_look_and_feel)) {
                        LocalLayoutStyleState.current?.let { layoutStyle ->
                            LayoutStylePicker(layoutStyle.style, layoutStyle::update)
                            SettingsDivider()
                        }
                        SettingsChoice(
                            stringResource(R.string.settings_theme_mode),
                            appearance,
                            listOf(
                                SettingsChoiceOption("System", stringResource(R.string.settings_appearance_system)),
                                SettingsChoiceOption("Light", stringResource(R.string.settings_appearance_light)),
                                SettingsChoiceOption("Dark", stringResource(R.string.settings_appearance_dark)),
                            ),
                            onChange = onAppearanceChange,
                        )
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                            SettingsDivider()
                            SettingsToggle(
                                stringResource(R.string.settings_material_you_colors),
                                stringResource(R.string.settings_material_you_colors_description),
                                useDynamicColor,
                                onUseDynamicColorChange,
                            )
                        }
                        SettingsDivider()
                        AccentColorRow(useDynamicColor) { page = SettingsPage.AccentPicker }
                    }
                    SettingsGroup(stringResource(R.string.settings_in_app_display)) {
                        var keypadLayout by remember { mutableStateOf(DisplayPreferences(context).keypadLayout) }
                        SettingsChoice(
                            stringResource(R.string.settings_keypad_layout),
                            keypadLayout.stored,
                            listOf(
                                SettingsChoiceOption(
                                    KeypadLayout.Calculator.stored,
                                    stringResource(R.string.settings_keypad_layout_calculator),
                                ),
                                SettingsChoiceOption(
                                    KeypadLayout.Phone.stored,
                                    stringResource(R.string.settings_keypad_layout_phone),
                                ),
                            ),
                            onChange = {
                                keypadLayout = KeypadLayout.fromStored(it)
                                DisplayPreferences(context).keypadLayout = keypadLayout
                            },
                        )
                        SettingsDivider()
                        SettingsChoice(
                            stringResource(R.string.settings_start_page),
                            startPage,
                            startPageOptions.map { option ->
                                SettingsChoiceOption(option, startPageLabel(option))
                            },
                            onChange = onStartPageChange,
                        )
                        SettingsDivider()
                        SettingsChoice(
                            stringResource(R.string.settings_bottom_navigation_labels),
                            if (tabBarDisplay?.showLabels != false) NAV_LABELS_ICONS_AND_NAMES else NAV_LABELS_ICONS_ONLY,
                            listOf(
                                SettingsChoiceOption(
                                    NAV_LABELS_ICONS_AND_NAMES,
                                    stringResource(R.string.settings_navigation_icons_names),
                                ),
                                SettingsChoiceOption(
                                    NAV_LABELS_ICONS_ONLY,
                                    stringResource(R.string.settings_navigation_icons_only),
                                ),
                            ),
                        ) { tabBarDisplay?.updateShowLabels(it == NAV_LABELS_ICONS_AND_NAMES) }
                        SettingsDivider()
                        SettingsChoice(
                            stringResource(R.string.settings_bottom_bar_style),
                            if (tabBarDisplay?.useRegularBar == true) NAV_STYLE_REGULAR else NAV_STYLE_FLOATING,
                            listOf(
                                SettingsChoiceOption(NAV_STYLE_FLOATING, stringResource(R.string.settings_bottom_bar_floating)),
                                SettingsChoiceOption(NAV_STYLE_REGULAR, stringResource(R.string.settings_bottom_bar_regular)),
                            ),
                        ) { tabBarDisplay?.updateUseRegularBar(it == NAV_STYLE_REGULAR) }
                        if (tabBarDisplay?.useRegularBar != true) {
                            SettingsDivider()
                            SettingsToggle(
                                stringResource(R.string.settings_hide_tab_bar_on_scroll),
                                stringResource(R.string.settings_hide_tab_bar_on_scroll_description),
                                tabBarDisplay?.hideOnScroll != false,
                                { tabBarDisplay?.updateHideOnScroll(it) },
                            )
                            if (com.azimulkabir.actua.ui.navigation.BackdropBlurSupported) {
                                SettingsDivider()
                                SettingsToggle(
                                    stringResource(R.string.settings_blur_tab_bar),
                                    stringResource(R.string.settings_blur_tab_bar_description),
                                    tabBarDisplay?.blur == true,
                                    { tabBarDisplay?.updateBlur(it) },
                                )
                            }
                        }
                        SettingsDivider()
                        SettingsChoice(
                            stringResource(R.string.settings_transaction_button_position),
                            if (tabBarDisplay?.buttonOnLeft == true) BUTTON_LEFT else BUTTON_RIGHT,
                            listOf(
                                SettingsChoiceOption(BUTTON_RIGHT, stringResource(R.string.settings_transaction_button_right)),
                                SettingsChoiceOption(BUTTON_LEFT, stringResource(R.string.settings_transaction_button_left)),
                            ),
                        ) { tabBarDisplay?.updateButtonOnLeft(it == BUTTON_LEFT) }
                        SettingsDivider()
                        SettingsRow(
                            stringResource(R.string.settings_tab_bar),
                            stringResource(R.string.settings_tab_bar_description),
                            true,
                        ) {
                            onCustomizeTabBarClick()
                        }
                        SettingsDivider()
                        val statusColors = LocalCategoryStatusColors.current
                        if (statusColors != null) {
                            SettingsToggle(
                                stringResource(R.string.settings_color_balances),
                                stringResource(R.string.settings_color_balances_description),
                                statusColors.colorBudgetedAmounts,
                                statusColors::updateColorBudgetedAmounts,
                            )
                            SettingsDivider()
                        }
                        SettingsToggle(
                            stringResource(R.string.settings_notes),
                            stringResource(R.string.settings_notes_description),
                            showNotes,
                            onShowNotesChange,
                        )
                    }
                    // Trust Play once it has answered; until then use the last confirmed status.
                    val isSupporter =
                        if (supportPurchaseState.purchasesRestored) supportPurchaseState.isSupporter else supporterPerks.isSupporter
                    SupporterExtras(
                        isSupporter = isSupporter,
                        onOpenSupport = ::openSupport,
                        onOpenAppIcon = { page = SettingsPage.AppIconPicker },
                        onOpenWidgetStyle = { page = SettingsPage.WidgetStylePicker },
                    )
                }
                SettingsPage.Privacy -> {
                    SettingsGroup {
                        SettingsChoice(
                            stringResource(R.string.settings_balances),
                            privacyMode,
                            listOf(
                                SettingsChoiceOption(
                                    EffectiveDisplayFormats.FOLLOW_BUDGET,
                                    stringResource(R.string.settings_follow_budget),
                                ),
                                SettingsChoiceOption(EffectiveDisplayFormats.SHOW, stringResource(R.string.settings_show)),
                                SettingsChoiceOption(EffectiveDisplayFormats.HIDE, stringResource(R.string.settings_hide)),
                            ),
                            preview = stringResource(R.string.settings_balances_hiding) +
                                if (privacyMode == EffectiveDisplayFormats.FOLLOW_BUDGET) {
                                    if (budgetDisplayFormats.privacyEnabled) {
                                        stringResource(R.string.settings_balances_budget_hidden)
                                    } else {
                                        stringResource(R.string.settings_balances_budget_shown)
                                    }
                                } else "",
                            onChange = onPrivacyModeChange,
                        )
                    }
                    SettingsGroup(stringResource(R.string.settings_section_app_lock)) {
                        SettingsToggle(
                            stringResource(R.string.settings_app_lock),
                            stringResource(R.string.settings_app_lock_description),
                            appLockEnabled,
                            ::setAppLockEnabled,
                        )
                        if (appLockEnabled) {
                            SettingsDivider()
                            SettingsChoice(
                                stringResource(R.string.settings_app_lock_timeout),
                                appLockTimeout.name,
                                AppLockTimeout.entries.map {
                                    SettingsChoiceOption(it.name, appLockTimeoutLabel(it))
                                },
                                onChange = {
                                    appLockTimeout = AppLockTimeout.fromStored(it)
                                    appLockPreferences.timeout = appLockTimeout
                                },
                            )
                            SettingsDivider()
                            SettingsToggle(
                                stringResource(R.string.settings_app_lock_hide_widget_amounts),
                                stringResource(R.string.settings_app_lock_hide_widget_amounts_description),
                                hideWidgetAmounts,
                            ) { hide ->
                                hideWidgetAmounts = hide
                                appLockPreferences.hideWidgetAmounts = hide
                                WidgetUpdater.requestAllAsync(context)
                            }
                        }
                    }
                    appLockMessage?.let { SettingsNote(it) }
                    SettingsGroup(stringResource(R.string.settings_section_screen_privacy)) {
                        SettingsToggle(
                            stringResource(R.string.settings_hide_in_recents),
                            stringResource(R.string.settings_hide_in_recents_description),
                            hideInRecents,
                        ) { enabled ->
                            hideInRecents = enabled
                            screenPrivacyPreferences.hideInRecents = enabled
                            (context as? Activity)?.let { ScreenPrivacyPreferences.apply(it, enabled) }
                        }
                    }
                    SettingsGroup(stringResource(R.string.settings_section_location_payees)) {
                        SettingsToggle(
                            stringResource(R.string.settings_record_payee_locations),
                            when {
                                usesSessionLocation ->
                                    stringResource(R.string.settings_record_payee_locations_session_description)
                                recordPayeeLocations && locationPermissionGranted ->
                                    stringResource(R.string.settings_record_payee_locations_enabled_description)
                                else -> stringResource(R.string.settings_record_payee_locations_disabled_description)
                            },
                            recordPayeeLocations,
                            ::setRecordPayeeLocations,
                        )
                        SettingsDivider()
                        SettingsRow(
                            stringResource(R.string.settings_payee_locations),
                            stringResource(R.string.settings_payee_locations_description),
                            true,
                        ) { onPayeeLocationsClick() }
                    }
                    if (!usesSessionLocation) {
                        SettingsNote(
                            if (locationPermissionGranted) {
                                stringResource(R.string.settings_location_permission_allowed)
                            } else {
                                stringResource(R.string.settings_location_permission_denied)
                            },
                        )
                    }
                }
                // Month start and holidays shape Home, Accounts, widgets and schedules, not only the Budget tab;
                // the budget's own options live in the Budget tab's menu and Display options.
                SettingsPage.Dates -> {
                    SettingsGroup {
                        MonthStartDayRow(monthStart, onMonthStartChange)
                        SettingsDivider()
                        SettingsRow(
                            stringResource(R.string.settings_holidays_row_title),
                            if (holidays.isEmpty()) stringResource(R.string.settings_holidays_row_none)
                            else stringResource(R.string.settings_holidays_row_count, holidays.size),
                            true,
                        ) { page = SettingsPage.Holidays }
                    }
                }
                SettingsPage.Holidays -> HolidaysSettings(holidays, onHolidaysChange)
                SettingsPage.AppIconPicker -> AppIconSettings(
                    isSupporter = if (supportPurchaseState.purchasesRestored) supportPurchaseState.isSupporter else supporterPerks.isSupporter,
                    onOpenSupport = ::openSupport,
                )
                SettingsPage.WidgetStylePicker -> WidgetStyleSettings(
                    isSupporter = if (supportPurchaseState.purchasesRestored) supportPurchaseState.isSupporter else supporterPerks.isSupporter,
                    onOpenSupport = ::openSupport,
                )
                SettingsPage.AccentPicker -> AccentSettings(
                    isSupporter = if (supportPurchaseState.purchasesRestored) supportPurchaseState.isSupporter else supporterPerks.isSupporter,
                    useDynamicColor = useDynamicColor,
                    onUseDynamicColorChange = onUseDynamicColorChange,
                    onOpenSupport = ::openSupport,
                )
                SettingsPage.Support -> SupportSettings(
                    state = supportPurchaseState,
                    greetingFigures = greetingFigures,
                    greetingVisible = greetingVisible,
                    greetingNickname = greetingNickname,
                    onPurchase = { product -> (context as? Activity)?.let { supportBillingManager.launchPurchase(it, product) } },
                    onManageSubscription = {
                        uriHandler.openUri(
                            "https://play.google.com/store/account/subscriptions?sku=" +
                                "${SupportProduct.MonthlySupporter.productId}&package=${context.packageName}",
                        )
                    },
                    onOpenAppearance = ::openAppearanceFromSupport,
                    onOpenGooglePlay = {
                        uriHandler.openUri("https://play.google.com/store/apps/details?id=${context.packageName}")
                    },
                )
                SettingsPage.About -> {
                    SettingsGroup {
                        AboutRow(stringResource(R.string.app_name), stringResource(R.string.settings_about_summary, BuildConfig.VERSION_NAME))
                    }
                    SettingsGroup(stringResource(R.string.settings_section_project)) {
                        AboutRow(stringResource(R.string.settings_actua_github), stringResource(R.string.settings_actua_github_url)) {
                            uriHandler.openUri("https://github.com/azimul-kabir/actua")
                        }
                        SettingsDivider()
                        AboutRow(stringResource(R.string.settings_website), stringResource(R.string.settings_website_url)) {
                            uriHandler.openUri("https://actua.azimulkabir.com")
                        }
                        SettingsDivider()
                        AboutRow(stringResource(R.string.settings_developer_website), stringResource(R.string.settings_developer_website_url)) {
                            uriHandler.openUri("https://www.azimulkabir.com")
                        }
                        SettingsDivider()
                        AboutRow(stringResource(R.string.settings_faq), stringResource(R.string.settings_faq_description)) {
                            uriHandler.openUri("https://actua.azimulkabir.com#faq")
                        }
                        SettingsDivider()
                        AboutRow(stringResource(R.string.settings_join_discord), stringResource(R.string.settings_join_discord_description)) {
                            uriHandler.openUri("https://discord.gg/FhedEyP97f")
                        }
                        if (appReviewAvailable(context)) {
                            SettingsDivider()
                            AboutRow(stringResource(R.string.settings_rate_actua), stringResource(R.string.settings_rate_actua_description)) {
                                (context as? Activity)?.let { activity -> ratingScope.launch { launchAppReview(activity) } }
                            }
                        }
                        SettingsDivider()
                        AboutRow(
                            stringResource(R.string.settings_independent_project),
                            stringResource(R.string.settings_independent_project_description),
                        )
                        SettingsDivider()
                        AboutRow(stringResource(R.string.settings_contact), stringResource(R.string.settings_contact_url)) {
                            uriHandler.openUri("mailto:actua@azimulkabir.com")
                        }
                        SettingsDivider()
                        AboutRow(stringResource(R.string.settings_privacy_policy), stringResource(R.string.settings_privacy_policy_description)) {
                            uriHandler.openUri("https://actua.azimulkabir.com/privacy")
                        }
                        SettingsDivider()
                        AboutRow(stringResource(R.string.settings_terms_of_service), stringResource(R.string.settings_terms_of_service_description)) {
                            uriHandler.openUri("https://actua.azimulkabir.com/terms")
                        }
                        SettingsDivider()
                        AboutRow(stringResource(R.string.settings_diagnostics), stringResource(R.string.settings_diagnostics_description)) {
                            page = SettingsPage.Diagnostics
                        }
                    }
                    SettingsGroup(stringResource(R.string.settings_section_credits)) {
                        AboutRow(
                            stringResource(R.string.settings_actuali_ios),
                            stringResource(R.string.settings_actuali_ios_description),
                        )
                        SettingsDivider()
                        AboutRow(
                            stringResource(R.string.settings_actual_budget),
                            stringResource(R.string.settings_actual_budget_description),
                        ) { uriHandler.openUri("https://actualbudget.org") }
                        SettingsDivider()
                        AboutRow(
                            stringResource(R.string.settings_catppuccin),
                            stringResource(R.string.settings_catppuccin_about_description),
                        ) { uriHandler.openUri("https://github.com/catppuccin/catppuccin") }
                        SettingsDivider()
                        var showLucideLicense by rememberSaveable { mutableStateOf(false) }
                        AboutRow(
                            stringResource(R.string.settings_lucide),
                            stringResource(R.string.settings_lucide_about_description),
                        ) { showLucideLicense = true }
                        if (showLucideLicense) LucideLicenseDialog { showLucideLicense = false }
                    }
                    SettingsGroup(stringResource(R.string.settings_section_compatibility)) {
                        AboutRow(
                            stringResource(R.string.settings_android_requirement),
                            stringResource(R.string.settings_server_requirement),
                        )
                    }
                    SettingsGroup(stringResource(R.string.settings_section_license)) {
                        AboutRow(
                            stringResource(R.string.settings_gpl_license),
                            stringResource(R.string.settings_license_description),
                        )
                    }
                }
                SettingsPage.Tags, SettingsPage.Diagnostics, SettingsPage.General, SettingsPage.SupporterExtras,
                SettingsPage.HomeStartup, SettingsPage.CategoryColors -> Unit
            }
            // This screen runs behind the floating tab bar, so its last row has to clear it.
            Spacer(Modifier.height(floatingBarClearance() + Spacing.xl))
        }
    }
}

private fun datePreview(format: String): String = when (format) {
    "DD/MM/YYYY" -> "31/12/2026"
    "MM/DD/YYYY" -> "12/31/2026"
    "YYYY-MM-DD" -> "2026-12-31"
    "MM.DD.YYYY" -> "12.31.2026"
    "DD.MM.YYYY" -> "31.12.2026"
    "DD-MM-YYYY" -> "31-12-2026"
    else -> java.time.LocalDate.of(2026, 12, 31)
        .format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM))
}

/** A sample amount in the applied display formats, so symbol placement can be checked before leaving. */
private fun currencyPlacementPreview(): String =
    formatMoneyCents(123456, hideDecimalPlaces = false, respectBalanceVisibility = false)

private fun numberPreview(format: String): String = when (format) {
    "1,234.56" -> "1,234.56"
    "1.234,56" -> "1.234,56"
    "1 234,56" -> "1 234,56"
    "1’234.56" -> "1’234.56"
    "1234.56" -> "1234.56"
    "1,23,456.78" -> "1,23,456.78"
    else -> java.text.NumberFormat.getNumberInstance().format(1234.56)
}

/** A currency menu entry: the ISO [code] stored in preferences and a display-label resource. */
private data class CurrencyOption(
    @StringRes val labelRes: Int,
    val code: String,
)

private val currencyOptions = listOf(
    CurrencyOption(R.string.settings_follow_budget, EffectiveDisplayFormats.FOLLOW_BUDGET),
    CurrencyOption(R.string.settings_none, ""),
    CurrencyOption(R.string.settings_currency_bdt, "BDT"),
    CurrencyOption(R.string.settings_currency_usd, "USD"),
    CurrencyOption(R.string.settings_currency_eur, "EUR"),
    CurrencyOption(R.string.settings_currency_gbp, "GBP"),
    CurrencyOption(R.string.settings_currency_cad, "CAD"),
    CurrencyOption(R.string.settings_currency_aud, "AUD"),
    CurrencyOption(R.string.settings_currency_jpy, "JPY"),
    CurrencyOption(R.string.settings_currency_inr, "INR"),
    CurrencyOption(R.string.settings_currency_cny, "CNY"),
    CurrencyOption(R.string.settings_currency_sgd, "SGD"),
    CurrencyOption(R.string.settings_currency_aed, "AED"),
    CurrencyOption(R.string.settings_currency_sar, "SAR"),
    CurrencyOption(R.string.settings_currency_ars, "ARS"),
    CurrencyOption(R.string.settings_currency_byn, "BYN"),
    CurrencyOption(R.string.settings_currency_brl, "BRL"),
    CurrencyOption(R.string.settings_currency_chf, "CHF"),
    CurrencyOption(R.string.settings_currency_clp, "CLP"),
    CurrencyOption(R.string.settings_currency_cop, "COP"),
    CurrencyOption(R.string.settings_currency_crc, "CRC"),
    CurrencyOption(R.string.settings_currency_czk, "CZK"),
    CurrencyOption(R.string.settings_currency_dkk, "DKK"),
    CurrencyOption(R.string.settings_currency_dop, "DOP"),
    CurrencyOption(R.string.settings_currency_egp, "EGP"),
    CurrencyOption(R.string.settings_currency_gtq, "GTQ"),
    CurrencyOption(R.string.settings_currency_hkd, "HKD"),
    CurrencyOption(R.string.settings_currency_huf, "HUF"),
    CurrencyOption(R.string.settings_currency_idr, "IDR"),
    CurrencyOption(R.string.settings_currency_ils, "ILS"),
    CurrencyOption(R.string.settings_currency_irr, "IRR"),
    CurrencyOption(R.string.settings_currency_jmd, "JMD"),
    CurrencyOption(R.string.settings_currency_krw, "KRW"),
    CurrencyOption(R.string.settings_currency_lkr, "LKR"),
    CurrencyOption(R.string.settings_currency_mdl, "MDL"),
    CurrencyOption(R.string.settings_currency_mkd, "MKD"),
    CurrencyOption(R.string.settings_currency_mxn, "MXN"),
    CurrencyOption(R.string.settings_currency_myr, "MYR"),
    CurrencyOption(R.string.settings_currency_nok, "NOK"),
    CurrencyOption(R.string.settings_currency_pen, "PEN"),
    CurrencyOption(R.string.settings_currency_php, "PHP"),
    CurrencyOption(R.string.settings_currency_pkr, "PKR"),
    CurrencyOption(R.string.settings_currency_pln, "PLN"),
    CurrencyOption(R.string.settings_currency_qar, "QAR"),
    CurrencyOption(R.string.settings_currency_ron, "RON"),
    CurrencyOption(R.string.settings_currency_rsd, "RSD"),
    CurrencyOption(R.string.settings_currency_rub, "RUB"),
    CurrencyOption(R.string.settings_currency_sek, "SEK"),
    CurrencyOption(R.string.settings_currency_thb, "THB"),
    CurrencyOption(R.string.settings_currency_try, "TRY"),
    CurrencyOption(R.string.settings_currency_twd, "TWD"),
    CurrencyOption(R.string.settings_currency_tzs, "TZS"),
    CurrencyOption(R.string.settings_currency_uah, "UAH"),
    CurrencyOption(R.string.settings_currency_uyu, "UYU"),
    CurrencyOption(R.string.settings_currency_uzs, "UZS"),
    CurrencyOption(R.string.settings_currency_zar, "ZAR"),
)

/** The display label for a stored currency [code]; [noneLabel] localizes the no-currency entry. */
@Composable
private fun currencyLabel(code: String, noneLabel: String): String =
    currencyOptions.firstOrNull { it.code == code }?.let { option ->
        // The no-currency option's label is a translatable word, not a symbol-plus-code notation.
        if (option.code.isEmpty()) noneLabel else stringResource(option.labelRes)
    } ?: code.ifBlank { noneLabel }

/** An optional section [label] over a rounded card holding the section's rows. */
@Composable
private fun SettingsGroup(label: String? = null, content: @Composable ColumnScope.() -> Unit) {
    if (label != null) ActuaSectionHeader(label) else Spacer(Modifier.height(Spacing.md))
    ActuaSectionCard(content = content)
}

/** Locale-neutral sentinel value for "no default account"; only its label is translated. */
private const val DEFAULT_ACCOUNT_NONE = "\u0000"

/** Locale-neutral values for the bottom-navigation-labels choice; only their labels are translated. */
private const val BUTTON_LEFT = "left"
private const val BUTTON_RIGHT = "right"
private const val NAV_STYLE_FLOATING = "floating"
private const val NAV_STYLE_REGULAR = "regular"
private const val NAV_LABELS_ICONS_AND_NAMES = "Icons and names"
private const val NAV_LABELS_ICONS_ONLY = "Icons only"

/**
 * The display label for a persisted start-page value. The stored values are the English
 * [com.azimulkabir.actua.ui.navigation] destination labels (matched against `MainDestination.label`),
 * so they stay untranslated; the shown label resolves from the destination's own `labelRes`, so
 * destinations added later localize without extending a per-screen mapping.
 */
@Composable
private fun startPageLabel(value: String): String =
    mainDestinationLabelRes(value)?.let { stringResource(it) } ?: value

/**
 * The Support Actua page: what the user already supports with, then every option Play offers.
 * Nothing here unlocks features; prices come from Play, localized for the user's country.
 */
@Composable
private fun SupportSettings(
    state: SupportPurchaseState,
    greetingFigures: List<GreetingFigure>,
    greetingVisible: Boolean,
    greetingNickname: String,
    onPurchase: (SupportProduct) -> Unit,
    onManageSubscription: () -> Unit,
    onOpenGooglePlay: () -> Unit,
    onOpenAppearance: () -> Unit,
) {
    SettingsNote(stringResource(R.string.settings_support_intro))
    if (showGooglePlayOnlyNote(state)) {
        SettingsNote(stringResource(R.string.settings_support_play_only))
        Button(shape = actuaButtonShape(), 
            onClick = onOpenGooglePlay,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
        ) {
            Text(stringResource(R.string.settings_support_open_play))
        }
    }
    if (state.isSupporter || state.showThanks) {
        SettingsGroup {
            ActuaFormRow(
                icon = Icons.Outlined.FavoriteBorder,
                label = stringResource(R.string.settings_supporter_badge),
                value = null,
                caption = when {
                    state.showThanks -> stringResource(R.string.settings_support_purchase_thanks)
                    state.isSubscribed -> stringResource(R.string.settings_support_monthly_active)
                    else -> stringResource(R.string.settings_supporter_thanks)
                },
            )
            if (state.isSubscribed) {
                SettingsDivider()
                ActuaFormRow(
                    icon = Icons.AutoMirrored.Outlined.OpenInNew,
                    label = stringResource(R.string.settings_support_manage_subscription),
                    value = null,
                    caption = stringResource(R.string.settings_support_manage_subscription_description),
                    onClick = onManageSubscription,
                )
            }
        }
        // The supporter's own page shows the greeting whatever the Greeting toggle says.
        if (state.isSupporter && greetingVisible) GreetingCard(greetingFigures, greetingNickname, Modifier.padding(top = Spacing.md))
    }
    val offered = state.offeredOptions
    if (offered.isNotEmpty()) {
        SettingsGroup(stringResource(R.string.settings_support_options_section)) {
            offered.forEachIndexed { index, option ->
                if (index > 0) SettingsDivider()
                SupportOptionRow(
                    option = option,
                    isProcessing = state.processingProduct == option.product,
                    enabled = !state.isProcessing,
                    onClick = { onPurchase(option.product) },
                )
            }
        }
    }
    if (offered.any { it.product.kind == SupportProductKind.Permanent }) {
        SettingsNote(stringResource(R.string.settings_support_tiers_note))
    }
    SettingsNote(stringResource(R.string.settings_support_free))
    SettingsGroup {
        SettingsRow(
            stringResource(R.string.settings_appearance),
            stringResource(R.string.settings_appearance_description),
            true,
            Icons.Outlined.Palette,
            onClick = onOpenAppearance,
        )
    }
}

/** Shown only once Play has answered that it can't sell here, so it never flashes while the options load. */
internal fun showGooglePlayOnlyNote(state: SupportPurchaseState): Boolean = state.playUnavailable && !state.isSupporter

/**
 * Home screen appearance and Supporter controls.
 */
@Composable
internal fun SupporterExtras(
    isSupporter: Boolean,
    onOpenSupport: () -> Unit,
    onOpenAppIcon: () -> Unit,
    onOpenWidgetStyle: () -> Unit,
) {
    val context = LocalContext.current
    SettingsGroup(stringResource(R.string.settings_home_screen_appearance)) {
        SettingsRow(
            label = stringResource(R.string.settings_app_icon),
            detail = stringResource(R.string.settings_app_icon_description),
            enabled = true,
            icon = Icons.Outlined.Apps,
            onClick = onOpenAppIcon,
        )
        SettingsDivider()
        SupporterExtraRow(
            icon = Icons.Outlined.Widgets,
            label = stringResource(R.string.settings_widget_style),
            current = if (isSupporter) stringResource(widgetStyleLabelRes(remember { DisplayPreferences(context).widgetStyle })) else null,
            onOpen = onOpenWidgetStyle,
        )
    }
    SettingsGroup(stringResource(R.string.settings_supporter_extras_section)) {
        if (isSupporter) {
            var greeting by remember { mutableStateOf(DisplayPreferences(context).greetingEnabled) }
            SettingsToggle(
                stringResource(R.string.settings_greeting),
                stringResource(R.string.settings_greeting_description),
                greeting,
            ) {
                greeting = it
                DisplayPreferences(context).greetingEnabled = it
            }
            SettingsDivider()
            var nickname by remember { mutableStateOf(DisplayPreferences(context).greetingNickname) }
            OutlinedTextField(
                value = nickname,
                onValueChange = {
                    nickname = it.take(GreetingNickname.MAX_NICKNAME_LENGTH)
                    DisplayPreferences(context).greetingNickname = nickname
                },
                label = { Text(stringResource(R.string.settings_greeting_nickname)) },
                supportingText = { Text(stringResource(R.string.settings_greeting_nickname_description)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            )
            SettingsDivider()
            var celebrations by remember { mutableStateOf(DisplayPreferences(context).celebrationsEnabled) }
            SettingsToggle(
                stringResource(R.string.settings_celebrations),
                stringResource(R.string.settings_celebrations_description),
                celebrations,
            ) {
                celebrations = it
                DisplayPreferences(context).celebrationsEnabled = it
            }
        } else {
            SupporterExtraRow(
                icon = Icons.Outlined.Lock,
                label = stringResource(R.string.settings_greeting),
                current = null,
                onOpen = onOpenSupport,
            )
            SettingsDivider()
            SupporterExtraRow(
                icon = Icons.Outlined.Lock,
                label = stringResource(R.string.settings_greeting_nickname),
                current = null,
                onOpen = onOpenSupport,
            )
            SettingsDivider()
            ActuaFormRow(
                icon = Icons.Outlined.Lock,
                label = stringResource(R.string.settings_celebrations),
                value = stringResource(R.string.settings_supporter_extras_marker),
                onClick = onOpenSupport,
            )
        }
    }
}

/** The accent color row: the current palette, or Material You when it is on. Opens the accent picker. */
@Composable
private fun AccentColorRow(useDynamicColor: Boolean, onOpen: () -> Unit) {
    val context = LocalContext.current
    ActuaFormRow(
        icon = Icons.Outlined.Palette,
        label = stringResource(R.string.settings_accent_color),
        value = stringResource(
            when {
                useDynamicColor && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S -> R.string.settings_accent_material_you
                DisplayPreferences(context).catppuccinEnabled -> R.string.settings_catppuccin
                else -> accentLabelRes(DisplayPreferences(context).accent)
            },
        ),
        onClick = onOpen,
    )
}

/** One supporter extra: its current choice for a supporter, or the "Supporter" marker that leads to the Support page. */
@Composable
private fun SupporterExtraRow(icon: ImageVector, label: String, current: String?, onOpen: () -> Unit) {
    ActuaFormRow(
        icon = if (current == null) Icons.Outlined.Lock else icon,
        label = label,
        value = current ?: stringResource(R.string.settings_supporter_extras_marker),
        onClick = onOpen,
    )
}

@Composable
private fun SupportOptionRow(option: SupportOption, isProcessing: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val (icon, labelRes, captionRes) = when (option.product) {
        SupportProduct.MonthlySupporter -> Triple(
            Icons.Outlined.Autorenew,
            R.string.settings_support_monthly_title,
            R.string.settings_support_monthly_description,
        )
        // Every price is the same badge: only the cheapest row explains it, the note below covers the rest.
        SupportProduct.SupporterBadge -> Triple(
            Icons.Outlined.FavoriteBorder,
            R.string.settings_supporter_badge,
            R.string.settings_supporter_description,
        )
        SupportProduct.SupporterTier2,
        SupportProduct.SupporterTier3,
        SupportProduct.SupporterTier4,
        -> Triple(Icons.Outlined.FavoriteBorder, R.string.settings_supporter_badge, null)
    }
    // A subscription price ("BDT 125.00 / month") is too long to sit beside the title without
    // squeezing the description, so it gets its own line under the title instead.
    val isSubscription = option.product.kind == SupportProductKind.Subscription
    ActuaFormRow(
        icon = icon,
        label = stringResource(labelRes),
        value = if (isSubscription) stringResource(R.string.settings_support_monthly_price, option.priceLabel) else null,
        caption = captionRes?.let { stringResource(it) },
        supportingValue = if (isSubscription) null else option.priceLabel,
        enabled = enabled,
        trailing = if (isProcessing) {
            { CircularProgressIndicator(Modifier.padding(start = Spacing.sm).size(18.dp), strokeWidth = 2.dp) }
        } else {
            null
        },
        onClick = onClick,
    )
}

/** Divider between text-only rows of a settings card. */
@Composable
private fun SettingsDivider() {
    ActuaCardDivider(inset = Spacing.screenHorizontal)
}

@Composable
private fun SettingsNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = Spacing.screenHorizontal + Spacing.xs, vertical = Spacing.sm),
    )
}

/** One entry of a [SettingsChoice] menu: the stored [value] with the [label] shown for it. */
private data class SettingsChoiceOption(
    val value: String,
    val label: String,
)

/** A row showing the current [value] (and an optional [preview]); tapping it opens a menu of [options]. */
@Composable
private fun SettingsChoice(
    label: String,
    value: String,
    options: List<String>,
    preview: String? = null,
    onChange: (String) -> Unit,
) = SettingsChoice(label, value, options.map { SettingsChoiceOption(it, it) }, preview, onChange)

@Composable
private fun appLockTimeoutLabel(timeout: AppLockTimeout): String = stringResource(
    when (timeout) {
        AppLockTimeout.IMMEDIATELY -> R.string.app_lock_timeout_immediately
        AppLockTimeout.ONE_MINUTE -> R.string.app_lock_timeout_1_minute
        AppLockTimeout.FIVE_MINUTES -> R.string.app_lock_timeout_5_minutes
        AppLockTimeout.FIFTEEN_MINUTES -> R.string.app_lock_timeout_15_minutes
    },
)

/**
 * As above, for choices whose stored value and displayed label differ (e.g. the app language).
 * Renamed on the JVM so it can overload the string-options variant despite generics erasure.
 */
@JvmName("SettingsChoiceWithOptions")
@Composable
private fun SettingsChoice(
    label: String,
    value: String,
    options: List<SettingsChoiceOption>,
    preview: String? = null,
    onChange: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.value == value }?.label ?: value
    Box {
        ActuaListRow(
            title = { Text(label, style = MaterialTheme.typography.bodyLarge) },
            subtitle = {
                Text(selectedLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                preview?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            trailing = {
                Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            },
            onClick = { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.distinctBy { it.value }.forEach { option ->
                DropdownMenuItem(text = { Text(option.label) }, onClick = {
                    expanded = false
                    onChange(option.value)
                })
            }
        }
    }
}

@Composable
private fun SettingsToggle(
    label: String,
    detail: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ActuaListRow(
        title = { Text(label, style = MaterialTheme.typography.bodyLarge) },
        subtitle = { Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        trailing = { Switch(checked = checked, onCheckedChange = onCheckedChange) },
        onClick = { onCheckedChange(!checked) },
    )
}

/**
 * A navigation row. With an [icon] it is an [ActuaFormRow] like the Add transaction fields;
 * without one it lines up with the text-only toggle and choice rows it shares a card with.
 */
@Composable
private fun SettingsRow(
    label: String,
    detail: String,
    enabled: Boolean = false,
    icon: ImageVector? = null,
    onClick: () -> Unit = {},
) {
    val shownDetail = if (enabled) detail else stringResource(R.string.settings_coming_with_backend, detail)
    if (icon != null) {
        ActuaFormRow(icon = icon, label = label, value = null, caption = shownDetail, enabled = enabled, onClick = onClick)
    } else ActuaListRow(
        title = { Text(label, style = MaterialTheme.typography.bodyLarge) },
        subtitle = {
            Text(shownDetail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        trailing = {
            if (enabled) Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        enabled = enabled,
        onClick = onClick,
    )
}

/** Lucide's ISC license (with the MIT notice for its Feather-derived icons), shipped with the icon pack. */
@Composable
private fun LucideLicenseDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val license = remember(context) {
        context.resources.openRawResource(R.raw.lucide_license).bufferedReader().use { it.readText() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_lucide)) },
        text = {
            Text(
                license,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) } },
    )
}

/** A text row on the About page; with [onClick] it opens a link and shows a chevron. */
@Composable
private fun AboutRow(title: String, detail: String, onClick: (() -> Unit)? = null) {
    ActuaListRow(
        title = { Text(title, style = MaterialTheme.typography.bodyLarge) },
        subtitle = {
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        trailing = onClick?.let {
            { Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        },
        onClick = onClick,
    )
}

@StringRes
internal fun supporterDescriptionRes(state: SupportPurchaseState): Int = when {
    state.isSupporter -> R.string.settings_support_thank_you
    else -> R.string.settings_support_description
}
