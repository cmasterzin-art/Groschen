package com.azimulkabir.actua.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.theme.Spacing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.ui.banksync.BankSyncScreen
import com.azimulkabir.actua.ui.banksync.EnableBankingUiState

/** The Bank Sync detail screen, kept out of AppNavigation's destination lambda (JVM method size). */
@Composable
internal fun BankSyncRoute(
    modifier: Modifier,
    onBack: () -> Unit,
    repository: ActuaRepository,
    state: BankSyncProviderState,
    actions: BankSyncNavigationActions,
    accounts: List<Account>,
    syncOnOpen: Boolean,
    onSyncOnOpenChange: (Boolean) -> Unit,
    onDiagnostics: () -> Unit,
    mutate: (label: Int, action: () -> Boolean) -> Unit,
) {
    if (repository.activeMetadata?.isDemo == true) {
        Column(modifier) {
            ActuaScreenHeader(title = stringResource(R.string.fs_bank_sync_title), onBack = onBack)
            Text(stringResource(R.string.onboarding_demo_note), Modifier.padding(Spacing.lg))
        }
        return
    }
    // Load on entry, including restored destinations that did not run a navigation click handler.
    LaunchedEffect(repository) { actions.loadBankSyncProviderStatus() }
    val enableBankingFlow = actions.enableBankingFlow
    BankSyncScreen(
        modifier = modifier,
        onBack = onBack,
        simpleFinConfigured = state.simpleFinConfigured.value,
        goCardlessConfigured = state.goCardlessConfigured.value,
        pluggyAiConfigured = state.pluggyAiConfigured.value,
        akahuConfigured = state.akahuConfigured.value,
        linkedAccounts = accounts.filter { it.bankSyncSource != null },
        linkableAccounts = accounts.filter { it.bankSyncSource == null && !it.closed },
        syncOnOpen = syncOnOpen,
        onSyncOnOpenChange = onSyncOnOpenChange,
        onDiagnostics = onDiagnostics,
        onSaveSimpleFinToken = actions.saveSimpleFinToken,
        simpleFinDiscovery = state.simpleFinDiscovery.value,
        onDiscoverSimpleFin = actions.discoverSimpleFinAccounts,
        onSaveGoCardlessCredentials = actions.saveGoCardlessCredentials,
        goCardlessInstitutions = state.goCardlessInstitutions.value,
        goCardlessInstitutionsLoading = state.goCardlessInstitutionsLoading.value,
        onLoadGoCardlessInstitutions = actions.loadGoCardlessInstitutions,
        onStartGoCardlessAuthorization = actions.startGoCardlessAuthorization,
        goCardlessDiscovery = state.goCardlessDiscovery.value,
        onCheckGoCardlessAccounts = actions.checkGoCardlessAccounts,
        enableBanking = EnableBankingUiState(
            configured = state.enableBankingConfigured.value,
            banks = enableBankingFlow.banks.map { it.name },
            banksLoading = enableBankingFlow.banksLoading,
            discovery = enableBankingFlow.discovery,
        ),
        onSaveEnableBankingCredentials = actions.saveEnableBankingCredentials,
        onLoadEnableBankingBanks = enableBankingFlow::loadBanks,
        onAuthorizeEnableBanking = { name ->
            enableBankingFlow.banks.firstOrNull { it.name == name }?.let(enableBankingFlow::authorize)
        },
        onSavePluggyAiCredentials = actions.savePluggyAiCredentials,
        pluggyAiDiscovery = state.pluggyAiDiscovery.value,
        onDiscoverPluggyAi = actions.discoverPluggyAiAccounts,
        onSaveAkahuCredentials = actions.saveAkahuCredentials,
        akahuDiscovery = state.akahuDiscovery.value,
        onDiscoverAkahu = actions.discoverAkahuAccounts,
        syncSettingsFor = { account -> repository.bankSyncSettings(account.id) },
        onSyncSettingChange = { account, flag, value ->
            mutate(R.string.navigation_saving_sync_setting) { repository.setBankSyncFlag(account.id, flag, value) }
        },
        onSaveMappings = { account, payment, deposit ->
            mutate(R.string.navigation_saving_sync_setting) { repository.setBankSyncMappings(account.id, payment, deposit) }
        },
        canStorePerBudgetCredentials = repository.canStorePerBudgetCredentials(),
        localBudget = !repository.isServerBacked,
        pluggyAiOnDevice = !repository.isServerBacked || state.pluggyAiOnDevice.value,
        devicePluggy = state.devicePluggy.value,
        devicePluggyActions = actions.devicePluggy,
        onLinkExisting = { discovered, account, source -> actions.linkBankAccount(discovered, account, source) },
        onCreateAndLink = { discovered, name, offBudget, source -> actions.createAndLinkBankAccount(discovered, name, offBudget, source) },
        onUnlink = actions.unlinkBankAccount,
    )
}
