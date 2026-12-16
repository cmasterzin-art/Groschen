package com.azimulkabir.actua.ui.transactions

import androidx.activity.ComponentActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.location.ForegroundLocationPermission
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test

class PayeeLocationFieldTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    /** Labels are read from the resources the field renders with, so the suite tracks translations. */
    private val strings get() = compose.activity

    @Test
    fun blankPayeeShowsCompactNearbyAction() {
        compose.setContent {
            MaterialTheme {
                PickerTextField(
                    label = "Payee",
                    value = "",
                    options = listOf("Cafe"),
                    onValueChange = {},
                    onFindNearby = { NearbyPayeeSearchResult() },
                )
            }
        }

        compose.onNodeWithText(strings.getString(R.string.location_nearby)).assertExists()
        compose.onNodeWithText(strings.getString(R.string.location_save)).assertDoesNotExist()
    }

    @Test
    fun decliningLocationExplanationKeepsTheManualPickerUsable() {
        assumeFalse(ForegroundLocationPermission.canSkipExplicitPrompt(compose.activity))
        var nearbyCalls = 0
        var chosenPayee: String? = null

        compose.setContent {
            MaterialTheme {
                PickerTextField(
                    label = "Payee",
                    value = "",
                    options = listOf("Cafe"),
                    onValueChange = { chosenPayee = it },
                    rowIcon = Icons.Outlined.Person,
                    onFindNearby = {
                        nearbyCalls++
                        NearbyPayeeSearchResult()
                    },
                )
            }
        }

        compose.onNodeWithText(strings.getString(R.string.location_nearby)).performClick()
        compose.onNodeWithText(strings.getString(R.string.location_use_question)).assertExists()
        compose.onNodeWithText(strings.getString(R.string.action_not_now)).performClick()
        compose.runOnIdle { assertEquals(0, nearbyCalls) }

        compose.onNodeWithText("Payee").performClick()
        compose.onNodeWithText("Cafe").performClick()
        compose.runOnIdle { assertEquals("Cafe", chosenPayee) }
    }

    @Test
    fun existingOrdinaryPayeeShowsSaveAction() {
        compose.setContent {
            MaterialTheme {
                PickerTextField(
                    label = "Payee",
                    value = "Cafe",
                    options = listOf("Cafe", "Transfer: Cash"),
                    onValueChange = {},
                    onFindNearby = { NearbyPayeeSearchResult() },
                    onSavePayeeLocation = {
                        PayeeLocationSaveResult(true, "Location saved for Cafe.")
                    },
                )
            }
        }
        compose.onNodeWithText(strings.getString(R.string.location_save)).assertExists()
    }

    @Test
    fun transferPayeeDoesNotShowSaveAction() {
        compose.setContent {
            MaterialTheme {
                PickerTextField(
                    label = "Payee",
                    value = "Transfer: Cash",
                    options = listOf("Cafe", "Transfer: Cash"),
                    onValueChange = {},
                    onFindNearby = { NearbyPayeeSearchResult() },
                    onSavePayeeLocation = {
                        PayeeLocationSaveResult(true, "Unexpected")
                    },
                )
            }
        }
        compose.onNodeWithText(strings.getString(R.string.location_save)).assertDoesNotExist()
    }
}
