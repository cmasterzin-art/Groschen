package com.azimulkabir.actua.data.home

import com.azimulkabir.actua.data.bank.institution.BankAccountSnapshot
import com.azimulkabir.actua.data.bank.institution.BankPanels
import com.azimulkabir.actua.data.bank.institution.Institution
import com.azimulkabir.actua.data.bank.institution.PanelAccount
import com.azimulkabir.actua.data.bank.institution.PanelInput
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.data.forecast.CommitmentSource
import com.azimulkabir.actua.data.forecast.CommitmentStatus
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.forecast.ForecastCalculator
import com.azimulkabir.actua.data.forecast.ForecastCommitment
import com.azimulkabir.actua.data.forecast.ForecastDoubt
import com.azimulkabir.actua.data.forecast.ForecastDoubtKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ActionCenterTest {
    private val today = LocalDate.parse("2026-12-21")
    private val now = Instant.parse("2026-12-21T15:00:00Z")
    private val calc = ForecastCalculator.calculate(today, 100_00, 0, emptyList())
    private val exact = DailyForecast(today, 100_00, 0, emptyList(), emptyList(), emptyList(), calc, null, emptyList())
    private val snapshot = BankAccountSnapshot(SnapshotKind.BANK, now.toEpochMilli(), bankUpdatedAt = now.toEpochMilli())
    private fun account(id: String, bank: Long? = 10_00, snap: BankAccountSnapshot? = snapshot) =
        PanelAccount(id, "Personal label", SnapshotKind.BANK, 10_00, 10_00, bank, snap)
    private fun panel(vararg accounts: PanelAccount) = BankPanels.build(
        PanelInput(Institution("one-institution", "Same label"), accounts.toList(), accounts.first().id,
            emptyList(), emptyList(), emptyMap(), emptyList(), emptyMap(), emptyMap(), emptyList(), null, now, today),
    )
    private fun obligation(key: String, offset: Long = 0L, source: CommitmentSource = CommitmentSource.SCHEDULE) =
        ForecastCommitment(key, source, "Private note", "account:local", -40_00, today.plusDays(offset), today.plusDays(offset))

    @Test fun missingIsNeverAllClearAndOneUsableSourceStillWorks() {
        val unavailable = ActionCenter.build(today, null, null)
        assertEquals(ActionSource.entries.toSet(), unavailable.unavailable)
        assertFalse(unavailable.isClear)
        val partial = ActionCenter.build(today, null, 2, null, -1)
        assertEquals(listOf(ActionKind.UNCATEGORIZED), partial.actions.map { it.kind })
        assertEquals(ActionRoute.UNCATEGORIZED, partial.actions.single().route)
        assertEquals(2, partial.actions.single().count)
        assertTrue(ActionSource.BUDGET in partial.unavailable)
        assertTrue(ActionCenter.build(today, exact, 0, emptyList(), 0).isClear)
    }

    @Test fun dueBillsLoansAndOverduesAreExclusiveSortedAndBounded() {
        val list = listOf(
            obligation("schedule-at-horizon", 6), obligation("loan", 1, CommitmentSource.LOAN),
            obligation("late", -4), obligation("late", -4), // Same stable occurrence, the source normally emits it only once.
            obligation("card", 2, CommitmentSource.CARD_BILL), obligation("too-far", 7),
            obligation("paid", -1).copy(status = CommitmentStatus.PAID), obligation("dismissed", -5).copy(dismissed = true),
            obligation("income").copy(cents = 3500), obligation("zero").copy(cents = 0),
        )
        val actions = ActionCenter.build(today, exact.copy(commitments = list), 4, emptyList(), 1).actions
        assertEquals(listOf(ActionKind.OVERDUE, ActionKind.DUE_BILLS, ActionKind.DUE_SOON, ActionKind.UNCATEGORIZED, ActionKind.OVER_BUDGET), actions.map { it.kind })
        assertEquals(listOf(1, 1, 2, 4, 1), actions.map { it.count })
        assertEquals(today.plusDays(1), actions[2].dueDate)
        assertEquals(actions.size, actions.distinctBy { it.id }.size)
        assertFalse(actions.toString().contains("Private note"))
        assertFalse(actions.toString().contains("account:local"))
    }

    @Test fun conflictingCopiesCannotBecomeOverdueByInputOrder() {
        val a = obligation("same", -1)
        val b = a.copy(status = CommitmentStatus.PAID)
        val one = ActionCenter.build(today, exact.copy(commitments = listOf(a, b)), 0, emptyList(), 0)
        val two = ActionCenter.build(today, exact.copy(commitments = listOf(b, a)), 0, emptyList(), 0)
        assertEquals(one, two)
        assertEquals(ActionKind.REVIEW_COMMITMENTS, one.actions.single().kind)
        assertEquals(1, one.actions.single().count)
        assertNull(one.actions.single().dueDate)
    }

    @Test fun ambiguousAndUnknownAreOneReviewEachNeverReportedAsKnownDue() {
        val pending = obligation("unknown", -4).copy(cents = 0, dateKnown = false, amountKnown = false)
        val match = obligation("match", -2).copy(status = CommitmentStatus.NEEDS_REVIEW)
        val doubts = listOf(
            ForecastDoubt(ForecastDoubtKind.SCHEDULE_AMOUNT_UNKNOWN, pending.name, pending.accountId, pending.key),
            ForecastDoubt(ForecastDoubtKind.AMBIGUOUS_MATCH, match.name, match.accountId, match.key),
        )
        val actions = ActionCenter.build(today, exact.copy(commitments = listOf(pending, match), doubts = doubts), 0, emptyList(), 0).actions
        assertEquals(ActionKind.REVIEW_COMMITMENTS, actions.single().kind)
        assertEquals(2, actions.single().count)
        assertNull(actions.single().dueDate)
    }

    @Test fun neverLeaksOldDayForecastOrExtendsPastItsMonth() {
        val prior = ActionCenter.build(today.plusDays(1), exact.copy(commitments = listOf(obligation("old"))), 0, emptyList(), 0)
        assertFalse(prior.isClear)
        assertEquals(setOf(ActionSource.FORECAST), prior.unavailable)
        assertTrue(prior.actions.isEmpty())
        val monthEnd = today.withDayOfMonth(31)
        val outOfMonth = exact.copy(today = monthEnd, commitments = listOf(obligation("next").copy(dueDate = monthEnd.plusDays(1))))
        assertTrue(ActionCenter.build(monthEnd, outOfMonth, 0, emptyList(), 0).isClear)
    }

    @Test fun secondaryAccountExpiryIsNotOverruledByPrimaryAndStaleDivergenceIsNotDuplicated() {
        val primary = account("p1", bank = 3500)
        val other = account("p2", bank = 5000, snap = snapshot.copy(consentExpiresAt = now.toEpochMilli()))
        val p = panel(primary, other)
        val otherProfile = panel(account("p3", bank = 33)).copy(profileNumber = 2)
        val stale = ForecastDoubt(ForecastDoubtKind.STALE, "not a public label", other.id)
        val result = ActionCenter.build(today, exact.copy(doubts = listOf(stale)), 0, listOf(p, p, otherProfile), 0, now)
        assertEquals(listOf(ActionKind.BANK_CONNECTION, ActionKind.BANK_DIVERGENCE), result.actions.map { it.kind })
        assertEquals(listOf(1, 2), result.actions.map { it.count })
        assertEquals(setOf(ActionSource.BANKS), result.unavailable)
        assertFalse(result.toString().contains("Personal label"))
    }

    @Test fun missingBankSnapshotOrBalanceIsNotAFreshComparison() {
        val p = panel(account("missing-snapshot", bank = 500, snap = null), account("missing-balance", bank = null))
        val result = ActionCenter.build(today, exact, 0, listOf(p), 0, now)
        assertTrue(result.actions.isEmpty())
        assertFalse(result.isClear)
        assertEquals(setOf(ActionSource.BANKS), result.unavailable)
    }

    @Test fun riskRoutesToCalculationAndSuspendedFiguresDoNotFabricateASecondShortfall() {
        val risk = exact.copy(calculation = calc.copy(firstRiskDate = today.plusDays(1)))
        val active = ActionCenter.build(today, risk, 0, emptyList(), 0).actions.single()
        assertEquals(ActionRoute.FORECAST_CALCULATION, active.route)
        assertEquals(today.plusDays(1), active.dueDate)
        val doubted = risk.copy(doubts = listOf(ForecastDoubt(ForecastDoubtKind.BALANCE, "unknown", "p1")))
        val review = ActionCenter.build(today, doubted, 0, emptyList(), 0).actions.single()
        assertEquals(ActionKind.CHECK_FORECAST, review.kind)
        assertEquals(1, review.count)
        assertNull(review.dueDate)
    }
}
