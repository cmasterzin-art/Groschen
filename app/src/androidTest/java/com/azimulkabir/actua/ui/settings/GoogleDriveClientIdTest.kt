package com.azimulkabir.actua.ui.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.budget.gdrive.GoogleDrivePreferences
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Groschen ships no Drive client ID: Connect stays off until one is saved, then turns on at once. */
@RunWith(AndroidJUnit4::class)
class GoogleDriveClientIdTest {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences = GoogleDrivePreferences(context)
    private var previous: String? = null

    @Before fun clearClientId() {
        previous = preferences.customClientId
        preferences.customClientId = null
    }

    @After fun restoreClientId() {
        preferences.customClientId = previous
    }

    @Test fun connectTurnsOnAfterSavingAClientId() {
        compose.setContent {
            MaterialTheme { BackupsScreen(budgetId = "drive-client-id-test", onBack = {}, onBeforeRestore = {}, onRestored = {}) }
        }
        compose.onNodeWithTag(DRIVE_CONNECT_TAG).performScrollTo().assertIsNotEnabled()

        compose.onNodeWithText(context.getString(R.string.configure)).performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.client_id_label)).performTextInput("123-test.apps.googleusercontent.com")
        compose.onNodeWithText(context.getString(R.string.save)).performClick()

        compose.onNodeWithTag(DRIVE_CONNECT_TAG).performScrollTo().assertIsEnabled()
    }
}
