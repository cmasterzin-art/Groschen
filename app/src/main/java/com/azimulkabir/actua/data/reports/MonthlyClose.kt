package com.azimulkabir.actua.data.reports

import com.azimulkabir.actua.data.bank.InvestmentSync
import com.azimulkabir.actua.data.bank.institution.OperationKind
import com.azimulkabir.actua.data.budget.model.ActualTransaction
import com.azimulkabir.actua.data.finance.MoneyClassifier
import com.azimulkabir.actua.data.finance.MoneyFlow
import com.azimulkabir.actua.data.finance.MoneyNature
import com.azimulkabir.actua.data.finance.MoneySummary
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.util.EnumMap

/** A cleared import can retain a historical pending flag. Parent authorizations come from monthlyCloseData. */
internal val ActualTransaction.unpostedForClose: Boolean get() = pending && !cleared

/** Ledger rows and tracked accounts observed in a single SQLite snapshot of the selected budget. */
internal data class MonthlyCloseLedger(
    val data: ReportDataSnapshot,
    val reserveIds: Set<String>,
    val openReserveIds: Set<String>,
    val openLoanIds: Set<String>,
)

enum class MonthClosePeriod { COMPLETED, CURRENT, FUTURE }
enum class MonthCloseCheck { MOVEMENTS, CATEGORIES, LIMITS, RESERVES, DEBT }
enum class MonthCloseStatus { REVIEW, READY, UNAVAILABLE }

data class MonthlyCloseStep(val check: MonthCloseCheck, val status: MonthCloseStatus)

/** Nonnegative amounts, of tracked debt / reserves only, measured ON this date (not the fetch date). */
data class MonthlyCloseSnapshot(val asOf: LocalDate, val debtCents: Long? = null, val reservesCents: Long? = null)

data class MonthlyCloseLimit(val categoryId: String, val name: String, val spentCents: Long, val limitCents: Long) {
    val remainingCents: Long get() = limitCents - spentCents
    val exceeded: Boolean get() = spentCents > limitCents
}

/** A read-only review, not an accounting lock or a bank reconciliation. Null is unavailable, never zero. */
data class MonthlyClose(
    val month: YearMonth,
    val through: LocalDate?,
    val period: MonthClosePeriod,
    val incomeCents: Long?,
    /** Net consumption; can be negative when refunds exceed purchases. */
    val spentCents: Long?,
    val uncategorized: MoneyFlow?,
    /** Net observed contributions minus withdrawals, NOT the balance or income less expenses. */
    val savedMovementCents: Long?,
    /** Null when limits couldn't be read, empty when there are no configured visible expense limits. */
    val limits: List<MonthlyCloseLimit>?,
    val debtCents: Long?,
    val reservesCents: Long?,
    /** Number of distinct ledger movements (split lines share their parent's id). */
    val bookedCount: Int?,
    val pendingBankCount: Int?,
) {
    val resultCents: Long? get() = incomeCents?.let { income -> spentCents?.let { spent -> income - spent } }

    /** Based on evidence, never a fake persisted "closed" flag or an assertion that everything was paid. */
    val steps: List<MonthlyCloseStep> get() = listOf(
        MonthlyCloseStep(MonthCloseCheck.MOVEMENTS, when {
            bookedCount == null -> MonthCloseStatus.UNAVAILABLE
            pendingBankCount != 0 -> MonthCloseStatus.REVIEW
            else -> MonthCloseStatus.READY
        }),
        MonthlyCloseStep(MonthCloseCheck.CATEGORIES, when {
            uncategorized == null -> MonthCloseStatus.UNAVAILABLE
            uncategorized.count > 0 -> MonthCloseStatus.REVIEW
            else -> MonthCloseStatus.READY
        }),
        MonthlyCloseStep(MonthCloseCheck.LIMITS, when {
            limits == null -> MonthCloseStatus.UNAVAILABLE
            limits.any { it.exceeded } -> MonthCloseStatus.REVIEW
            else -> MonthCloseStatus.READY
        }),
        MonthlyCloseStep(MonthCloseCheck.RESERVES, if (reservesCents == null && savedMovementCents == null) MonthCloseStatus.UNAVAILABLE else MonthCloseStatus.READY),
        MonthlyCloseStep(MonthCloseCheck.DEBT, if (debtCents == null) MonthCloseStatus.UNAVAILABLE else MonthCloseStatus.READY),
    )
}

object MonthlyCloseEngine {
    /**
     * Calendar dates as in Actual's IncomeSpending report, but the daily-use MoneySummary classification:
     * unlike the general Actual report, unexplained amounts never silently become spending. Supply the
     * active budget's report snapshot (stored rows, split children not parents) and its selected-month
     * allocations. A scheduled row actually posted is history; previews/synthetic schedules aren't inputs.
     *
     * [reserveAccountIds] are confirmed linked pots, not every savings/investment-named account. With
     * such accounts their side is authoritative; otherwise only explicit applications/redemptions count.
     * Today's stock figures never stand in for the last day of an earlier month.
     */
    fun build(
        month: YearMonth,
        today: LocalDate,
        data: ReportDataSnapshot?,
        limitsByCategoryId: Map<String, Long>? = null,
        reserveAccountIds: Set<String> = emptySet(),
        snapshot: MonthlyCloseSnapshot? = null,
    ): MonthlyClose {
        val current = YearMonth.from(today)
        val period = when {
            month < current -> MonthClosePeriod.COMPLETED
            month > current -> MonthClosePeriod.FUTURE
            else -> MonthClosePeriod.CURRENT
        }
        val through = when (period) {
            MonthClosePeriod.CURRENT -> today
            MonthClosePeriod.COMPLETED -> month.atEndOfMonth()
            MonthClosePeriod.FUTURE -> null
        }
        val unavailable = MonthlyClose(month, through, period, null, null, null, null, null, null, null, null, null)
        if (data == null || through == null || data.accounts.isEmpty()) return unavailable

        val accounts = data.accounts.associateBy { it.id }
        val categories = data.groups.flatMap { group -> group.categories.map { category -> category.id to (category to group) } }.toMap()
        val reserveIds = reserveAccountIds.intersect(accounts.keys)
        val first = month.atDay(1).number()
        val last = through.number()
        val flows = EnumMap<MoneyNature, MoneyFlow>(MoneyNature::class.java)
        val spentByCategory = mutableMapOf<String, Long>()
        val booked = mutableSetOf<String>()
        val pending = mutableSetOf<String>()
        var reserveMoved = 0L
        var observedReserve = reserveIds.isNotEmpty()
        var ambiguousPotMovement = false
        val hasBudgetAccounts = data.accounts.any { !it.offBudget }

        for (row in data.transactions) {
            if (row.tombstone || row.isParent || row.startingBalance || row.date !in first..last) continue
            val account = accounts[row.accountId] ?: continue
            val inReserve = row.accountId in reserveIds
            // The legacy daily yield is an estimate from a balance gap, never posted bank income.
            if (row.financialId?.startsWith(InvestmentSync.YIELD_ID_PREFIX) == true) continue
            val potType = if (inReserve) row.rawSyncedData?.let { raw ->
                runCatching { JSONObject(raw).optString("type") }.getOrNull()
            } else null
            val yieldRow = row.bankKind == OperationKind.YIELD || (potType == "INTEREST" && row.amountCents > 0)
            // Exclude bank-pending authorizations, not legitimate uncleared ledger entries.
            if (row.unpostedForClose) {
                if (!account.offBudget || inReserve) pending += row.parentId ?: row.id
                continue
            }
            val transfer = row.transferId != null || row.transferAccountId != null
            val ledgerId = row.parentId ?: row.id
            val amount = row.amountCents
            val categoryIncome = categories[row.categoryId]?.first?.isIncome ?: row.categoryIsIncome
            val nature = MoneyClassifier.classify(
                amountCents = amount, categoryIsIncome = categoryIncome,
                transfer = transfer, offBudget = account.offBudget, bankKind = row.bankKind, yieldRow = yieldRow,
            )

            // The pot's own leg has the deposit/withdrawal sign. Ignore its other leg, between-pot moves,
            // opening balances, income/fees and ordinary transfers to an arbitrary non-pot account.
            if (inReserve && !yieldRow && row.transferAccountId !in reserveIds &&
                (transfer || potType in potMovements || row.bankKind == OperationKind.APPLICATION || row.bankKind == OperationKind.REDEMPTION)
            ) {
                reserveMoved += amount
            } else if (inReserve && !transfer && !yieldRow && amount != 0L && potType !in otherPotOperations) {
                // A balance adjustment or untyped pot entry is not evidence of a contribution or zero.
                ambiguousPotMovement = true
            } else if (reserveIds.isEmpty() && !account.offBudget && (nature == MoneyNature.APPLICATION || nature == MoneyNature.REDEMPTION)) {
                observedReserve = true
                reserveMoved -= amount
            }

            // As in IncomeSpending, a linked transfer between two on-budget accounts never counts as
            // consumption even if the imported row carries a category. Transfers to a known pot also
            // only move money. A user-categorized ordinary off-budget boundary follows Actual's rule.
            val sameBudgetTransfer = transfer && (accounts[row.transferAccountId]?.offBudget ?: account.offBudget) == account.offBudget
            val potTransfer = transfer && (inReserve || row.transferAccountId in reserveIds)
            if (account.offBudget && !(inReserve && nature == MoneyNature.YIELD)) continue
            booked += ledgerId
            if (sameBudgetTransfer || potTransfer) continue
            flows[nature] = (flows[nature] ?: MoneyFlow()) + amount
            if (nature == MoneyNature.EXPENSE) row.categoryId?.let { id ->
                spentByCategory[id] = (spentByCategory[id] ?: 0L) - amount
            }
        }

        val money = if (hasBudgetAccounts || flows.isNotEmpty()) MoneySummary(flows) else null
        val limits = if (money == null) null else limitsByCategoryId?.mapNotNull { (id, limit) ->
            val (category, group) = categories[id] ?: return@mapNotNull null
            // Groschen's optional tracking limits use positive monthly allocations; zero means unset.
            if (limit <= 0 || category.isIncome || category.hidden || group.isIncome || group.hidden) null
            else MonthlyCloseLimit(id, category.name, spentByCategory[id] ?: 0L, limit)
        }?.sortedWith(compareByDescending<MonthlyCloseLimit> { it.exceeded }.thenBy { it.remainingCents }.thenBy { it.name }.thenBy { it.categoryId })
        val measured = snapshot?.takeIf { it.asOf == through }
        return MonthlyClose(
            month, through, period, money?.incomeCents, money?.expenseCents, money?.pending,
            reserveMoved.takeIf { observedReserve && !ambiguousPotMovement }, limits, measured?.debtCents?.takeIf { it >= 0 },
            measured?.reservesCents?.takeIf { it >= 0 }, booked.size.takeIf { money != null }, pending.size.takeIf { money != null },
        )
    }

    private val potMovements = setOf("BUY", "SELL", "TRANSFER")
    private val otherPotOperations = setOf("INTEREST", "TAX")

    private fun LocalDate.number() = year * 10_000 + monthValue * 100 + dayOfMonth
}
