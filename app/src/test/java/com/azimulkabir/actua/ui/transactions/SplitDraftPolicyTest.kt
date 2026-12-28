package com.azimulkabir.actua.ui.transactions

import com.azimulkabir.actua.model.SplitLine
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitDraftPolicyTest {
    @Test fun untouchedPlaceholdersDoNotInterruptEntry() {
        assertFalse(hasEnteredSplitDetails(SplitLine()))
        assertFalse(hasEnteredSplitDetails(SplitLine(notes = "   ")))
    }

    @Test fun signedAmountsNotesRecipientsCategoriesAndExistingChildIdsAreProtected() {
        val lines = listOf(
            SplitLine(amountCents = 1), SplitLine(notes = "partial"), SplitLine(payee = "Shop"),
            SplitLine(category = "Food"), SplitLine(categoryId = "c"), SplitLine(childId = "s"),
            SplitLine(isOpposite = true),
        )
        lines.forEach { assertTrue(hasEnteredSplitDetails(it)) }
    }
}
