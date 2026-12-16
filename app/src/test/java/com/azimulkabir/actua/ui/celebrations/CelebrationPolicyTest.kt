package com.azimulkabir.actua.ui.celebrations

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CelebrationPolicyTest {

    private val month = "2026-11"

    @Test
    fun celebratesWhenReadyToBudgetReachesZeroFromAnAmountInTheSameMonth() {
        assertTrue(CelebrationPolicy.readyToBudgetReachedZero(month, 120_000L, month, 0L))
        // Covering an overspent month back to exactly zero counts too.
        assertTrue(CelebrationPolicy.readyToBudgetReachedZero(month, -4_500L, month, 0L))
    }

    @Test
    fun doesNotCelebrateWithoutAChangeToZero() {
        assertFalse("already zero", CelebrationPolicy.readyToBudgetReachedZero(month, 0L, month, 0L))
        assertFalse("still above zero", CelebrationPolicy.readyToBudgetReachedZero(month, 120_000L, month, 50_000L))
        assertFalse("went negative", CelebrationPolicy.readyToBudgetReachedZero(month, 1_000L, month, -1L))
        assertFalse("zero to non-zero", CelebrationPolicy.readyToBudgetReachedZero(month, 0L, month, 1_000L))
    }

    @Test
    fun aMonthChangeNeverCelebrates() {
        assertFalse(CelebrationPolicy.readyToBudgetReachedZero("2026-10", 120_000L, month, 0L))
        assertFalse(CelebrationPolicy.readyToBudgetReachedZero(null, 120_000L, month, 0L))
    }

    @Test
    fun aBudgetThatTracksInsteadOfEnvelopesNeverCelebrates() {
        assertFalse(CelebrationPolicy.readyToBudgetReachedZero(month, null, month, 0L))
        assertFalse(CelebrationPolicy.readyToBudgetReachedZero(month, 120_000L, month, null))
    }

    @Test
    fun playsForEveryoneWithTheToggleOnAndAnimationsEnabled() {
        assertTrue(CelebrationPolicy.shouldPlay(enabled = true, animationScale = 1f))
        assertTrue(CelebrationPolicy.shouldPlay(enabled = true, animationScale = 0.5f))
    }

    @Test
    fun staysQuietWhenAnyConditionFails() {
        assertFalse("toggle off", CelebrationPolicy.shouldPlay(false, 1f))
        assertFalse("animations off", CelebrationPolicy.shouldPlay(true, 0f))
    }
}
