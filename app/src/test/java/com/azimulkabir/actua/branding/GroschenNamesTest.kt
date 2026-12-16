package com.azimulkabir.actua.branding

import com.azimulkabir.actua.data.budget.webdav.WebDavConfig
import com.azimulkabir.actua.data.diagnostics.DiagnosticsReport
import com.azimulkabir.actua.data.importing.TaskerPlugin
import com.azimulkabir.actua.data.receipts.ReceiptPhotoFolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Folders, files and messages a person sees carry the app's own name, not the upstream one. */
class GroschenNamesTest {
    @Test fun backupAndReceiptFoldersUseGroschen() {
        assertEquals("Groschen Backups", WebDavConfig.DEFAULT_FOLDER)
        assertEquals("Groschen receipts", ReceiptPhotoFolder.DIRECTORY)
    }

    @Test fun diagnosticsReportUsesGroschen() {
        val report = DiagnosticsReport.build(events = emptyList(), nowMillis = 0, appVersion = "0.1.0", androidVersion = "16", device = "Test")
        assertTrue(report.startsWith("Groschen diagnostics report"))
        assertTrue(DiagnosticsReport.fileName(0).startsWith("groschen-diagnostics-"))
    }

    @Test fun taskerAdviceUsesGroschen() {
        assertEquals("Open the Groschen action in Tasker and save it again", TaskerPlugin.TOKEN_ADVICE)
    }
}
