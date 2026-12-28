package com.azimulkabir.actua.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.forecast.ForecastDoubt
import com.azimulkabir.actua.data.forecast.ForecastDoubtKind
import com.azimulkabir.actua.data.home.NonWorkingDays
import com.azimulkabir.actua.ui.forecast.ForecastActions
import com.azimulkabir.actua.ui.forecast.ForecastCalculationScreen
import com.azimulkabir.actua.ui.forecast.ForecastCalendarScreen
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.delay

/** Recompute the midnight deadline on every resume. Delays can pause while the device sleeps. */
@Composable
internal fun DayChangeEffect(onDay: (LocalDate) -> Unit) {
    val report by rememberUpdatedState(onDay)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val now = ZonedDateTime.now()
                report(now.toLocalDate())
                delay(millisToNextDay(now))
            }
        }
    }
}

internal fun millisToNextDay(now: ZonedDateTime): Long =
    Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay(now.zone)).toMillis().coerceAtLeast(0) + 1_000

/** Home's daily suggestion, loaded apart so Home never waits for it, and only while its section is shown. */
@Composable
internal fun rememberDailyForecast(repository: ActuaRepository, dataVersion: Int, today: LocalDate, nonWorkingDays: NonWorkingDays, shown: Boolean): DailyForecast? =
    rememberHomeRead(repository, dataVersion, today to nonWorkingDays, shown) { repository.dailyForecast(today, nonWorkingDays) }

private class ForecastLoad(val forecast: DailyForecast?)

/** "Ver cálculo" and "Abrir calendário", kept out of AppNavigation's destination lambda (JVM method size). */
@Composable
internal fun ForecastRoute(
    modifier: Modifier,
    repository: ActuaRepository,
    dataVersion: Int,
    today: LocalDate,
    nonWorkingDays: NonWorkingDays,
    /** Opened on the calendar rather than on the calculation. */
    calendar: Boolean,
    hideDecimals: Boolean,
    conventionalAmountEntry: Boolean,
    onOpenBank: (accountId: String?) -> Unit,
    onOpenCards: () -> Unit,
    onOpenLoans: () -> Unit,
    onBack: () -> Unit,
    mutate: (label: Int, action: () -> Boolean) -> Unit,
    initialFocusKey: String? = null,
) {
    var fromCalculation by rememberSaveable { mutableStateOf(false) }
    var focusKey by rememberSaveable(initialFocusKey) { mutableStateOf(initialFocusKey) }
    val load = rememberLoaded<ForecastLoad?>(repository, dataVersion, today, nonWorkingDays, initial = null) { ForecastLoad(repository.dailyForecast(today, nonWorkingDays)) } ?: return
    val budgetId = repository.activeMetadata?.id ?: return
    val save = R.string.panel_saving
    val actions = ForecastActions(
        onMargin = { mutate(save) { repository.saveForecastMargin(it) } },
        onReviewedLink = { item, row -> mutate(save) {
            LocalDate.now() == today && repository.linkReviewedForecast(budgetId, item, row, today, nonWorkingDays)
        } },
        onReviewedForget = { item -> mutate(save) {
            LocalDate.now() == today && repository.forgetReviewedForecastLink(budgetId, item, today, nonWorkingDays)
        } },
        onOverride = { key, override -> mutate(save) { repository.overrideForecast(key, override) } },
        onResolve = { doubt -> resolve(doubt, { focusKey = doubt.commitmentKey; fromCalculation = !calendar }, onOpenBank, onOpenCards, onOpenLoans) },
    )
    if (calendar || fromCalculation) {
        BackHandler(enabled = fromCalculation) { fromCalculation = false }
        ForecastCalendarScreen(load.forecast, hideDecimals, actions, onBack = { if (fromCalculation) fromCalculation = false else onBack() }, modifier = modifier,
            focusKey = focusKey, onFocused = { focusKey = null })
    } else {
        ForecastCalculationScreen(load.forecast, hideDecimals, actions, onOpenCalendar = { fromCalculation = true }, onBack = onBack, modifier = modifier,
            conventionalAmountEntry = conventionalAmountEntry)
    }
}

/** Where the user settles a doubt. */
private fun resolve(doubt: ForecastDoubt, openCalendar: () -> Unit, openBank: (String?) -> Unit, openCards: () -> Unit, openLoans: () -> Unit) = when (doubt.kind) {
    ForecastDoubtKind.AMBIGUOUS_MATCH, ForecastDoubtKind.SCHEDULE_AMOUNT_UNKNOWN -> openCalendar()
    ForecastDoubtKind.CARD_UNRELIABLE -> openCards()
    // A contract of the bank has no account: its installment is corrected or removed in the calendar.
    ForecastDoubtKind.LOAN_UNRELIABLE -> if (doubt.accountId != null) openLoans() else openCalendar()
    else -> openBank(doubt.accountId)
}
