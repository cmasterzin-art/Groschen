package com.azimulkabir.actua.ui.banksync

import androidx.compose.material3.MaterialTheme
import com.azimulkabir.actua.data.bank.pluggy.PluggyProfileSlot
import androidx.compose.ui.test.assert
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import com.azimulkabir.actua.model.Account
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.activity.ComponentActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** With Pluggy on the device, its section explains that and offers removal instead of the per-budget option. */
@RunWith(AndroidJUnit4::class)
class BankSyncPluggyDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val primary = PluggyProfileSlot.PRIMARY
    private val secondary = PluggyProfileSlot.SECONDARY
    private fun label(res: Int, vararg args: Any) = compose.activity.getString(res, *args)
    private fun select(slot: PluggyProfileSlot) {
        compose.onNodeWithText(label(R.string.pluggy_profile_number, slot.ordinal + 1)).performScrollTo().performClick()
    }

    private fun show(
        local: Boolean = true,
        configured: Set<PluggyProfileSlot> = emptySet(),
        discovery: Map<PluggyProfileSlot, DiscoveryState> = emptyMap(),
        actions: DevicePluggyUiActions = DevicePluggyUiActions(),
        onServerSave: () -> Unit = {},
        routeReady: Boolean = true,
        linked: List<Account> = emptyList(),
        onUnlinkAccount: (Account) -> Unit = {},
    ) {
        compose.setContent {
            MaterialTheme {
                BankSyncScreen(
                    onBack = {},
                    simpleFinConfigured = false,
                    goCardlessConfigured = false,
                    pluggyAiConfigured = configured.isNotEmpty(),
                    localBudget = local,
                    linkedAccounts = linked,
                    linkableAccounts = emptyList(),
                    onSaveSimpleFinToken = {},
                    simpleFinDiscovery = DiscoveryState.Idle,
                    onDiscoverSimpleFin = {},
                    onSaveGoCardlessCredentials = { _, _ -> },
                    goCardlessInstitutions = emptyList(),
                    goCardlessInstitutionsLoading = false,
                    onLoadGoCardlessInstitutions = {},
                    onStartGoCardlessAuthorization = {},
                    goCardlessDiscovery = DiscoveryState.Idle,
                    onCheckGoCardlessAccounts = {},
                    canStorePerBudgetCredentials = true,
                    pluggyAiOnDevice = true,
                    devicePluggy = DevicePluggyUiState(configured = configured, discovery = discovery, routeReady = routeReady),
                    devicePluggyActions = actions,
                    onSavePluggyAiCredentials = { _, _, _, _ -> onServerSave() },
                    onLinkExisting = { _, _, _ -> },
                    onCreateAndLink = { _, _, _, _ -> },
                    onUnlink = onUnlinkAccount,
                )
            }
        }
    }

    @Test fun standaloneStartsAtPluggyWithoutServerForms() {
        show()
        val activity = compose.activity
        compose.onNodeWithText(activity.getString(R.string.pluggy_instructions)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(activity.getString(R.string.fs_provider_simplefin)).assertDoesNotExist()
        compose.onNodeWithText(activity.getString(R.string.fs_provider_gocardless)).assertDoesNotExist()
        compose.onNodeWithText(activity.getString(R.string.fs_pluggyai_note)).assertDoesNotExist()
        compose.onNodeWithText(activity.getString(R.string.fs_pluggyai_per_budget)).assertDoesNotExist()
    }

    @Test fun deviceModeShowsNoteAndRemovalButNotPerBudget() {
        var removed: PluggyProfileSlot? = null
        show(local = false, configured = setOf(primary, secondary), actions = DevicePluggyUiActions(remove = { removed = it }))
        val activity = compose.activity
        compose.onNodeWithText(activity.getString(R.string.fs_provider_pluggyai)).performClick()

        select(secondary)
        compose.onNodeWithText(activity.getString(R.string.pluggy_device_note)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(activity.getString(R.string.fs_pluggyai_per_budget)).assertDoesNotExist()
        compose.onNodeWithText(activity.getString(R.string.pluggy_device_remove)).performScrollTo().performClick()
        compose.runOnIdle { check(removed == null) }
        compose.onNodeWithText(activity.getString(R.string.pluggy_profile_remove_title, 2)).assertExists()
        compose.onNodeWithText(activity.getString(R.string.pluggy_remove_warning)).assertExists()
        compose.onNodeWithText(activity.getString(R.string.fs_cancel)).performClick()
        compose.runOnIdle { check(removed == null) }
        compose.onNodeWithText(activity.getString(R.string.pluggy_device_remove)).performScrollTo().performClick()
        compose.onNode(hasAnyAncestor(isDialog()) and hasClickAction() and
            hasText(activity.getString(R.string.pluggy_device_remove))).performClick()
        compose.runOnIdle { check(removed == secondary) }
    }

    @Test fun secondarySaveUsesOnlyItsLocalRouteAndSwitchingDropsDraftSecrets() {
        val saved = mutableListOf<List<String>>()
        var serverSaves = 0
        show(configured = setOf(primary), actions = DevicePluggyUiActions(save = { slot, id, secret, items ->
            saved += listOf(slot.name, id, secret, items)
        }), onServerSave = { serverSaves++ })
        select(secondary)
        compose.onNodeWithText(label(R.string.pluggy_bank_consent_help)).performScrollTo().assertIsDisplayed()
        fun enter(res: Int, text: String) = compose.onNodeWithText(label(res)).performScrollTo().performTextInput(text)
        enter(R.string.fs_pluggyai_client_id, "synthetic-b")
        enter(R.string.fs_pluggyai_client_secret, "fixture-only")
        enter(R.string.fs_pluggyai_item_ids, "item-one item-two")
        select(primary)
        compose.onNodeWithText(label(R.string.fs_edit)).performScrollTo().performClick()
        compose.onNodeWithText(label(R.string.fs_save)).performScrollTo().assertIsNotEnabled()
        select(secondary)
        compose.onNodeWithText(label(R.string.fs_save)).performScrollTo().assertIsNotEnabled()
        enter(R.string.fs_pluggyai_client_id, "synthetic-b")
        enter(R.string.fs_pluggyai_client_secret, "fixture-only")
        enter(R.string.fs_pluggyai_item_ids, "item-one item-two")
        compose.onNodeWithText(label(R.string.fs_save)).performScrollTo().performClick()
        compose.runOnIdle {
            check(saved == listOf(listOf(secondary.name, "synthetic-b", "fixture-only", "item-one,item-two")))
            check(serverSaves == 0)
        }
    }

    @Test fun failureOfOneProfileDoesNotHideOtherAccounts() {
        val requested = mutableListOf<PluggyProfileSlot>()
        show(configured = setOf(primary, secondary), discovery = mapOf(
            primary to DiscoveryState.Error("Synthetic consent expired"),
            secondary to DiscoveryState.Available(listOf(DiscoveredBankAccount("synthetic", "Itaú fixture"))),
        ), actions = DevicePluggyUiActions(discover = { requested += it }))
        compose.onNodeWithText("Synthetic consent expired").performScrollTo().assertIsDisplayed()
        select(secondary)
        compose.onNodeWithText("Synthetic consent expired").assertDoesNotExist()
        compose.onNodeWithText("Itaú fixture").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(label(R.string.fs_discover_accounts)).performScrollTo().performClick()
        compose.runOnIdle { check(requested == listOf(secondary)) }
        select(primary)
        compose.onNodeWithText("Synthetic consent expired").performScrollTo().assertIsDisplayed()
    }

    @Test fun credentialFormIsUnavailableUntilTargetIsKnown() {
        show(routeReady = false)
        compose.onNodeWithText(label(R.string.fs_loading)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(label(R.string.fs_pluggyai_client_id)).assertDoesNotExist()
    }
    @Test fun sameAppCanHoldTwoBanksWithoutExposingDraftIdentifiers() {
        show()
        compose.onNodeWithText(label(R.string.g080_banksync_example)).performScrollTo().assertIsDisplayed()
        for (field in listOf(R.string.fs_pluggyai_client_id, R.string.fs_pluggyai_client_secret, R.string.fs_pluggyai_item_ids)) {
            compose.onNodeWithText(label(field)).performScrollTo().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
        }
        compose.onNodeWithText(label(R.string.fs_pluggyai_item_ids))
            .performTextInput("item-fixture-a, item-fixture-b, item-fixture-a")
        compose.onNodeWithText(label(R.string.g080_banksync_items, 2), useUnmergedTree = true).assertExists()
    }

    @Test fun partialDiscoveryOffersAnotherSearchWithoutUnlinkingTheOtherBank() {
        val searches = mutableListOf<PluggyProfileSlot>()
        val actions = DevicePluggyUiActions(discover = { searches += it }, remove = { error("Unexpected removal") })
        show(configured = setOf(secondary), discovery = mapOf(secondary to DiscoveryState.Available(
            accounts = listOf(DiscoveredBankAccount("fixture-b", "Itaú fixture")),
            problems = listOf("Nubank fixture: renew consent"),
        )), actions = actions)
        compose.onNodeWithText("Itaú fixture").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(label(R.string.g080_banksync_recovery)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(label(R.string.g080_banksync_retry)).performScrollTo().performClick()
        compose.runOnIdle { check(searches == listOf(secondary)) }
    }

    @Test fun lastCompletedSyncIsSeparateFromTodayErrorAndUnlinkRequiresConfirmation() {
        val stamp = 1_760_000_000_000L
        val linked = Account("Nubank fixture", 0, "checking", id = "synthetic-ledger",
            bankSyncSource = "pluggyai", bankSyncLastSync = stamp.toString(), bankSyncStatus = "reauth-required")
        val unlinked = mutableListOf<String>()
        show(configured = setOf(primary), linked = listOf(linked), onUnlinkAccount = { unlinked += it.id })
        val date = java.util.Date(stamp)
        val expected = label(R.string.g080_banksync_last_ok,
            android.text.format.DateFormat.getDateFormat(compose.activity).format(date),
            android.text.format.DateFormat.getTimeFormat(compose.activity).format(date))
        compose.onNodeWithText(expected).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(label(R.string.fs_status_needs_reauth)).assertExists()
        compose.onNodeWithText(label(R.string.fs_unlink)).performScrollTo().performClick()
        compose.onNodeWithText(label(R.string.g080_banksync_unlink_title, "Nubank fixture")).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.fs_cancel)).performClick()
        compose.runOnIdle { check(unlinked.isEmpty()) }
        compose.onNodeWithText(label(R.string.fs_unlink)).performScrollTo().performClick()
        compose.onNode(hasAnyAncestor(isDialog()) and hasClickAction() and hasText(label(R.string.fs_unlink))).performClick()
        compose.runOnIdle { check(unlinked == listOf("synthetic-ledger")) }
    }

}
