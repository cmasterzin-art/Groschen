package com.azimulkabir.actua.ui.search

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises the real Android Unicode implementation, including API 28's ICU runtime. */
@RunWith(AndroidJUnit4::class)
class SearchableNameAndroidTest {
    @Test fun latinNameFoldingWorksWithAndroidUnicode() {
        assertEquals("loja sao joao", searchableName(" Loja São João "))
        assertEquals("cao", searchableName("C\u0327a\u0303o\u0308\u0301"))
        assertEquals("itau i", searchableName("ITAÚ İ"))
    }

    @Test fun nonLatinMarksAndSupplementaryCodePointsSurvive() {
        val emoji = String(Character.toChars(0x1F600))
        val symbolMark = String(Character.toChars(0x1D165))
        assertEquals("ガ", searchableName("カ\u3099"))
        assertNotEquals(searchableName("ガ"), searchableName("カ"))
        assertEquals("قَلْب", searchableName("قَلْب"))
        assertEquals(emoji + symbolMark + "a", searchableName(emoji + symbolMark + "Á"))
    }
}
