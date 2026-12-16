package com.azimulkabir.actua.data.receipts

import java.util.Locale

/** How the receipt scanner picks between ML Kit's Latin model and its Chinese, Japanese, Korean and Devanagari ones. */
object RecognitionChoice {
    /** Letters and digits from the Latin model that count as a receipt read well enough to skip the other models. */
    const val ENOUGH_CHARACTERS = 60

    /** Chinese, Japanese or Korean characters a result needs before it is taken for a screen in those scripts. */
    private const val ENOUGH_CJK = 4

    /**
     * Whether the CJK models should run even when Latin read plenty, and win when they find text in their
     * scripts: the device or app speaks Chinese, Japanese or Korean, Latin saw a yuan or yen sign, or Latin's
     * reading is mostly digits. A screen in another script read with Latin keeps its digits (amounts, times,
     * order numbers) but loses its words, so a mixed screenshot would otherwise stop at Latin, which cannot read
     * the labels. An English receipt has more letters than digits and is not affected.
     */
    fun prefersCjk(locales: List<Locale>, latin: List<RecognizedLine>): Boolean {
        if (locales.any { it.language in cjkLanguages }) return true
        if (latin.any { line -> line.text.any { it == '¥' || it == '￥' || it == '元' } }) return true
        val letters = latin.sumOf { line -> line.text.count(Char::isLetter) }
        val digits = latin.sumOf { line -> line.text.count(Char::isDigit) }
        return digits > letters
    }

    /** Whether Latin's result is good enough on its own. */
    fun latinIsEnough(latin: List<RecognizedLine>, prefersCjk: Boolean): Boolean =
        !prefersCjk && size(latin) >= ENOUGH_CHARACTERS

    /**
     * Picks a result. When CJK is preferred, the candidate with the most CJK characters wins if it found a few
     * (those models read Latin letters and digits too). Otherwise the candidate that read the most text wins,
     * unless Latin is nearly as good.
     */
    fun choose(latin: List<RecognizedLine>, candidates: List<List<RecognizedLine>>, prefersCjk: Boolean): List<RecognizedLine> {
        if (prefersCjk) {
            candidates.maxByOrNull(::cjkSize)?.takeIf { cjkSize(it) >= ENOUGH_CJK }?.let { return it }
        }
        val best = candidates.fold(latin) { best, candidate -> if (size(candidate) > size(best)) candidate else best }
        return if (size(latin) * 5 >= size(best) * 4) latin else best
    }

    private val cjkLanguages = setOf("zh", "ja", "ko")

    private fun size(lines: List<RecognizedLine>): Int = lines.sumOf { line -> line.text.count(Char::isLetterOrDigit) }

    private fun cjkSize(lines: List<RecognizedLine>): Int = lines.sumOf { line ->
        line.text.count { ch ->
            when (Character.UnicodeScript.of(ch.code)) {
                Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA,
                Character.UnicodeScript.HANGUL -> true
                else -> false
            }
        }
    }
}
