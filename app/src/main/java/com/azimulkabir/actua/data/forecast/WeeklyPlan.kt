package com.azimulkabir.actua.data.forecast

import java.time.LocalDate

enum class PlanHorizon { WEEK, NEXT_INCOME }
enum class PlanBlock { UNRESOLVED, UNREPRESENTABLE }

/** End-of-day available cash after open outflows but before discretionary spending. Includes the safety margin. */
data class PlanDay(val date: LocalDate, val balanceCents: Long)

enum class PurchaseState { FITS, OVER_PERIOD_ALLOWANCE, MONTHLY_SHORTFALL, UNAVAILABLE, INVALID_AMOUNT, OUTSIDE_PERIOD }

data class PurchaseScenario(
    val state: PurchaseState,
    /** The original period allowance minus this purchase; negative means over the period budget. */
    val periodRemainingCents: Long? = null,
    /** Positive if even making no other discretionary purchases cannot preserve all monthly obligations and the margin. */
    val monthlyShortfallCents: Long? = null,
    val days: List<PlanDay> = emptyList(),
)

/**
 * A conservative, read-only view of the existing monthly forecast. A week is today plus at most six days.
 * The income horizon ends on the next reliable receipt date (inclusive), or falls back to the week if none
 * is known. Neither view extrapolates beyond this calendar month or treats an expected receipt as cash.
 */
class WeeklyPlan private constructor(
    val start: LocalDate,
    val endInclusive: LocalDate,
    val nextIncome: ForecastCommitment?,
    val safeToSpendCents: Long?,
    val dailyAllowanceCents: Long?,
    val monthlyShortfallCents: Long?,
    val blockedReason: PlanBlock?,
    val days: List<PlanDay>,
    private val monthlyFreeCents: Long?,
) {
    /**
     * Model a purchase once, as part of (not in addition to) discretionary spending. Nothing is
     * written. It affects cash only from [date] onward. Independently, it uses up period/month room.
     */
    fun simulatePurchase(date: LocalDate, amountCents: Long): PurchaseScenario {
        if (amountCents <= 0L) return PurchaseScenario(PurchaseState.INVALID_AMOUNT)
        if (date !in start..endInclusive) return PurchaseScenario(PurchaseState.OUTSIDE_PERIOD)
        if (safeToSpendCents == null || monthlyFreeCents == null) return PurchaseScenario(PurchaseState.UNAVAILABLE)
        return try {
            val left = Math.subtractExact(safeToSpendCents, amountCents)
            val free = Math.subtractExact(monthlyFreeCents, amountCents)
            val gap = if (free < 0L) Math.negateExact(free) else 0L
            val state = when {
                gap > 0L -> PurchaseState.MONTHLY_SHORTFALL
                left < 0L -> PurchaseState.OVER_PERIOD_ALLOWANCE
                else -> PurchaseState.FITS
            }
            PurchaseScenario(state, left, gap, days.map { day ->
                if (day.date < date) day else day.copy(balanceCents = Math.subtractExact(day.balanceCents, amountCents))
            })
        } catch (_: ArithmeticException) {
            PurchaseScenario(PurchaseState.UNAVAILABLE)
        }
    }

    companion object {
        fun build(forecast: DailyForecast, horizon: PlanHorizon = PlanHorizon.WEEK): WeeklyPlan {
            val today = forecast.today
            val end = forecast.end
            val open = forecast.commitments.filter { it.isOpen && !it.dismissed && (!it.dateKnown || it.dueDate <= end) }
            val income = open.asSequence().filter {
                it.reliable && it.status == CommitmentStatus.PLANNED && it.cents > 0L && it.dueDate in today..end
            }.minWithOrNull(compareBy<ForecastCommitment>({ it.dueDate }, { it.key }))
            val weekEnd = today.withDayOfMonth(minOf(end.dayOfMonth, today.dayOfMonth + 6))
            val until = if (horizon == PlanHorizon.NEXT_INCOME) income?.dueDate ?: weekEnd else weekEnd
            fun blocked(reason: PlanBlock) = WeeklyPlan(today, until, income, null, null, null, reason, emptyList(), null)
            if (forecast.suspended || open.any { !it.reliable || (it.isOutflow && it.status == CommitmentStatus.NEEDS_REVIEW && !it.singleExactSuggestion) }) {
                return blocked(PlanBlock.UNRESOLVED)
            }
            val calc = forecast.calculation
            if (calc.marginCents < 0L || forecast.reservedCents < 0L || calc.dailyAllowanceCents < 0L) {
                return blocked(PlanBlock.UNRESOLVED)
            }
            return try {
                val available = Math.subtractExact(forecast.accountsCents, forecast.reservedCents)
                // Reconcile the month before publishing a new numeric suggestion. The source model
                // uses Long; a wrapped amount must never become a positive offer of spending money.
                val outflows = mutableMapOf<LocalDate, Long>()
                var total = 0L
                for (item in open.filter { it.isOutflow }) {
                    val day = maxOf(today, item.dueDate) // unpaid, overdue bills are reserved today
                    val amount = Math.negateExact(item.cents)
                    total = Math.addExact(total, amount)
                    outflows[day] = Math.addExact(outflows[day] ?: 0L, amount)
                }
                val free = Math.subtractExact(Math.subtractExact(available, total), calc.marginCents)
                val gap = if (free < 0L) Math.negateExact(free) else 0L
                val monthDays = end.dayOfMonth - today.dayOfMonth + 1
                if (calc.availableCents != available || calc.openOutflowCents != total || calc.freeCents != free ||
                    calc.shortfallCents != gap || calc.daysRemaining != monthDays) return blocked(PlanBlock.UNRESOLVED)
                // Never spend money reserved for the rest of the month or distribute fractional cents.
                val daily = minOf(maxOf(0L, free) / monthDays, calc.dailyAllowanceCents)
                val periodDays = until.dayOfMonth - today.dayOfMonth + 1
                val allowance = Math.multiplyExact(daily, periodDays.toLong())
                var balance = available
                val days = (0 until periodDays).map { offset ->
                    val date = today.plusDays(offset.toLong())
                    balance = Math.subtractExact(balance, outflows[date] ?: 0L)
                    PlanDay(date, balance)
                }
                WeeklyPlan(today, until, income, allowance, daily, gap, null, days, free)
            } catch (_: ArithmeticException) {
                blocked(PlanBlock.UNREPRESENTABLE)
            }
        }
    }
}
