package com.azimulkabir.actua.data.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedGlobalSearchCodecTest {
    private val searches = listOf(
        SavedGlobalSearch("a", "Coffee", "coffee", "TRANSACTIONS"),
        SavedGlobalSearch("b", "Everything rent", "rent"),
    )

    @Test fun round_trips_in_order() {
        assertEquals(searches, SavedGlobalSearchCodec.decode(SavedGlobalSearchCodec.encode(searches)))
    }

    @Test fun empty_or_unreadable_payloads_decode_to_nothing() {
        assertTrue(SavedGlobalSearchCodec.decode(null).isEmpty())
        assertTrue(SavedGlobalSearchCodec.decode("not json").isEmpty())
        assertTrue(SavedGlobalSearchCodec.decode("{\"version\":1}").isEmpty())
    }

    @Test fun incomplete_entries_are_dropped_and_a_missing_scope_means_all() {
        val raw = """{"version":1,"searches":[
            {"id":"a","name":"Old","query":"x"},
            {"id":"","name":"No id","query":"x"},
            {"id":"c","name":" ","query":"x"},
            {"id":"d","name":"No query","query":""}]}"""
        assertEquals(listOf(SavedGlobalSearch("a", "Old", "x", "ALL")), SavedGlobalSearchCodec.decode(raw))
    }
}
