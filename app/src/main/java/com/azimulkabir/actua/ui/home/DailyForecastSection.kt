package com.azimulkabir.actua.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import com.azimulkabir.actua.ui.components.HeroFigure
import com.azimulkabir.actua.ui.components.HeroSlab
import com.azimulkabir.actua.ui.components.SheetAction
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.ui.components.Text
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.forecast.formatAllowance
import com.azimulkabir.actua.ui.forecast.freeCaption
import com.azimulkabir.actua.ui.forecast.shortDate
import com.azimulkabir.actua.ui.forecast.text
import com.azimulkabir.actua.ui.forecast.title
import com.azimulkabir.actua.ui.theme.Spacing

private const val SHOWN_DOUBTS = 2

/** "Quanto posso gastar hoje?": the amount per day until the end of the month, or why there is none. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyForecastSection(forecast: DailyForecast, hideDecimals: Boolean, onCalculation: () -> Unit, onCalendar: () -> Unit) {
    val calculation = forecast.calculation
    // No header above it: the slab says what it is, and it opens the screen.
    HeroSlab(Modifier.testTag(HomeSection.DAILY_FORECAST.blockTag).padding(horizontal = Spacing.screenHorizontal)) {
        val allowance = forecast.dailyAllowanceCents
        if (allowance == null) {
            Text(stringResource(R.string.forecast_section), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.forecast_suspended), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("forecastSuspended"))
            forecast.doubts.take(SHOWN_DOUBTS).forEach { Text(it.text(), style = MaterialTheme.typography.bodyMedium) }
            (forecast.doubts.size - SHOWN_DOUBTS).takeIf { it > 0 }?.let { Text(stringResource(R.string.forecast_more_doubts, it), style = MaterialTheme.typography.bodySmall) }
        } else {
            HeroFigure(stringResource(R.string.forecast_section), formatAllowance(allowance, hideDecimals), Modifier.testTag("forecastAmount"))
            val risk = calculation.firstRiskDate
            if (risk == null) Text(freeCaption(forecast, hideDecimals), style = MaterialTheme.typography.bodyMedium)
            else {
                Text(stringResource(R.string.forecast_risk, formatDate(risk)), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.forecast_shortfall, formatMoneyCents(calculation.shortfallCents, hideDecimals)), style = MaterialTheme.typography.bodyMedium)
            }
        }
        forecast.nextCommitment?.let {
            HorizontalDivider(Modifier.padding(vertical = Spacing.sm), color = LocalContentColor.current.copy(alpha = 0.25f))
            Text(stringResource(R.string.forecast_next), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.forecast_next_line, it.title(), shortDate(it.dueDate), formatMoneyCents(-it.cents, hideDecimals)), style = MaterialTheme.typography.titleSmall)
        }
        val ink = LocalContentColor.current
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
            SheetAction(onClick = onCalculation) { Text(stringResource(R.string.forecast_see_calculation), color = ink) }
            SheetAction(onClick = onCalendar) { Text(stringResource(R.string.forecast_open_calendar), color = ink) }
        }
    }
}
