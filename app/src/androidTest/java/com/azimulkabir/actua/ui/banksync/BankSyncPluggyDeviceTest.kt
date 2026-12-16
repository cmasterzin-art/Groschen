package com.azimulkabir.actua.ui.banksync

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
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

    @Test fun deviceModeShowsNoteAndRemovalButNotPerBudget() {
        var removed = false
        compose.setContent {
            MaterialTheme {
                BankSyncScreen(
                    onBack = {},
                    simpleFinConfigured = false,
                    goCardlessConfigured = false,
                    pluggyAiConfigured = true,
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
                    onRemovePluggyAiFromDevice = { removed = true },
                    onLinkExisting = { _, _, _ -> },
                    onCreateAndLink = { _, _, _, _ -> },
                    onUnlink = {},
                )
            }
        }
        val activity = compose.activity
        compose.onNodeWithText(activity.getString(R.string.fs_provider_pluggyai)).performClick()

        compose.onNodeWithText(activity.getString(R.string.pluggy_device_note)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(activity.getString(R.string.fs_pluggyai_per_budget)).assertDoesNotExist()
        compose.onNodeWithText(activity.getString(R.string.pluggy_device_remove)).performScrollTo().performClick()
        compose.runOnIdle { check(removed) }
    }
}
