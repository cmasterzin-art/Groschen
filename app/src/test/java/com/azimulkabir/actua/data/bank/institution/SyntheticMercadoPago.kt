package com.azimulkabir.actua.data.bank.institution

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * A made-up Mercado Pago connection with the shape a real 0.4.0 diagnostics file showed: one account whose
 * balance equals the invested figure, five reserved balances, no cards, no investments, five contracts and
 * 219 rows (105 Pix, 18 redemptions, 33 OUTROS and 63 of a type 0.4.0 did not know). Every value, name and
 * identifier here is invented.
 */
object SyntheticMercadoPago {
    val TODAY: LocalDate = LocalDate.of(2026, 12, 20)
    val NAMES = listOf("Reserva de teste", "Viagem exemplo", "Carro exemplo", "Curso exemplo", "Presente exemplo")
    val CENTS = listOf(425_000L, 200_050, 0, 75_125, 10_000)

    fun uuid(n: Int) = "00000000-0000-4000-8000-%012d".format(n)

    fun reserve(index: Int, name: String? = NAMES[index], cents: Long = CENTS[index], id: String? = uuid(index)): JSONObject = JSONObject()
        .put("name", name ?: JSONObject.NULL).put("identification", id ?: JSONObject.NULL)
        .put("availableAmounts", JSONArray().put(JSONObject().put("amount", cents / 100.0).put("currencyCode", "BRL")
            .put("remuneration", JSONObject().put("indexer", "CDI").put("postFixedIndexerPercentage", 1.05).put("preFixedRate", JSONObject.NULL))))

    fun account(reserves: List<JSONObject> = NAMES.indices.map { reserve(it) }): JSONObject = JSONObject().put("id", "acc-mp").put("itemId", "item-mp").put("type", "BANK")
        .put("name", "Conta exemplo").put("balance", 1000).put("currencyCode", "BRL").put("updatedAt", "2026-12-20T09:00:00.000Z")
        .put("bankData", JSONObject().put("closingBalance", 1000).put("automaticallyInvestedBalance", 1000).put("hasReservedBalance", true).put("reservedBalances", JSONArray(reserves)))

    /** The consent ends on the "no end" date a real connection sent. */
    fun item(): JSONObject = JSONObject().put("id", "item-mp").put("status", "UPDATED").put("executionStatus", "SUCCESS").put("lastUpdatedAt", "2026-12-20T09:00:00.000Z")
        .put("consentExpiresAt", "9999-12-31T23:59:59.000Z").put("connector", JSONObject().put("id", 606).put("name", "Mercado Pago"))

    private fun party(n: Int) = JSONObject().put("name", if (n % 5 < 2) "Pessoa Igual" else "Pessoa Exemplo ${n % 5}")
        .put("documentNumber", JSONObject().put("type", "CPF").put("value", "%011d".format(90000000000 + n % 5)))

    fun transactions(): List<JSONObject> = (0 until 219).map { n ->
        val type = when { n < 105 -> "PIX"; n < 123 -> "RESGATE_APLIC_FINANCEIRA"; n < 156 -> "OUTROS"; else -> "TRANSFERENCIA_SALDO_RESERVADO" }
        val incoming = if (type == "RESGATE_APLIC_FINANCEIRA") true else n % 3 == 0
        val cents = 1_000L + n * 7
        val payment = JSONObject().put("paymentMethod", if (type == "PIX") "PIX" else "OTHER")
        // 201 rows name the payer and 189 the receiver.
        if (n < 201) payment.put("payer", party(n))
        if (n < 189) payment.put("receiver", party(n + 1))
        JSONObject().put("id", "row-$n").put("accountId", "acc-mp").put("date", TODAY.minusDays(n % 58L).toString() + "T12:00:00.000Z")
            .put("amount", (if (incoming) cents else -cents) / 100.0).put("currencyCode", "BRL").put("status", "POSTED").put("type", if (incoming) "CREDIT" else "DEBIT")
            .put("operationType", type).put("description", "Movimento exemplo $n").put("descriptionRaw", "MOVIMENTO EXEMPLO $n").put("category", "Other").put("paymentData", payment)
    }

    fun loan(
        id: Int, outstanding: Double?, paid: Int?, due: Int?, pastDue: Int? = 0, settled: String? = null, payments: List<Triple<String, Double, Boolean>> = emptyList(),
    ): JSONObject = JSONObject().put("id", "loan-$id").put("productName", "Crédito exemplo $id").put("type", "CREDITO_PESSOAL_SEM_CONSIGNACAO").put("kind", "LOAN")
        .put("contractDate", "2026-0${id + 1}-05T00:00:00.000Z").put("contractAmount", 1200).put("currencyCode", "BRL").put("dueDate", "2027-0${id + 1}-10T00:00:00.000Z")
        .put("firstInstallmentDueDate", "2026-0${id + 2}-10T00:00:00.000Z").put("installmentPeriodicity", "MONTHLY").put("CET", 0.29).putOpt("settlementDate", settled)
        .put("installments", JSONObject().put("typeNumberOfInstallments", "MONTH").put("totalNumberOfInstallments", 12).putOpt("paidInstallments", paid)
            .putOpt("dueInstallments", due).putOpt("pastDueInstallments", pastDue).put("balloonPayments", JSONArray()))
        .put("payments", JSONObject().putOpt("contractOutstandingBalance", outstanding).put("releases", JSONArray(payments.mapIndexed { index, (day, amount, extra) ->
            JSONObject().put("paidDate", "${day}T00:00:00.000Z").put("paidAmount", amount).put("currencyCode", "BRL").put("isOverParcelPayment", extra).put("installmentId", "p$index")
        })))

    fun loans(): List<JSONObject> = listOf(
        // Active, monthly: first due 2026-03-10, ten paid, two to come.
        loan(1, 230.0, 10, 2, payments = listOf(Triple("2026-11-10", 110.0, false), Triple("2026-12-10", 110.0, false))),
        // Active with one installment late.
        loan(2, 700.0, 7, 4, pastDue = 1, payments = listOf(Triple("2026-10-10", 120.0, false))),
        // Settled ahead of time by an extra payment.
        loan(3, 0.0, 12, 0, settled = "2026-10-01", payments = listOf(Triple("2026-10-01", 900.0, true))),
        // Settled by the counts alone.
        loan(4, null, 12, 0),
        // Nothing says how it stands.
        loan(5, null, null, null, null),
    )

    fun consents(): List<JSONObject> = listOf("ACCOUNTS_ALL", "CREDIT_OPERATIONS_ALL").map {
        JSONObject().put("id", "consent-$it").put("createdAt", "2026-10-01T00:00:00.000Z").put("openFinancePermissionsGranted", JSONArray().put(it)).put("products", JSONArray().put("ACCOUNTS"))
    }

    private fun page(rows: List<JSONObject>) = JSONObject().put("page", 1).put("totalPages", 1).put("results", JSONArray(rows)).toString()

    /** Path without its query → body, as Pluggy would answer. */
    fun routes(): Map<String, String> = mapOf(
        "/items/item-mp" to item().toString(), "/accounts" to page(listOf(account())), "/accounts/acc-mp" to account().toString(),
        "/v2/transactions" to JSONObject().put("results", JSONArray(transactions())).put("next", JSONObject.NULL).toString(),
        "/loans" to page(loans()), "/consents" to page(consents()), "/investments" to page(emptyList()),
    )
}
