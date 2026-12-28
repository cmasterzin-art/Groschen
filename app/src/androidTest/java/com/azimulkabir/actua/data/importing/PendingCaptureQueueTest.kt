package com.azimulkabir.actua.data.importing

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The Accounts tab's pending-capture badge follows every change to the review queue (#1050). */
@RunWith(AndroidJUnit4::class)
class PendingCaptureQueueTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val store = NotificationImportPreferences(instrumentation.targetContext)
    private val coffee = ImportCandidate(1, 20261012, "Coffee", "Imported from Bank", -500, sourceLabel = "Bank")

    @Before @After fun clear() = store.clearAll()

    @Test fun observedCountFollowsCapturesImportsAndDeletion() {
        val counts = mutableListOf<Int>()
        val stop = store.observeQueue { counts += store.queued().size }
        fun settle() = instrumentation.waitForIdleSync()

        val first = store.enqueue(coffee); settle()
        store.enqueue(coffee.copy(payee = "Fuel")); settle()
        store.removeQueued(requireNotNull(first.queueId)); settle()
        store.replaceQueue(emptyList()); settle()
        store.enqueue(coffee); settle()
        store.clearAll(); settle()
        assertEquals(listOf(1, 2, 1, 0, 1, 0), counts)

        stop()
        store.enqueue(coffee); settle()
        assertEquals(6, counts.size)
    }

    @Test fun finishingReviewKeepsUncheckedAndNewRowsWithoutRevivingRejectedOnes() {
        val imported = requireNotNull(store.enqueue(coffee).queueId)
        val edited = store.enqueue(coffee.copy(payee = "Padaria"))
        val unchecked = requireNotNull(store.enqueue(coffee.copy(payee = "Livro")).queueId)
        val rejected = requireNotNull(store.enqueue(coffee.copy(payee = "Ônibus")).queueId)
        val newArrival = requireNotNull(store.enqueue(coffee.copy(payee = "Mercado")).queueId)
        store.removeQueued(rejected)
        val id = requireNotNull(edited.queueId)
        val remaining = store.finishReview(setOf(imported), mapOf(
            id to edited.copy(amountCents = -720, categoryId = "food"),
            rejected to coffee.copy(payee = "stale"),
        ))
        assertEquals(listOf(newArrival, unchecked, id), remaining.map { it.queueId })
        assertEquals(-720L, store.queued().last().amountCents)
        assertEquals("food", store.queued().last().categoryId)
    }

    @Test fun queueClaimsProtectAgainstAnotherReviewOrNotificationAndReleaseOnFailure() {
        val ids = setOf(requireNotNull(store.enqueue(coffee).queueId))
        assertFalse(store.withReviewedCaptures(ids, "budget-a") {
            assertNull(store.removeQueued(ids.single()))
            assertFalse(store.withReviewedCaptures(ids, "budget-a") { error("concurrent second write") })
            false
        })
        assertEquals(ids, store.queued().map { it.queueId }.toSet())
        assertEquals("budget-a", store.queued().single().captureBudgetId)
        assertFalse(store.withReviewedCaptures(ids, "budget-b") { error("wrong budget") })
        assertTrue(runCatching { store.withReviewedCaptures(ids, "budget-a") { error("write failed") } }.isFailure)
        assertTrue(store.withReviewedCaptures(ids, "budget-a") { true })
        assertTrue(store.queued().isEmpty())
        assertFalse(store.withReviewedCaptures(ids, "budget-a") { error("stale second write") })
    }

    @Test fun missingCaptureRejectsWholeBatchLeavingOtherRowsInPlace() {
        val id = requireNotNull(store.enqueue(coffee).queueId)
        assertFalse(store.withReviewedCaptures(setOf(id, "already-handled"), "budget-a") { error("partial write") })
        assertEquals(id, store.queued().single().queueId)
    }

    @Test fun legacyCaptureGetsStableIdentityWithoutChangingAmountOrDate() {
        val prefs = instrumentation.targetContext.getSharedPreferences("notification_import", android.content.Context.MODE_PRIVATE)
        prefs.edit().putString("queue", """[{"date":20260913,"payee":"Padaria","amount":-540,"confidence":"HIGH","source":"Banco"}]""").commit()
        val legacy = store.queued().single()
        val id = requireNotNull(legacy.queueId)
        assertEquals(id, NotificationImportPreferences(instrumentation.targetContext).queued().single().queueId)
        assertEquals(-540L, legacy.amountCents)
        assertTrue(store.withReviewedCaptures(setOf(id), "budget-a") { true })
    }
}
