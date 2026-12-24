package com.azimulkabir.actua.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.ui.bankpanel.formatMoment
import com.azimulkabir.actua.ui.components.Text
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.forecast.forecastPeriod
import com.azimulkabir.actua.ui.forecast.formatAllowance
import com.azimulkabir.actua.ui.forecast.freeCaption
import com.azimulkabir.actua.ui.forecast.shortDate
import com.azimulkabir.actua.ui.forecast.text
import com.azimulkabir.actua.ui.forecast.title
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Spacing

private const val SHOWN_DOUBTS = 2

/** "Quanto posso gastar hoje?": the amount per day until the end of the month, or why there is none. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyForecastSection(forecast: DailyForecast, hideDecimals: Boolean, onCalculation: () -> Unit, onCalendar: () -> Unit) {
    val content = MaterialTheme.colorScheme.onPrimaryContainer
    val quiet = content.copy(alpha = 0.78f)
    val calculation = forecast.calculation
    Column(Modifier.testTag(HomeSection.DAILY_FORECAST.blockTag)) {
        DashboardSectionHeader(stringResource(HomeSection.DAILY_FORECAST.titleRes))
        CollapsibleBody {
            Surface(
                Modifier.padding(horizontal = Spacing.screenHorizontal).fillMaxWidth(), shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer, contentColor = content,
            ) {
                Column(Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.lg, bottom = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(forecastPeriod(forecast).uppercase(LocalConfiguration.current.locales[0]), style = MaterialTheme.typography.labelMedium, color = quiet)
                    Text(stringResource(R.string.forecast_daily), style = MaterialTheme.typography.titleMedium)
                    val allowance = forecast.dailyAllowanceCents
                    if (allowance == null) {
                        Text(stringResource(R.string.forecast_suspended), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("forecastSuspended"))
                        forecast.doubts.take(SHOWN_DOUBTS).forEach { Text(it.text(), style = MaterialTheme.typography.bodyMedium) }
                        (forecast.doubts.size - SHOWN_DOUBTS).takeIf { it > 0 }?.let { Text(stringResource(R.string.forecast_more_doubts, it), style = MaterialTheme.typography.bodySmall, color = quiet) }
                    } else {
                        Text(formatAllowance(allowance, hideDecimals), style = AmountTypography.mediumHeroAmount, modifier = Modifier.testTag("forecastAmount"))
                        val risk = calculation.firstRiskDate
                        if (risk == null) Text(freeCaption(forecast, hideDecimals), style = MaterialTheme.typography.bodyMedium)
                        else {
                            Text(stringResource(R.string.forecast_risk, formatDate(risk)), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(R.string.forecast_shortfall, formatMoneyCents(calculation.shortfallCents, hideDecimals)), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    HorizontalDivider(color = content.copy(alpha = 0.2f))
                    Text(stringResource(R.string.forecast_next), style = MaterialTheme.typography.labelMedium, color = quiet)
                    Text(
                        forecast.nextCommitment?.let { stringResource(R.string.forecast_next_line, it.title(), shortDate(it.dueDate), formatMoneyCents(-it.cents, hideDecimals)) }
                            ?: stringResource(R.string.forecast_next_none),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    forecast.updatedAt?.let { Text(stringResource(R.string.panel_bank_updated, formatMoment(it)), style = MaterialTheme.typography.bodySmall, color = quiet) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        TextButton(onClick = onCalculation) { Text(stringResource(R.string.forecast_see_calculation), color = content) }
                        TextButton(onClick = onCalendar) { Text(stringResource(R.string.forecast_open_calendar), color = content) }
                    }
                }
            }
        }
    }
}
