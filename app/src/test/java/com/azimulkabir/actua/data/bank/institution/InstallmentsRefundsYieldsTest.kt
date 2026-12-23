package com.azimulkabir.actua.data.bank.institution

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

class InstallmentsRefundsYieldsTest {
    private fun row(number: Int, total: Int, cents: Long, merchant: String = "LOJA TESTE", id: String = "$merchant-$number", purchase: LocalDate? = null,
        date: LocalDate = LocalDate.of(2026, 9, 10).plusMonths(number.toLong()), whole: Long? = null) =
        InstallmentRow(id, date, -cents, "$merchant ${"%02d".format(number)}/$total", InstallmentInfo(number, total, purchase, whole))

    /** The example of the specification: R$ 1.200 in 12, after the third R$ 900 remain. */
    @Test fun twelveInstallments() {
        val plan = InstallmentPlans.build((1..3).map { row(it, 12, 10_000) }).single()
        assertEquals(3, plan.current)
        assertEquals(120_000L, plan.purchaseCents)
        assertEquals(90_000L, plan.remainingCents)
        assertTrue(plan.purchaseIsEstimate)
        assertEquals(YearMonth.of(2027, 1), plan.projected.first().month)
    }

    @Test fun anArrivingInstallmentReplacesItsProjection() {
        val before = InstallmentPlans.build((1..3).map { row(it, 12, 10_000) }).single()
        val after = InstallmentPlans.build((1..4).map { row(it, 12, 10_000) }).single()
        assertTrue(before.projected.any { it.number == 4 })
        assertFalse(after.projected.any { it.number == 4 })
        assertEquals(80_000L, after.remainingCents)
        assertEquals(before.purchaseCents, after.purchaseCents)
    }

    @Test fun informedTotalKeepsEveryCent() {
        // R$ 100,00 in 3: 33,34 + 33,33 + 33,33.
        val plan = InstallmentPlans.build(listOf(row(1, 3, 3_334, whole = 10_000), row(2, 3, 3_333, whole = 10_000))).single()
        assertEquals(10_000L, plan.purchaseCents)
        assertEquals(3_333L, plan.remainingCents)
    }

    @Test fun equalPurchasesAreNotMergedAndAreFlagged() {
        val plans = InstallmentPlans.build(listOf(row(1, 2, 5_000, id = "a"), row(1, 2, 5_000, id = "b")))
        assertEquals(2, plans.size)
        assertTrue(plans.all { it.ambiguous })
        val dated = InstallmentPlans.build(listOf(
            row(1, 2, 5_000, id = "a", purchase = LocalDate.of(2026, 10, 1)), row(1, 2, 5_000, id = "b", purchase = LocalDate.of(2026, 10, 2))))
        assertFalse(dated.any { it.ambiguous })
    }

    private val day = LocalDate.of(2026, 12, 10)
    private fun tx(id: String, cents: Long, text: String, date: LocalDate = day, account: String = "card") = RefundRow(id, account, date, cents, text)

    @Test fun refundIsLinkedOnlyWhenCertain() {
        val purchase = tx("p", -5_000, "Mercado Livre Vendedor", day.minusDays(4))
        assertEquals("p", RefundMatcher.match(listOf(tx("r", 5_000, "Estorno Mercado Livre Vendedor")), listOf(purchase)).single().purchaseId)
        // Two equal purchases: the user decides.
        val twins = RefundMatcher.match(listOf(tx("r", 5_000, "Estorno Mercado Livre Vendedor")), listOf(purchase, purchase.copy(id = "p2"))).single()
        assertNull(twins.purchaseId)
        assertEquals(setOf("p", "p2"), twins.candidates.toSet())
        // A partial refund is only offered.
        assertNull(RefundMatcher.match(listOf(tx("r", 2_000, "Estorno Mercado Livre Vendedor")), listOf(purchase)).single().purchaseId)
        // Another account, or a purchase made later, is never it.
        assertTrue(RefundMatcher.match(listOf(tx("r", 5_000, "Estorno Mercado Livre Vendedor", account = "x")), listOf(purchase)).single().candidates.isEmpty())
        assertTrue(RefundMatcher.match(listOf(tx("r", 5_000, "Estorno", day.minusDays(9))), listOf(purchase)).single().candidates.isEmpty())
    }

    @Test fun theUsersRefundAnswerHolds() {
        val purchases = listOf(tx("p", -5_000, "Loja"), tx("p2", -5_000, "Loja"))
        val refunds = listOf(tx("r", 5_000, "Estorno Loja"), tx("r2", 5_000, "Estorno Loja"))
        val matches = RefundMatcher.match(refunds, purchases, mapOf("r" to "p2"))
        assertEquals("p2" to true, matches[0].purchaseId to matches[0].confirmedByUser)
        assertEquals("p", matches[1].purchaseId)
        assertNull(RefundMatcher.match(refunds, purchases, mapOf("r" to ""))[0].purchaseId)
    }

    @Test fun yieldPeriodsKeepTheirOrigin() {
        val today = LocalDate.of(2026, 12, 20)
        val summary = Yields.summarize(listOf(
            YieldRow("a", today, 10, YieldSource.ESTIMATED), YieldRow("a", today.minusDays(6), 20, YieldSource.CONFIRMED),
            YieldRow("b", today.minusDays(7), 40, YieldSource.CONFIRMED), YieldRow("b", LocalDate.of(2026, 11, 30), 80, YieldSource.CONFIRMED),
            YieldRow("b", LocalDate.of(2025, 12, 31), 160, YieldSource.CONFIRMED), YieldRow("b", today.plusDays(1), 999, YieldSource.ESTIMATED),
        ), today)
        assertEquals(YieldAmount(0, 10), summary.today)
        assertEquals(YieldAmount(20, 10), summary.lastSevenDays)
        assertEquals(70L, summary.month.totalCents)
        assertEquals(80L, summary.previousMonth.totalCents)
        assertEquals(150L, summary.year.totalCents)
        assertEquals(310L, summary.all.totalCents)
        assertEquals("b", summary.byAccount.first().first)
        assertEquals(12, summary.byMonth.size)
    }

    @Test fun confirmedYieldReplacesOnlyTheDaysItCovers() {
        val estimates = mapOf("e1" to 20261201, "e2" to 20261205, "e3" to 20261210)
        assertEquals(setOf("e2"), Yields.replacedEstimates(estimates, 20261205, previousConfirmedDay = 20261201))
        assertEquals(setOf("e1", "e2"), Yields.replacedEstimates(estimates, 20261205, null))
    }

    @Test fun projectionUsesOnlyItsPremises() {
        // R$ 1.000,00 at 100% of a 0,05% CDI for one day is fifty cents.
        val result = YieldProjection.project(ProjectionInput(100_000, BigDecimal(100), BigDecimal("0.05"), 1))
        assertEquals(50L, result.grossCents)
        assertEquals(BigDecimal("22.5"), result.taxPercent)
        assertEquals(39L, result.netCents)
        assertEquals(BigDecimal("15"), YieldProjection.project(ProjectionInput(100_000, BigDecimal(100), BigDecimal("0.05"), 600)).taxPercent)
        assertEquals(CdiRate(LocalDate.of(2026, 12, 22), BigDecimal("0.050788")), CdiClient.parse("""[{"data":"22/12/2026","valor":"0.050788"}]"""))
        assertNull(CdiClient.parse("<html>"))
        assertNull(CdiClient.parse("[]"))
    }

    @Test fun billIsSettledByThePaymentsOfTheNextOne() {
        fun bill(id: String, due: Int, total: Long, paid: Long, charges: Long = 0) = CardBill(id, due, null, total, null, paid, charges)
        val views = CardBills.views(listOf(bill("n", 20261210, 9_000, 0), bill("o", 20261010, 5_000, 0), bill("m", 20261110, 7_000, 5_000))).associate { it.bill.id to it.status }
        assertEquals(mapOf("n" to BillStatus.UNKNOWN, "m" to BillStatus.UNPAID, "o" to BillStatus.PAID), views)
        assertEquals(BillStatus.PARTIAL, CardBills.views(listOf(bill("o", 20261010, 5_000, 0), bill("m", 20261110, 7_000, 5_000, charges = 100))).last().status)
    }

    @Test fun ownMovesNeedBothSidesAndOneOption() {
        fun move(id: String, account: String, cents: Long, kind: OperationKind, card: Boolean = false, at: LocalDate = day) = OwnMove(id, account, at, cents, card, kind)
        val paid = move("out", "bank", -9_000, OperationKind.CARD_PAYMENT)
        val received = move("in", "card", 9_000, OperationKind.CARD_PAYMENT, card = true, at = day.plusDays(1))
        assertEquals(listOf("out" to "in"), OwnMoves.pairs(listOf(paid, received), setOf("in")))
        assertTrue(OwnMoves.pairs(listOf(paid, received), emptySet()).isEmpty())
        assertTrue(OwnMoves.pairs(listOf(paid, paid.copy(id = "out2"), received), setOf("in")).isEmpty())
        assertTrue(OwnMoves.pairs(listOf(paid.copy(kind = OperationKind.PIX_OUT), received), setOf("in")).isEmpty())
        assertTrue(OwnMoves.pairs(listOf(paid, received.copy(date = day.plusDays(4))), setOf("in")).isEmpty())
        val own = move("a", "bank", -100, OperationKind.OWN_TRANSFER)
        assertEquals(1, OwnMoves.pairs(listOf(own, move("b", "other", 100, OperationKind.OWN_TRANSFER)), setOf("a")).size)
        assertTrue(OwnMoves.pairs(listOf(own, move("b", "other", 100, OperationKind.PIX_IN)), setOf("a")).isEmpty())
    }
}
