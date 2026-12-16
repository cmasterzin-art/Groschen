package com.azimulkabir.actua.data.receipts

import java.util.Locale
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic recognition results (#1861). */
class RecognitionChoiceTest {
    private fun lines(vararg text: String) = text.map { RecognizedLine(it, 0, 0, 10, 10) }

    // Latin reads the digits of a Chinese screenshot well (order numbers) and misses the labels.
    private val latinOfChinese = lines("17:05", "-25.80", "2026 11 26 17:05:12", "4200001234567890123456789012", "20261126170512000001")
    private val chinese = lines("17:05", "账单详情", "-25.80", "支付时间 2026年11月26日 17:05:12", "交易单号 4200001234567890123456789012")
    private val english = lines("GREEN LEAF MARKET", "12 Example Street", "Milk 2.50", "Bread 3.00", "TOTAL 5.50", "Thank you")

    @Test fun aChineseSpeakerAlwaysGetsTheChineseReading() {
        val prefers = RecognitionChoice.prefersCjk(listOf(Locale.SIMPLIFIED_CHINESE), latinOfChinese)
        assertTrue(prefers)
        assertFalse(RecognitionChoice.latinIsEnough(latinOfChinese, prefers))
        assertSame(chinese, RecognitionChoice.choose(latinOfChinese, listOf(lines(), chinese), prefers))
    }

    @Test fun aYuanSignAsksForTheChineseModelsOnAnEnglishDevice() {
        assertTrue(RecognitionChoice.prefersCjk(listOf(Locale.US), lines("¥25.80")))
        assertFalse(RecognitionChoice.prefersCjk(listOf(Locale.US), english))
    }

    @Test fun aMostlyNumericLatinReadingTriesTheOtherModelsOnAnEnglishDevice() {
        val prefers = RecognitionChoice.prefersCjk(listOf(Locale.US), latinOfChinese)
        assertTrue(prefers)
        assertFalse(RecognitionChoice.latinIsEnough(latinOfChinese, prefers))
        assertSame(chinese, RecognitionChoice.choose(latinOfChinese, listOf(lines(), chinese), prefers))
    }

    @Test fun englishReceiptsOnAnEnglishDeviceStillStopAtLatin() {
        assertTrue(RecognitionChoice.latinIsEnough(english, RecognitionChoice.prefersCjk(listOf(Locale.UK), english)))
    }

    @Test fun aDigitHeavyEnglishReadingKeepsLatinWhenNoChineseIsFound() {
        val numbers = lines("Order 4200001234567890", "Card 1234 5678 9012 3456", "TOTAL 25.80")
        assertTrue(RecognitionChoice.prefersCjk(listOf(Locale.US), numbers))
        assertSame(numbers, RecognitionChoice.choose(numbers, listOf(lines("Order 4200001234567890", "TOTAL 25.80")), prefersCjk = true))
    }

    @Test fun anEnglishReceiptForAChineseSpeakerKeepsLatinWhenNoChineseIsFound() {
        val otherReading = lines("GREEN LEAF MARKET", "12 Example Street", "Milk 2.50", "Bread 3.00", "TOTAL 5.50")
        assertSame(english, RecognitionChoice.choose(english, listOf(otherReading), prefersCjk = true))
    }

    @Test fun withoutAPreferenceTheMostTextWinsUnlessLatinIsNearlyAsGood() {
        val sparse = lines("12.50")
        assertSame(chinese, RecognitionChoice.choose(sparse, listOf(chinese), prefersCjk = false))
        assertSame(english, RecognitionChoice.choose(english, listOf(lines("GREEN LEAF MARKET 12 Example Street Milk 2.50")), prefersCjk = false))
    }
}
