package com.azimulkabir.actua.data.home

import com.azimulkabir.actua.data.bank.institution.BankPanel
import com.azimulkabir.actua.data.bank.institution.BankPanels
import com.azimulkabir.actua.data.bank.institution.DataState
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.data.forecast.CommitmentSource
import com.azimulkabir.actua.data.forecast.CommitmentStatus
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.forecast.ForecastDoubtKind
import java.time.Instant
import java.time.LocalDate

enum class ActionSource { FORECAST, CATEGORIES, BANKS, BUDGET }

enum class ActionRoute { FORECAST_CALENDAR, FORECAST_CALCULATION, BANKS, UNCATEGORIZED, BUDGET }

/** Presentation order: unresolved past dues and unreliable bank data precede upcoming and housekeeping items. */
enum class ActionKind(val route: ActionRoute) {
    OVERDUE(ActionRoute.FORECAST_CALENDAR),
    BANK_CONNECTION(ActionRoute.BANKS),
    CHECK_FORECAST(ActionRoute.FORECAST_CALCULATION),
    DUE_BILLS(ActionRoute.FORECAST_CALENDAR),
    DUE_SOON(ActionRoute.FORECAST_CALENDAR),
    REVIEW_COMMITMENTS(ActionRoute.FORECAST_CALENDAR),
    BANK_DIVERGENCE(ActionRoute.BANKS),
    UNCATEGORIZED(ActionRoute.UNCATEGORIZED),
    OVER_BUDGET(ActionRoute.BUDGET),
}

/** Deliberately no payee/account/institution labels, balances or transaction identifiers in a Home row. */
data class CenterAction(val kind: ActionKind, val count: Int, val dueDate: LocalDate? = null) {
    val id: String get() = kind.name
    val route: ActionRoute get() = kind.route
}

data class ActionCenterSummary(val actions: List<CenterAction>, val unavailable: Set<ActionSource>) {
    val isClear: Boolean get() = actions.isEmpty() && unavailable.isEmpty()
}

/** A pure projection of a *single active budget*. It neither links payments nor changes the ledger.
 * Bank panels must come from that budget's repository, never from a previously displayed profile.
 * Null means not loaded/usable; a non-null empty set of bank panels means no linked banks. */
object ActionCenter {
    fun build(
        today: LocalDate,
        forecast: DailyForecast?,
        uncategorizedCount: Int?,
        bankPanels: List<BankPanel>? = null,
        overLimitCount: Int? = null,
        now: Instant? = null,
    ): ActionCenterSummary {
        val unavailable = mutableSetOf<ActionSource>()
        val rows = mutableListOf<CenterAction>()
        fun row(kind: ActionKind, count: Int, due: LocalDate? = null) {
            if (count > 0) rows.add(CenterAction(kind, count, due))
        }
        fun counted(kind: ActionKind, source: ActionSource, count: Int?) {
            if (count == null || count < 0) unavailable.add(source) else row(kind, count)
        }
        counted(ActionKind.UNCATEGORIZED, ActionSource.CATEGORIES, uncategorizedCount)
        counted(ActionKind.OVER_BUDGET, ActionSource.BUDGET, overLimitCount)

        // A local account id is budget-unique. Never infer identity from the bank name or a display slot.
        val reconnect = mutableSetOf<String>()
        val divergent = mutableSetOf<String>()
        if (bankPanels == null) unavailable.add(ActionSource.BANKS)
        bankPanels.orEmpty().forEach { panel ->
            if (panel.accounts.isEmpty()) unavailable.add(ActionSource.BANKS)
            panel.accounts.forEach { account ->
                val state = when {
                    now != null -> BankPanels.state(account.snapshot, now)
                    account.id == (panel.main ?: panel.accounts.firstOrNull())?.id -> panel.state
                    else -> DataState.UNAVAILABLE // The primary's consent never covers another account.
                }
                when (state) {
                    DataState.CONSENT_EXPIRED, DataState.STALE, DataState.ERROR -> {
                        reconnect.add(account.id)
                        unavailable.add(ActionSource.BANKS)
                    }
                    DataState.AVAILABLE -> if (account.kind != SnapshotKind.INVESTMENT) {
                        val diff = panel.divergences[account.id]
                        if (account.bankCents == null) unavailable.add(ActionSource.BANKS)
                        else if (diff != null && diff.bankCents != diff.groschenCents) divergent.add(account.id)
                    }
                    else -> unavailable.add(ActionSource.BANKS)
                }
            }
        }
        row(ActionKind.BANK_CONNECTION, reconnect.size)
        row(ActionKind.BANK_DIVERGENCE, (divergent - reconnect).size)

        if (forecast == null || forecast.today != today) {
            unavailable.add(ActionSource.FORECAST)
        } else {
            // A possible match is a review, not a missed payment. Unknown dates/amounts don't become a
            // zero-valued item due 'today'. Each occurrence can contribute to only one commitment action.
            val seen = HashSet<Pair<String?, String>>()
            val dates = mutableMapOf<ActionKind, LocalDate>()
            val counts = mutableMapOf<ActionKind, Int>()
            val horizon = minOf(today.plusDays(6), forecast.end)
            forecast.commitments.groupBy { it.accountId to it.key }.forEach { (key, occurrences) ->
                val item = occurrences.first()
                if (occurrences.any { it.dismissed } || occurrences.none { it.isOpen }) return@forEach
                seen.add(key)
                // Replayed duplicates ordinarily agree. Contradictory copies never become an overdue
                // payment solely because one was delivered before the other.
                val conflicting = occurrences.any {
                    it.status != item.status || it.amountKnown != item.amountKnown || it.dateKnown != item.dateKnown ||
                        it.dueDate != item.dueDate || it.cents != item.cents || it.source != item.source
                }
                val kind = when {
                    conflicting || item.status == CommitmentStatus.NEEDS_REVIEW || !item.reliable -> ActionKind.REVIEW_COMMITMENTS
                    !item.isOutflow -> return@forEach
                    item.dueDate < today -> ActionKind.OVERDUE
                    item.dueDate > horizon -> return@forEach
                    item.source == CommitmentSource.CARD_BILL -> ActionKind.DUE_BILLS
                    else -> ActionKind.DUE_SOON
                }
                counts[kind] = counts.getOrDefault(kind, 0) + 1
                if (kind != ActionKind.REVIEW_COMMITMENTS) dates[kind] = minOf(dates[kind] ?: item.dueDate, item.dueDate)
            }
            counts.forEach { (kind, count) -> row(kind, count, dates[kind]) }

            // Existing forecast/calculation is the authority. Do not duplicate already routed reviews
            // or a stale account whose connection is already flagged, or show shortfalls from withheld data.
            val otherDoubts = forecast.doubts.filterNot {
                (it.commitmentKey != null && (it.accountId to it.commitmentKey) in seen) ||
                    (it.kind == ForecastDoubtKind.STALE && it.accountId in reconnect)
            }.distinctBy { Triple(it.kind, it.accountId, it.commitmentKey) }
            if (otherDoubts.isNotEmpty()) row(ActionKind.CHECK_FORECAST, otherDoubts.size)
            else if (!forecast.suspended) forecast.calculation.firstRiskDate?.let { row(ActionKind.CHECK_FORECAST, 1, it) }
        }
        return ActionCenterSummary(rows.sortedBy { it.kind.ordinal }, unavailable.toSet())
    }
}
