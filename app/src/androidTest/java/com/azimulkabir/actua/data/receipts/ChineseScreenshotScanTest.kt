package com.azimulkabir.actua.data.receipts

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Reads a synthetic Chinese payment screenshot (rendered by docs/tools/receipt-fixtures/render_chinese_bill.swift)
 * with the on-device recognizer and parser, as a shared screenshot would be (#1861). The screen has Chinese labels
 * with Latin digits and a long transaction number, which Latin recognition alone reads without the labels.
 */
@RunWith(AndroidJUnit4::class)
class ChineseScreenshotScanTest {
    @Test fun aMixedScriptPaymentScreenshotPrefillsTheTransaction() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val image = File(context.cacheDir, "synthetic_chinese_bill.png")
        try {
            instrumentation.context.assets.open("receipts/synthetic_chinese_bill.png").use { input ->
                image.outputStream().use(input::copyTo)
            }
            val scanner = checkNotNull(createReceiptScanner(context))
            val rows = ReceiptLayout.rows(scanner.recognize(Uri.fromFile(image)))
            val parsed = ReceiptTextParser.parse(rows, decimalPlaces = 2, today = LocalDate.of(2026, 11, 29))

            assertEquals(2580L, parsed.totalCents)
            assertEquals(LocalDate.of(2026, 11, 26), parsed.date)
            assertEquals("示例甲", parsed.payer)
            assertEquals(listOf("示例银行储蓄卡(1234)"), parsed.paymentMethods)
            assertNotNull(parsed.payee)
        } finally {
            image.delete()
        }
    }
}
