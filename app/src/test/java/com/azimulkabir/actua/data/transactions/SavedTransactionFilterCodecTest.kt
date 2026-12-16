package com.azimulkabir.actua.data.transactions

import com.azimulkabir.actua.model.TransactionStatusFilter
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedTransactionFilterCodecTest {
    private val filters = listOf(
        SavedTransactionFilter("a", "Tax 2026", "#tax2026", TransactionStatusFilter.CLEARED),
        SavedTransactionFilter("b", "To sort", "", TransactionStatusFilter.UNCATEGORIZED),
        SavedTransactionFilter("c", "Q1", "", TransactionStatusFilter.ALL, TransactionDateRange(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31))),
        SavedTransactionFilter("d", "Since June", "", TransactionStatusFilter.ALL, TransactionDateRange(start = LocalDate.of(2026, 6, 1))),
        SavedTransactionFilter("e", "Tax groceries", "#tax2026", TransactionStatusFilter.CLEARED, TransactionDateRange(LocalDate.of(2026, 1, 1), null), TransactionRefFilter("cat-1", "acc-1")),
        SavedTransactionFilter("f", "Account only", "", TransactionStatusFilter.ALL, refs = TransactionRefFilter(accountId = "acc-2")),
        SavedTransactionFilter("g", "Big spends", "", TransactionStatusFilter.ALL, amount = TransactionAmountFilter(minCents = 5000, maxCents = 25000)),
        SavedTransactionFilter("h", "Under ten", "", TransactionStatusFilter.ALL, amount = TransactionAmountFilter(maxCents = 1000)),
    )

    @Test fun round_trips_in_order() {
        assertEquals(filters, SavedTransactionFilterCodec.decode(SavedTransactionFilterCodec.encode(filters)))
    }

    @Test fun empty_or_unreadable_payloads_decode_to_nothing() {
        assertTrue(SavedTransactionFilterCodec.decode(null).isEmpty())
        assertTrue(SavedTransactionFilterCodec.decode("").isEmpty())
        assertTrue(SavedTransactionFilterCodec.decode("not json").isEmpty())
        assertTrue(SavedTransactionFilterCodec.decode("{\"version\":1}").isEmpty())
    }

    @Test fun unknown_status_falls_back_to_all_and_incomplete_entries_are_dropped() {
        val raw = """{"version":1,"filters":[
            {"id":"a","name":"Old","search":"x","status":"FUTURE_STATUS"},
            {"id":"","name":"No id","search":"","status":"ALL"},
            {"id":"c","name":"  ","search":"","status":"ALL"}]}"""
        assertEquals(
            listOf(SavedTransactionFilter("a", "Old", "x", TransactionStatusFilter.ALL)),
            SavedTransactionFilterCodec.decode(raw),
        )
    }

    @Test fun filters_saved_without_a_date_range_decode_with_no_range_and_bad_dates_are_ignored() {
        val raw = """{"version":1,"filters":[
            {"id":"a","name":"Old","search":"x","status":"ALL"},
            {"id":"b","name":"Bad","search":"","status":"ALL","start":"yesterday","end":"2026-02-30"}]}"""
        assertEquals(
            listOf(
                SavedTransactionFilter("a", "Old", "x", TransactionStatusFilter.ALL),
                SavedTransactionFilter("b", "Bad", "", TransactionStatusFilter.ALL),
            ),
            SavedTransactionFilterCodec.decode(raw),
        )
    }

    @Test fun blank_category_and_account_ids_decode_to_no_filter() {
        val raw = """{"version":1,"filters":[{"id":"a","name":"Old","search":"","status":"ALL","categoryId":"","accountId":"acc-1"}]}"""
        assertEquals(
            listOf(SavedTransactionFilter("a", "Old", "", TransactionStatusFilter.ALL, refs = TransactionRefFilter(accountId = "acc-1"))),
            SavedTransactionFilterCodec.decode(raw),
        )
    }

    @Test fun negative_or_missing_amount_bounds_decode_to_no_bound() {
        val raw = """{"version":1,"filters":[{"id":"a","name":"A","search":"","status":"ALL","minCents":-5,"maxCents":700}]}"""
        assertEquals(TransactionAmountFilter(null, 700), SavedTransactionFilterCodec.decode(raw).single().amount)
    }
}
