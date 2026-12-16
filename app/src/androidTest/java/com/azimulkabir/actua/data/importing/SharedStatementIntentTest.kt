package com.azimulkabir.actua.data.importing

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedStatementIntentTest {
    private val statement = Uri.parse("content://com.example.mail.files/statement.ofx")

    @Test
    fun imageSharesHaveAnImageUriForTheReceiptOrStatementFlow() {
        val screenshot = Uri.parse("content://com.example.gallery/screenshot.png")
        val image = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, screenshot)
        val pdf = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, statement)
        val viewImage = Intent(Intent.ACTION_VIEW).setDataAndType(screenshot, "image/png")

        assertTrue(SharedStatementIntent.isImage(image))
        assertEquals(screenshot, SharedStatementIntent.fileUri(image))
        assertFalse(SharedStatementIntent.isImage(pdf))
        assertFalse(SharedStatementIntent.isImage(viewImage))
    }

    @Test
    fun sendWithStreamReturnsTheSharedFile() {
        val intent = Intent(Intent.ACTION_SEND).setType("application/octet-stream")
            .putExtra(Intent.EXTRA_STREAM, statement)

        assertEquals(statement, SharedStatementIntent.fileUri(intent))
    }

    @Test
    fun sendFallsBackToTheClipDataUri() {
        val intent = Intent(Intent.ACTION_SEND).setType("text/csv")
        intent.clipData = ClipData.newRawUri("statement", statement)

        assertEquals(statement, SharedStatementIntent.fileUri(intent))
    }

    @Test
    fun viewReturnsTheDataUri() {
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(statement, "application/x-ofx")

        assertEquals(statement, SharedStatementIntent.fileUri(intent))
    }

    @Test
    fun onlyContentUrisAreAccepted() {
        val file = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("file:///sdcard/statement.ofx"), "application/x-ofx")
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/statement.ofx"))
        val oidc = Intent(Intent.ACTION_VIEW, Uri.parse("groschen://oidc-complete"))

        assertNull(SharedStatementIntent.fileUri(file))
        assertNull(SharedStatementIntent.fileUri(web))
        assertNull(SharedStatementIntent.fileUri(oidc))
    }

    @Test
    fun plainTextSharesAndOtherActionsAreIgnored() {
        val text = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Card spend 4.50")
        val main = Intent(Intent.ACTION_MAIN)

        assertNull(SharedStatementIntent.fileUri(text))
        assertNull(SharedStatementIntent.fileUri(main))
    }
}
