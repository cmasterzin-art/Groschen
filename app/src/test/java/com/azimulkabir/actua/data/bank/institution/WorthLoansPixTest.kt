package com.azimulkabir.actua.data.bank.institution

import com.azimulkabir.actua.data.bank.pluggy.PluggySnapshots
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import com.azimulkabir.actua.data.bank.institution.SyntheticMercadoPago as Bank

class WorthLoansPixTest {
    private val balance = BankBalance.resolve(100_000, 100_000, Institutions.MERCADO_PAGO, null)
    private fun pot(cents: Long, amount: PotAmount = PotAmount.KNOWN) = ReservedPot("p$cents", "x", cents, amount = amount)
    private fun worth(relation: ReservedRelation?, vararg pots: ReservedPot, balance: BankBalance? = this.balance) = NetWorth.of(balance, pots.toList(), 0, relation)

    /** Scenarios A, B and C of the specification: R$ 1.000 in the account, the same R$ 1.000 earning, R$ 500 in cofrinhos. */
    @Test fun theThreeScenarios() {
        assertEquals(100_000L to BalanceConfidence.CONFIRMED, balance.totalCents to balance.confidence)
        assertEquals(150_000L, worth(ReservedRelation.ADDITIONAL, pot(50_000)).confirmedCents)
        assertEquals(100_000L, worth(ReservedRelation.INCLUDED, pot(50_000)).confirmedCents)
        val unknown = worth(null, pot(50_000))
        assertNull(unknown.confirmedCents)
        assertEquals(100_000L to 50_000L, unknown.accountCents to unknown.reservedCents)
        assertEquals(setOf(WorthDoubt.RESERVED_RELATION), unknown.doubts)
        assertEquals(listOf(100_000L, 150_000L), unknown.readings.map { it.totalCents })
    }

    @Test fun incompleteOrImpossibleFiguresGiveNoTotal() {
        assertEquals(setOf(WorthDoubt.NO_BALANCE, WorthDoubt.RESERVED_RELATION), worth(null, pot(1), balance = null).doubts)
        assertNull(worth(ReservedRelation.ADDITIONAL, pot(1), pot(0, PotAmount.MISSING)).confirmedCents)
        assertNull(worth(ReservedRelation.ADDITIONAL, pot(0, PotAmount.OTHER_CURRENCY)).confirmedCents)
        assertEquals(setOf(WorthDoubt.CONTRADICTION), worth(ReservedRelation.INCLUDED, pot(100_001)).doubts)
        assertEquals(listOf(ReservedRelation.ADDITIONAL), worth(null, pot(100_001)).readings.map { it.relation })
        // Nothing reserved, or only empty cofrinhos: there is nothing to ask.
        assertEquals(100_000L, worth(null).confirmedCents)
        assertEquals(100_000L, worth(null, pot(0)).confirmedCents)
        val overdrawn = BankBalance.resolve(-5_000, null, null, null)
        assertEquals(5_000L, worth(ReservedRelation.ADDITIONAL, pot(10_000), balance = overdrawn).confirmedCents)
        assertEquals(0L, worth(null, balance = BankBalance.resolve(0, 0, null, null)).confirmedCents)
        assertNull(NetWorth.of(BankBalance.resolve(10, 5, Institutions.MERCADO_PAGO, null), emptyList(), 0, null).confirmedCents)
    }

    private val loans = Bank.loans().map { PluggySnapshots.loan(it)!! }

    @Test fun contractsAreReadWithoutGuessing() {
        assertEquals(listOf(LoanStatus.ACTIVE, LoanStatus.ACTIVE, LoanStatus.SETTLED, LoanStatus.SETTLED, LoanStatus.UNKNOWN), loans.map { it.status(Bank.TODAY) })
        val summary = LoansSummary.of(loans + loans, Bank.TODAY)
        assertEquals(5, summary.all.size)
        // The contracted value is never the debt.
        assertEquals(93_000L, summary.outstandingCents)
        assertEquals(11_000L to 1, summary.monthlyCents to summary.withoutMonthly)
        assertEquals(1, summary.pastDue)
        assertEquals(LocalDate.of(2027, 1, 10), summary.next!!.second.date)
        assertEquals(29.0, loans.first().cetPercent!!, 0.0001)
        assertEquals(loans, loans.map { LoanContract.fromJson(JSONObject(it.toJson().toString())) })
    }

    @Test fun scheduleStopsWhereTheBankStops() {
        val upcoming = loans[0].upcoming(Bank.TODAY)
        assertEquals(listOf(LocalDate.of(2027, 1, 10), LocalDate.of(2027, 2, 10)), upcoming.map { it.date })
        assertTrue(upcoming.all { it.projected && it.cents == 11_000L })
        assertTrue(loans[4].upcoming(Bank.TODAY).isEmpty())
        // One payment alone does not say what an installment is worth.
        assertNull(loans[1].installmentCents)
        // Paid ahead: the counted schedule falls in the past, so none is shown.
        assertTrue(loans[0].copy(paid = 3).upcoming(Bank.TODAY).isEmpty())
        val informed = loans[0].copy(due = 1, balloons = listOf(LoanDue(LocalDate.of(2027, 1, 5), 50_000, false)))
        assertEquals(listOf(LoanDue(LocalDate.of(2027, 1, 5), 50_000, false)), informed.upcoming(Bank.TODAY))
    }

    @Test fun contradictionsStayUnknown() {
        fun status(json: JSONObject) = PluggySnapshots.loan(json)!!.status(Bank.TODAY)
        assertEquals(LoanStatus.UNKNOWN, status(Bank.loan(1, 500.0, 2, 10, settled = "2026-01-01")))
        assertEquals(LoanStatus.UNKNOWN, status(Bank.loan(1, 500.0, 12, 0)))
        assertEquals(LoanStatus.ACTIVE, status(Bank.loan(1, 500.0, 2, 10, settled = "2027-06-01")))
        assertEquals(LoanStatus.ACTIVE, status(Bank.loan(1, 500.0, null, null, null)))
        assertEquals(LoanStatus.UNKNOWN, status(JSONObject().put("id", "x")))
    }

    @Test fun partsOfAnInstallmentCountTogether() {
        fun pay(day: Int, cents: Long, id: String?, extra: Boolean = false) = LoanPayment(day, cents, extra, id)
        val loan = loans[0].copy(payments = listOf(pay(20261110, 11_000, "a"), pay(20261208, 5_000, "b"), pay(20261210, 6_000, "b"), pay(20261212, 90_000, null, extra = true)))
        assertEquals(11_000L, loan.installmentCents)
        assertEquals(112_000L, loan.paidCents)
    }

    @Test fun paymentFindsItsRowOnlyWhenCertain() {
        fun row(id: String, day: LocalDate, cents: Long, credit: Boolean = true) = LoanPayments.Row(id, day, cents, credit)
        val nov = LocalDate.of(2026, 11, 11)
        fun match(vararg rows: LoanPayments.Row, answers: Map<String, String> = emptyMap()) = LoanPayments.match(listOf(loans[0]), rows.toList(), answers).first()
        assertEquals("a", match(row("a", nov, -11_000)).rowId)
        assertEquals(listOf("a"), match(row("a", nov, -11_000, credit = false)).candidates)
        assertEquals(listOf("a", "b"), match(row("a", nov, -11_000), row("b", nov, -11_000)).candidates)
        assertTrue(match(row("a", nov.plusDays(9), -11_000), row("c", nov, 11_000)).candidates.isEmpty())
        val key = match().key
        assertEquals("b" to true, match(row("a", nov, -11_000), row("b", nov, -11_000), answers = mapOf(key to "b")).let { it.rowId to it.confirmedByUser })
    }

    private fun pix(id: String, day: LocalDate, cents: Long, name: String, document: String?, category: String? = null, account: String? = null): PanelRow {
        val side = if (cents > 0) "payer" else "receiver"
        val raw = JSONObject().put("operationType", "PIX").put("description", "PIX $name").put("paymentData.$side.name", name)
            .putOpt("paymentData.$side.documentNumber.value", document).putOpt("paymentData.$side.accountNumber", account).putOpt("paymentData.$side.routingNumberISPB", account?.let { "123" })
        val row = ActualTransaction(id, "conta", day.year * 10000 + day.monthValue * 100 + day.dayOfMonth, cents, null, name, category, category?.let { "Cat $it" }, null, true, false, null,
            false, null, false, null, null, null, null, rawSyncedData = raw.toString())
        return PanelRow(row, false, BankPanels.read(row, false, Institutions.MERCADO_PAGO))
    }

    @Test fun equalNamesAreNotTheSamePerson() {
        val day = Bank.TODAY
        val book = PixContacts.of(listOf(
            pix("1", day, -100, "Pessoa Igual", "90000000001"), pix("2", day, -200, "Pessoa Igual", "90000000002"), pix("3", day, 50, "Outro nome", "900.000.000-01"),
            pix("4", day, -7, "Pessoa Igual", null), pix("5", day, -8, "Pessoa Igual", "***000000**"), pix("6", day, -9, "Loja", null, account = "55-1")))
        assertEquals(3, book.contacts.size)
        assertEquals(setOf("4", "5"), book.unidentified.map { it.id }.toSet())
        val one = book.contacts.first { it.rows.any { row -> row.id == "1" } }
        assertEquals(100L to 50L, one.sentCents to one.receivedCents)
        assertTrue(book.contacts.none { "9000000000" in it.key || it.maskedDocument?.contains("90000000001") == true })
    }

    @Test fun monthlyPixAndCategoryAreOnlySuggested() {
        fun month(n: Int, cents: Long, category: String?) = pix("m$n", LocalDate.of(2026, n, 9 + n % 3), cents, "Aluguel exemplo", "90000000001", category)
        val contact = PixContacts.of(listOf(month(9, -100_000, "c"), month(10, -100_000, "c"), month(11, -105_000, null), month(12, -105_000, "d"))).contacts.single()
        assertEquals(4, contact.recurring!!.months)
        assertNull(PixContacts.suggestion(contact))
        val agreed = PixContacts.of(listOf(month(9, -100_000, "c"), month(10, -100_000, "c"), month(11, -105_000, null))).contacts.single()
        assertEquals(CategorySuggestion("c", "Cat c", listOf("m11"), 2), PixContacts.suggestion(agreed))
        assertNull(PixContacts.of(listOf(month(9, -100_000, null), month(11, -100_000, null), month(12, -100_000, null))).contacts.single().recurring)
        assertNull(PixContacts.of(listOf(month(10, -100_000, null), month(11, -300_000, null), month(12, -100_000, null))).contacts.single().recurring)
    }

    @Test fun reservedTransfersAreReadByType() {
        fun kind(cents: Long, vararg fields: Pair<String, Any?>) = StatementReader.read(JSONObject(fields.toMap()).toString(), cents, false, null).let { it.kind to it.evidence }
        assertEquals(OperationKind.APPLICATION to Evidence.STRUCTURED, kind(-1, "operationType" to "TRANSFERENCIA_SALDO_RESERVADO", "description" to "Compra"))
        assertEquals(OperationKind.REDEMPTION to Evidence.STRUCTURED, kind(1, "operationType" to "TRANSFERENCIA_SALDO_RESERVADO", "description" to "Salario rendimento"))
        assertEquals(OperationKind.APPLICATION to Evidence.STRUCTURED, kind(-1, "operationType" to "OUTROS", "operationTypeAdditionalInfo" to "APLIC_FINANCEIRA"))
        assertNotEquals(OperationKind.APPLICATION, kind(-1, "operationType" to "OUTROS", "operationTypeAdditionalInfo" to "X").first)
    }
}
