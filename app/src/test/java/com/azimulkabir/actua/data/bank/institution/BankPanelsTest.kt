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
        answers: Map<String, String> = emptyMap(), opened: String = accounts.first().id) = BankPanels.build(PanelInput(
        Institutions.MERCADO_PAGO, accounts, opened, rows, pots, rules, listOf("cofrinho", "reserva"), answers, emptyMap(), emptyList(), null, now, LocalDate.of(2026, 12, 20)))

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
        // Reserved money may already be in the balance, so only the investment is added.
        assertEquals(40_100L, panel.consolidatedCents)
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

    @Test fun potEvolutionWalksBackFromToday() {
        val months = Pots.monthlyBalances(6_000, listOf(LocalDate.of(2026, 10, 5) to 5_000L, LocalDate.of(2026, 12, 1) to 1_000L), LocalDate.of(2026, 12, 20))
        assertEquals(listOf(YearMonth.of(2026, 10) to 5_000L, YearMonth.of(2026, 11) to 5_000L, YearMonth.of(2026, 12) to 6_000L), months)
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
}
