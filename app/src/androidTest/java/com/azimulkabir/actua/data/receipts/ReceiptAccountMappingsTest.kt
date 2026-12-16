package com.azimulkabir.actua.data.receipts

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReceiptAccountMappingsTest {
    @Test fun mappingsKeepTheirOrderForEachBudget() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val first = UUID.randomUUID().toString()
        val second = UUID.randomUUID().toString()
        val store = ReceiptAccountMappings(context)
        try {
            val mappings = listOf(ReceiptAccountMapping("示例乙 1234", "b"), ReceiptAccountMapping("零钱", "d"))
            store.save(first, mappings)
            store.save(second, listOf(ReceiptAccountMapping("5678", "c")))

            assertEquals(mappings, ReceiptAccountMappings(context).list(first))
            store.save(first, mappings.reversed())
            assertEquals(mappings.reversed(), store.list(first))
            assertEquals(listOf(ReceiptAccountMapping("5678", "c")), store.list(second))

            // Blank entries are never stored, and an empty list removes the budget's key.
            store.save(first, listOf(ReceiptAccountMapping(" ", "a")))
            assertEquals(emptyList<ReceiptAccountMapping>(), store.list(first))
        } finally {
            store.save(first, emptyList())
            store.save(second, emptyList())
        }
    }
}
