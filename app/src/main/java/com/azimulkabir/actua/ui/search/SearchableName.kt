package com.azimulkabir.actua.ui.search

import java.text.Normalizer
import java.util.Locale

/** Compare names locally without changing their spelling in the budget or in navigation callbacks. */
internal fun searchableName(value: String): String {
    val decomposed = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
    val folded = StringBuilder(decomposed.length)
    var latinBase = false
    var offset = 0
    // Android 9's ICU regex compiler does not support the previous script-property lookbehind.
    // Iterate code points and remember the base script through an entire run of combining marks.
    // Preserve non-Latin diacritics and surrogate pairs: e.g. Japanese voiced kana are different letters.
    while (offset < decomposed.length) {
        val codePoint = decomposed.codePointAt(offset)
        val combining = when (Character.getType(codePoint)) {
            Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(),
            Character.ENCLOSING_MARK.toInt() -> true
            else -> false
        }
        if (!combining) latinBase = Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.LATIN
        if (!combining || !latinBase) folded.appendCodePoint(codePoint)
        offset += Character.charCount(codePoint)
    }
    return Normalizer.normalize(folded, Normalizer.Form.NFC).lowercase(Locale.ROOT)
}
