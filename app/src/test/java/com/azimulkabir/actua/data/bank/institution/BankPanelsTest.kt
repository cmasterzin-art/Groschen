package com.azimulkabir.actua.data.bank.institution

import com.azimulkabir.actua.data.budget.model.ActualTransaction
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/** The panel's figures from synthetic accounts and rows. */
class BankPanelsTest {
    private val now = Instant.parse("2026-12-20T12:00:00Z")
    private val fresh = now.minusSeconds(3600).toEpochMilli()

    private fun snapshot(kind: SnapshotKind, balance: BankBalance? = null, pots: List<ReservedPot> = emptyList(), card: CardFigures? = null,
        vanished: List<String> = emptyList(), updated: Long = fresh) =
        BankAccountSnapshot(kind, now.toEpochMilli(), updated, institutionId = "mercado-pago", balance = balance, pots = pots, card = card, vanished = vanished)

    private fun account(id: String, kind: SnapshotKind, cents: Long, bank: Long? = cents, snapshot: BankAccountSnapshot? = null, cleared: Long = cents) =
        PanelAccount(id, id, kind, cents, cleared, bank, snapshot)

    private fun tx(id: String, account: String, date: Int, cents: Long, text: String = "", financialId: String? = "f-$id", transfer: String? = null,
        partner: String? = null, vararg raw: Pair<String, Any?>) = ActualTransaction(
        id = id, accountId = account, date = date, amountCents = cents, payeeId = null, payeeName = text, categoryId = null, categoryName = null, notes = null,
        cleared = raw.none { it.second == "PENDING" }, reconciled = false, transferId = transfer, isParent = false, parentId = null, tombstone = false, sortOrder = null, importedPayee = null,
        scheduleId = null, transferAccountId = partner, financialId = financialId,
        rawSyncedData = JSONObject(raw.toMap() + ("description" to text)).toString(),
    )

    private fun panel(accounts: List<PanelAccount>, rows: List<ActualTransaction>, pots: List<PotSettings> = emptyList(), rules: Map<String, PotRules> = emptyMap(),
        answers: Map<String, String> = emptyMap(), opened: String = accounts.first().id, institution: Institution = Institutions.MERCADO_PAGO) = BankPanels.build(PanelInput(
        institution, accounts, opened, rows, pots, rules, listOf("cofrinho", "reserva"), answers, emptyMap(), emptyList(), null, now, LocalDate.of(2026, 12, 20)))

    private val checking = account("conta", SnapshotKind.BANK, 10_000, snapshot = snapshot(SnapshotKind.BANK, BankBalance(10_000, null, 10_000, BalanceConfidence.CONFIRMED)))

    @Test fun monthLeavesOutMoneyThatOnlyMoved() {
        val card = account("cartao", SnapshotKind.CARD, -3_000)
        val panel = panel(listOf(checking, card), listOf(
            tx("1", "conta", 20261205, 50_000, "Pix recebido"), tx("2", "conta", 20261206, -2_000, "Compra no débito"),
            tx("3", "conta", 20261207, -5_000, "Dinheiro reservado cofrinho"), tx("4", "conta", 20261208, -9_000, "Pagamento de fatura do cartão"),
            tx("5", "cartao", 20261209, -3_000, "LOJA"), tx("6", "cartao", 20261208, 9_000, "Pagamento recebido"), tx("7", "conta", 20261130, -700, "Compra"),
        ))
        assertEquals(MonthFlow(50_000, 5_000), panel.month)
        // Without the card linked its bill is the only trace of that spending.
        assertEquals(9_000L + 2_000, panel(listOf(checking), listOf(
            tx("2", "conta", 20261206, -2_000, "Compra no débito"), tx("4", "conta", 20261208, -9_000, "Pagamento de fatura do cartão"))).month.outCents)
    }

    @Test fun openFinanceCardsDoNotInventInvoicesAndLimitCreditsAreNotIncome() {
        val card = account("card", SnapshotKind.CARD, -35_000, snapshot = snapshot(SnapshotKind.CARD,
            card = CardFigures(100_000, 65_000, 35_000, null, null, null, null, null, null)))
        for (bank in listOf(Institutions.NUBANK, Institutions.ITAU)) {
            val view = panel(listOf(checking, card), listOf(
                tx("income", "conta", 20261202, 20_000, "Pix recebido"),
                tx("pending-debit", "conta", 20261203, -5_000, raw = arrayOf("status" to "PENDING")),
                tx("future", "conta", 20261229, 80_000, "salário"),
                tx("buy", "card", 20261202, -8_000, "Mercado"),
                tx("refund", "card", 20261203, 2_000, "Estorno", raw = arrayOf("operationType" to "ESTORNO")),
                tx("next", "card", 20261210, -6_000, raw = arrayOf("status" to "PENDING"))
            ), institution = bank)
            assertEquals(MonthFlow(20_000, 8_000), view.month)
            assertEquals(35_000L, view.cards.single().figures!!.usedCents)
            assertNull(view.cards.single().openBillCents)
            assertNull(view.cards.single().nextBill(LocalDate.of(2026, 12, 20)))
            assertTrue(view.rows.any { it.id == "refund" && it.reading.kind == OperationKind.REFUND })
        }
    }

    @Test fun itauAutomaticInvestmentDoesNotInflatePanelOrHome() {
        val itau = Institutions.ITAU
        val checkingItau = checking.copy(snapshot = checking.snapshot!!.copy(balance = BankBalance.resolve(10_000, 7_000, itau, null)))
        val fund = account("inv", SnapshotKind.INVESTMENT, 7_000, snapshot = snapshot(SnapshotKind.INVESTMENT,
            pots = listOf(ReservedPot("fund", "Aplicação", 7_000))))
        val without = panel(listOf(checkingItau), emptyList(), institution = itau)
        assertEquals(10_000L, without.worth.confirmedCents)
        val ambiguous = panel(listOf(checkingItau, fund), emptyList(), institution = itau)
        assertEquals(10_000L, ambiguous.worth.accountCents)
        assertEquals(7_000L, ambiguous.worth.investmentCents)
        assertNull(ambiguous.worth.confirmedCents)
        assertNull(ambiguous.confirmedEarningCents)
        assertTrue(ambiguous.worth.investmentOverlapPossible)
        val home = HomeBank.of(listOf(ambiguous), listOf(HomeBank.Ledger("conta", 10_000, false, false),
            HomeBank.Ledger("inv", 7_000, false, false)), LocalDate.of(2026, 12, 20))!!
        assertNull(home.totalCents)
        assertTrue(HomeDoubt.BALANCE in home.doubts)
        val separate = panel(listOf(checking, fund), emptyList(), institution = itau)
        assertEquals(17_000L, separate.worth.confirmedCents)
    }

    @Test fun unavailableInvestmentIsNotAReportedZero() {
        for (status in listOf(PotAmount.MISSING, PotAmount.OTHER_CURRENCY)) {
            val position = account("inv", SnapshotKind.INVESTMENT, 0, snapshot = snapshot(SnapshotKind.INVESTMENT,
                pots = listOf(ReservedPot("fund", "Investment", 0, amount = status))))
            val unpriced = panel(listOf(checking, position), emptyList(), institution = Institutions.NUBANK)
            assertFalse(unpriced.pots.single().counts)
            assertNull(unpriced.worth.confirmedCents)
            assertNull(unpriced.confirmedEarningCents)
            assertEquals(1, unpriced.worth.unknownPots)
            assertTrue(WorthDoubt.UNKNOWN_AMOUNT in unpriced.worth.doubts)
        }
        val zero = account("inv", SnapshotKind.INVESTMENT, 0, snapshot = snapshot(SnapshotKind.INVESTMENT,
            pots = listOf(ReservedPot("fund", "Investment", 0))))
        val reported = panel(listOf(checking, zero), emptyList(), institution = Institutions.NUBANK)
        assertTrue(reported.pots.single().counts)
        assertEquals(10_000L, reported.worth.confirmedCents)
    }

    @Test fun listedCofrinhosAreCountedOnce() {
        val pot = account("cofre", SnapshotKind.INVESTMENT, 30_000, snapshot = snapshot(SnapshotKind.INVESTMENT, pots = listOf(ReservedPot("inv", "Viagem", 30_100))))
        // The bank also reports the same cofrinho as a reserved balance.
        val bank = checking.copy(snapshot = checking.snapshot!!.copy(pots = listOf(ReservedPot("r", "viagem", 30_100), ReservedPot("r2", "Carro", 5_000))))
        val local = PotSettings("local:x", name = "Extrato", accountId = "conta")
        val panel = panel(listOf(bank, pot), listOf(
            tx("out", "conta", 20261205, -30_000, "Dinheiro reservado cofrinho", transfer = "in", partner = "cofre"),
            tx("in", "cofre", 20261205, 30_000, "Aplicação", transfer = "out", partner = "conta"),
            tx("e", "cofre", 20261206, 60, "Rendimento", financialId = "groschen-yield-20261206"),
            tx("c", "cofre", 20261207, 40, "Rendimento", raw = arrayOf("type" to "INTEREST")),
        ), listOf(local))
        assertEquals(listOf(PotSource.INVESTMENT, PotSource.RESERVED, PotSource.LOCAL), panel.pots.map { it.source })
        assertEquals(35_100L, panel.listedPotsCents)
        // The linked transfer feeds the listed cofrinho only.
        assertEquals(0L, panel.statementPotsCents)
        val listed = panel.pots.first()
        assertEquals(30_000L, listed.depositedCents)
        assertEquals(YieldAmount(40, 60), listed.yield)
        assertEquals(YieldAmount(40, 60), panel.yields.month)
        // Reserved money may already be in the balance: until the user says, there is no total.
        assertNull(panel.worth.confirmedCents)
        assertEquals(listOf(40_100L, 45_100L), panel.worth.readings.map { it.totalCents })
    }

    @Test fun statementCofrinhosFollowAnswersAndRules() {
        val travel = PotSettings("local:v", name = "Viagem", accountId = "conta", openingCents = 1_000, goalCents = 20_000)
        val car = PotSettings("local:c", name = "Carro", accountId = "conta", remembered = listOf("reserva carro"))
        val rows = listOf(
            tx("1", "conta", 20261101, -5_000, "Cofrinho novo"), tx("2", "conta", 20261201, 2_000, "Cofrinho novo"),
            tx("3", "conta", 20261202, -3_000, "Reserva CARRO"), tx("4", "conta", 20261203, -900, "Reserva hotel"), tx("5", "conta", 20261204, -100, "Padaria"),
        )
        val panel = panel(listOf(checking), rows, listOf(travel, car), mapOf("conta" to PotRules(listOf("cofrinho", "reserva"), listOf("hotel"))), mapOf("1" to "local:v"))
        val views = panel.pots.associateBy { it.key }
        assertEquals(6_000L, views.getValue("local:v").balanceCents)
        assertEquals(30, views.getValue("local:v").goalPercent)
        assertEquals(14_000L, views.getValue("local:v").remainingCents)
        assertEquals(3_000L, views.getValue("local:c").balanceCents)
        assertEquals(listOf("2"), panel.unassigned.map { it.transactionId })
        assertEquals(0L, panel.listedPotsCents)
        assertTrue(panel(listOf(checking), rows, listOf(travel, car), answers = rows.associate { it.id to PotAssignments.NOT_A_POT }).unassigned.isEmpty())
    }

    @Test fun oldSumIsExplainedToTheCent() {
        // 0.3.0 booked 100,00 + 40,00; the bank balance is now read as 100,00.
        val account = account("conta", SnapshotKind.BANK, 14_000, bank = 10_000,
            snapshot = snapshot(SnapshotKind.BANK, BankBalance(10_000, 4_000, 10_000, BalanceConfidence.ESTIMATED)))
        val divergence = panel(listOf(account), emptyList()).divergences.getValue("conta")
        assertEquals(-4_000L, divergence.differenceCents)
        assertEquals(DivergenceCause.INVESTED_COUNTED_TWICE, divergence.causes.first())
        assertTrue(DivergenceCause.INVESTED_RELATION_UNKNOWN in divergence.causes)
    }

    @Test fun otherDivergencesNameTheirCauses() {
        assertTrue(panel(listOf(checking), emptyList()).divergences.isEmpty())
        val card = account("cartao", SnapshotKind.CARD, -10_000, bank = -100_000,
            snapshot = snapshot(SnapshotKind.CARD, card = CardFigures(500_000, 400_000, 100_000, null, null, null, null, null, null), vanished = listOf("x"),
                updated = now.minusSeconds(3 * 86_400).toEpochMilli()), cleared = -9_000)
        val causes = panel(listOf(checking, card), emptyList()).divergences.getValue("cartao").causes
        assertEquals(listOf(DivergenceCause.CARD_USED_LIMIT, DivergenceCause.VANISHED_ROWS, DivergenceCause.PENDING_ROWS, DivergenceCause.STALE_DATA,
            DivergenceCause.MISSING_MOVEMENT), causes)
    }

    @Test fun statesAreToldApart() {
        assertEquals(DataState.NOT_REPORTED, BankPanels.state(null, now))
        assertEquals(DataState.AVAILABLE, BankPanels.state(checking.snapshot, now))
        assertEquals(DataState.STALE, BankPanels.state(checking.snapshot!!.copy(staleProducts = listOf("accounts")), now))
        assertEquals(DataState.CONSENT_EXPIRED, BankPanels.state(checking.snapshot.copy(consentExpiresAt = 1), now))
    }

    @Test fun cardShowsOpenBillAndPlansWithoutWritingAnything() {
        val card = account("cartao", SnapshotKind.CARD, -30_000, snapshot = snapshot(SnapshotKind.CARD))
        val rows = (1..3).map {
            tx("i$it", "cartao", 20261000 + if (it == 1) 10 else if (it == 2) 110 else 210, -10_000, "LOJA", raw = arrayOf(
                "creditCardMetadata.installmentNumber" to it, "creditCardMetadata.totalInstallments" to 12, "status" to if (it == 3) "PENDING" else "POSTED"))
        }
        val shown = panel(listOf(checking, card), rows).cards.single()
        assertEquals(10_000L, shown.openBillCents)
        // A 0.3.0 row that posted but kept its "pending" copy is not on the open bill.
        assertNull(panel(listOf(checking, card), rows.map { it.copy(cleared = true) }).cards.single().openBillCents)
        assertEquals(90_000L, shown.plans.single().remainingCents)
        assertEquals(9, shown.futureInstallments.size)
        assertEquals(YearMonth.of(2027, 1), shown.futureInstallments.first().first)
    }

    /** An account migrated from 0.3.0 opens the panel before its first 0.4.0 sync, without invented figures. */
    @Test fun accountWithoutSnapshotShowsNothingAsReported() {
        val old = account("Mercado Pago", SnapshotKind.BANK, 10_000)
        val panel = panel(listOf(old), listOf(tx("1", "Mercado Pago", 20261205, 100, "Pix recebido")))
        assertEquals(DataState.NOT_REPORTED, panel.state)
        assertNull(panel.main!!.snapshot)
        assertEquals(1, panel.rows.size)
        assertFalse(panel.divergences.isNotEmpty())
    }

    private fun synthetic(settings: List<PotSettings> = emptyList(), answers: Map<String, String> = emptyMap(), relation: ReservedRelation? = null, records: Map<String, PotRecord> = emptyMap(),
        history: Map<String, List<PotObservation>> = emptyMap(), snapshot: BankAccountSnapshot? = syntheticSnapshot()): BankPanel {
        val rows = SyntheticMercadoPago.transactions().map { row ->
            val flat = com.azimulkabir.actua.data.bank.pluggy.PluggyFeed.flatten(row)
            tx(row.getString("id"), "conta", row.getString("date").take(10).replace("-", "").toInt(), centsOf(row.get("amount"))!!, row.getString("description"),
                raw = flat.keys().asSequence().map { it to flat.get(it) }.toList().toTypedArray())
        }
        return BankPanels.build(PanelInput(Institutions.MERCADO_PAGO, listOf(account("conta", SnapshotKind.BANK, 100_000, snapshot = snapshot)), "conta", rows, settings, emptyMap(),
            listOf("cofrinho"), answers, emptyMap(), emptyList(), null, now, SyntheticMercadoPago.TODAY, listOfNotNull(relation?.let { "conta" to it }).toMap(), records, history))
    }

    private fun syntheticSnapshot() = snapshot(SnapshotKind.BANK, BankBalance(100_000, 100_000, 100_000, BalanceConfidence.CONFIRMED),
        com.azimulkabir.actua.data.bank.pluggy.PluggySnapshots.reserved(SyntheticMercadoPago.NAMES.indices.map { SyntheticMercadoPago.reserve(it) }))
        .copy(loans = SyntheticMercadoPago.loans().map { com.azimulkabir.actua.data.bank.pluggy.PluggySnapshots.loan(it)!! }, loansState = DataState.AVAILABLE)

    private fun potKey(n: Int) = "reserved:conta:" + SyntheticMercadoPago.uuid(n)

    @Test fun theSyntheticAccountShowsFiveCofrinhosAndFiveContracts() {
        val panel = synthetic()
        assertEquals(SyntheticMercadoPago.NAMES, panel.pots.map { it.name })
        assertEquals(SyntheticMercadoPago.CENTS.sum(), panel.listedPotsCents)
        assertEquals(5, panel.loans.size)
        assertEquals(219, panel.rows.size)
        assertEquals(105, panel.pix.contacts.sumOf { it.rows.size } + panel.pix.unidentified.size)
        // The 18 redemptions and the 63 reserved transfers wait for the user; none is spending or income.
        assertEquals(81, panel.unassigned.size)
        assertEquals(0L, panel.pots.sumOf { it.depositedCents + it.withdrawnCents })
        assertEquals(CardAbsence.NOT_PROVIDED, panel.cardAbsence)
        assertNull(panel.worth.confirmedCents)
        // The cofrinhos hold more than the account, so they cannot be inside it.
        assertEquals(listOf(ReservedRelation.ADDITIONAL), panel.worth.readings.map { it.relation })
        // A projection never starts from money that may be counted twice.
        assertEquals(100_000L, panel.earningCents)
        assertEquals(100_000 + SyntheticMercadoPago.CENTS.sum(), synthetic(relation = ReservedRelation.ADDITIONAL).earningCents)
        assertEquals(100_000 + SyntheticMercadoPago.CENTS.sum(), synthetic(relation = ReservedRelation.ADDITIONAL).worth.confirmedCents)
    }

    @Test fun answersMoveRowsAndNeverBalances() {
        val row = synthetic().unassigned.first()
        val panel = synthetic(answers = mapOf(row.transactionId to potKey(1)))
        val pot = panel.pots.single { it.key == potKey(1) }
        assertEquals(listOf(row.transactionId), pot.movements.map { it.transactionId })
        assertEquals(SyntheticMercadoPago.CENTS[1], pot.balanceCents)
        assertEquals(80, panel.unassigned.size)
    }

    @Test fun aNewIdentifierCanContinueAnOldCofrinho() {
        val old = "reserved:conta:antigo"
        val seen = mapOf(old to PotRecord("Reserva de teste", LocalDate.of(2026, 11, 1), missingSince = LocalDate.of(2026, 12, 1)))
        val history = mapOf(old to listOf(PotObservation(Instant.parse("2026-11-01T00:00:00Z").toEpochMilli(), null, 5_000, "BRL", PotSource.RESERVED)))
        assertEquals(listOf(old), synthetic(records = seen, history = history).pots.filter { it.missing }.map { it.key })
        assertEquals(SyntheticMercadoPago.CENTS.sum(), synthetic(records = seen, history = history).listedPotsCents)
        val joined = synthetic(listOf(PotSettings(potKey(0), continues = old)), records = seen, history = history)
        assertEquals(5, joined.pots.size)
        assertEquals(5_000L, joined.pots.first().history.first().cents)
    }

    @Test fun knownCofrinhosSurviveAnIncompleteAnswer() {
        val seen = mapOf(potKey(0) to PotRecord("Reserva de teste", LocalDate.of(2026, 12, 1)))
        val history = mapOf(potKey(0) to listOf(PotObservation(Instant.parse("2026-12-01T00:00:00Z").toEpochMilli(), null, 5_000, "BRL", PotSource.RESERVED)))
        for (snapshot in listOf(null, syntheticSnapshot().copy(pots = emptyList()))) {
            val panel = synthetic(records = seen, history = history, snapshot = snapshot, relation = ReservedRelation.ADDITIONAL)
            assertEquals("Reserva de teste" to 5_000L, panel.pots.single().let { it.name to it.balanceCents })
            // Yesterday's figure is shown with its date and never confirms today's total.
            assertNull(panel.worth.confirmedCents)
        }
    }

    @Test fun aCofrinhoGoneFromTheListKeepsItsFigureAndHoldsTheTotalBack() {
        val gone = "reserved:conta:sumiu"
        val seen = mapOf(gone to PotRecord("Sumiu", LocalDate.of(2026, 11, 1), missingSince = LocalDate.of(2026, 12, 19)))
        val history = mapOf(gone to listOf(PotObservation(Instant.parse("2026-12-18T00:00:00Z").toEpochMilli(), null, 5_000, "BRL", PotSource.RESERVED)))
        fun of(vararg settings: PotSettings) = synthetic(settings.toList(), records = seen, history = history, relation = ReservedRelation.ADDITIONAL)
            .copy(loans = emptyList())
        val panel = of()
        assertEquals(setOf(WorthDoubt.ABSENT_POT), panel.worth.doubts)
        assertEquals(5_000L to null, panel.worth.absentCents to panel.worth.confirmedCents)
        val account = HomeBank.Ledger("conta", 100_000, card = false, debt = false)
        val home = HomeBank.of(listOf(panel), listOf(account), SyntheticMercadoPago.TODAY)!!
        // Home withholds its total for the same reason, and counts the figure nowhere else.
        assertEquals(setOf(HomeDoubt.ABSENT_POT), home.doubts)
        assertNull(home.totalCents)
        assertEquals(5_000L to SyntheticMercadoPago.CENTS.sum(), home.absentCents to home.potsCents)
        val closed = of(PotSettings(gone, closed = true))
        assertEquals(100_000 + SyntheticMercadoPago.CENTS.sum(), closed.worth.confirmedCents)
        assertEquals(PotSettings(gone, closed = true), PotSettings.parse(gone, PotSettings(gone, closed = true).toJson()))
    }

    @Test fun homeAsksWhatOnlyTheUserKnows() {
        val account = HomeBank.Ledger("conta", 100_000, card = false, debt = false)
        val home = HomeBank.of(listOf(synthetic().copy(loans = emptyList())), listOf(account), SyntheticMercadoPago.TODAY)!!
        val question = home.questions.single()
        assertEquals("conta", question.accountId)
        assertEquals(listOf(ReservedRelation.ADDITIONAL), question.readings.map { it.relation })
        assertTrue(HomeBank.of(listOf(synthetic(relation = ReservedRelation.ADDITIONAL)), listOf(account), SyntheticMercadoPago.TODAY)!!.questions.isEmpty())
    }

    @Test fun reservesThatAreNoCofrinhoLeaveTheList() {
        val panel = synthetic(listOf(PotSettings(potKey(0), notPot = true)))
        assertEquals(4, panel.pots.size)
        assertEquals(listOf(potKey(0)), panel.otherReserves.map { it.key })
    }

    @Test fun homeAddsOnlyWhatIsCertain() {
        val today = SyntheticMercadoPago.TODAY
        fun home(relation: ReservedRelation?, vararg ledger: HomeBank.Ledger) = HomeBank.of(listOf(synthetic(relation = relation).let { it.copy(loans = it.loans.take(4)) }), ledger.toList(), today)!!
        val account = HomeBank.Ledger("conta", 100_000, card = false, debt = false)
        val pots = SyntheticMercadoPago.CENTS.sum()
        assertEquals(100_000 + pots - 93_000, home(ReservedRelation.ADDITIONAL, account).totalCents)
        assertEquals(setOf(HomeDoubt.RESERVED_RELATION), home(null, account).doubts)
        assertNull(home(null, account).totalCents)
        assertEquals(setOf(HomeDoubt.DEBT_TWICE), home(ReservedRelation.ADDITIONAL, account, HomeBank.Ledger("d", -93_000, card = false, debt = true)).doubts)
        assertEquals(setOf(HomeDoubt.LOANS), HomeBank.of(listOf(synthetic(relation = ReservedRelation.ADDITIONAL)), listOf(account), today)!!.doubts)
        assertNull(HomeBank.of(listOf(panel(listOf(checking), emptyList())), listOf(account), today))
    }
}
