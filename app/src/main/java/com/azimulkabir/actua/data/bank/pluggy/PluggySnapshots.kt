package com.azimulkabir.actua.data.bank.pluggy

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
            pots = bank?.optJSONArray("reservedBalances").objects().mapNotNull(::reserved),
            card = account.optJSONObject("creditData")?.let { card(account, it) },
            bills = parsedBills.orEmpty(),
            billsState = when {
                bills == null -> DataState.NOT_REPORTED
                parsedBills == null -> DataState.ERROR
                parsedBills.isEmpty() -> DataState.EMPTY
                else -> DataState.AVAILABLE
            },
        )
    }

    fun investment(investment: JSONObject, item: PluggyItem?, now: Long): BankAccountSnapshot {
        val rate = PotRate(investment.nonBlank("rateType"), investment.number("rate"), investment.number("fixedAnnualRate"))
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
                investment.optString("id"), investment.nonBlank("name"), centsOf(investment.opt("balance")) ?: 0,
                rate.takeIf { it.indexer != null || it.fixedPercent != null },
            )),
        )
    }

    /** One entry per remuneration band becomes one pot whose money is their sum; the first band's rate is shown. */
    private fun reserved(json: JSONObject): ReservedPot? {
        val id = json.nonBlank("identification") ?: return null
        val bands = json.optJSONArray("availableAmounts").objects()
        val rate = bands.firstNotNullOfOrNull { it.optJSONObject("remuneration") }?.let {
            PotRate(it.nonBlank("indexer"), it.number("postFixedIndexerPercentage")?.times(100), it.number("preFixedRate")?.times(100))
        }?.takeIf { it.indexer != null || it.fixedPercent != null }
        return ReservedPot(id, json.nonBlank("name"), bands.sumOf { centsOf(it.opt("amount")) ?: 0 }, rate)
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
}
