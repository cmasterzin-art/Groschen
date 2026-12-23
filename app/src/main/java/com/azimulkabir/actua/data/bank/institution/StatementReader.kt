package com.azimulkabir.actua.data.bank.institution

import com.azimulkabir.actua.data.bank.BankCategorySuggestions.normalize
import com.azimulkabir.actua.data.bank.pluggy.PluggyFeed.nonBlank
import com.azimulkabir.actua.data.bank.pluggy.PluggyFeed.optInstant
import com.azimulkabir.actua.data.bank.pluggy.PluggyFeed.utcDay
import org.json.JSONObject
import java.time.LocalDate

/** What kind of operation a bank row is. */
enum class OperationKind {
    PIX_IN, PIX_OUT, PIX_QR, OWN_TRANSFER, TRANSFER_IN, TRANSFER_OUT,
    DEBIT_PURCHASE, CREDIT_PURCHASE, BOLETO, SUBSCRIPTION,
    APPLICATION, REDEMPTION, YIELD, REFUND, CASHBACK, FEE,
    CARD_PAYMENT, LOAN, SALARY, CASH, OTHER,
}

/** Where a reading comes from: the user, a field the bank filled in, words in the description, or nothing at all. */
enum class Evidence { USER, STRUCTURED, TEXT, NONE }

/** Services around Mercado Pago that a statement row can name. */
enum class Ecosystem { MERCADO_LIVRE, MELI_PLUS, MERCADO_CREDITO }

/** One installment of a card purchase, as the bank numbers it. */
data class InstallmentInfo(
    val number: Int,
    val total: Int,
    val purchaseDate: LocalDate?,
    /** The whole purchase, when the bank says so (Open Finance does not). */
    val purchaseCents: Long?,
)

/** What Groschen understood of one bank row. The bank's own text stays in [original]. */
data class StatementReading(
    val kind: OperationKind,
    val evidence: Evidence,
    val ecosystem: Ecosystem? = null,
    /** The other party's name as the bank sent it; null when it sent none. */
    val counterparty: String? = null,
    /** The other party's CPF or CNPJ with most digits hidden. */
    val maskedDocument: String? = null,
    /** Tells one counterparty from another: a digest of its document, or of its account. Null without either. */
    val partyKey: String? = null,
    /** The bank's description, untouched. */
    val original: String = "",
    val paymentMethod: String? = null,
    /** The message the payer wrote. */
    val reason: String? = null,
    val bankOperation: String? = null,
    val installment: InstallmentInfo? = null,
    val billId: String? = null,
    /** `YYYY-MM` of the bill the bank expects to charge the row to. */
    val billMonth: String? = null,
    val pending: Boolean = false,
    /** The bank's own id for the row, stable even when Pluggy gives it a new one. */
    val providerId: String? = null,
)

/** A bank's own statement wording, tried only when no structured field says what the row is. */
interface StatementHints {
    fun kind(text: String, incoming: Boolean, card: Boolean): OperationKind?
    fun ecosystem(text: String): Ecosystem?
}

/**
 * Reads the Pluggy row kept in `raw_synced_data` (flattened, `a.b` keys). Structured fields
 * (`operationType`, `paymentData`, `creditCardMetadata`) come first; the description is only read
 * when they say nothing. It never invents a name: what the bank did not send stays null.
 */
object StatementReader {
    fun read(raw: String?, amountCents: Long, card: Boolean, institution: Institution?, fallbackText: String = ""): StatementReading {
        val json = raw?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()
        val incoming = amountCents > 0
        val description = json.nonBlank("descriptionRaw") ?: json.nonBlank("description") ?: json.nonBlank("notes")
        val original = description ?: fallbackText
        val text = words(listOfNotNull(json.nonBlank("description"), json.nonBlank("descriptionRaw"), json.nonBlank("operationTypeAdditionalInfo"), original,
            json.nonBlank("merchant.name"), json.nonBlank("merchant.businessName")).distinct().joinToString(" "))
        val operation = json.nonBlank("operationType")?.uppercase()
        val method = json.nonBlank("paymentData.paymentMethod")?.uppercase()
        val hints = institution?.statementHints
        val own = sameHolder(json)
        val structured = structuredKind(operation, method, json.nonBlank("operationTypeAdditionalInfo")?.uppercase(), incoming, card, own, text)
        val kind = structured ?: textKind(text, incoming, card, hints)
        val party = if (incoming) "payer" else "receiver"
        return StatementReading(
            kind = kind ?: if (card && !incoming) OperationKind.CREDIT_PURCHASE else OperationKind.OTHER,
            evidence = when {
                structured != null -> Evidence.STRUCTURED
                kind != null -> Evidence.TEXT
                // A row on a card account that takes money out is a purchase by construction.
                card && !incoming -> Evidence.STRUCTURED
                else -> Evidence.NONE
            },
            ecosystem = hints?.ecosystem(text),
            counterparty = json.nonBlank("merchant.name") ?: json.nonBlank("merchant.businessName") ?: json.nonBlank("paymentData.$party.name"),
            maskedDocument = json.nonBlank("paymentData.$party.documentNumber.value")?.let(::maskDocument),
            partyKey = partyKey(json, party),
            original = original,
            paymentMethod = method,
            reason = json.nonBlank("paymentData.reason"),
            bankOperation = operation,
            installment = installment(json),
            billId = json.nonBlank("creditCardMetadata.billId"),
            billMonth = json.nonBlank("creditCardMetadata.billForecastDate")?.take(7)?.takeIf { Regex("\\d{4}-\\d{2}").matches(it) },
            pending = json.optString("status") == "PENDING",
            providerId = json.nonBlank("providerId"),
        )
    }

    private fun structuredKind(operation: String?, method: String?, additional: String?, incoming: Boolean, card: Boolean, own: Boolean, text: String): OperationKind? {
        val refundWords = REFUND.containsMatchIn(text)
        return when (operation) {
            "PAGAMENTO_FATURA" -> OperationKind.CARD_PAYMENT
            "PAGAMENTO" -> if (card && incoming) OperationKind.CARD_PAYMENT else null
            "ESTORNO" -> OperationKind.REFUND
            "CASHBACK" -> OperationKind.CASHBACK
            "TARIFA", "PACOTE_TARIFA_SERVICOS", "TARIFA_SERVICOS_AVULSOS", "ENCARGOS_JUROS_CHEQUE_ESPECIAL" -> OperationKind.FEE
            "RENDIMENTO_APLIC_FINANCEIRA" -> if (incoming) OperationKind.YIELD else null
            "RESGATE_APLIC_FINANCEIRA" -> if (incoming) redemptionOrYield(text) else null
            // Open Finance 2.5.0: money moved to or from a cofrinho.
            "TRANSFERENCIA_SALDO_RESERVADO" -> if (incoming) redemptionOrYield(text) else OperationKind.APPLICATION
            // The specification's own example of what an OUTROS row can add.
            "OUTROS" -> if (additional == "APLIC_FINANCEIRA") (if (incoming) redemptionOrYield(text) else OperationKind.APPLICATION)
                else byMethod(method, incoming, own, refundWords, text)
            "OPERACAO_CREDITO", "OPERACOES_CREDITO_CONTRATADAS_CARTAO" -> OperationKind.LOAN
            "FOLHA_PAGAMENTO", "PORTABILIDADE_SALARIO" -> OperationKind.SALARY
            "SAQUE", "DEPOSITO" -> OperationKind.CASH
            "BOLETO", "CONVENIO_ARRECADACAO" -> if (BILL_PAYMENT.containsMatchIn(text)) OperationKind.CARD_PAYMENT else OperationKind.BOLETO
            "CARTAO" -> if (!incoming) OperationKind.DEBIT_PURCHASE else if (refundWords) OperationKind.REFUND else null
            "PIX" -> pix(incoming, own, refundWords, text)
            "TED", "DOC", "TRANSFERENCIA_MESMA_INSTITUICAO" -> transfer(incoming, own)
            else -> byMethod(method, incoming, own, refundWords, text)
        }
    }

    /**
     * Mercado Pago files the daily yield of a cofrinho under the same types as a withdrawal. It is yield only when
     * the type and the words agree: money coming in whose description opens as a yield and never names a withdrawal.
     * Anything less stays a withdrawal, for the user to review.
     */
    private fun redemptionOrYield(text: String): OperationKind =
        if (YIELD_FIRST.containsMatchIn(text) && !WITHDRAWAL.containsMatchIn(text)) OperationKind.YIELD else OperationKind.REDEMPTION

    private fun byMethod(method: String?, incoming: Boolean, own: Boolean, refundWords: Boolean, text: String): OperationKind? = when (method) {
        "PIX" -> pix(incoming, own, refundWords, text)
        "TED", "DOC" -> transfer(incoming, own)
        "BOLETO" -> OperationKind.BOLETO
        else -> if (own) OperationKind.OWN_TRANSFER else null
    }

    /** A full document, or bank, branch and account together. A name or a masked document could be anyone's. */
    private fun partyKey(json: JSONObject, party: String): String? {
        val document = json.nonBlank("paymentData.$party.documentNumber.value")?.takeIf { '*' !in it }?.filter(Char::isLetterOrDigit)?.takeIf { it.length >= 11 }
        if (document != null) return PixContacts.digest("doc:$document")
        val account = json.nonBlank("paymentData.$party.accountNumber") ?: return null
        val bank = json.nonBlank("paymentData.$party.routingNumberISPB") ?: json.nonBlank("paymentData.$party.routingNumber") ?: return null
        return if ('*' in account) null else PixContacts.digest("acc:$bank:${json.nonBlank("paymentData.$party.branchNumber").orEmpty()}:$account")
    }

    private fun pix(incoming: Boolean, own: Boolean, refund: Boolean, text: String): OperationKind = when {
        own -> OperationKind.OWN_TRANSFER
        refund && incoming -> OperationKind.REFUND
        QR.containsMatchIn(text) && !incoming -> OperationKind.PIX_QR
        incoming -> OperationKind.PIX_IN
        else -> OperationKind.PIX_OUT
    }

    private fun transfer(incoming: Boolean, own: Boolean): OperationKind =
        if (own) OperationKind.OWN_TRANSFER else if (incoming) OperationKind.TRANSFER_IN else OperationKind.TRANSFER_OUT

    private fun textKind(text: String, incoming: Boolean, card: Boolean, hints: StatementHints?): OperationKind? {
        hints?.kind(text, incoming, card)?.let { return it }
        return when {
            incoming && REFUND.containsMatchIn(text) -> OperationKind.REFUND
            incoming && CASHBACK.containsMatchIn(text) -> OperationKind.CASHBACK
            BILL_PAYMENT.containsMatchIn(text) || (card && incoming && CARD_RECEIPT.containsMatchIn(text)) -> OperationKind.CARD_PAYMENT
            card -> if (incoming) null else if (FEE.containsMatchIn(text)) OperationKind.FEE
                else if (SUBSCRIPTION.containsMatchIn(text)) OperationKind.SUBSCRIPTION else null
            incoming && YIELD.containsMatchIn(text) -> OperationKind.YIELD
            incoming && REDEMPTION.containsMatchIn(text) -> OperationKind.REDEMPTION
            !incoming && APPLICATION.containsMatchIn(text) -> OperationKind.APPLICATION
            PIX.containsMatchIn(text) -> if (QR.containsMatchIn(text) && !incoming) OperationKind.PIX_QR else if (incoming) OperationKind.PIX_IN else OperationKind.PIX_OUT
            QR.containsMatchIn(text) && !incoming -> OperationKind.PIX_QR
            !incoming && FEE.containsMatchIn(text) -> OperationKind.FEE
            !incoming && SUBSCRIPTION.containsMatchIn(text) -> OperationKind.SUBSCRIPTION
            !incoming && BOLETO.containsMatchIn(text) -> OperationKind.BOLETO
            !incoming && DEBIT_CARD.containsMatchIn(text) -> OperationKind.DEBIT_PURCHASE
            TRANSFER.containsMatchIn(text) -> if (incoming) OperationKind.TRANSFER_IN else OperationKind.TRANSFER_OUT
            else -> null
        }
    }

    private fun installment(json: JSONObject): InstallmentInfo? {
        val number = json.optInt("creditCardMetadata.installmentNumber", 0)
        val total = json.optInt("creditCardMetadata.totalInstallments", 0)
        if (total < 2 || number !in 1..total) return null
        return InstallmentInfo(
            number, total,
            purchaseDate = json.optInstant("creditCardMetadata.purchaseDate")?.let(::utcDay),
            purchaseCents = json.opt("creditCardMetadata.totalAmount")?.let(::centsOf)?.takeIf { it > 0 },
        )
    }

    /** Both sides carry the same full document: money moved between the holder's own accounts. */
    private fun sameHolder(json: JSONObject): Boolean {
        val payer = json.nonBlank("paymentData.payer.documentNumber.value") ?: return false
        val receiver = json.nonBlank("paymentData.receiver.documentNumber.value") ?: return false
        if ('*' in payer || '*' in receiver) return false
        val digits = payer.filter(Char::isDigit)
        return digits.length >= 11 && digits == receiver.filter(Char::isDigit)
    }

    /** Keeps only a document's middle digits, as banks print it on receipts. */
    internal fun maskDocument(document: String): String? {
        val digits = document.filter(Char::isDigit)
        return when (digits.length) {
            11 -> "***.${digits.substring(3, 6)}.${digits.substring(6, 9)}-**"
            14 -> "**.${digits.substring(2, 5)}.${digits.substring(5, 8)}/****-**"
            else -> null
        }
    }

    /** Accent-free lowercase words separated by single spaces. */
    internal fun words(text: String): String = normalize(text).replace(Regex("[^a-z0-9+]+"), " ").trim()

    private val REFUND = Regex("\\b(estorno|estornad[oa]|reembolso|reembolsad[oa]|devolucao|devolvid[oa]|cancelamento|cancelad[oa]|refund)\\b")
    private val CASHBACK = Regex("\\bcash ?back\\b")
    private val BILL_PAYMENT = Regex("\\b(pagamento|pagto|pgto|pag) (de |da |do )*(fatura|cartao)\\b|\\bfatura (de |do )?(cartao|paga)\\b")
    private val CARD_RECEIPT = Regex("\\bpagamento (recebido|efetuado)\\b|^pagamento$")
    private val YIELD = Regex("\\b(rendimento|rendimentos|rendeu)\\b")
    private val REDEMPTION = Regex("\\b(resgate|resgatad[oa]|dinheiro retirado)\\b")
    private val YIELD_FIRST = Regex("^(rendimentos?|rendeu)\\b")
    private val WITHDRAWAL = Regex("\\b(resgate|resgatad[oa]|retirad[oa]|retirada|saque|transferid[oa]|transferencia)\\b")
    private val APPLICATION = Regex("\\b(aplicacao|aplicad[oa]|dinheiro (reservado|guardado))\\b")
    private val PIX = Regex("\\bpix\\b")
    private val QR = Regex("\\bqr( ?code)?s?\\b")
    private val FEE = Regex("\\b(tarifa|anuidade|iof|juros|multa)\\b")
    private val SUBSCRIPTION = Regex("\\b(assinatura|mensalidade)\\b")
    private val BOLETO = Regex("\\b(boleto|pagamento de conta)\\b")
    private val DEBIT_CARD = Regex("\\b(compra|cartao de debito|debito)\\b")
    private val TRANSFER = Regex("\\b(transferencia|ted|doc)\\b")
}

/** Mercado Pago's statement wording and the services around it. Words only: kept as text evidence. */
object MercadoPagoStatementHints : StatementHints {
    private val POT = Regex("\\b(cofrinhos?|dinheiro reservado|reserva por)\\b")
    private val CREDIT = Regex("\\b(mercado credito|parcela (do |de )?emprestimo|emprestimo)\\b")
    private val MELI_PLUS = Regex("\\bmeli ?\\+|\\b(meli plus|meli mais)\\b")
    private val MARKET = Regex("\\b(mercado ?livre|mercadolivre|meli|mercado libre)\\b")

    override fun kind(text: String, incoming: Boolean, card: Boolean): OperationKind? = when {
        !card && POT.containsMatchIn(text) && !Regex("\\brendimentos?\\b").containsMatchIn(text) ->
            if (incoming) OperationKind.REDEMPTION else OperationKind.APPLICATION
        CREDIT.containsMatchIn(text) -> OperationKind.LOAN
        !incoming && MELI_PLUS.containsMatchIn(text) -> OperationKind.SUBSCRIPTION
        else -> null
    }

    override fun ecosystem(text: String): Ecosystem? = when {
        MELI_PLUS.containsMatchIn(text) -> Ecosystem.MELI_PLUS
        Regex("\\bmercado credito\\b").containsMatchIn(text) -> Ecosystem.MERCADO_CREDITO
        MARKET.containsMatchIn(text) -> Ecosystem.MERCADO_LIVRE
        else -> null
    }
}

/** A JSON amount in cents, rounded half up from its decimal text; null when it is not a number. */
internal fun centsOf(value: Any?): Long? {
    if (value == null || value == JSONObject.NULL) return null
    val decimal = runCatching { java.math.BigDecimal(value.toString().trim()) }.getOrNull() ?: return null
    return runCatching { decimal.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact() }.getOrNull()
}
