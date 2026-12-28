package com.azimulkabir.actua.ui.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.budget.BudgetFileManager
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupActionPrivacyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun exportingAndRestoringHaveDifferentWarningsAndCancelChangesNothing() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val files = BudgetFileManager(context)
        val id = "backup-ui-${UUID.randomUUID()}"
        var closures = 0
        try {
            // The screen lists archives without opening their contents; no budget or provider is needed.
            java.io.File(files.backupsDirectory(id), "example.zip").writeText("synthetic placeholder")
            compose.setContent {
                MaterialTheme {
                    BackupsScreen(budgetId = id, onBack = {}, onBeforeRestore = { closures++ }, onRestored = {})
                }
            }
            val export = context.getString(R.string.export)
            val cancel = context.getString(R.string.cancel)
            compose.waitUntil(7_000) { compose.onAllNodesWithText(export).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(export).performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.g080_backup_export_warning)).assertExists()
            compose.onNodeWithText(cancel).performClick()
            compose.onNodeWithText(context.getString(R.string.tap_to_restore)).performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.g080_backup_restore_warning)).assertExists()
            compose.onNodeWithText(cancel).performClick()
            compose.runOnIdle { assertEquals(0, closures) }
        } finally {
            files.budgetDirectory(id).deleteRecursively()
        }
    }
}
