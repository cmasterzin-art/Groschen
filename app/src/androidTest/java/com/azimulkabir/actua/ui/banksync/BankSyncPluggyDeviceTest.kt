package com.azimulkabir.actua.ui.banksync

import androidx.compose.material3.MaterialTheme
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

    private fun show(local: Boolean, configured: Boolean, onRemove: () -> Unit = {}) {
        compose.setContent {
            MaterialTheme {
                BankSyncScreen(
                    onBack = {},
                    simpleFinConfigured = false,
                    goCardlessConfigured = false,
                    pluggyAiConfigured = configured,
                    localBudget = local,
                    linkedAccounts = emptyList(),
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
                    onRemovePluggyAiFromDevice = onRemove,
                    onLinkExisting = { _, _, _ -> },
                    onCreateAndLink = { _, _, _, _ -> },
                    onUnlink = {},
                )
            }
        }
    }

    @Test fun standaloneStartsAtPluggyWithoutServerForms() {
        show(local = true, configured = false)
        val activity = compose.activity
        compose.onNodeWithText(activity.getString(R.string.pluggy_instructions)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(activity.getString(R.string.fs_provider_simplefin)).assertDoesNotExist()
        compose.onNodeWithText(activity.getString(R.string.fs_provider_gocardless)).assertDoesNotExist()
        compose.onNodeWithText(activity.getString(R.string.fs_pluggyai_note)).assertDoesNotExist()
        compose.onNodeWithText(activity.getString(R.string.fs_pluggyai_per_budget)).assertDoesNotExist()
    }

    @Test fun deviceModeShowsNoteAndRemovalButNotPerBudget() {
        var removed = false
        show(local = false, configured = true) { removed = true }
        val activity = compose.activity
        compose.onNodeWithText(activity.getString(R.string.fs_provider_pluggyai)).performClick()

        compose.onNodeWithText(activity.getString(R.string.pluggy_device_note)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(activity.getString(R.string.fs_pluggyai_per_budget)).assertDoesNotExist()
        compose.onNodeWithText(activity.getString(R.string.pluggy_device_remove)).performScrollTo().performClick()
        compose.runOnIdle { check(!removed) }
        compose.onNodeWithText(activity.getString(R.string.pluggy_remove_warning)).assertExists()
        compose.onNodeWithText(activity.getString(R.string.fs_cancel)).performClick()
        compose.runOnIdle { check(!removed) }
        compose.onNodeWithText(activity.getString(R.string.pluggy_device_remove)).performScrollTo().performClick()
        compose.onNode(hasAnyAncestor(isDialog()) and hasClickAction() and
            hasText(activity.getString(R.string.pluggy_device_remove))).performClick()
        compose.runOnIdle { check(removed) }
    }
}
