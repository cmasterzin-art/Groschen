package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.bank.institution.LoanContract
import com.azimulkabir.actua.data.bank.institution.LoanDue
import com.azimulkabir.actua.data.bank.institution.LoanPayment
import com.azimulkabir.actua.data.bank.institution.LoanRate
import com.azimulkabir.actua.data.bank.institution.PotAmount
import com.azimulkabir.actua.data.bank.institution.StatementReader
import com.azimulkabir.actua.data.bank.institution.BankAccountSnapshot
import com.azimulkabir.actua.data.bank.institution.BankBalance
import com.azimulkabir.actua.data.bank.institution.BankIdentity
import com.azimulkabir.actua.data.bank.institution.CardBill
import com.azimulkabir.actua.data.bank.institution.CardFigures
import com.azimulkabir.actua.data.bank.institution.DataState
import com.azimulkabir.actua.data.bank.institution.Institution
import com.azimulkabir.actua.data.bank.institution.Institutions
import com.azimulkabir.actua.data.bank.institution.PotRate
import com.azimulkabir.actua.data.bank.institution.ReservedPot
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.data.bank.institution.centsOf
import com.azimulkabir.actua.data.bank.pluggy.PluggyFeed.nonBlank
import com.azimulkabir.actua.data.bank.pluggy.PluggyFeed.optInstant
import org.json.JSONArray
import org.json.JSONObject
import java.time.format.DateTimeFormatter

/** Reads Pluggy answers into Groschen's own typed snapshot. Fields Pluggy did not send stay null. */
internal object PluggySnapshots {
    fun institution(account: JSONObject, item: PluggyItem?): Institution? = Institutions.identify(BankIdentity(
        connectorId = item?.connectorId,
        connectorName = item?.connectorName,
        accountName = listOfNotNull(account.nonBlank("marketingName"), account.nonBlank("name")).joinToString(" ").ifBlank { null },
        compe = account.optJSONObject("bankData")?.nonBlank("transferNumber")?.substringBefore('/')?.trim()?.takeIf { it.length == 3 },
    ))

    /** [bills] is null when they were not asked for, a failure when Pluggy refused them. */
    fun account(
        account: JSONObject, item: PluggyItem?, institution: Institution?, balance: BankBalance?, bills: Result<List<JSONObject>>?, now: Long,
        loans: Result<List<JSONObject>>? = null, consents: List<JSONObject>? = null,
    ): BankAccountSnapshot {
        val bank = account.optJSONObject("bankData")
        val closing = centsOf(bank?.opt("closingBalance"))
        val parsedBills = bills?.getOrNull()?.mapNotNull(::bill)
        return BankAccountSnapshot(
            kind = if (account.optString("type") == "CREDIT") SnapshotKind.CARD else SnapshotKind.BANK,
            fetchedAt = now,
            bankUpdatedAt = (item?.lastUpdatedAt ?: account.optInstant("updatedAt"))?.toEpochMilli(),
            institutionId = institution?.id,
            connectorName = item?.connectorName,
            itemStatus = item?.status,
            executionStatus = item?.executionStatus,
            consentExpiresAt = item?.consentExpiresAt?.toEpochMilli(),
            staleProducts = item?.staleProducts.orEmpty(),
            balance = balance,
            blockedCents = if (closing != null && balance != null) (closing - balance.availableCents).takeIf { it > 0 } else null,
            hasReserved = if (bank != null && bank.has("hasReservedBalance") && !bank.isNull("hasReservedBalance")) bank.optBoolean("hasReservedBalance") else null,
            pots = bank?.optJSONArray("reservedBalances").objects().let(::reserved),
            card = account.optJSONObject("creditData")?.let { card(account, it) },
            bills = parsedBills.orEmpty(),
            billsState = when {
                bills == null -> DataState.NOT_REPORTED
                parsedBills == null -> DataState.ERROR
                parsedBills.isEmpty() -> DataState.EMPTY
                else -> DataState.AVAILABLE
            },
            loans = loans?.getOrNull()?.mapNotNull(::loan).orEmpty(),
            loansState = when {
                loans == null -> DataState.NOT_REPORTED
                loans.isFailure -> DataState.ERROR
                loans.getOrThrow().isEmpty() -> DataState.EMPTY
                else -> DataState.AVAILABLE
            },
            cardsAuthorized = consents?.let(::cardsAuthorized),
        )
    }

    /** Null when no consent lists what it covers. */
    private fun cardsAuthorized(consents: List<JSONObject>): Boolean? {
        val granted = consents.filter { !it.has("revokedAt") || it.isNull("revokedAt") }.flatMap { it.optJSONArray("openFinancePermissionsGranted").strings() }
        return if (granted.isEmpty()) null else granted.any { it.startsWith("CREDIT_CARDS") }
    }

    /** Open Finance sends contract rates and the CET as fractions (1 = 100%). */
    fun loan(json: JSONObject): LoanContract? {
        val installments = json.optJSONObject("installments")
        val payments = json.optJSONObject("payments")
        fun JSONObject?.count(key: String) = this?.number(key)?.takeIf { it >= 0 && it == Math.floor(it) }?.toInt()
        return LoanContract(
            id = json.nonBlank("id") ?: return null,
            product = json.nonBlank("productName"), type = json.nonBlank("type"),
            contractDay = json.day("contractDate"), firstDueDay = json.day("firstInstallmentDueDate"), dueDay = json.day("dueDate"), settlementDay = json.day("settlementDate"),
            contractCents = centsOf(json.opt("contractAmount")), outstandingCents = centsOf(payments?.opt("contractOutstandingBalance")),
            currency = json.nonBlank("currencyCode"), cetPercent = json.number("CET")?.times(100),
            rates = json.optJSONArray("interestRates").objects().map {
                LoanRate(it.number("preFixedRate")?.times(100), it.nonBlank("referentialRateIndexerType"), it.number("postFixedRate")?.times(100),
                    when (it.optString("taxPeriodicity")) { "MONTHLY" -> true; "YEARLY" -> false; else -> null })
            },
            periodicity = json.nonBlank("installmentPeriodicity"),
            term = installments.count("totalNumberOfInstallments"), termUnit = installments?.nonBlank("typeNumberOfInstallments"),
            paid = installments.count("paidInstallments"), due = installments.count("dueInstallments"), pastDue = installments.count("pastDueInstallments"),
            balloons = installments?.optJSONArray("balloonPayments").objects().mapNotNull {
                it.day("dueDate")?.let { day -> LoanDue(com.azimulkabir.actua.data.bank.institution.day(day), centsOf(it.optJSONObject("amount")?.opt("value")), false) }
            },
            payments = payments?.optJSONArray("releases").objects().mapNotNull {
                LoanPayment(it.day("paidDate"), centsOf(it.opt("paidAmount")) ?: return@mapNotNull null, it.optBoolean("isOverParcelPayment"), it.nonBlank("installmentId"))
            },
        )
    }

    fun investment(investment: JSONObject, item: PluggyItem?, now: Long): BankAccountSnapshot {
        val rate = PotRate(investment.nonBlank("rateType"), investment.number("rate"), investment.number("fixedAnnualRate"))
        val cents = centsOf(investment.opt("balance"))
        val currency = investment.nonBlank("currencyCode")
        // The BRL panel cannot price an unknown or foreign-currency position. Never turn
        // a missing field into a reported zero, or an issuer into the custodian.
        val amount = when {
            currency != null && !currency.equals("BRL", ignoreCase = true) -> PotAmount.OTHER_CURRENCY
            cents == null || currency == null -> PotAmount.MISSING
            else -> PotAmount.KNOWN
        }
        return BankAccountSnapshot(
            kind = SnapshotKind.INVESTMENT,
            fetchedAt = now,
            bankUpdatedAt = item?.lastUpdatedAt?.toEpochMilli(),
            institutionId = Institutions.identify(BankIdentity(item?.connectorId, item?.connectorName))?.id,
            connectorName = item?.connectorName,
            itemStatus = item?.status,
            executionStatus = item?.executionStatus,
            consentExpiresAt = item?.consentExpiresAt?.toEpochMilli(),
            staleProducts = item?.staleProducts.orEmpty(),
            pots = listOf(ReservedPot(
                investment.optString("id"), investment.nonBlank("name"), if (amount == PotAmount.KNOWN) cents ?: 0L else 0L,
                rate.takeIf { it.indexer != null || it.fixedPercent != null }, currency, amount,
            )),
        )
    }

    /**
     * The bank's reserved balances. One entry per remuneration band becomes one cofrinho whose money is
     * their sum; the first band's rate is shown. A missing amount makes the whole figure unknown, and
     * bands in another currency are never added to reais.
     */
    fun reserved(list: List<JSONObject>): List<ReservedPot> {
        val used = HashMap<String, Int>()
        return list.map { json ->
            val given = json.nonBlank("identification")
            val base = given ?: ("name-" + StatementReader.words(json.nonBlank("name").orEmpty()).replace(' ', '-'))
            // A repeated identifier would hide money, so the repetition gets its own provisional one.
            val order = used.merge(base, 1, Int::plus)!!
            val bands = json.optJSONArray("availableAmounts").objects()
            val amounts = bands.map { centsOf(it.opt("amount")) }
            val currencies = bands.mapNotNull { it.nonBlank("currencyCode") }.distinct()
            val state = when {
                currencies.any { it != "BRL" } -> PotAmount.OTHER_CURRENCY
                amounts.isEmpty() || null in amounts -> PotAmount.MISSING
                else -> PotAmount.KNOWN
            }
            val rate = bands.firstNotNullOfOrNull { it.optJSONObject("remuneration") }?.let {
                PotRate(it.nonBlank("indexer"), it.number("postFixedIndexerPercentage")?.times(100), it.number("preFixedRate")?.times(100))
            }?.takeIf { it.indexer != null || it.fixedPercent != null }
            ReservedPot(if (order == 1) base else "$base#$order", json.nonBlank("name"), if (state == PotAmount.KNOWN) amounts.sumOf { it ?: 0 } else 0, rate,
                currencies.singleOrNull(), state, provisional = given == null || order > 1)
        }
    }

    private fun card(account: JSONObject, credit: JSONObject) = CardFigures(
        limitCents = centsOf(credit.opt("creditLimit")),
        availableCents = centsOf(credit.opt("availableCreditLimit")),
        usedCents = centsOf(account.opt("balance")),
        minimumPaymentCents = centsOf(credit.opt("minimumPayment")),
        closeDay = credit.day("balanceCloseDate"),
        dueDay = credit.day("balanceDueDate"),
        brand = credit.nonBlank("brand"),
        level = credit.nonBlank("level"),
        flexibleLimit = if (credit.has("isLimitFlexible") && !credit.isNull("isLimitFlexible")) credit.optBoolean("isLimitFlexible") else null,
    )

    fun bill(json: JSONObject): CardBill? = CardBill(
        id = json.nonBlank("id") ?: return null,
        dueDay = json.day("dueDate") ?: return null,
        closeDay = json.day("billClosingDate"),
        totalCents = centsOf(json.opt("totalAmount")) ?: return null,
        minimumCents = centsOf(json.opt("minimumPaymentAmount")),
        paymentsCents = json.optJSONArray("payments").objects().sumOf { centsOf(it.opt("amount")) ?: 0 },
        chargesCents = json.optJSONArray("financeCharges").objects().filter { it.optString("type") != "OTHER" }.sumOf { centsOf(it.opt("amount")) ?: 0 },
    )

    private fun JSONObject.day(key: String): Int? =
        optInstant(key)?.let(PluggyFeed::utcDay)?.format(DateTimeFormatter.BASIC_ISO_DATE)?.toInt()

    private fun JSONObject.number(key: String): Double? = if (has(key) && !isNull(key)) optDouble(key).takeIf { it.isFinite() } else null

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    private fun JSONArray?.strings(): List<String> =
        if (this == null) emptyList() else (0 until length()).map { optString(it) }
}
