package com.azimulkabir.actua.data.bank.institution

import com.azimulkabir.actua.data.budget.ActualBudgetDatabase.FuzzyMatchCandidate
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic data only. */
class BalanceAndStatementTest {
    private val mp = Institutions.MERCADO_PAGO

    private fun total(available: Long, invested: Long?, institution: Institution? = mp, choice: InvestedRelation? = null) =
        BankBalance.resolve(available, invested, institution, choice).let { it.totalCents to it.confidence }

    @Test fun balanceWithoutInvestedIsTheBanksOwn() {
        assertEquals(10_000L to BalanceConfidence.CONFIRMED, total(10_000, null))
        assertEquals(10_000L to BalanceConfidence.CONFIRMED, total(10_000, 0))
    }

    @Test fun ambiguousFiguresAreNeverSummed() {
        assertEquals(10_000L to BalanceConfidence.ESTIMATED, total(10_000, 4_000))
        assertEquals(14_000L to BalanceConfidence.ESTIMATED, total(10_000, 14_000))
        assertEquals(4_000L to BalanceConfidence.CONFIRMED, total(0, 4_000))
        assertEquals(4_000L to BalanceConfidence.CONFIRMED, total(4_000, 4_000))
    }

    @Test fun documentedBanksKeepTheirBalance() {
        val itau = Institutions.identify(BankIdentity(connectorId = 601))
        assertEquals(10_000L to BalanceConfidence.CONFIRMED, total(10_000, 14_000, itau))
    }

    @Test fun theUsersAnswerWins() {
        assertEquals(14_000L to BalanceConfidence.USER_CONFIRMED, total(10_000, 4_000, choice = InvestedRelation.SEPARATE))
        assertEquals(10_000L to BalanceConfidence.USER_CONFIRMED, total(10_000, 14_000, choice = InvestedRelation.INCLUDED_IN_BALANCE))
    }

    @Test fun institutionsAreIdentifiedInOnePlace() {
        assertEquals(mp, Institutions.identify(BankIdentity(connectorId = 606)))
        assertEquals(mp, Institutions.identify(BankIdentity(connectorName = "MeuPluggy", accountName = "Conta Mercado Pago")))
        assertEquals(mp, Institutions.identify(BankIdentity(connectorName = "MeuPluggy", compe = "323")))
        assertEquals(Institutions.NUBANK, Institutions.identify(BankIdentity(connectorName = "Nubank")))
        assertNull(Institutions.byName("Mercado Pagode"))
    }

    @Test fun openFinanceIdentityUsesDocumentedIdsBankCodesThenWholeNames() {
        for ((bank, pf, pj, code) in listOf(
            listOf("nubank", "612", "664", "260"), listOf("itau", "601", "618", "341")
        )) {
            assertTrue(Institutions.byId(bank)!!.hasPanel)
            for (id in listOf(pf, pj)) assertEquals(bank, Institutions.identify(BankIdentity(id.toInt(), "Outra instituição"))?.id)
            assertEquals(bank, Institutions.identify(BankIdentity(connectorName = "MeuPluggy", compe = code))?.id)
        }
        assertEquals(Institutions.NUBANK, Institutions.byName("NU PAGAMENTOS S.A."))
        assertEquals(Institutions.ITAU, Institutions.byName("Itaú-Unibanco"))
        assertEquals(Institutions.ITAU, Institutions.identify(BankIdentity(connectorName = "Nubank", compe = "341")))
        assertEquals(Institutions.NUBANK, Institutions.identify(BankIdentity(612, "Itaú", compe = "341")))
        for (text in listOf("Cartão Nu", "Nubankinho", "Banco Itaubá")) assertNull(Institutions.byName(text))
        assertNull(Institutions.NUBANK.investedRelation)
        assertNull(Institutions.NUBANK.statementHints)
        assertNull(Institutions.ITAU.statementHints)
    }

    private fun read(cents: Long, card: Boolean = false, institution: Institution? = mp, vararg fields: Pair<String, Any?>) =
        StatementReader.read(JSONObject(fields.toMap()).toString(), cents, card, institution)

    private fun kind(cents: Long, vararg fields: Pair<String, Any?>) = read(cents, false, mp, *fields).kind

    @Test fun structuredFieldsComeFirst() {
        assertEquals(OperationKind.PIX_IN, kind(100, "operationType" to "PIX", "description" to "Compra na loja"))
        assertEquals(OperationKind.PIX_OUT, kind(-100, "paymentData.paymentMethod" to "PIX"))
        assertEquals(OperationKind.PIX_QR, kind(-100, "operationType" to "PIX", "description" to "Pagamento com QR Code Padaria"))
        assertEquals(OperationKind.BOLETO, kind(-100, "operationType" to "BOLETO"))
        assertEquals(OperationKind.YIELD, kind(12, "operationType" to "RENDIMENTO_APLIC_FINANCEIRA"))
        assertEquals(OperationKind.REDEMPTION, kind(100, "operationType" to "RESGATE_APLIC_FINANCEIRA"))
        assertEquals(OperationKind.FEE, kind(-100, "operationType" to "TARIFA"))
        assertEquals(Evidence.STRUCTURED, read(100, false, mp, "operationType" to "PIX").evidence)
    }

    @Test fun textIsUsedOnlyWithoutFieldsAndSaysSo() {
        val pix = read(-100, false, null, "description" to "Pix enviado Fulano")
        assertEquals(OperationKind.PIX_OUT to Evidence.TEXT, pix.kind to pix.evidence)
        val unknown = read(-100, false, null, "description" to "XPTO 123")
        assertEquals(OperationKind.OTHER to Evidence.NONE, unknown.kind to unknown.evidence)
    }

    @Test fun potsRefundsCashbackAndServices() {
        assertEquals(OperationKind.APPLICATION, kind(-100, "description" to "Dinheiro reservado Cofrinho Viagem"))
        assertEquals(OperationKind.REDEMPTION, kind(100, "description" to "Dinheiro retirado Cofrinho Viagem"))
        assertEquals(OperationKind.YIELD, kind(3, "description" to "Rendimentos do cofrinho"))
        assertEquals(OperationKind.REFUND, kind(100, "description" to "Estorno de compra Mercado Livre"))
        assertEquals(OperationKind.CASHBACK, kind(100, "description" to "Cashback"))
        assertEquals(Ecosystem.MERCADO_LIVRE, read(-100, false, mp, "description" to "MERCADOLIVRE*VENDEDOR").ecosystem)
        assertEquals(Ecosystem.MELI_PLUS, read(-100, false, mp, "description" to "Assinatura Meli+").ecosystem)
        assertEquals(Ecosystem.MERCADO_CREDITO, read(-100, false, mp, "description" to "Parcela Mercado Crédito").ecosystem)
        assertNull(read(-100, false, null, "description" to "MERCADOLIVRE").ecosystem)
    }

    @Test fun ownTransferNeedsBothFullDocuments() {
        fun pix(payer: String, receiver: String) = kind(-100, "operationType" to "PIX",
            "paymentData.payer.documentNumber.value" to payer, "paymentData.receiver.documentNumber.value" to receiver)
        assertEquals(OperationKind.OWN_TRANSFER, pix("111.444.777-35", "11144477735"))
        assertEquals(OperationKind.PIX_OUT, pix("11144477735", "52998224725"))
        assertEquals(OperationKind.PIX_OUT, pix("***444777**", "***444777**"))
    }

    @Test fun documentsAreMaskedAndTheBankTextIsKept() {
        val reading = read(-100, false, mp, "operationType" to "PIX", "description" to "Pix  ENVIADO*loja",
            "paymentData.receiver.name" to "Loja Teste", "paymentData.receiver.documentNumber.value" to "11144477735")
        assertEquals("***.444.777-**", reading.maskedDocument)
        assertEquals("Pix  ENVIADO*loja", reading.original)
        assertEquals("Loja Teste", reading.counterparty)
        assertNull(StatementReader.maskDocument("123"))
    }

    @Test fun cardRows() {
        assertEquals(OperationKind.CREDIT_PURCHASE, read(-100, true, mp, "description" to "LOJA").kind)
        assertEquals(OperationKind.CARD_PAYMENT, read(100, true, mp, "operationType" to "PAGAMENTO_FATURA").kind)
        assertEquals(OperationKind.CARD_PAYMENT, read(100, true, mp, "description" to "Pagamento recebido").kind)
        val installment = read(-100, true, mp, "description" to "LOJA", "creditCardMetadata.installmentNumber" to 3, "creditCardMetadata.totalInstallments" to 12)
        assertEquals(3 to 12, installment.installment!!.let { it.number to it.total })
    }

    private fun raw(providerId: String?) = JSONObject().putOpt("providerId", providerId).toString()
    private fun candidate(id: String, providerId: String?, cleared: Boolean) =
        FuzzyMatchCandidate(id, 20261201, null, false, "f-$id", cleared, raw(providerId))

    @Test fun bankIdKeepsTheSameRowAndSeparatesTwins() {
        val old = candidate("old", "P1", cleared = true)
        // The same row with a new Pluggy id, and another Pix of the same value.
        val narrowed = ProviderIds.narrow(mapOf("same" to raw("P1"), "twin" to raw("P2")), mapOf("same" to listOf(old), "twin" to listOf(old)))
        assertEquals(listOf("old"), narrowed.getValue("same").map { it.id })
        assertTrue(narrowed.getValue("twin").isEmpty())
        // A pending row may get its definitive id when it posts.
        val pending = candidate("pending", "TEMP", cleared = false)
        assertEquals(1, ProviderIds.narrow(mapOf("n" to raw("P3")), mapOf("n" to listOf(pending))).getValue("n").size)
        // Without bank ids the usual matching is untouched.
        assertEquals(1, ProviderIds.narrow(mapOf("n" to raw(null)), mapOf("n" to listOf(old))).getValue("n").size)
    }

    @Test fun snapshotSurvivesStorage() {
        val snapshot = BankAccountSnapshot(
            SnapshotKind.BANK, fetchedAt = 10, bankUpdatedAt = 5, balanceReadAt = 7, institutionId = "mercado-pago", staleProducts = listOf("investments"),
            balance = BankBalance(100, 40, 100, BalanceConfidence.ESTIMATED), blockedCents = 3, hasReserved = true,
            pots = listOf(ReservedPot("r1", "Viagem", 40, PotRate("CDI", 110.0, null))),
            bills = listOf(CardBill("b", 20261210, null, 100, null, 0, 0)), billsState = DataState.AVAILABLE, vanished = listOf("t1"),
        )
        assertEquals(snapshot, BankAccountSnapshot.fromJson(snapshot.toJson().toString()))
        assertNull(BankAccountSnapshot.fromJson("{}"))
        val run = SyncRun(1, SyncTrigger.AUTOMATIC, listOf(SyncRunAccount("a", 1, 2, 3, "erro", false)))
        assertEquals(run, SyncRun.fromJson(run.toJson()))
        assertFalse(run.toJson().toString().contains("null"))
    }

    @Test fun yieldFiledAsAWithdrawalIsYieldOnlyWhenTypeAndWordsAgree() {
        fun kind(operation: String, text: String, cents: Long = 3, additional: String? = null) = StatementReader.read(
            org.json.JSONObject().put("operationType", operation).put("description", text).putOpt("operationTypeAdditionalInfo", additional).toString(),
            cents, card = false, Institutions.byId("mercado-pago"),
        ).kind
        assertEquals(OperationKind.YIELD, kind("RESGATE_APLIC_FINANCEIRA", "Rendimentos"))
        assertEquals(OperationKind.YIELD, kind("TRANSFERENCIA_SALDO_RESERVADO", "Rendimentos"))
        assertEquals(OperationKind.YIELD, kind("OUTROS", "Rendimentos", additional = "APLIC_FINANCEIRA"))
        // Words for a withdrawal, or none for a yield, leave it for review.
        assertEquals(OperationKind.REDEMPTION, kind("RESGATE_APLIC_FINANCEIRA", "Resgate com rendimentos"))
        assertEquals(OperationKind.REDEMPTION, kind("TRANSFERENCIA_SALDO_RESERVADO", "Dinheiro retirado Viagem"))
        assertEquals(OperationKind.REDEMPTION, kind("RESGATE_APLIC_FINANCEIRA", "Dinheiro resgatado"))
        assertEquals(OperationKind.APPLICATION, kind("TRANSFERENCIA_SALDO_RESERVADO", "Rendimentos", cents = -3))
    }
}
