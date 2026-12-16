package com.azimulkabir.actua.data.importing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.data.receipts.ReceiptAiProvider
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StatementAiImportTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val purchase = """{"date":"2024-02-29","payee":"Cafe","amount":"4.25","direction":"outflow","note":"Lunch"}"""
    private val refund = """{"date":"2024-03-01","payee":"Cafe","amount":"1.5","direction":"inflow","note":null}"""

    @Test
    fun validatesRowsAndKeepsSourceRowNumbersAcrossPages() {
        val result = checkNotNull(StatementAiRows.parse(
            """[$purchase, ${purchase.replace("2024-02-29", "2025-02-29")}, $refund]""", precedingRows = 7,
        ))
        assertEquals(listOf(8, 10), result.candidates.map { it.sourceRow })
        assertEquals(listOf(20240229, 20240301), result.candidates.map { it.date })
        assertEquals(listOf(-425L, 150L), result.candidates.map { it.amountCents })
        assertEquals(listOf("Lunch", ""), result.candidates.map { it.notes })
        assertEquals(listOf(ImportProblem(9, ImportProblemCode.ROW_COULD_NOT_BE_PARSED)), result.problems)
    }

    @Test
    fun dropsInvalidValuesAndRejectsMalformedOrOversizedReplies() {
        val invalid = listOf(
            purchase.replace("\"4.25\"", "4.25"),
            purchase.replace("4.25", "4.251"),
            purchase.replace("4.25", "0"),
            purchase.replace("4.25", "99999999999999999999"),
            purchase.replace("outflow", "expense"),
            purchase.replace("Cafe", """Cafe\u0000"""),
            purchase.replace("Cafe", "a".repeat(501)),
            purchase.replace("Cafe", " "),
            purchase.replace("2024-02-29", "0000-01-01"),
            purchase.replace("\"note\":\"Lunch\"", "\"account_number\":\"12345\""),
            purchase.replace("\"note\":\"Lunch\"", "\"payee\":\"Other\""),
            "null",
        )
        val result = checkNotNull(StatementAiRows.parse(invalid.joinToString(",", "[", "]"), 0))
        assertTrue(result.candidates.isEmpty())
        assertEquals(invalid.size, result.problems.size)
        assertNull(StatementAiRows.parse("[$purchase", 0))
        assertNull(StatementAiRows.parse("[$purchase] extra", 0))
        assertNull(StatementAiRows.parse("[{date:'2024-02-29'}]", 0))
        assertNull(StatementAiRows.parse(
            List(StatementAiRows.MAX_ROWS_PER_PAGE + 1) { purchase }.joinToString(",", "[", "]"), 0,
        ))
    }

    @Test
    fun unreadablePdfIsSentOnePageAtATimeAndMalformedBatchRejectsPartialResults() = runBlocking {
        val bytes = scannedPdf(2)
        assertEquals(
            StatementReadResult.NeedsAi(StatementFormat.PDF),
            StatementDocumentReader.read(context, bytes, StatementFormat.PDF, allowAiFallback = true),
        )
        val attachment = StatementAiAttachment(bytes, StatementFormat.PDF)
        MockWebServer().use { server ->
            server.enqueue(reply("[$purchase]"))
            server.enqueue(reply("[$refund]"))
            server.enqueue(reply("[$purchase]"))
            server.enqueue(reply("{invalid"))
            val config = ReceiptAiConfig(ReceiptAiProvider.CUSTOM, server.url("/v1").toString(), "test", "", false)
            withContext(Dispatchers.IO) {
                val count = attachment.pageCount(context)
                assertEquals(2, count)
                val pages = mutableListOf<Int>()
                val result = checkNotNull(attachment.read(context, config, count, { pages += it }, { true }))
                assertEquals(listOf(1, 2), pages)
                assertEquals(listOf(-425L, 150L), result.candidates.map { it.amountCents })
                repeat(count) {
                    val request = server.takeRequest()
                    val content = JSONObject(request.body.readUtf8()).getJSONArray("messages")
                        .getJSONObject(0).getJSONArray("content")
                    assertEquals(2, content.length())
                    val image = content.getJSONObject(1).getJSONObject("image_url").getString("url")
                    assertTrue(image.startsWith("data:image/jpeg;base64,"))
                }
                assertNull(attachment.read(context, config, count, {}, { true }))
                assertEquals(4, server.requestCount)
                assertNull(attachment.read(context, config, count, {}, { false }))
                assertEquals(4, server.requestCount)
            }
        }
    }

    @Test
    fun imageInOcrOnlyModeSendsTextWithoutImageData() = runBlocking {
        val bitmap = Bitmap.createBitmap(1000, 300, Bitmap.Config.ARGB_8888)
        val bytes = try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 60f
            }
            canvas.drawText("CAFE 4.25", 60f, 140f, paint)
            ByteArrayOutputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                output.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
        val attachment = StatementAiAttachment(bytes, StatementFormat.IMAGE)
        MockWebServer().use { server ->
            server.enqueue(reply("[$purchase]"))
            val config = ReceiptAiConfig(ReceiptAiProvider.CUSTOM, server.url("/v1").toString(), "test", "", true)
            withContext(Dispatchers.IO) {
                val result = checkNotNull(attachment.read(context, config, 1, {}, { true }))
                assertEquals(-425L, result.candidates.single().amountCents)
                val request = server.takeRequest()
                val content = JSONObject(request.body.readUtf8()).getJSONArray("messages")
                    .getJSONObject(0).getJSONArray("content")
                assertEquals(1, content.length())
                val part = content.getJSONObject(0)
                assertEquals("text", part.getString("type"))
                assertTrue(part.getString("text").contains("CAFE", ignoreCase = true))
            }
        }
    }

    private fun reply(rows: String) =
        MockResponse().setBody("""{"choices":[{"message":{"content":${JSONObject.quote(rows)}}}]}""")

    private fun scannedPdf(pages: Int): ByteArray {
        val document = PdfDocument()
        try {
            repeat(pages) { index ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(600, 800, index + 1).create())
                page.canvas.drawColor(Color.WHITE)
                document.finishPage(page)
            }
            return ByteArrayOutputStream().use { output ->
                document.writeTo(output)
                output.toByteArray()
            }
        } finally {
            document.close()
        }
    }
}
