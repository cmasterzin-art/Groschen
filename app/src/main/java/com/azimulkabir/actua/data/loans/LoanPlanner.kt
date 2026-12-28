package com.azimulkabir.actua.data.loans

import com.azimulkabir.actua.data.schedules.DayDate
import com.azimulkabir.actua.model.LoanConfig
import com.azimulkabir.actua.model.LoanPaymentFrequency

/**
 * "What if" payoff projections for a loan, ported from Actuali iOS `LoanPayoffPlannerView`: the
 * chosen payment (and an optional one-off extra in the first period) against the required
 * minimum. Nothing here is saved; it only shows what would happen.
 */
object LoanPlanner {
    data class Plan(
        val owedCents: Long,
        val minimum: LoanAmortization.Schedule?,
        /** Null when the chosen payment can't clear the loan (it doesn't cover the periodic interest). */
        val chosen: LoanAmortization.Schedule?,
        val isAtMinimum: Boolean,
        val frequency: LoanPaymentFrequency = LoanPaymentFrequency.MONTHLY,
        val paymentDay: Int? = null,
        val secondPaymentDay: Int? = null,
        /** Alternative annual rate (a refinance) the chosen schedule uses, or null for the loan's own rate. */
        val alternativeRatePercent: Double? = null,
    ) {
        val interestRemainingCents: Long? get() = chosen?.totalInterest
        val totalRemainingCents: Long? get() = chosen?.let { owedCents + it.totalInterest }

        /** What the chosen plan saves over the minimum; null when it saves nothing worth reporting. */
        val savings: LoanAmortization.Savings?
            get() {
                val min = minimum ?: return null
                val target = chosen ?: return null
                if (isAtMinimum) return null
                return LoanAmortization.savings(min, target, frequency).takeIf { it.interestCents > 0 || it.months > 0 }
            }
    }

    /**
     * Payment number (zero-based) a lump sum lands on when it is paid in [month] (1 = the first payment,
     * counted in calendar months from the start, so a biweekly loan reaches it after about 26 / 12 payments
     * a month, rounded down).
     */
    fun lumpSumPeriod(month: Int, frequency: LoanPaymentFrequency): Int =
        ((month.coerceAtLeast(1) - 1) * frequency.periodsPerYear) / 12

    /**
     * Both schedules start at [start]. The baseline is always the loan's own rate at its minimum payment.
     * The chosen schedule pays [paymentCents] plus [extraMonthlyCents] every period, plus a one-off
     * [extraCents] on the payment that falls in [lumpSumMonth] (1 = first), and charges
     * [alternativeRatePercent] instead of the loan's rate when it is set. Every period's interest is
     * rounded HALF_UP to the cent, as in [LoanAmortization.schedule], so with every adjustment at zero the
     * chosen schedule equals the baseline.
     */
    fun plan(
        config: LoanConfig,
        accountBalanceCents: Long,
        paymentCents: Long,
        extraCents: Long,
        start: DayDate,
        extraMonthlyCents: Long = 0,
        lumpSumMonth: Int = 1,
        alternativeRatePercent: Double? = null,
    ): Plan {
        val owed = LoanConfig.owedCents(accountBalanceCents)
        val lumpPeriod = lumpSumPeriod(lumpSumMonth, config.paymentFrequency)
        fun schedule(payment: Long, extra: Long, rate: Double) = LoanAmortization.schedule(
            owed, rate, payment, start, config.escrowOrFeesCents ?: 0,
            frequency = config.paymentFrequency,
            paymentDay = config.paymentDay,
            secondPaymentDay = config.secondPaymentDay,
            extraByPeriod = if (extra > 0) mapOf(lumpPeriod to extra) else emptyMap(),
        )
        val rate = alternativeRatePercent?.takeIf { it != config.annualRatePercent }
        return Plan(
            owedCents = owed,
            minimum = schedule(config.minimumPaymentCents, 0, config.annualRatePercent),
            chosen = schedule(paymentCents + extraMonthlyCents, extraCents, rate ?: config.annualRatePercent),
            isAtMinimum = paymentCents == config.minimumPaymentCents && extraCents == 0L &&
                extraMonthlyCents == 0L && rate == null,
            frequency = config.paymentFrequency,
            paymentDay = config.paymentDay,
            secondPaymentDay = config.secondPaymentDay,
            alternativeRatePercent = rate,
        )
    }

    /** The periodic payment that clears the loan in [months] months, or null when out of range. */
    fun paymentForMonths(config: LoanConfig, accountBalanceCents: Long, months: Int, start: DayDate): Long? {
        val periods = (months * config.paymentFrequency.periodsPerYear + 6) / 12
        return LoanAmortization.requiredPayment(
            LoanConfig.owedCents(accountBalanceCents), config.annualRatePercent, periods, start,
            config.escrowOrFeesCents ?: 0,
            frequency = config.paymentFrequency,
            paymentDay = config.paymentDay,
            secondPaymentDay = config.secondPaymentDay,
        )
    }

    /** Balances for a burndown chart: the opening balance, then after each payment of this schedule. */
    fun balancePoints(schedule: LoanAmortization.Schedule, openingCents: Long): List<Long> =
        listOf(openingCents) + schedule.entries.map { it.balance }

    /** One chart period label per point: the period before [start] (opening), then each payment period. */
    fun periods(
        start: DayDate,
        points: Int,
        frequency: LoanPaymentFrequency = LoanPaymentFrequency.MONTHLY,
        paymentDay: Int? = null,
        secondPaymentDay: Int? = null,
    ): List<String> {
        if (points <= 0) return emptyList()
        val opening = when (frequency) {
            LoanPaymentFrequency.MONTHLY -> start.addingMonths(-1)
            LoanPaymentFrequency.BIWEEKLY -> start.addingDays(-14)
            LoanPaymentFrequency.WEEKLY -> start.addingDays(-7)
            LoanPaymentFrequency.SEMI_MONTHLY -> {
                val d1 = paymentDay ?: start.day
                val d2 = secondPaymentDay ?: if (d1 <= 14) d1 + 14 else maxOf(1, d1 - 14)
                val firstDay = minOf(d1, d2)
                val secondDay = if (firstDay == maxOf(d1, d2)) {
                    if (firstDay <= 14) firstDay + 14 else maxOf(1, firstDay - 14)
                } else {
                    maxOf(d1, d2)
                }
                val minDay = minOf(firstDay, secondDay)
                val maxDay = maxOf(firstDay, secondDay)
                if (start.day > minDay) {
                    DayDate(start.year, start.month, minOf(minDay, DayDate.lastDay(start.year, start.month)))
                } else {
                    val prev = start.addingMonths(-1)
                    DayDate(prev.year, prev.month, minOf(maxDay, DayDate.lastDay(prev.year, prev.month)))
                }
            }
        }
        val result = ArrayList<String>(points)
        result.add(opening.iso)
        var current = start
        for (i in 1 until points) {
            result.add(current.iso)
            current = LoanAmortization.advanceDate(current, frequency,
                if (frequency == LoanPaymentFrequency.MONTHLY) paymentDay ?: start.day else paymentDay, secondPaymentDay)
        }
        return result
    }

    /** Splits a month count into whole years and remaining months. */
    fun years(months: Int): Pair<Int, Int> = months / 12 to months % 12
}
