package com.azimulkabir.actua.ui.search

import java.text.Normalizer
import java.util.Locale

private val latinMarks = Regex("(?<=\\p{IsLatin})\\p{M}+")

/** Compare names locally without changing their spelling in the budget or in navigation callbacks. */
internal fun searchableName(value: String): String =
    Normalizer.normalize(latinMarks.replace(Normalizer.normalize(value.trim(), Normalizer.Form.NFD), ""),
        Normalizer.Form.NFC).lowercase(Locale.ROOT)
