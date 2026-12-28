package com.azimulkabir.actua.ui.banksync

import com.azimulkabir.actua.ui.components.ActuaSectionCard
import com.azimulkabir.actua.ui.theme.actuaButtonShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.azimulkabir.actua.data.bank.pluggy.PluggyItemIds
import com.azimulkabir.actua.data.bank.pluggy.PluggyProfileSlot
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.BankSyncAccountSettings
import com.azimulkabir.actua.data.bank.BankSyncFlag
import com.azimulkabir.actua.data.bank.BankSyncMappings
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.ui.components.ActuaCardDivider
import com.azimulkabir.actua.ui.components.ActuaFormTextField
import com.azimulkabir.actua.ui.components.ActuaListRow
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.components.ActuaSheetAction
import com.azimulkabir.actua.ui.components.ActuaSheetCard
import com.azimulkabir.actua.ui.components.ActuaSheetContent
import com.azimulkabir.actua.ui.components.ActuaSheetTitle
import com.azimulkabir.actua.ui.theme.Sizes
import com.azimulkabir.actua.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A bank-sync provider account discovered on the server, not yet linked to an Actua account. */
/** A provider account to link; [bankId] and [bankName] become Actual's `banks` row. */
data class DiscoveredBankAccount(
    val id: String, val label: String, val subtitle: String? = null,
    val bankId: String? = null, val bankName: String? = null,
    val pluggyOrigin: String? = null,
)

/** A cofrinho is money set aside, not this month's money, so its new account starts off budget. */
internal fun startsOffBudget(discovered: DiscoveredBankAccount): Boolean =
    discovered.id.startsWith(com.azimulkabir.actua.data.bank.pluggy.PluggyInvestmentFeed.INVESTMENT_PREFIX)

/** The discovered row's subtitle: a cofrinho is marked as one (spec 1b.1), before its bank. */
internal fun discoveredSubtitle(discovered: DiscoveredBankAccount, cofrinhoLabel: String): String? =
    if (startsOffBudget(discovered)) listOfNotNull(cofrinhoLabel, discovered.subtitle).joinToString(" · ") else discovered.subtitle

sealed class DiscoveryState {
    data object Idle : DiscoveryState()
    data object Loading : DiscoveryState()
    /** [problems]: e.g. a Pluggy bank whose consent must be renewed while the others list fine. */
    data class Available(
        val accounts: List<DiscoveredBankAccount>,
        val problems: List<String> = emptyList(),
        val notes: List<String> = emptyList(),
    ) : DiscoveryState()
    /** e.g. GoCardless still awaiting the user's bank authorization. */
    data class Pending(val message: String) : DiscoveryState()
    data class Error(val message: String) : DiscoveryState()
}

/** Only non-sensitive UI state. Draft credentials never enter this object or saved instance state. */
data class DevicePluggyUiState(
    val routeReady: Boolean = true,
    val routeReadFailed: Boolean = false,
    val configured: Set<PluggyProfileSlot> = emptySet(),
    val discovery: Map<PluggyProfileSlot, DiscoveryState> = emptyMap(),
    val changing: Set<PluggyProfileSlot> = emptySet(),
    val revision: Map<PluggyProfileSlot, Int> = emptyMap(),
)

data class DevicePluggyUiActions(
    val retry: () -> Unit = {},
    val save: (PluggyProfileSlot, String, String, String) -> Unit = { _, _, _, _ -> },
    val remove: (PluggyProfileSlot) -> Unit = {},
    val discover: (PluggyProfileSlot) -> Unit = {},
)

data class GoCardlessInstitutionUi(val id: String, val name: String)

data class EnableBankingUiState(
    val configured: Boolean = false,
    val banks: List<String> = emptyList(),
    val banksLoading: Boolean = false,
    val discovery: DiscoveryState = DiscoveryState.Idle,
)

/** Countries Enable Banking offers banks in; the server filters `/aspsps` by ISO code. */
internal val enableBankingCountries = listOf(
    "AT", "BE", "BG", "HR", "CY", "CZ", "DK", "EE", "FI", "FR", "DE", "GR", "HU", "IS", "IE", "IT",
    "LV", "LT", "LU", "MT", "NL", "NO", "PL", "PT", "RO", "SK", "SI", "ES", "SE", "CH", "GB",
)

/** Localized status line for a linked bank-sync account; null while healthy. */
@Composable
private fun bankSyncStatusLabel(status: String?): String? = when (status) {
    null, "ok" -> null
    "reauth-required" -> stringResource(R.string.fs_status_needs_reauth)
    "attention-required" -> stringResource(R.string.fs_status_needs_attention)
    "rate-limit-exceeded" -> stringResource(R.string.fs_status_rate_limited)
    "timed-out" -> stringResource(R.string.fs_status_timed_out)
    "server-down" -> stringResource(R.string.fs_status_server_down)
    "account-missing" -> stringResource(R.string.fs_status_account_missing)
    else -> stringResource(R.string.fs_status_sync_problem)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankSyncScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    simpleFinConfigured: Boolean,
    goCardlessConfigured: Boolean,
    pluggyAiConfigured: Boolean = false,
    akahuConfigured: Boolean = false,
    linkedAccounts: List<Account>,
    linkableAccounts: List<Account>,
    syncOnOpen: Boolean = false,
    onSyncOnOpenChange: (Boolean) -> Unit = {},
    /** Groschen only: opens the connection diagnostics; the row shows only for Pluggy on this device. */
    onDiagnostics: () -> Unit = {},
    onSaveSimpleFinToken: (String) -> Unit,
    simpleFinDiscovery: DiscoveryState,
    onDiscoverSimpleFin: () -> Unit,
    onSaveGoCardlessCredentials: (secretId: String, secretKey: String) -> Unit,
    goCardlessInstitutions: List<GoCardlessInstitutionUi>,
    goCardlessInstitutionsLoading: Boolean,
    onLoadGoCardlessInstitutions: (country: String) -> Unit,
    onStartGoCardlessAuthorization: (institutionId: String) -> Unit,
    goCardlessDiscovery: DiscoveryState,
    onCheckGoCardlessAccounts: () -> Unit,
    enableBanking: EnableBankingUiState = EnableBankingUiState(),
    onSaveEnableBankingCredentials: (applicationId: String, secretKey: String) -> Unit = { _, _ -> },
    onLoadEnableBankingBanks: (country: String) -> Unit = {},
    onAuthorizeEnableBanking: (bankName: String) -> Unit = {},
    onSavePluggyAiCredentials: (clientId: String, clientSecret: String, itemIds: String, perBudget: Boolean) -> Unit = { _, _, _, _ -> },
    pluggyAiDiscovery: DiscoveryState = DiscoveryState.Idle,
    onDiscoverPluggyAi: () -> Unit = {},
    onSaveAkahuCredentials: (userToken: String, appToken: String) -> Unit = { _, _ -> },
    akahuDiscovery: DiscoveryState = DiscoveryState.Idle,
    onDiscoverAkahu: () -> Unit = {},
    syncSettingsFor: (Account) -> BankSyncAccountSettings? = { null },
    onSyncSettingChange: (Account, BankSyncFlag, Boolean) -> Unit = { _, _, _ -> },
    onSaveMappings: (Account, payment: Map<String, String>, deposit: Map<String, String>) -> Unit = { _, _, _ -> },
    canStorePerBudgetCredentials: Boolean = false,
    /** Pluggy credentials live on this device (no server, or already saved here). */
    pluggyAiOnDevice: Boolean = false,
    localBudget: Boolean = false,
    devicePluggy: DevicePluggyUiState = DevicePluggyUiState(),
    devicePluggyActions: DevicePluggyUiActions = DevicePluggyUiActions(),
    onLinkExisting: (DiscoveredBankAccount, Account, source: String) -> Unit,
    onCreateAndLink: (DiscoveredBankAccount, name: String, offBudget: Boolean, source: String) -> Unit,
    onUnlink: (Account) -> Unit,
) {
    var expanded by remember(localBudget) { mutableStateOf(if (localBudget) "pluggyai" else null) }
    var linkingSource by remember { mutableStateOf<Pair<DiscoveredBankAccount, String>?>(null) }
    var settingsAccount by remember { mutableStateOf<Account?>(null) }
    var unlinkId by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        ActuaScreenHeader(title = stringResource(R.string.fs_bank_sync_title), onBack = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = floatingBarClearance() + Spacing.xl)) {
            if (linkedAccounts.isNotEmpty()) {
                ActuaSectionCard(Modifier.padding(vertical = Spacing.sm)) {
                    ActuaListRow(
                        title = { Text(stringResource(R.string.fs_bank_sync_on_open)) },
                        subtitle = { Text(stringResource(R.string.fs_bank_sync_on_open_desc), style = MaterialTheme.typography.bodySmall) },
                        onClick = { onSyncOnOpenChange(!syncOnOpen) },
                        trailing = { Switch(checked = syncOnOpen, onCheckedChange = null) },
                    )
                }
                SectionLabel(stringResource(R.string.fs_linked_accounts))
                ActuaSectionCard {
                    linkedAccounts.forEachIndexed { index, account ->
                        if (index > 0) ActuaCardDivider(inset = Spacing.screenHorizontal)
                        val statusLabel = bankSyncStatusLabel(account.bankSyncStatus)
                        ActuaListRow(
                            title = { Text(account.name) },
                            subtitle = {
                                Column {
                                    Text(
                                        statusLabel ?: ((when {
                                            account.isCofrinho -> stringResource(R.string.cofrinhos_title)
                                            account.bankSyncSource == "pluggyai" -> stringResource(R.string.fs_provider_pluggyai)
                                            else -> account.bankSyncSource.orEmpty()
                                        }).ifBlank {
                                            stringResource(R.string.fs_bank_sync_linked)
                                        } + " · " + stringResource(R.string.fs_sync_settings)),
                                        color = if (statusLabel != null) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    LastBankSyncLabel(account.bankSyncLastSync)
                                }
                            },
                            onClick = { settingsAccount = account },
                            trailing = { TextButton(onClick = { unlinkId = account.id }) { Text(stringResource(R.string.fs_unlink)) } },
                        )
                    }
                }
            }
            if (devicePluggy.configured.isNotEmpty()) {
                ActuaSectionCard(Modifier.padding(vertical = Spacing.sm)) {
                    ActuaListRow(
                        title = { Text(stringResource(R.string.diag_title)) },
                        subtitle = { Text(stringResource(R.string.diag_intro), style = MaterialTheme.typography.bodySmall) },
                        onClick = onDiagnostics,
                    )
                }
            }
            SectionLabel(stringResource(R.string.fs_bank_sync_providers))
            ActuaSectionCard {
                if (!localBudget) {
                    ProviderRow(
                        name = stringResource(R.string.fs_provider_simplefin), configured = simpleFinConfigured,
                        expanded = expanded == "simpleFin",
                        onClick = { expanded = if (expanded == "simpleFin") null else "simpleFin" },
                    ) {
                        SimpleFinSetup(
                            configured = simpleFinConfigured,
                            onSaveToken = onSaveSimpleFinToken,
                            discovery = simpleFinDiscovery,
                            onDiscover = onDiscoverSimpleFin,
                            onLink = { linkingSource = it to "simpleFin" },
                        )
                    }
                    ActuaCardDivider(inset = Spacing.screenHorizontal)
                    ProviderRow(
                        name = stringResource(R.string.fs_provider_gocardless), configured = goCardlessConfigured,
                        expanded = expanded == "goCardless",
                        onClick = { expanded = if (expanded == "goCardless") null else "goCardless" },
                    ) {
                        GoCardlessSetup(
                            configured = goCardlessConfigured,
                            onSaveCredentials = onSaveGoCardlessCredentials,
                            institutions = goCardlessInstitutions,
                            institutionsLoading = goCardlessInstitutionsLoading,
                            onLoadInstitutions = onLoadGoCardlessInstitutions,
                            onAuthorize = onStartGoCardlessAuthorization,
                            discovery = goCardlessDiscovery,
                            onCheckAccounts = onCheckGoCardlessAccounts,
                            onLink = { linkingSource = it to "goCardless" },
                        )
                    }
                    ActuaCardDivider(inset = Spacing.screenHorizontal)
                    ProviderRow(
                        name = stringResource(R.string.fs_provider_enable_banking), configured = enableBanking.configured,
                        expanded = expanded == "enableBanking",
                        onClick = { expanded = if (expanded == "enableBanking") null else "enableBanking" },
                    ) {
                        EnableBankingSetup(
                            state = enableBanking,
                            onSaveCredentials = onSaveEnableBankingCredentials,
                            onLoadBanks = onLoadEnableBankingBanks,
                            onAuthorize = onAuthorizeEnableBanking,
                            onLink = { linkingSource = it to "enableBanking" },
                        )
                    }
                    ActuaCardDivider(inset = Spacing.screenHorizontal)
                }
                ProviderRow(
                    name = stringResource(R.string.fs_provider_pluggyai),
                    configured = if (localBudget || pluggyAiOnDevice) devicePluggy.configured.isNotEmpty() else pluggyAiConfigured,
                    expanded = expanded == "pluggyai",
                    onClick = { expanded = if (expanded == "pluggyai") null else "pluggyai" },
                ) {
                    if (!devicePluggy.routeReady) {
                        if (devicePluggy.routeReadFailed) {
                            Text(stringResource(R.string.pluggy_profiles_unavailable), style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = devicePluggyActions.retry) { Text(stringResource(R.string.disconnect_try_again)) }
                        } else {
                            DiscoveryResults(DiscoveryState.Loading) {}
                        }
                    } else if (localBudget || pluggyAiOnDevice) {
                        DevicePluggyProfiles(devicePluggy, devicePluggyActions) { linkingSource = it to "pluggyai" }
                    } else {
                        PluggyAiSetup(
                            configured = pluggyAiConfigured,
                            canStorePerBudget = canStorePerBudgetCredentials,
                            onSaveCredentials = onSavePluggyAiCredentials,
                            discovery = pluggyAiDiscovery,
                            onDiscover = onDiscoverPluggyAi,
                            onLink = { linkingSource = it to "pluggyai" },
                        )
                    }
                }
                if (!localBudget) {
                    ActuaCardDivider(inset = Spacing.screenHorizontal)
                    ProviderRow(
                        name = stringResource(R.string.fs_provider_akahu), configured = akahuConfigured,
                        expanded = expanded == "akahu",
                        onClick = { expanded = if (expanded == "akahu") null else "akahu" },
                    ) {
                        AkahuSetup(
                            configured = akahuConfigured,
                            onSaveCredentials = onSaveAkahuCredentials,
                            discovery = akahuDiscovery,
                            onDiscover = onDiscoverAkahu,
                            onLink = { linkingSource = it to "akahu" },
                        )
                    }
                }
            }
        }
    }

    // A confirmation targets a currently linked account, never a row index or a stale Account.
    linkedAccounts.firstOrNull { it.id == unlinkId }?.let { account ->
        AlertDialog(
            onDismissRequest = { unlinkId = null },
            title = { Text(stringResource(R.string.g080_banksync_unlink_title, account.name)) },
            text = { Text(stringResource(R.string.g080_banksync_unlink_body)) },
            confirmButton = {
                TextButton(onClick = { unlinkId = null; onUnlink(account) }) { Text(stringResource(R.string.fs_unlink)) }
            },
            dismissButton = {
                TextButton(onClick = { unlinkId = null }) { Text(stringResource(R.string.fs_cancel)) }
            },
        )
    }
    settingsAccount?.let { account ->
        SyncSettingsSheet(
            account = account,
            loadSettings = syncSettingsFor,
            onChange = { flag, value -> onSyncSettingChange(account, flag, value) },
            onSaveMappings = { payment, deposit -> onSaveMappings(account, payment, deposit) },
            onDismiss = { settingsAccount = null },
        )
    }

    linkingSource?.let { (discovered, source) ->
        LinkAccountSheet(
            discovered = discovered,
            profile = if (source == "pluggyai" && (localBudget || pluggyAiOnDevice)) {
                stringResource(R.string.pluggy_profile_number, com.azimulkabir.actua.data.bank.pluggy.PluggyProfileIds.slot(discovered.id).ordinal + 1)
            } else null,
            candidates = linkableAccounts,
            onDismiss = { linkingSource = null },
            onLinkExisting = { account -> onLinkExisting(discovered, account, source); linkingSource = null },
            onCreateNew = { name, offBudget -> onCreateAndLink(discovered, name, offBudget, source); linkingSource = null },
        )
    }
}

/** last_sync is a successful bank import in epoch milliseconds, not discovery or a failed attempt. */
@Composable
private fun LastBankSyncLabel(raw: String?) {
    val context = LocalContext.current
    val stamp = recordedBankSyncMillis(raw)?.let { java.util.Date(it) }
    val label = if (stamp != null) {
        val date = android.text.format.DateFormat.getDateFormat(context).format(stamp)
        val time = android.text.format.DateFormat.getTimeFormat(context).format(stamp)
        stringResource(R.string.g080_banksync_last_ok, date, time)
    } else stringResource(R.string.g080_banksync_no_history)
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(
            start = Spacing.screenHorizontal + Spacing.xs, end = Spacing.screenHorizontal,
            top = 20.dp, bottom = 6.dp,
        ),
    )
}

@Composable
private fun ProviderRow(
    name: String,
    configured: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column {
        ActuaListRow(
            title = { Text(name) },
            subtitle = {
                Text(
                    stringResource(
                        if (configured) R.string.fs_provider_configured else R.string.fs_provider_not_configured,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (configured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            onClick = onClick,
        )
        if (expanded) {
            Column(Modifier.padding(start = Spacing.screenHorizontal, end = Spacing.screenHorizontal, bottom = Spacing.md)) { content() }
        }
    }
}

/** Server-wide bank sync secrets can be used by every user of that Actual server (upstream #9439). */
@Composable
private fun SharedCredentialsNote(perBudgetAvailable: Boolean = false) {
    Text(
        stringResource(if (perBudgetAvailable) R.string.fs_shared_credentials_note_per_budget else R.string.fs_shared_credentials_note),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(Spacing.sm))
}

@Composable
private fun SimpleFinSetup(
    configured: Boolean,
    onSaveToken: (String) -> Unit,
    discovery: DiscoveryState,
    onDiscover: () -> Unit,
    onLink: (DiscoveredBankAccount) -> Unit,
) {
    var token by remember { mutableStateOf("") }
    Column {
        Text(
            stringResource(R.string.fs_simplefin_token_hint),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.sm))
        SharedCredentialsNote()
        OutlinedTextField(
            value = token, onValueChange = { token = it },
            label = { Text(stringResource(R.string.fs_setup_token)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Spacing.sm))
        Button(shape = actuaButtonShape(), onClick = { onSaveToken(token); token = "" }, enabled = token.isNotBlank()) { Text(stringResource(R.string.fs_save)) }
        if (configured) {
            Spacer(Modifier.height(Spacing.sm))
            Button(shape = actuaButtonShape(), onClick = onDiscover, enabled = discovery != DiscoveryState.Loading) { Text(stringResource(R.string.fs_discover_accounts)) }
            DiscoveryResults(discovery, onLink)
        }
    }
}

@Composable
private fun GoCardlessSetup(
    configured: Boolean,
    onSaveCredentials: (String, String) -> Unit,
    institutions: List<GoCardlessInstitutionUi>,
    institutionsLoading: Boolean,
    onLoadInstitutions: (String) -> Unit,
    onAuthorize: (String) -> Unit,
    discovery: DiscoveryState,
    onCheckAccounts: () -> Unit,
    onLink: (DiscoveredBankAccount) -> Unit,
) {
    var secretId by remember { mutableStateOf("") }
    var secretKey by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("GB") }
    var countryMenuOpen by remember { mutableStateOf(false) }
    var bankMenuOpen by remember { mutableStateOf(false) }
    Column {
        Text(
            stringResource(R.string.fs_gocardless_notice),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.sm))
        SharedCredentialsNote()
        OutlinedTextField(secretId, { secretId = it }, label = { Text(stringResource(R.string.fs_secret_id)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(Spacing.xs))
        OutlinedTextField(secretKey, { secretKey = it }, label = { Text(stringResource(R.string.fs_secret_key)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(Spacing.sm))
        Button(shape = actuaButtonShape(), onClick = { onSaveCredentials(secretId, secretKey); secretId = ""; secretKey = "" },
            enabled = secretId.isNotBlank() && secretKey.isNotBlank()) { Text(stringResource(R.string.fs_save)) }
        if (configured) {
            Spacer(Modifier.height(Spacing.md))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { countryMenuOpen = true }) { Text(stringResource(R.string.fs_country_label, country)) }
                DropdownMenu(countryMenuOpen, { countryMenuOpen = false }) {
                    listOf("GB", "DE", "FR", "ES", "IT", "NL", "IE", "SE").forEach { code ->
                        DropdownMenuItem(text = { Text(code) }, onClick = { country = code; countryMenuOpen = false; onLoadInstitutions(code) })
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (institutionsLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp))
            }
            if (institutions.isNotEmpty()) {
                Box {
                    TextButton(onClick = { bankMenuOpen = true }) { Text(stringResource(R.string.fs_choose_bank)) }
                    DropdownMenu(bankMenuOpen, { bankMenuOpen = false }) {
                        institutions.forEach { bank ->
                            DropdownMenuItem(text = { Text(bank.name) }, onClick = { bankMenuOpen = false; onAuthorize(bank.id) })
                        }
                    }
                }
            }
            Spacer(Modifier.height(Spacing.sm))
            Button(shape = actuaButtonShape(), onClick = onCheckAccounts, enabled = discovery != DiscoveryState.Loading) {
                Text(stringResource(R.string.fs_gocardless_check_accounts))
            }
            DiscoveryResults(discovery, onLink)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DevicePluggyProfiles(
    state: DevicePluggyUiState,
    actions: DevicePluggyUiActions,
    onLink: (DiscoveredBankAccount) -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf<PluggyProfileSlot?>(null) }
    val slot = selected ?: state.configured.singleOrNull() ?: PluggyProfileSlot.PRIMARY
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            PluggyProfileSlot.entries.forEachIndexed { index, choice ->
                SegmentedButton(
                    selected = slot == choice,
                    onClick = { selected = choice },
                    shape = SegmentedButtonDefaults.itemShape(index, PluggyProfileSlot.entries.size),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.pluggy_profile_number, index + 1))
                        Text(
                            stringResource(if (choice in state.configured) R.string.fs_provider_configured else R.string.fs_provider_not_configured),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
        Text(stringResource(R.string.pluggy_profiles_help), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        // A different profile gets a fresh form: neither drafts nor destructive confirmations cross slots.
        key(slot, state.revision[slot]) {
            PluggyAiSetup(
                configured = slot in state.configured, canStorePerBudget = false, deviceSlot = slot,
                changing = slot in state.changing, onRemoveFromDevice = { actions.remove(slot) },
                onSaveCredentials = { id, secret, items, _ -> actions.save(slot, id, secret, items) },
                discovery = state.discovery[slot] ?: DiscoveryState.Idle,
                onDiscover = { actions.discover(slot) }, onLink = onLink,
            )
        }
    }
}

@Composable
private fun PluggyAiSetup(
    configured: Boolean,
    canStorePerBudget: Boolean,
    deviceSlot: PluggyProfileSlot? = null,
    changing: Boolean = false,
    onRemoveFromDevice: () -> Unit = {},
    onSaveCredentials: (clientId: String, clientSecret: String, itemIds: String, perBudget: Boolean) -> Unit,
    discovery: DiscoveryState,
    onDiscover: () -> Unit,
    onLink: (DiscoveredBankAccount) -> Unit,
) {
    val onDevice = deviceSlot != null
    var editing by remember(configured, onDevice) { mutableStateOf(false) }
    var confirmRemoval by remember { mutableStateOf(false) }
    val busy = changing || discovery == DiscoveryState.Loading
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (onDevice) {
            Text(stringResource(R.string.pluggy_device_note),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(stringResource(R.string.fs_pluggyai_note),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SharedCredentialsNote(perBudgetAvailable = canStorePerBudget)
        }
        if (configured && !editing) {
            val shouldRetry = onDevice && discovery.needsPluggyDiscoveryRetry()
            Button(shape = actuaButtonShape(), modifier = Modifier.fillMaxWidth(), onClick = onDiscover, enabled = !busy) {
                Text(stringResource(if (shouldRetry) R.string.g080_banksync_retry else R.string.fs_discover_accounts))
            }
            if (onDevice && discovery == DiscoveryState.Idle) {
                Text(stringResource(R.string.g080_banksync_discover_hint),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DiscoveryResults(discovery, onLink)
            if (shouldRetry) {
                Text(stringResource(R.string.g080_banksync_recovery),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { editing = true }, enabled = !busy) { Text(stringResource(R.string.fs_edit)) }
            if (onDevice) {
                TextButton(onClick = { confirmRemoval = true }, enabled = !busy) {
                    Text(stringResource(R.string.pluggy_device_remove), color = MaterialTheme.colorScheme.error)
                }
            }
        } else {
            if (onDevice) {
                if (configured) {
                    Text(stringResource(R.string.g080_banksync_replace_items), style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(stringResource(R.string.g080_banksync_example), style = MaterialTheme.typography.bodyMedium)
                }
                PluggyInstructions()
            }
            PluggyCredentialForm(onDevice, canStorePerBudget, changing) { id, secret, items, scope ->
                onSaveCredentials(id, secret, items, scope)
                // In device mode the form is dismissed only after the credential store confirms the save.
                if (!onDevice) editing = false
            }
            if (configured) {
                TextButton(onClick = { editing = false }, enabled = !changing) { Text(stringResource(R.string.fs_cancel)) }
            }
        }
    }
    if (confirmRemoval && configured && deviceSlot != null) {
        AlertDialog(
            onDismissRequest = { confirmRemoval = false },
            title = { Text(stringResource(R.string.pluggy_profile_remove_title, deviceSlot.ordinal + 1)) },
            text = { Text(stringResource(R.string.pluggy_remove_warning)) },
            confirmButton = {
                TextButton(onClick = { confirmRemoval = false; onRemoveFromDevice() }) {
                    Text(stringResource(R.string.pluggy_device_remove))
                }
            },
            dismissButton = { TextButton(onClick = { confirmRemoval = false }) { Text(stringResource(R.string.fs_cancel)) } },
        )
    }
}

@Composable
private fun PluggyInstructions() {
    val uriHandler = LocalUriHandler.current
    var unavailable by remember { mutableStateOf<String?>(null) }
    fun open(url: String) {
        try {
            uriHandler.openUri(url)
        } catch (_: IllegalArgumentException) {
            unavailable = url
        }
    }
    Text(stringResource(R.string.pluggy_instructions), style = MaterialTheme.typography.bodyMedium)
    Text(stringResource(R.string.pluggy_bank_consent_help), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    TextButton(onClick = { open("https://dashboard.pluggy.ai/") }) { Text("dashboard.pluggy.ai") }
    TextButton(onClick = { open(MEU_PLUGGY_GUIDE) }) { Text(stringResource(R.string.pluggy_device_help)) }
    unavailable?.let { androidx.compose.foundation.text.selection.SelectionContainer { Text(it) } }
}

@Composable
private fun PluggyCredentialForm(
    onDevice: Boolean,
    canStorePerBudget: Boolean,
    saving: Boolean,
    onSaveCredentials: (String, String, String, Boolean) -> Unit,
) {
    // Credentials deliberately stay out of saved instance state.
    var clientId by remember { mutableStateOf("") }
    var clientSecret by remember { mutableStateOf("") }
    var itemIds by remember { mutableStateOf("") }
    var perBudget by remember { mutableStateOf(false) }
    val ids = remember(itemIds) { PluggyItemIds.parse(itemIds) }
    Column {
        OutlinedTextField(clientId, { clientId = it }, enabled = !saving, label = { Text(stringResource(R.string.fs_pluggyai_client_id)) },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(Spacing.xs))
        OutlinedTextField(
            clientSecret, { clientSecret = it }, enabled = !saving, label = { Text(stringResource(R.string.fs_pluggyai_client_secret)) },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Spacing.xs))
        OutlinedTextField(itemIds, { itemIds = it }, enabled = !saving, label = { Text(stringResource(R.string.fs_pluggyai_item_ids)) },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            supportingText = if (onDevice && ids.isNotEmpty()) {
                { Text(stringResource(R.string.g080_banksync_items, ids.size)) }
            } else null,
            modifier = Modifier.fillMaxWidth())
        if (canStorePerBudget) {
            Row(Modifier.fillMaxWidth().clickable { perBudget = !perBudget }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = perBudget, onCheckedChange = null)
                Spacer(Modifier.width(Spacing.sm))
                Column {
                    Text(stringResource(R.string.fs_pluggyai_per_budget))
                    Text(
                        stringResource(R.string.fs_pluggyai_per_budget_desc),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(Spacing.sm))
        Button(shape = actuaButtonShape(),
            onClick = {
                onSaveCredentials(clientId.trim(), clientSecret.trim(), if (onDevice) ids.joinToString(",") else itemIds.trim(), perBudget && canStorePerBudget)
                if (!onDevice) { clientId = ""; clientSecret = ""; itemIds = "" }
            },
            enabled = !saving && clientId.isNotBlank() && clientSecret.isNotBlank() && ids.isNotEmpty(),
        ) { Text(stringResource(R.string.fs_save)) }
    }
}

/** Pluggy's guide to Meu Pluggy, its free personal-use connections. */
private const val MEU_PLUGGY_GUIDE = "https://docs.pluggy.ai/pt/docs/guides/meu-pluggy-personal-use"

@Composable
private fun AkahuSetup(
    configured: Boolean,
    onSaveCredentials: (userToken: String, appToken: String) -> Unit,
    discovery: DiscoveryState,
    onDiscover: () -> Unit,
    onLink: (DiscoveredBankAccount) -> Unit,
) {
    var userToken by remember { mutableStateOf("") }
    var appToken by remember { mutableStateOf("") }
    Column {
        Text(
            stringResource(R.string.fs_akahu_note),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.sm))
        SharedCredentialsNote()
        OutlinedTextField(
            userToken, { userToken = it }, label = { Text(stringResource(R.string.fs_akahu_user_token)) },
            singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Spacing.xs))
        OutlinedTextField(
            appToken, { appToken = it }, label = { Text(stringResource(R.string.fs_akahu_app_token)) },
            singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Spacing.sm))
        Button(shape = actuaButtonShape(), 
            onClick = { onSaveCredentials(userToken.trim(), appToken.trim()); userToken = ""; appToken = "" },
            enabled = userToken.isNotBlank() && appToken.isNotBlank(),
        ) { Text(stringResource(R.string.fs_save)) }
        if (configured) {
            Spacer(Modifier.height(Spacing.sm))
            Button(shape = actuaButtonShape(), onClick = onDiscover, enabled = discovery != DiscoveryState.Loading) { Text(stringResource(R.string.fs_discover_accounts)) }
            DiscoveryResults(discovery, onLink)
        }
    }
}

@Composable
private fun EnableBankingSetup(
    state: EnableBankingUiState,
    onSaveCredentials: (String, String) -> Unit,
    onLoadBanks: (String) -> Unit,
    onAuthorize: (String) -> Unit,
    onLink: (DiscoveredBankAccount) -> Unit,
) {
    val context = LocalContext.current
    var applicationId by remember { mutableStateOf("") }
    var secretKey by remember { mutableStateOf("") }
    var keyFileName by remember { mutableStateOf<String?>(null) }
    var keyFileError by remember { mutableStateOf<String?>(null) }
    var country by remember { mutableStateOf("DE") }
    var countryMenuOpen by remember { mutableStateOf(false) }
    var bankMenuOpen by remember { mutableStateOf(false) }
    val keyFileOpenFailed = stringResource(R.string.fs_key_file_open_failed)
    val keyFileEmpty = stringResource(R.string.fs_key_file_empty)
    val keyFileReadFailed = stringResource(R.string.fs_key_file_read_failed)
    val keyFileFallback = stringResource(R.string.fs_key_file_fallback)
    val pickKey = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                ?: error(keyFileOpenFailed)
            require(text.isNotBlank()) { keyFileEmpty }
            secretKey = text
            keyFileName = uri.lastPathSegment?.substringAfterLast('/') ?: keyFileFallback
            keyFileError = null
        }.onFailure {
            secretKey = ""; keyFileName = null
            keyFileError = it.message ?: keyFileReadFailed
        }
    }
    Column {
        Text(
            stringResource(R.string.fs_enable_banking_note),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.sm))
        SharedCredentialsNote()
        OutlinedTextField(
            applicationId, { applicationId = it }, label = { Text(stringResource(R.string.fs_application_id)) },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Spacing.xs))
        TextButton(onClick = { pickKey.launch(arrayOf("*/*")) }) {
            Text(
                keyFileName?.let { stringResource(R.string.fs_key_file_selected, it) }
                    ?: stringResource(R.string.fs_choose_key_file),
            )
        }
        keyFileError?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(Spacing.sm))
        Button(shape = actuaButtonShape(), 
            onClick = { onSaveCredentials(applicationId.trim(), secretKey); applicationId = ""; secretKey = ""; keyFileName = null },
            enabled = applicationId.isNotBlank() && secretKey.isNotBlank(),
        ) { Text(stringResource(R.string.fs_save)) }
        if (state.configured) {
            Spacer(Modifier.height(Spacing.md))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { countryMenuOpen = true }) { Text(stringResource(R.string.fs_country_label, country)) }
                DropdownMenu(countryMenuOpen, { countryMenuOpen = false }) {
                    enableBankingCountries.forEach { code ->
                        DropdownMenuItem(text = { Text(code) }, onClick = { country = code; countryMenuOpen = false; onLoadBanks(code) })
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (state.banksLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp))
            }
            if (state.banks.isEmpty() && !state.banksLoading) {
                TextButton(onClick = { onLoadBanks(country) }) { Text(stringResource(R.string.fs_load_banks_for, country)) }
            }
            if (state.banks.isNotEmpty()) {
                Box {
                    TextButton(onClick = { bankMenuOpen = true }) { Text(stringResource(R.string.fs_choose_bank)) }
                    DropdownMenu(bankMenuOpen, { bankMenuOpen = false }) {
                        state.banks.forEach { name ->
                            DropdownMenuItem(text = { Text(name) }, onClick = { bankMenuOpen = false; onAuthorize(name) })
                        }
                    }
                }
            }
            DiscoveryResults(state.discovery, onLink)
        }
    }
}

@Composable
private fun DiscoveryResults(discovery: DiscoveryState, onLink: (DiscoveredBankAccount) -> Unit) {
    when (discovery) {
        is DiscoveryState.Loading -> Row(Modifier.padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.fs_loading))
        }
        is DiscoveryState.Pending -> Text(discovery.message, modifier = Modifier.padding(top = Spacing.sm),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        is DiscoveryState.Error -> Text(discovery.message, modifier = Modifier.padding(top = Spacing.sm),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        is DiscoveryState.Available -> Column(Modifier.padding(top = Spacing.sm)) {
            discovery.problems.forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            discovery.notes.forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val cofrinhoLabel = stringResource(R.string.discovered_cofrinho_label)
            if (discovery.accounts.isEmpty()) {
                Text(stringResource(R.string.fs_no_accounts_found), style = MaterialTheme.typography.bodySmall)
            } else discovery.accounts.forEach { account ->
                ActuaListRow(
                    title = { Text(account.label) },
                    subtitle = discoveredSubtitle(account, cofrinhoLabel)?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
                    trailing = { TextButton(onClick = { onLink(account) }) { Text(stringResource(R.string.fs_link)) } },
                )
            }
        }
        DiscoveryState.Idle -> {}
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinkAccountSheet(
    discovered: DiscoveredBankAccount,
    profile: String?,
    candidates: List<Account>,
    onDismiss: () -> Unit,
    onLinkExisting: (Account) -> Unit,
    onCreateNew: (name: String, offBudget: Boolean) -> Unit,
) {
    var creatingNew by remember { mutableStateOf(candidates.isEmpty()) }
    var name by remember { mutableStateOf(discovered.label) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        ActuaSheetContent {
            ActuaSheetTitle(listOfNotNull(profile, stringResource(R.string.fs_link_account_title, discovered.label)).joinToString(" · "))
            if (!creatingNew) {
                ActuaSheetCard {
                    candidates.forEachIndexed { index, account ->
                        if (index > 0) ActuaCardDivider()
                        ActuaSheetAction(account.name, icon = Icons.Outlined.AccountBalance,
                            onClick = { onLinkExisting(account) })
                    }
                }
                ActuaSheetCard {
                    ActuaSheetAction(stringResource(R.string.fs_create_new_account_instead), icon = Icons.Outlined.Add,
                        onClick = { creatingNew = true })
                }
            } else {
                ActuaSheetCard {
                    ActuaFormTextField(icon = Icons.Outlined.Edit, label = stringResource(R.string.fs_account_name), value = name,
                        onValueChange = { name = it })
                }
                Column(Modifier.padding(horizontal = Spacing.screenHorizontal)) {
                    Button(
                        onClick = { onCreateNew(name.trim(), startsOffBudget(discovered)) },
                        enabled = name.isNotBlank(),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.primaryButtonHeight),
                    ) { Text(stringResource(R.string.fs_create_and_link)) }
                    if (candidates.isNotEmpty()) {
                        TextButton(onClick = { creatingNew = false }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.fs_link_existing_instead))
                        }
                    }
                }
            }
        }
    }
}

/** Actual's per-account Bank Sync toggles. Changes apply at once and are written through the synced preferences. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SyncSettingsSheet(
    account: Account,
    loadSettings: (Account) -> BankSyncAccountSettings?,
    onChange: (BankSyncFlag, Boolean) -> Unit,
    onSaveMappings: (payment: Map<String, String>, deposit: Map<String, String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val values = remember(account.id) { mutableStateMapOf<BankSyncFlag, Boolean>() }
    val payment = remember(account.id) { mutableStateMapOf<String, String>() }
    val deposit = remember(account.id) { mutableStateMapOf<String, String>() }
    var availableFields by remember(account.id) { mutableStateOf<List<String>>(emptyList()) }
    // The budget database is read off the main thread; the toggles appear once their values are known.
    val loaded by produceState(false, account.id) {
        val settings = withContext(Dispatchers.IO) { loadSettings(account) }
        BankSyncFlag.entries.forEach { values[it] = settings?.get(it) ?: it.default }
        BankSyncMappings.FIELDS.forEach {
            payment[it] = settings?.payment?.get(it) ?: BankSyncMappings.DEFAULT.getValue(it)
            deposit[it] = settings?.deposit?.get(it) ?: BankSyncMappings.DEFAULT.getValue(it)
        }
        availableFields = settings?.availableFields.orEmpty()
        value = true
    }
    val rows = listOf(
        Triple(BankSyncFlag.ImportPending, R.string.fs_sync_import_pending, R.string.fs_sync_import_pending_desc),
        Triple(BankSyncFlag.ImportNotes, R.string.fs_sync_import_notes, R.string.fs_sync_import_notes_desc),
        Triple(BankSyncFlag.ImportTransactions, R.string.fs_sync_import_transactions, R.string.fs_sync_import_transactions_desc),
        Triple(BankSyncFlag.UpdateDates, R.string.fs_sync_update_dates, R.string.fs_sync_update_dates_desc),
        Triple(BankSyncFlag.ReimportDeleted, R.string.fs_sync_reimport_deleted, R.string.fs_sync_reimport_deleted_desc),
    )
    ModalBottomSheet(onDismissRequest = onDismiss) {
        ActuaSheetContent {
            ActuaSheetTitle(stringResource(R.string.fs_sync_settings_title, account.name))
            if (!loaded) {
                CircularProgressIndicator(Modifier.padding(Spacing.screenHorizontal).size(24.dp))
                return@ActuaSheetContent
            }
            ActuaSheetCard {
                rows.forEachIndexed { index, (flag, title, description) ->
                    if (index > 0) ActuaCardDivider()
                    val checked = values[flag] ?: flag.default
                    ActuaListRow(
                        title = { Text(stringResource(title)) },
                        subtitle = { Text(stringResource(description), style = MaterialTheme.typography.bodySmall) },
                        onClick = { values[flag] = !checked; onChange(flag, !checked) },
                        trailing = {
                            // The row handles the tap, so the switch itself is not a second target.
                            Switch(checked = checked, onCheckedChange = null)
                        },
                    )
                }
            }
            MappingSection(stringResource(R.string.fs_sync_mappings_payment), payment, availableFields)
            MappingSection(stringResource(R.string.fs_sync_mappings_deposit), deposit, availableFields)
            Row(Modifier.padding(horizontal = Spacing.screenHorizontal), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Button(shape = actuaButtonShape(), 
                    onClick = { onSaveMappings(payment.toMap(), deposit.toMap()); onDismiss() },
                    enabled = payment.values.none(String::isBlank) && deposit.values.none(String::isBlank),
                ) { Text(stringResource(R.string.fs_sync_mappings_save)) }
                TextButton(onClick = {
                    BankSyncMappings.FIELDS.forEach { payment[it] = BankSyncMappings.DEFAULT.getValue(it); deposit[it] = BankSyncMappings.DEFAULT.getValue(it) }
                }) { Text(stringResource(R.string.fs_sync_mappings_reset)) }
            }
            Text(
                stringResource(R.string.fs_sync_mappings_note),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.sm),
            )
        }
    }
}

/** One direction's `date`, `payee` and `notes` provider fields, with the fields seen in recent downloads as suggestions. */
@Composable
private fun MappingSection(title: String, values: MutableMap<String, String>, suggestions: List<String>) {
    Column(Modifier.padding(horizontal = Spacing.screenHorizontal)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        BankSyncMappings.FIELDS.forEach { field ->
            var menuOpen by remember { mutableStateOf(false) }
            Spacer(Modifier.height(Spacing.xs))
            Box {
                OutlinedTextField(
                    value = values[field].orEmpty(), onValueChange = { values[field] = it },
                    label = { Text(stringResource(when (field) {
                        "date" -> R.string.fs_sync_mappings_date
                        "payee" -> R.string.fs_sync_mappings_payee
                        else -> R.string.fs_sync_mappings_notes
                    })) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    trailingIcon = if (suggestions.isEmpty()) null else {
                        { TextButton(onClick = { menuOpen = true }) { Text(stringResource(R.string.fs_sync_mappings_pick)) } }
                    },
                )
                DropdownMenu(menuOpen, { menuOpen = false }) {
                    suggestions.forEach { name ->
                        DropdownMenuItem(text = { Text(name) }, onClick = { values[field] = name; menuOpen = false })
                    }
                }
            }
        }
    }
}
