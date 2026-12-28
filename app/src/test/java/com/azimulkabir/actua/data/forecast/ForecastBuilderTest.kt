package com.azimulkabir.actua.data.forecast

import com.azimulkabir.actua.data.bank.institution.BalanceConfidence
import com.azimulkabir.actua.data.bank.institution.BankAccountSnapshot
import com.azimulkabir.actua.data.bank.institution.BankBalance
import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.BankPanels
import com.azimulkabir.actua.data.bank.institution.CardFigures
import com.azimulkabir.actua.data.bank.institution.CardBill
import com.azimulkabir.actua.data.bank.institution.DataState
import com.azimulkabir.actua.data.bank.institution.Institution
import com.azimulkabir.actua.data.bank.institution.Institutions
import com.azimulkabir.actua.data.bank.institution.LoanContract
import com.azimulkabir.actua.data.bank.institution.LoanPayment
import com.azimulkabir.actua.data.bank.institution.PanelAccount
import com.azimulkabir.actua.data.bank.institution.PanelInput
import com.azimulkabir.actua.data.bank.institution.PotAmount
import com.azimulkabir.actua.data.bank.institution.ReservedPot
import com.azimulkabir.actua.data.bank.institution.ReservedRelation
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.data.budget.model.ActualAccount
import com.azimulkabir.actua.data.budget.model.ActualAccountType
import com.azimulkabir.actua.data.schedules.ActualScheduleSummary
import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.data.schedules.RecurConfig
import com.azimulkabir.actua.data.schedules.ScheduleAmountOp
import com.azimulkabir.actua.data.schedules.ScheduleDateCondition
import com.azimulkabir.actua.data.schedules.ScheduleListItem
import com.azimulkabir.actua.data.schedules.ScheduleStatus
import com.azimulkabir.actua.data.schedules.ScheduledAmount
import com.azimulkabir.actua.model.CreditCardCycle.StatementDue
import com.azimulkabir.actua.model.LoanConfig
import com.azimulkabir.actua.model.LoanStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ForecastBuilderTest {
    private val today = LocalDate.of(2026, 4, 16)
    private val now = today.atTime(12, 0).toInstant(ZoneOffset.UTC)

    private fun account(id: String, cents: Long, type: ActualAccountType = ActualAccountType.CHECKING, offBudget: Boolean = false, closed: Boolean = false) =
        ActualAccount(id, id, type, offBudget, closed, 0.0, cents)

    private fun day(value: Int) = DayDate.fromYyyymmdd(value)!!

    private fun schedule(
        id: String, date: Int, cents: Long, monthly: Boolean = false, account: String? = "mp", op: ScheduleAmountOp = ScheduleAmountOp.EXACT,
        next: Int = date, transfer: String? = null, completed: Boolean = false, daily: Boolean = false,
    ) = ForecastSchedule(ScheduleListItem(ActualScheduleSummary(
        id, id, null, day(next), null, null, account, null, ScheduledAmount.Fixed(cents), op, "is",
        if (monthly || daily) ScheduleDateCondition.Recurring(RecurConfig.parse(org.json.JSONObject("""{"start":"${day(date).iso}","frequency":"${if (daily) "daily" else "monthly"}","interval":1}"""))!!)
        else ScheduleDateCondition.Fixed(day(date)),
        postsTransaction = false, completed = completed, customUpcomingLength = null, sortOrder = null, isCustom = false,
        conditionsJson = null, actionsJson = null, categoryId = null,
    ), ScheduleStatus.UPCOMING, account, null), transfer)

    private fun row(id: String, date: Int, cents: Long, account: String = "mp", schedule: String? = null, transfer: String? = null) =
        StatementRow(id, account, day(date).localDate, cents, id, scheduleId = schedule, transferAccountId = transfer)

    private val rent = schedule("aluguel", 20260420, -70_000)
    private val salary = schedule("salario", 20260421, 100_000)
    private val rentKey = "sched:mp:aluguel:20260420"

    private fun source(
        accounts: List<ActualAccount> = listOf(account("mp", 120_000)), schedules: List<ForecastSchedule> = listOf(rent), rows: List<StatementRow> = emptyList(),
        links: Map<String, String> = emptyMap(), overrides: Map<String, ForecastOverride> = emptyMap(), panels: List<BankPanel> = emptyList(),
        cards: List<ForecastCard> = emptyList(), loans: List<LoanStatus> = emptyList(), margin: Long = 20_000, on: LocalDate = today,
    ) = ForecastSource(on, now, accounts, panels, schedules, cards, loans, rows, margin, links, overrides)

    private fun build(source: ForecastSource) = requireNotNull(ForecastBuilder.build(source))

    private fun panel(
        pots: List<ReservedPot> = emptyList(), relation: ReservedRelation? = null, loans: List<LoanContract> = emptyList(),
        loansState: DataState = DataState.AVAILABLE, balance: Long = 120_000, card: BankAccountSnapshot? = null, updated: java.time.Instant = now,
        institution: Institution = Institution("mercado-pago", "Mercado Pago"),
    ): BankPanel {
        val snapshot = BankAccountSnapshot(SnapshotKind.BANK, updated.toEpochMilli(), bankUpdatedAt = updated.toEpochMilli(),
            balance = BankBalance(balance, null, balance, BalanceConfidence.CONFIRMED), pots = pots, loans = loans, loansState = loansState)
        val accounts = listOfNotNull(PanelAccount("mp", "mp", SnapshotKind.BANK, balance, balance, balance, snapshot),
            card?.let { PanelAccount("card", "card", SnapshotKind.CARD, -50_000, -50_000, null, it) })
        return BankPanels.build(PanelInput(institution, accounts, "mp", emptyList(), emptyList(), emptyMap(), emptyList(),
            emptyMap(), emptyMap(), emptyList(), null, now, today, reservedChoices = relation?.let { mapOf("mp" to it) }.orEmpty()))
    }

    private fun pot(cents: Long, amount: PotAmount = PotAmount.KNOWN) = ReservedPot("p", "Praia", cents, amount = amount)

    // Lifecycle

    @Test fun workedExampleThroughTheBuilder() {
        val forecast = build(source(schedules = listOf(rent, salary)))
        assertEquals(2_000L, forecast.dailyAllowanceCents)
        assertEquals(rentKey, forecast.nextCommitment?.key)
        assertEquals(listOf(CommitmentStatus.PLANNED, CommitmentStatus.PLANNED), forecast.commitments.map { it.status })
    }

    private fun ForecastSchedule.withAmount(amount: ScheduledAmount?) = copy(item = item.copy(
        schedule = item.schedule.copy(amount = amount, amountOp = if (amount is ScheduledAmount.Range) ScheduleAmountOp.BETWEEN else ScheduleAmountOp.EXACT),
    ))

    @Test fun unknownRecurringRentIsVisibleAndHoldsTheForecastInsteadOfReportingZero() {
        val recurring = schedule("aluguel", 20260420, -1, monthly = true)
        for (amount in listOf(null, ScheduledAmount.Range(-5_000, 5_000), ScheduledAmount.Range(0, -1))) {
            val data = source(accounts = listOf(account("mp", 10_000)), schedules = listOf(recurring.withAmount(amount)), margin = 0)
            val forecast = build(data)
            val rent = forecast.openOutflows.single()
            assertEquals(rentKey, rent.key)
            assertTrue(!rent.amountKnown && rent.dateKnown)
            assertEquals(listOf(ForecastDoubt(ForecastDoubtKind.SCHEDULE_AMOUNT_UNKNOWN, "aluguel", "mp", rentKey)), forecast.doubts)
            assertTrue(forecast.suspended)
            assertNull(forecast.dailyAllowanceCents)
            assertEquals(0L, forecast.calculation.dailyAllowanceCents)
            assertTrue(rent.candidates.isEmpty())
            val dismissed = build(data.copy(overrides = mapOf(rentKey to ForecastOverride(dismissed = true))))
            assertEquals(listOf(rentKey), dismissed.dismissed.map { it.key })
            assertNotNull(dismissed.dailyAllowanceCents)
        }
        for (zero in listOf(ScheduledAmount.Fixed(0), ScheduledAmount.Range(0, 0))) {
            val forecast = build(source(accounts = listOf(account("mp", 10_000)), schedules = listOf(recurring.withAmount(zero)), margin = 0))
            assertTrue(forecast.commitments.isEmpty() && forecast.doubts.isEmpty())
            assertEquals(666L, forecast.dailyAllowanceCents)
        }
    }

    @Test fun zeroPendingAndUnrelatedRowsNeverSettleAnUndefinedSchedule() {
        val unknown = rent.withAmount(null)
        val zero = row("placeholder", 20260420, 0, schedule = "aluguel")
        val unposted = row("authorization", 20260420, -5_000, schedule = "aluguel").copy(pending = true)
        val unrelated = row("shopping", 20260420, -5_000)
        val data = source(schedules = listOf(unknown), rows = listOf(zero, unposted, unrelated), on = day(20260420).localDate)
        for (link in listOf(emptyMap(), mapOf(rentKey to "tx:placeholder"), mapOf(rentKey to "tx:authorization"))) {
            val forecast = build(data.copy(links = link))
            val scheduled = forecast.commitments.single()
            assertNull(scheduled.matched)
            assertTrue(scheduled.candidates.isEmpty())
            assertTrue(forecast.linkable(scheduled).none { it.id == zero.id || it.id == unposted.id })
            assertNull(forecast.dailyAllowanceCents)
        }
        val confirmed = build(data.copy(links = mapOf(rentKey to ForecastPreferences.transaction(unrelated.id))))
        assertEquals(CommitmentStatus.PAID, confirmed.commitments.single().status)
        assertEquals(-5_000L, confirmed.commitments.single().cents)
        assertNotNull(confirmed.dailyAllowanceCents)
    }

    @Test fun actualPostingIdentifiesOnlyItsOwnOccurrenceAndCannotBeClaimedTwice() {
        val recurring = schedule("variavel", 20260429, -1, daily = true).withAmount(null)
        for (signed in listOf(-1_250L, 1_250L)) {
            val payment = row("posted", 20260429, signed, schedule = "variavel")
            val data = source(schedules = listOf(recurring), rows = listOf(payment), on = day(20260429).localDate)
            val forecast = build(data)
            val (first, second) = forecast.commitments
            assertEquals(CommitmentStatus.PAID, first.status)
            assertEquals(signed, first.cents)
            assertTrue(first.amountKnown)
            assertEquals(CommitmentStatus.PLANNED, second.status)
            assertTrue(!second.amountKnown)
            assertEquals(listOf(second.key), forecast.doubts.map { it.commitmentKey })
            assertNull(forecast.dailyAllowanceCents)
            val undone = build(data.copy(links = mapOf(first.key to ForecastPreferences.NONE)))
            assertEquals(2, undone.openOutflows.count { !it.amountKnown })
        }
    }

    @Test fun noAllowanceFromUnknownRentDueThisMonthAndFutureLedgerRowOutsideTheProjection() {
        val recurring = schedule("aluguel", 20260430, -1, monthly = true).withAmount(null)
        val data = source(schedules = listOf(recurring), rows = listOf(row("next-month", 20260501, -3_000, schedule = "aluguel")))
        val forecast = build(data)
        assertEquals("sched:mp:aluguel:20260430", forecast.openOutflows.single().key)
        assertNull(forecast.dailyAllowanceCents)
    }

    @Test fun buildingTwiceNeverDuplicates() {
        val source = source(schedules = listOf(rent, salary))
        assertEquals(build(source), build(source))
        val keys = build(source).commitments.map { it.key }
        assertEquals(keys.distinct(), keys)
    }

    @Test fun unrelatedSoleDebitOfSevenHundredNeverReleasesTheRentReservation() {
        val purchase = row("Compra de eletrodoméstico", 20260416, -70_000)
        val data = source(schedules = listOf(schedule("aluguel", 20260418, -70_000)), rows = listOf(purchase))
        val forecast = build(data)
        val rent = forecast.commitments.single()
        assertEquals(CommitmentStatus.NEEDS_REVIEW, rent.status)
        assertNull(rent.matched)
        assertEquals(listOf(purchase), rent.candidates)
        assertEquals(70_000L, forecast.calculation.openOutflowCents)
        assertEquals(30_000L, forecast.calculation.freeCents)
        assertEquals(2_000L, forecast.dailyAllowanceCents)
        assertEquals(listOf(purchase), forecast.statement)
        assertEquals(forecast, build(data))
    }

    @Test fun explicitlyConfirmedDebitPaysTheRentAndUndoingBringsItBack() {
        val paid = source(accounts = listOf(account("mp", 50_000)), rows = listOf(row("pix", 20260418, -70_000)), on = LocalDate.of(2026, 4, 18))
        val forecast = build(paid.copy(links = mapOf(rentKey to ForecastPreferences.transaction("pix"))))
        assertEquals(CommitmentStatus.PAID, forecast.commitments.single().status)
        assertEquals("pix", forecast.commitments.single().matched?.id)
        assertEquals(30_000L, forecast.calculation.freeCents)
        val undone = build(paid.copy(links = mapOf(rentKey to ForecastPreferences.NONE)))
        assertEquals(CommitmentStatus.PLANNED, undone.commitments.single().status)
        assertEquals(-40_000L, undone.calculation.freeCents)
        // The balance itself never depends on the link.
        assertEquals(forecast.availableCents, undone.availableCents)
    }

    @Test fun debitsFurtherAwayOrOfAnotherAmountDoNotPay() {
        val rows = listOf(row("cedo", 20260412, -70_000), row("outro", 20260416, -69_999), row("entrada", 20260416, 70_000))
        assertEquals(CommitmentStatus.PLANNED, build(source(rows = rows)).commitments.single().status)
    }

    @Test fun moneyPutInACofrinhoPaysNoBill() {
        val saved = row("cofrinho", 20260416, -70_000).copy(onlyMoved = true)
        val due = schedule("aluguel", 20260417, -70_000)
        assertEquals(CommitmentStatus.PLANNED, build(source(schedules = listOf(due), rows = listOf(saved))).commitments.single().status)
        val forecast = build(source(schedules = listOf(due), rows = listOf(saved, row("pix", 20260416, -70_000))))
        assertEquals(listOf("pix"), forecast.commitments.single().candidates.map { it.id })
        assertEquals(CommitmentStatus.NEEDS_REVIEW, forecast.commitments.single().status)
        assertEquals(70_000L, forecast.calculation.openOutflowCents)
    }

    @Test fun twoCompatibleDebitsWaitForTheUserAndSuspend() {
        val ambiguous = source(schedules = listOf(schedule("aluguel", 20260415, -70_000)), rows = listOf(row("a", 20260414, -70_000), row("b", 20260416, -70_000)))
        val forecast = build(ambiguous)
        val key = forecast.commitments.single().key
        assertEquals(CommitmentStatus.NEEDS_REVIEW, forecast.commitments.single().status)
        assertEquals(setOf("a", "b"), forecast.commitments.single().candidates.mapTo(HashSet()) { it.id })
        assertNull(forecast.dailyAllowanceCents)
        assertEquals(listOf(ForecastDoubtKind.AMBIGUOUS_MATCH), forecast.doubts.map { it.kind })
        val chosen = build(ambiguous.copy(links = mapOf(key to "tx:b")))
        assertEquals("b", chosen.commitments.single().matched?.id)
        assertNotNull(chosen.dailyAllowanceCents)
        assertNotNull(build(ambiguous.copy(links = mapOf(key to ForecastPreferences.NONE))).dailyAllowanceCents)
    }

    @Test fun ambiguousIncomeDoesNotSuspend() {
        val forecast = build(source(schedules = listOf(schedule("salario", 20260415, 1_000)), rows = listOf(row("a", 20260414, 1_000), row("b", 20260416, 1_000))))
        assertEquals(CommitmentStatus.NEEDS_REVIEW, forecast.commitments.single().status)
        assertNotNull(forecast.dailyAllowanceCents)
    }

    @Test fun oneDebitNeverPaysTwoBills() {
        val both = source(schedules = listOf(schedule("luz", 20260415, -5_000), schedule("agua", 20260415, -5_000)), rows = listOf(row("a", 20260415, -5_000)))
        val waiting = build(both)
        assertEquals(setOf(CommitmentStatus.NEEDS_REVIEW), waiting.commitments.mapTo(HashSet()) { it.status })
        assertEquals(10_000L, waiting.calculation.openOutflowCents)
        assertNull(waiting.dailyAllowanceCents)
        // Two devices could each have chosen it for another bill: only one keeps it.
        val twice = build(both.copy(links = mapOf("sched:mp:luz:20260415" to "tx:a", "sched:mp:agua:20260415" to "tx:a")))
        assertEquals(1, twice.commitments.count { it.status == CommitmentStatus.PAID })
        assertEquals(5_000L, twice.calculation.openOutflowCents)
    }

    @Test fun actualsOwnLinkPaysAndADeletedTransactionDoesNot() {
        val linked = build(source(rows = listOf(row("t", 20260418, -71_500, schedule = "aluguel")), on = LocalDate.of(2026, 4, 20)))
        assertEquals(CommitmentStatus.PAID, linked.commitments.single().status)
        assertEquals(CommitmentStatus.PLANNED, build(source(links = mapOf(rentKey to "tx:gone"))).commitments.single().status)
    }

    @Test fun approximateAmountsAskFirst() {
        val energy = schedule("luz", 20260415, -10_000, op = ScheduleAmountOp.APPROXIMATE)
        val forecast = build(source(schedules = listOf(energy), rows = listOf(row("a", 20260415, -10_400))))
        assertEquals(CommitmentStatus.NEEDS_REVIEW, forecast.commitments.single().status)
        assertNull(forecast.dailyAllowanceCents)
    }

    @Test fun recurringScheduleKeepsOneOccurrencePerDate() {
        // Actual already moved on to May: April was paid or skipped, so nothing is owed for it.
        val moved = schedule("net", 20260110, -10_000, monthly = true, next = 20260510)
        assertTrue(build(source(schedules = listOf(moved))).commitments.isEmpty())
        val late = build(source(schedules = listOf(schedule("net", 20260110, -10_000, monthly = true, next = 20260410))))
        assertEquals(listOf("sched:mp:net:20260410"), late.commitments.map { it.key })
        assertEquals(10_000L, late.calculation.openOutflowCents)
    }

    // Overrides

    @Test fun dueDateAndDismissalRecalculateAndRevert() {
        val moved = build(source(overrides = mapOf(rentKey to ForecastOverride(dueDate = LocalDate.of(2026, 4, 25)))))
        assertEquals(LocalDate.of(2026, 4, 25), moved.commitments.single().dueDate)
        assertEquals(rentKey, moved.commitments.single().key)
        assertEquals(30_000L, moved.calculation.freeCents)
        assertEquals(100_000L, build(source(overrides = mapOf(rentKey to ForecastOverride(dueDate = LocalDate.of(2026, 5, 2))))).calculation.freeCents)
        val dismissed = build(source(overrides = mapOf(rentKey to ForecastOverride(dismissed = true))))
        assertTrue(dismissed.commitments.isEmpty())
        assertEquals(listOf(rentKey), dismissed.dismissed.map { it.key })
        assertEquals(100_000L, dismissed.calculation.freeCents)
        assertEquals(30_000L, build(source()).calculation.freeCents)
    }

    @Test fun aCommitmentMovedPastTheMonthIsCountedInTheNextOne() {
        val overrides = mapOf(rentKey to ForecastOverride(dueDate = LocalDate.of(2026, 5, 2)))
        val may = build(source(overrides = overrides, on = LocalDate.of(2026, 5, 1)))
        assertEquals(listOf(rentKey), may.commitments.map { it.key })
    }

    @Test fun overridesSurviveTheirText() {
        val both = ForecastOverride(LocalDate.of(2026, 4, 25), dismissed = true)
        assertEquals(both, ForecastOverride.parse(both.toJson()))
        assertNull(ForecastOverride().toJson())
        assertNull(ForecastOverride.parse("broken"))
    }

    // Accounts and cofrinhos

    @Test fun onlySpendableAccountsCount() {
        val accounts = listOf(account("mp", 100_000), account("carteira", 5_000, ActualAccountType.OTHER), account("poupanca", 1, ActualAccountType.SAVINGS),
            account("fora", 2, offBudget = true), account("fechada", 4, closed = true), account("invest", 8, ActualAccountType.INVESTMENT), account("card", -16, ActualAccountType.CREDIT))
        assertEquals(105_000L, build(source(accounts = accounts, schedules = emptyList(), cards = listOf(ForecastCard("card", "card", -16, emptyList())))).availableCents)
        assertNull(ForecastBuilder.build(source(accounts = accounts.drop(2))))
    }

    @Test fun aPixAlreadyDebitedIsNotTakenAgain() {
        val forecast = build(source(schedules = emptyList(), rows = listOf(row("pix", 20260415, -30_000))))
        assertEquals(120_000L, forecast.availableCents)
        assertEquals(0L, forecast.calculation.openOutflowCents)
    }

    @Test fun aFutureTransactionIsACommitmentNotTodaysMoney() {
        // The ledger already holds both rows; the salary of the 25th is not money yet.
        val rows = listOf(row("conta", 20260418, -10_000), row("credito", 20260425, 50_000))
        val forecast = build(source(accounts = listOf(account("mp", 160_000)), schedules = emptyList(), rows = rows))
        assertEquals(120_000L, forecast.availableCents)
        assertEquals(90_000L, forecast.calculation.freeCents)
        assertEquals(50_000L, forecast.calculation.expectedInflowCents)
    }

    @Test fun overdueAndFuturePendingCreditsNeverIncreaseTodaysSpending() {
        val rows = listOf(
            row("old deposit", 20260214, 30_000).copy(pending = true),
            row("today deposit", 20260416, 40_000).copy(pending = true),
            row("pending debit", 20260416, -10_000).copy(pending = true),
            row("future pending", 20260425, 20_000).copy(pending = true),
            row("future booked", 20260426, 10_000),
        )
        // Opening R$1,200 plus the credits/debit already in the local register.
        val data = source(accounts = listOf(account("mp", 210_000)), schedules = emptyList(), rows = rows)
        val pending = build(data)
        assertEquals(110_000L, pending.availableCents)
        assertEquals(0L, pending.calculation.openOutflowCents)
        assertEquals(10_000L, pending.calculation.expectedInflowCents)
        assertEquals(6_000L, pending.dailyAllowanceCents)
        val settled = build(data.copy(rows = rows.map { if (it.id == "today deposit") it.copy(pending = false) else it }))
        assertEquals(150_000L, settled.availableCents)
        assertEquals(8_666L, settled.dailyAllowanceCents)
    }

    @Test fun aPendingIncomeCannotSettleAScheduleEvenWithAnExplicitLink() {
        val income = schedule("renda", 20260416, 40_000)
        val receipt = row("receipt", 20260416, 40_000, schedule = "renda").copy(pending = true)
        val key = "sched:mp:renda:20260416"
        val data = source(accounts = listOf(account("mp", 160_000)), schedules = listOf(income),
            rows = listOf(receipt), links = mapOf(key to ForecastPreferences.transaction(receipt.id)))
        val waiting = build(data)
        assertEquals(120_000L, waiting.availableCents)
        assertEquals(CommitmentStatus.PLANNED, waiting.commitments.single().status)
        assertEquals(40_000L, waiting.calculation.expectedInflowCents)
        assertTrue(waiting.linkable(waiting.commitments.single()).isEmpty())
        val posted = build(data.copy(rows = listOf(receipt.copy(pending = false))))
        assertEquals(160_000L, posted.availableCents)
        assertEquals(CommitmentStatus.PAID, posted.commitments.single().status)
        assertEquals(0L, posted.calculation.expectedInflowCents)
    }

    @Test fun pendingLinkedOrManuallyLinkedRentNeverSettlesBeforePosting() {
        val date = day(20260420).localDate
        for (actualLink in listOf("aluguel", null)) {
            val hold = row("rent-payment", 20260420, -70_000, schedule = actualLink).copy(pending = true)
            val saved = if (actualLink == null) mapOf(rentKey to ForecastPreferences.transaction(hold.id)) else emptyMap()
            val data = source(accounts = listOf(account("mp", 50_000)), rows = listOf(hold), links = saved, on = date)
            val forecast = build(data)
            val bill = forecast.commitments.single()
            assertEquals(CommitmentStatus.NEEDS_REVIEW, bill.status)
            assertNull(bill.matched)
            assertTrue(bill.candidates.isEmpty() && !bill.singleExactSuggestion)
            assertTrue(forecast.linkable(bill).isEmpty() && ReconciliationReview.forManualSelection(forecast, bill).isEmpty())
            assertNull(forecast.dailyAllowanceCents)
            assertNull(WeeklyPlan.build(forecast).safeToSpendCents)
            assertEquals(listOf(ForecastDoubtKind.AMBIGUOUS_MATCH), forecast.doubts.map { it.kind })
            val posted = build(data.copy(rows = listOf(hold.copy(pending = false))))
            assertEquals(CommitmentStatus.PAID, posted.commitments.single().status)
            assertEquals(0L, posted.calculation.openOutflowCents)
            assertNotNull(posted.dailyAllowanceCents)
        }
    }

    @Test fun plausiblePendingScheduleDebitIsUnconfirmableUntilPostedButUnrelatedHoldIsIgnored() {
        val hold = row("authorization", 20260420, -70_000).copy(pending = true)
        val data = source(rows = listOf(hold), on = day(20260420).localDate)
        val blocked = build(data)
        assertEquals(CommitmentStatus.NEEDS_REVIEW, blocked.commitments.single().status)
        assertTrue(blocked.commitments.single().candidates.isEmpty())
        assertNull(blocked.dailyAllowanceCents)
        assertEquals(CommitmentStatus.PLANNED, build(data.copy(rows = listOf(hold.copy(cents = -99)))).commitments.single().status)
        val posted = build(data.copy(rows = listOf(hold.copy(pending = false))))
        assertEquals(CommitmentStatus.NEEDS_REVIEW, posted.commitments.single().status)
        assertTrue(posted.commitments.single().singleExactSuggestion)
        assertEquals(listOf(hold.id), ReconciliationReview.forCommitment(posted, posted.commitments.single()).map { it.row.id })
    }

    @Test fun aFutureTransactionOfAScheduleCountsOnce() {
        val rows = listOf(row("t", 20260420, -70_000, schedule = "aluguel"))
        val forecast = build(source(accounts = listOf(account("mp", 50_000)), rows = rows))
        assertEquals(70_000L, forecast.calculation.openOutflowCents)
        assertEquals(1, forecast.commitments.size)
    }

    @Test fun transfersBetweenSpendableAccountsAreNotCommitments() {
        val accounts = listOf(account("mp", 120_000), account("carteira", 0, ActualAccountType.OTHER))
        assertTrue(build(source(accounts = accounts, schedules = listOf(schedule("saque", 20260420, -5_000, transfer = "carteira")))).commitments.isEmpty())
        assertTrue(build(source(schedules = listOf(schedule("assinatura", 20260420, -5_000, account = "card")))).commitments.isEmpty())
    }

    @Test fun includedCofrinhosAreTakenOnceAndAdditionalOnesNever() {
        val included = build(source(schedules = emptyList(), panels = listOf(panel(listOf(pot(30_000)), ReservedRelation.INCLUDED))))
        assertEquals(30_000L, included.reservedCents)
        assertEquals(90_000L, included.availableCents)
        val additional = build(source(schedules = emptyList(), panels = listOf(panel(listOf(pot(30_000)), ReservedRelation.ADDITIONAL))))
        assertEquals(120_000L, additional.availableCents)
        assertNotNull(additional.dailyAllowanceCents)
    }

    @Test fun cofrinhoDoubtsSuspend() {
        fun kinds(panel: BankPanel) = build(source(panels = listOf(panel))).also { assertNull(it.dailyAllowanceCents) }.doubts.map { it.kind }
        assertEquals(listOf(ForecastDoubtKind.RESERVED_RELATION), kinds(panel(listOf(pot(30_000)))))
        assertEquals(listOf(ForecastDoubtKind.UNKNOWN_POT), kinds(panel(listOf(pot(0, PotAmount.MISSING)), ReservedRelation.ADDITIONAL)))
        assertEquals(listOf(ForecastDoubtKind.CONTRADICTION), kinds(panel(listOf(pot(900_000)), ReservedRelation.INCLUDED)))
    }

    @Test fun oldBankDataSuspendsAndSaysSince() {
        val old = now.minusSeconds(3 * 86_400)
        val forecast = build(source(panels = listOf(panel(updated = old))))
        assertEquals(listOf(ForecastDoubtKind.STALE), forecast.doubts.map { it.kind })
        assertEquals(old.toEpochMilli(), forecast.updatedAt)
        assertNotNull(build(source(panels = listOf(panel()))).dailyAllowanceCents)
    }

    // Cards

    private fun due(date: Int, statement: Long, paid: Long, left: Long) = StatementDue(statement, paid, left, day(date))

    @Test fun theUnpaidStatementIsReservedOnce() {
        val accounts = listOf(account("mp", 120_000), account("card", -50_000, ActualAccountType.CREDIT))
        // March's statement was not paid either: April's already carries it.
        val card = ForecastCard("card", "Cartão", -50_000, listOf(due(20260325, 10_000, 0, 10_000), due(20260425, 40_000, 0, 40_000), due(20260525, 50_000, 0, 50_000)))
        val forecast = build(source(accounts = accounts, schedules = emptyList(), cards = listOf(card), rows = listOf(row("compra", 20260414, -9_000, account = "card"))))
        assertEquals(40_000L, forecast.calculation.openOutflowCents)
        assertEquals(listOf("card:card:20260325", "card:card:20260425"), forecast.commitments.map { it.key })
        assertEquals(120_000L, forecast.availableCents)
    }

    @Test fun aPaidStatementIsShownPaid() {
        val card = ForecastCard("card", "Cartão", 0, listOf(due(20260410, 40_000, 40_000, 0)))
        val forecast = build(source(schedules = emptyList(), cards = listOf(card)))
        assertEquals(CommitmentStatus.PAID, forecast.commitments.single().status)
        assertEquals(0L, forecast.calculation.openOutflowCents)
    }

    @Test fun aScheduleThatPaysTheCardIsNotAddedToTheBill() {
        val card = ForecastCard("card", "Cartão", -40_000, listOf(due(20260425, 40_000, 0, 40_000)))
        val forecast = build(source(schedules = listOf(schedule("fatura", 20260424, -39_000, transfer = "card")), cards = listOf(card)))
        assertEquals(40_000L, forecast.calculation.openOutflowCents)
    }

    @Test fun aPaymentAlreadyOnTheCardDoesNotPayTheRest() {
        val card = ForecastCard("card", "Cartão", -20_000, listOf(due(20260417, 40_000, 20_000, 20_000)))
        val rows = listOf(row("saida", 20260416, -20_000), row("credito", 20260416, 20_000, account = "card"))
        assertEquals(20_000L, build(source(schedules = emptyList(), cards = listOf(card), rows = rows)).calculation.openOutflowCents)
        // The bank debit alone is not proof that it paid the balance still due.
        val data = source(schedules = emptyList(), cards = listOf(card), rows = rows.take(1))
        val waiting = build(data)
        assertEquals(20_000L, waiting.calculation.openOutflowCents)
        val bill = waiting.commitments.single()
        assertEquals(CommitmentStatus.NEEDS_REVIEW, bill.status)
        assertEquals(listOf("saida"), bill.candidates.map { it.id })
        assertEquals(0L, build(data.copy(links = mapOf(bill.key to ForecastPreferences.transaction("saida")))).calculation.openOutflowCents)
    }

    @Test fun aCardWithoutADueDateSuspendsUntilItGetsOne() {
        val card = ForecastCard("card", "Cartão", -50_000, null)
        val forecast = build(source(schedules = emptyList(), cards = listOf(card)))
        assertNull(forecast.dailyAllowanceCents)
        assertEquals(listOf(ForecastDoubtKind.CARD_UNRELIABLE), forecast.doubts.map { it.kind })
        val key = forecast.doubts.single().commitmentKey!!
        val dated = build(source(schedules = emptyList(), cards = listOf(card), overrides = mapOf(key to ForecastOverride(LocalDate.of(2026, 4, 28)))))
        assertEquals(50_000L, dated.calculation.openOutflowCents)
        assertNotNull(dated.dailyAllowanceCents)
        assertNotNull(build(source(schedules = emptyList(), cards = listOf(card.copy(balanceCents = 0)))).dailyAllowanceCents)
    }

    @Test fun theBanksOwnBillServesACardWithoutSettings() {
        val snapshot = BankAccountSnapshot(SnapshotKind.CARD, now.toEpochMilli(), bankUpdatedAt = now.toEpochMilli(),
            bills = listOf(CardBill("b", 20260422, 20260412, 30_000, null, 0, 0)), billsState = DataState.AVAILABLE)
        val forecast = build(source(schedules = emptyList(), panels = listOf(panel(card = snapshot)), cards = listOf(ForecastCard("card", "Cartão", -50_000, null))))
        assertEquals(listOf("card:card:20260422"), forecast.commitments.map { it.key })
        assertEquals(30_000L, forecast.calculation.openOutflowCents)
    }

    @Test fun postedTransferToIdentifiedIssuerCardIsReviewableButNeverAutomaticPayment() {
        val snapshot = BankAccountSnapshot(SnapshotKind.CARD, now.toEpochMilli(), bankUpdatedAt = now.toEpochMilli(),
            bills = listOf(CardBill("invoice", 20260416, 20260406, 10_000, null, 0, 0)), billsState = DataState.AVAILABLE)
        val paid = row("posted", 20260416, -10_000, transfer = "card")
        val rows = listOf(paid, paid.copy(id = "other-card", transferAccountId = "different-local-card"),
            paid.copy(id = "pending", pending = true), paid.copy(id = "only-moved", transferAccountId = null, onlyMoved = true),
            paid.copy(id = "part", cents = -1), paid.copy(id = "other-date", date = today.minusDays(4)),
            paid.copy(id = "credit", accountId = "card", cents = 10_000, transferAccountId = "mp"))
        for (institution in listOf(Institutions.NUBANK, Institutions.ITAU)) {
            val source = source(schedules = emptyList(), panels = listOf(panel(card = snapshot, institution = institution)),
                cards = listOf(ForecastCard("card", "Cartão", -10_000, null)), rows = rows)
            val forecast = build(source)
            val bill = forecast.commitments.single()
            assertEquals(CommitmentStatus.NEEDS_REVIEW, bill.status)
            assertEquals(10_000L, forecast.calculation.openOutflowCents)
            assertEquals(listOf(paid.id), bill.candidates.map { it.id })
            val review = ReconciliationReview.forCommitment(forecast, bill).single()
            assertTrue(review.linkedDestination && review.exactAmount)
            assertEquals(paid.id, review.row.id)
            assertEquals(listOf(paid), ReconciliationReview.forManualSelection(forecast, bill))
            val confirmed = build(source.copy(links = mapOf(bill.key to ForecastPreferences.transaction(paid.id))))
            assertEquals(CommitmentStatus.PAID, confirmed.commitments.single().status)
            assertEquals(0L, confirmed.calculation.openOutflowCents)
        }
    }

    @Test fun refundInLaterCycleCannotSettleOrReduceAnImportedUnpaidBill() {
        val snapshot = BankAccountSnapshot(SnapshotKind.CARD, now.toEpochMilli(), bankUpdatedAt = now.toEpochMilli(),
            bills = listOf(CardBill("abril", 20260412, 20260402, 30_000, null, 0, 0),
                CardBill("maio", 20260512, 20260502, 40_000, null, 0, 0)), billsState = DataState.AVAILABLE)
        val data = source(schedules = emptyList(), panels = listOf(panel(card = snapshot)), cards = listOf(ForecastCard("card", "Cartão", -15_000, null)),
            rows = listOf(row("estorno de compra", 20260415, 30_000, account = "card")))
        val forecast = build(data)
        assertEquals("card:card:20260412", forecast.commitments.single().key)
        assertEquals(CommitmentStatus.PLANNED, forecast.commitments.single().status)
        assertEquals(30_000L, forecast.calculation.openOutflowCents)
    }

    @Test fun issuerInvoiceOverridesCounterfeitLocalSettlementWithUserConfiguredCycle() {
        val snapshot = BankAccountSnapshot(SnapshotKind.CARD, now.toEpochMilli(), bankUpdatedAt = now.toEpochMilli(),
            bills = listOf(CardBill("apr", 20260412, 20260402, 30_000, null, 0, 0),
                CardBill("may", 20260512, 20260502, 40_000, null, 0, 0)), billsState = DataState.AVAILABLE)
        for (bank in listOf(Institutions.NUBANK, Institutions.ITAU)) {
            val forecast = build(source(schedules = emptyList(), panels = listOf(panel(card = snapshot, institution = bank)),
                cards = listOf(ForecastCard("card", "Cartão", 0, listOf(due(20260413, 30_000, 30_000, 0)))),
                rows = listOf(row("refund", 20260415, 30_000, account = "card"))))
            assertEquals(listOf("card:card:20260412"), forecast.commitments.map { it.key })
            assertEquals(CommitmentStatus.PLANNED, forecast.commitments.single().status)
            assertEquals(30_000L, forecast.calculation.openOutflowCents)
        }
    }

    @Test fun issuerEvidenceOnlyReplacesTheCorrespondingConfiguredCycle() {
        val snapshot = BankAccountSnapshot(SnapshotKind.CARD, now.toEpochMilli(), bankUpdatedAt = now.toEpochMilli(),
            bills = listOf(CardBill("mar", 20260322, 20260312, 12_000, null, 0, 0)), billsState = DataState.AVAILABLE)
        val data = source(schedules = emptyList(), panels = listOf(panel(card = snapshot)),
            cards = listOf(ForecastCard("card", "Cartão", -31_000,
                listOf(due(20260321, 20_000, 0, 20_000), due(20260421, 31_000, 0, 31_000)))))
        val forecast = build(data)
        // March does not silently settle on rollover; April adds its local increment, not its running total.
        assertEquals(listOf("card:card:20260322", "card:card:20260421"), forecast.commitments.map { it.key })
        assertEquals(listOf(-12_000L, -11_000L), forecast.commitments.map { it.cents })
        assertEquals(23_000L, forecast.calculation.openOutflowCents)
        // These Open Finance accounts can also include credit used for *future* installments. A local
        // date is useful, but must not be turned into a made-up amount for the unreported April invoice.
        val imported = build(data.copy(panels = listOf(panel(card = snapshot, institution = Institutions.NUBANK))))
        assertEquals(listOf(true, false), imported.commitments.map { it.amountKnown })
        assertNull(imported.dailyAllowanceCents)
    }

    @Test fun overridingAnUndatedBillDoesNotInventAnOriginalDueDate() {
        val data = source(schedules = emptyList(), cards = listOf(ForecastCard("card", "Cartão", -12_000, null)))
        val bill = build(data).commitments.single()
        assertTrue(!bill.dateKnown && !bill.originalDateKnown)
        val corrected = LocalDate.of(2026, 4, 23)
        val edited = build(data.copy(overrides = mapOf(bill.key to ForecastOverride(dueDate = corrected)))).commitments.single()
        assertTrue(edited.dateKnown && edited.moved && !edited.originalDateKnown)
        assertEquals(corrected, edited.dueDate)
        assertEquals(bill.key, edited.key)
        // Removing the override restores the lack of a date, not the calculation’s month-end placeholder.
        assertTrue(!build(data).commitments.single().dateKnown)
    }

    @Test fun unreportedBankBillIsUnknownRegardlessOfUsedCreditOrConfiguredCycleOrPlannedTransfer() {
        for (bank in listOf(Institutions.NUBANK, Institutions.ITAU)) {
            val noInvoice = BankAccountSnapshot(SnapshotKind.CARD, now.toEpochMilli(), bankUpdatedAt = now.toEpochMilli(),
                card = CardFigures(100_000, 30_000, 70_000, null, null, 20260422, null, null, null), billsState = DataState.EMPTY)
            for (cycles in listOf(null, listOf(due(20260422, 70_000, 0, 70_000)), listOf(due(20260422, 70_000, 70_000, 0)))) {
                val data = source(schedules = emptyList(), panels = listOf(panel(card = noInvoice, institution = bank)),
                    cards = listOf(ForecastCard("card", "Cartão", -70_000, cycles)),
                    rows = listOf(row("future-transfer", 20260421, -200, transfer = "card")))
                val forecast = build(data)
                val bill = forecast.commitments.single { it.source == CommitmentSource.CARD_BILL }
                assertEquals("card:card:20260422", bill.key)
                assertTrue(bill.isOpen && !bill.amountKnown)
                assertNull(forecast.dailyAllowanceCents)
                assertEquals(200L, forecast.calculation.openOutflowCents) // only the independently scheduled transfer
                // An intended partial payment also cannot certify or clear the missing invoice.
                val scheduled = build(data.copy(schedules = listOf(schedule("fatura", 20260423, -400, transfer = "card")), rows = emptyList()))
                assertEquals(400L, scheduled.calculation.openOutflowCents)
                assertNull(scheduled.dailyAllowanceCents)
            }
            val actualZero = noInvoice.copy(bills = listOf(CardBill("zero", 20260422, null, 0, null, 0, 0)), billsState = DataState.AVAILABLE)
            val zero = build(source(schedules = emptyList(), panels = listOf(panel(card = actualZero, institution = bank)),
                cards = listOf(ForecastCard("card", "Cartão", -70_000, null))))
            assertTrue(zero.commitments.isEmpty())
            assertNotNull(zero.dailyAllowanceCents)
        }
    }

    @Test fun onePaymentOnlyClosesTheExplicitlyAllocatedOneOfTwoImportedBills() {
        val snapshot = BankAccountSnapshot(SnapshotKind.CARD, now.toEpochMilli(), bankUpdatedAt = now.toEpochMilli(),
            bills = listOf(CardBill("março", 20260322, 20260312, 30_000, null, 0, 0),
                CardBill("abril", 20260422, 20260412, 30_000, null, 0, 0)), billsState = DataState.AVAILABLE)
        val data = source(schedules = emptyList(), panels = listOf(panel(card = snapshot)), cards = listOf(ForecastCard("card", "Cartão", -30_000, null)),
            rows = listOf(row("saída", 20260415, -30_000, transfer = "card"), row("crédito", 20260415, 30_000, account = "card", transfer = "mp")))
        val april = "card:card:20260422"
        assertEquals(60_000L, build(data).calculation.openOutflowCents)
        val confirmed = build(data.copy(links = mapOf(april to ForecastPreferences.transaction("saída"))))
        assertEquals(listOf(CommitmentStatus.PLANNED, CommitmentStatus.PAID), confirmed.commitments.map { it.status })
        assertEquals("saída", confirmed.commitments.single { it.key == april }.matched?.id)
        assertEquals(30_000L, confirmed.calculation.openOutflowCents)
        assertEquals(60_000L, build(data.copy(links = mapOf(april to ForecastPreferences.NONE))).calculation.openOutflowCents)
    }

    @Test fun aPartialBankPaymentWithInterestIsNotMistakenForSettlementOfThePreviousBill() {
        val snapshot = BankAccountSnapshot(SnapshotKind.CARD, now.toEpochMilli(), bankUpdatedAt = now.toEpochMilli(),
            bills = listOf(CardBill("março", 20260322, 20260312, 30_000, null, 0, 0),
                CardBill("abril", 20260422, 20260412, 12_000, null, 30_000, 1_000)), billsState = DataState.AVAILABLE)
        val forecast = build(source(schedules = emptyList(), panels = listOf(panel(card = snapshot)),
            cards = listOf(ForecastCard("card", "Cartão", 0, null))))
        val march = forecast.commitments.single { it.key == "card:card:20260322" }
        assertEquals(CommitmentStatus.PLANNED, march.status)
        assertEquals(-1_000L, march.cents)
        assertEquals(13_000L, forecast.calculation.openOutflowCents)
    }

    // Loans

    private val contract = LoanContract("L1", "Mercado Crédito", null, firstDueDay = 20260120, outstandingCents = 60_000, periodicity = "MONTHLY",
        paid = 3, due = 3, pastDue = 0, payments = listOf(LoanPayment(20260220, 20_000, false), LoanPayment(20260320, 20_000, false)))

    @Test fun anActiveContractReservesItsInstallmentAndASettledOneNothing() {
        val active = build(source(schedules = emptyList(), panels = listOf(panel(loans = listOf(contract)))))
        assertEquals(listOf("loan:L1:20260420"), active.commitments.map { it.key })
        assertEquals(20_000L, active.calculation.openOutflowCents)
        val settled = contract.copy(outstandingCents = 0, paid = 6, due = 0, contractCents = 120_000)
        val closed = build(source(schedules = emptyList(), panels = listOf(panel(loans = listOf(settled)))))
        assertTrue(closed.commitments.isEmpty())
        assertNotNull(closed.dailyAllowanceCents)
    }

    @Test fun aContractWithoutAmountOrDateSuspends() {
        listOf(contract.copy(payments = emptyList()), contract.copy(firstDueDay = null), contract.copy(paid = null, due = null, pastDue = null, firstDueDay = null)).forEach { loan ->
            val forecast = build(source(schedules = emptyList(), panels = listOf(panel(loans = listOf(loan)))))
            assertNull(forecast.dailyAllowanceCents)
            assertEquals(listOf(ForecastDoubtKind.LOAN_UNRELIABLE), forecast.doubts.map { it.kind })
            val key = forecast.doubts.single().commitmentKey!!
            assertNotNull(build(source(schedules = emptyList(), panels = listOf(panel(loans = listOf(loan))), overrides = mapOf(key to ForecastOverride(dismissed = true)))).dailyAllowanceCents)
        }
        assertEquals(listOf(ForecastDoubtKind.LOANS_ERROR), build(source(panels = listOf(panel(loansState = DataState.ERROR)))).doubts.map { it.kind })
    }

    @Test fun overdueInstallmentsAreStillOwed() {
        val late = contract.copy(due = 2, pastDue = 1, paid = 2, payments = listOf(LoanPayment(20260120, 20_000, false), LoanPayment(20260220, 20_000, false)))
        val forecast = build(source(schedules = emptyList(), panels = listOf(panel(loans = listOf(late)))))
        assertEquals(listOf("loan:L1:20260320", "loan:L1:20260420"), forecast.commitments.map { it.key })
        assertEquals(40_000L, forecast.calculation.openOutflowCents)
    }

    @Test fun aTrackedLoanYieldsToItsOwnSchedule() {
        val loan = LoanStatus("car", "Carro", -500_000, LoanConfig(1_000_000, 5.0, 30_000, paymentDay = 25), false)
        assertEquals(30_000L, build(source(schedules = emptyList(), loans = listOf(loan))).calculation.openOutflowCents)
        assertEquals(31_000L, build(source(schedules = listOf(schedule("carro", 20260425, -31_000, transfer = "car")), loans = listOf(loan))).calculation.openOutflowCents)
        assertEquals(0L, build(source(schedules = emptyList(), loans = listOf(loan), rows = listOf(row("p", 20260415, 30_000, account = "car")))).calculation.openOutflowCents)
        assertEquals(listOf(ForecastDoubtKind.LOAN_UNRELIABLE), build(source(schedules = emptyList(), loans = listOf(loan.copy(config = loan.config.copy(paymentDay = null))))).doubts.map { it.kind })
    }

    @Test fun repeatedPostingsAreAssignedToOnlyTheirOwnDay() {
        val recurring = schedule("bus", 20260416, -500, daily = true)
        val future = row("ticket", 20260418, -500, schedule = "bus")
        val forecast = build(source(schedules = listOf(recurring), rows = listOf(future)))
        assertEquals(15, forecast.commitments.size)
        assertEquals(7_500L, forecast.calculation.openOutflowCents)
        val paid = build(source(schedules = listOf(recurring), rows = listOf(future), on = today.plusDays(2)))
        assertEquals(today.plusDays(2), paid.commitments.single { it.matched != null }.dueDate)
        assertEquals(7_000L, paid.calculation.openOutflowCents)
    }

    @Test fun twoLinkedDebitsRequireReviewAndUndoOverridesAutomaticLinks() {
        val rows = listOf("a", "b").map { row(it, 20260416, -70_000, schedule = "aluguel") }
        val ambiguous = source(rows = rows)
        assertNull(build(ambiguous).dailyAllowanceCents)
        assertEquals(CommitmentStatus.NEEDS_REVIEW, build(ambiguous).commitments.single().status)
        val undone = build(ambiguous.copy(links = mapOf(rentKey to ForecastPreferences.NONE)))
        assertEquals(70_000L, undone.calculation.openOutflowCents)
        assertEquals(CommitmentStatus.PLANNED, undone.commitments.single().status)
    }

    @Test fun anEditedCreditCannotKeepPayingRentAndARepeatedDebitIsStillDue() {
        val rows = listOf(row("changed", 20260416, 70_000), row("old", 20260415, -600), row("new", 20260417, -600))
        val forecast = build(source(rows = rows, links = mapOf(rentKey to "tx:changed")))
        assertEquals(70_600L, forecast.calculation.openOutflowCents)
    }

    @Test fun ambiguousCreditDoesNotRepeatInTheProjection() {
        val rows = listOf(row("one", 20260416, 100_000), row("two", 20260416, 100_000))
        for (credits in listOf(rows.take(1), rows)) {
            val forecast = build(source(schedules = listOf(schedule("salary", 20260417, 100_000)), rows = credits))
            assertEquals(CommitmentStatus.NEEDS_REVIEW, forecast.commitments.single().status)
            assertNotNull(forecast.dailyAllowanceCents)
            assertEquals(0L, forecast.calculation.expectedInflowCents)
        }
    }

    @Test fun allWorthDoubtsHoldTheSuggestionEvenWithoutAnyReportedPots() {
        val bank = panel()
        com.azimulkabir.actua.data.bank.institution.WorthDoubt.entries.forEach { doubt ->
            val worth = bank.worth.copy(doubts = setOf(doubt))
            val forecast = build(source(panels = listOf(bank.copy(worths = mapOf("mp" to worth)))))
            assertNull(doubt.name, forecast.dailyAllowanceCents)
        }
    }

    @Test fun aFutureTransferCoversOnlyItsShareOfTheBill() {
        val card = ForecastCard("card", "Card", -40_000, listOf(due(20260425, 40_000, 0, 40_000)))
        val transfer = row("transfer", 20260420, -12_000, transfer = "card")
        val forecast = build(source(schedules = emptyList(), cards = listOf(card), rows = listOf(transfer)))
        assertEquals(listOf(-12_000L, -28_000L), forecast.openOutflows.map { it.cents })
        assertEquals(40_000L, forecast.calculation.openOutflowCents)
    }

    @Test fun anUnpaidBankBillIsNotSettledByAnEmptyLocalLedger() {
        val bill = CardBill("invoice", 20260422, 20260412, 30_000, null, 0, 0)
        val card = BankAccountSnapshot(SnapshotKind.CARD, now.toEpochMilli(), bankUpdatedAt = now.toEpochMilli(),
            bills = listOf(bill), billsState = DataState.AVAILABLE)
        val forecast = build(source(schedules = emptyList(), panels = listOf(panel(card = card)), cards = listOf(ForecastCard("card", "Card", 0, null))))
        assertEquals(30_000L, forecast.calculation.openOutflowCents)
    }

    @Test fun sameDayInstallmentsShareOneCalendarKeyAndMissingAmountsSuspend() {
        val part = com.azimulkabir.actua.data.bank.institution.LoanDue(today, 10_000L, false)
        fun result(cents: Long?) = build(source(schedules = emptyList(), panels = listOf(panel(loans = listOf(
            contract.copy(due = 2, balloons = listOf(part, part.copy(cents = cents))),
        )))))
        assertEquals(-25_000L, result(15_000L).commitments.single().cents)
        assertNull(result(null).dailyAllowanceCents)
        assertNull(result(0L).dailyAllowanceCents)
    }

    @Test fun partialPaymentLeavesTheRestAndFeesAreAlreadyInTheMinimum() {
        val loan = LoanStatus("car", "Car", -500_000, LoanConfig(1_000_000, 5.0, 30_000, escrowOrFeesCents = 1_000, paymentDay = 20), false)
        val forecast = build(source(schedules = emptyList(), loans = listOf(loan), rows = listOf(row("part", 20260415, 5_000, account = "car"))))
        assertEquals(25_000L, forecast.calculation.openOutflowCents)
    }

    @Test fun rangeMidpointPreservesActualRoundingAboveDoublePrecision() {
        assertEquals(9_007_199_254_740_993L, ScheduledAmount.Range(9_007_199_254_740_992L, 9_007_199_254_740_993L).postAmount)
        assertEquals(-50L, ScheduledAmount.Range(-51L, -50L).postAmount)
    }

    @Test fun aCorrectionBeyondNextMonthRemainsReversibleAndIsCountedWhenDue() {
        val june = LocalDate.of(2026, 6, 25)
        val data = source(overrides = mapOf(rentKey to ForecastOverride(dueDate = june)))
        assertEquals(0L, build(data).calculation.openOutflowCents)
        assertEquals(rentKey, build(data).postponed.single().key)
        val later = build(data.copy(today = june.minusDays(1)))
        assertEquals(june, later.nextCommitment?.dueDate)
        assertEquals(70_000L, later.calculation.openOutflowCents)
    }

    @Test fun failedLoanRefreshAndOldSnapshotsWithoutBankTimestampsSuspend() {
        val bank = panel()
        val account = bank.accounts.single()
        val current = requireNotNull(account.snapshot)
        fun check(snapshot: BankAccountSnapshot) = build(source(panels = listOf(bank.copy(accounts = listOf(account.copy(snapshot = snapshot))))))
        assertNull(check(current.copy(staleProducts = listOf("loans"))).dailyAllowanceCents)
        assertNull(check(current.copy(bankUpdatedAt = null, fetchedAt = now.minusSeconds(3 * 86_400L).toEpochMilli())).dailyAllowanceCents)
        assertNotNull(check(current.copy(staleProducts = listOf("investments"))).dailyAllowanceCents)
    }

    @Test fun theCreditOnlyChangesTheAllowanceOncePosted() {
        val data = source(accounts = listOf(account("mp", 140_000)), schedules = listOf(rent, salary),
            rows = listOf(row("rent", 20260420, -70_000, schedule = "aluguel"), row("salary", 20260421, 100_000, schedule = "salario")), on = today.plusDays(5))
        val forecast = build(data)
        assertEquals(12_000L, forecast.dailyAllowanceCents)
        assertEquals(0L, forecast.calculation.expectedInflowCents)
        assertEquals(20_000L, forecast.calculation.days.last().projectedCents)
    }

    @Test fun anUndonePaymentRemainsOpenAcrossTheMonthBoundary() {
        val monthly = schedule("aluguel", 20260420, -70_000, monthly = true, next = 20260520)
        val posted = row("rent", 20260420, -70_000, schedule = "aluguel")
        val data = source(schedules = listOf(monthly), rows = listOf(posted), on = LocalDate.of(2026, 5, 1))
        assertEquals(70_000L, build(data).calculation.openOutflowCents)
        val undone = build(data.copy(links = mapOf(rentKey to ForecastPreferences.NONE)))
        assertEquals(140_000L, undone.calculation.openOutflowCents)
        assertEquals(rentKey, undone.nextCommitment?.key)
    }
}
