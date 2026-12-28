package com.azimulkabir.actua.ui.forecast

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.forecast.CommitmentStatus
import com.azimulkabir.actua.data.forecast.DailyForecast
import com.azimulkabir.actua.data.forecast.ForecastCommitment
import com.azimulkabir.actua.ui.components.ActuaGroupLabel
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.components.ActuaSectionCard
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.Text
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.success
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields

/** The month's commitments by date. A tap on a day keeps only that day. */
@Composable
fun ForecastCalendarScreen(
    forecast: DailyForecast?,
    hideDecimals: Boolean,
    actions: ForecastActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    focusKey: String? = null,
    onFocused: () -> Unit = {},
) {
    var selectedText by rememberSaveable { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableStateOf(AgendaFilter.ALL) }
    Column(modifier.fillMaxSize()) {
        ActuaScreenHeader(title = stringResource(R.string.forecast_calendar_title), onBack = onBack)
        if (forecast == null) {
            ForecastNoAccount()
            return@Column
        }
        // A day picked last month means nothing after the month turns.
        val selected = selectedText?.let(LocalDate::parse)?.takeIf { YearMonth.from(it) == YearMonth.from(forecast.today) }
        val agenda = remember(forecast.commitments, filter) { ForecastAgenda(forecast.commitments, filter) }
        val entries = remember(agenda, selected) { agenda.entries(selected) }
        val listState = rememberLazyListState()
        LaunchedEffect(focusKey, selected, filter, entries) {
            val key = focusKey ?: return@LaunchedEffect
            if (selected != null || filter != AgendaFilter.ALL) {
                selectedText = null
                filter = AgendaFilter.ALL
                return@LaunchedEffect
            }
            val position = entries.indexOfFirst { it is AgendaEntry.Item && it.commitment.key == key }
            // The month/filter card and optional warning precede the actual grouped list.
            if (position >= 0) listState.scrollToItem(position + if (forecast.suspended) 2 else 1)
            onFocused()
        }
        LazyColumn(
            Modifier.fillMaxSize().testTag("forecastCalendar"), state = listState,
            contentPadding = PaddingValues(bottom = floatingBarClearance() + Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (forecast.suspended) item(key = "doubts") { DoubtsCard(forecast, actions) }
            item(key = "month") {
                Column {
                    MonthGrid(forecast.today, selected, agenda.byDate) { selectedText = if (it == selected) null else it.toString() }
                    AgendaFilters(filter) { filter = it }
                }
            }
            if (selected != null) item(key = "all") {
                TextButton(onClick = { selectedText = null }, modifier = Modifier.padding(horizontal = Spacing.sm)) { Text(stringResource(R.string.forecast_calendar_all)) }
            }
            if (entries.isEmpty()) item(key = "empty") {
                Column {
                    if (selected != null) DayHeader(selected, forecast, hideDecimals)
                    Text(stringResource(when {
                        filter != AgendaFilter.ALL -> R.string.g080_forecast_filter_empty
                        selected != null -> R.string.forecast_calendar_empty_day
                        else -> R.string.forecast_calendar_empty
                    }), Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.md), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(entries, key = { it.key }) { entry ->
                when (entry) {
                    is AgendaEntry.Day -> entry.date?.let { DayHeader(it, forecast, hideDecimals) }
                        ?: ActuaGroupLabel(stringResource(R.string.forecast_no_date), Modifier.padding(horizontal = Spacing.screenHorizontal))
                    is AgendaEntry.Item -> CommitmentCard(entry.commitment, forecast, hideDecimals, actions)
                }
            }
            if (selected == null && filter == AgendaFilter.ALL && forecast.postponed.isNotEmpty()) {
                item(key = "postponed") { ActuaGroupLabel(stringResource(R.string.forecast_postponed), Modifier.padding(horizontal = Spacing.screenHorizontal)) }
                items(forecast.postponed, key = { it.key }) { CommitmentCard(it, forecast, hideDecimals, actions) }
            }
            if (selected == null && filter == AgendaFilter.ALL && forecast.dismissed.isNotEmpty()) {
                item(key = "dismissed") { ActuaGroupLabel(stringResource(R.string.forecast_dismissed), Modifier.padding(horizontal = Spacing.screenHorizontal)) }
                items(forecast.dismissed, key = { it.key }) { CommitmentCard(it, forecast, hideDecimals, actions) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgendaFilters(filter: AgendaFilter, onSelect: (AgendaFilter) -> Unit) {
    FlowRow(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        AgendaFilter.entries.forEach { option ->
            val label = when (option) {
                AgendaFilter.ALL -> R.string.fs_filter_all
                AgendaFilter.OPEN -> R.string.g080_forecast_open
                AgendaFilter.REVIEW -> R.string.fs_status_needs_attention
            }
            FilterChip(selected = filter == option, onClick = { onSelect(option) },
                label = { Text(stringResource(label)) }, modifier = Modifier.testTag("forecastFilter_${option.name}"))
        }
    }
}

@Composable
private fun DayHeader(date: LocalDate, forecast: DailyForecast, hideDecimals: Boolean) = Column(Modifier.padding(horizontal = Spacing.screenHorizontal)) {
    ActuaGroupLabel(formatDate(date))
    if (!forecast.suspended) forecast.calculation.days.firstOrNull { it.date == date }?.let { day ->
        Text(stringResource(R.string.forecast_day_balance, formatMoneyCents(day.conservativeCents, hideDecimals)),
            Modifier.padding(start = Spacing.xs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!BalanceVisibility.hidden && day.projectedCents != day.conservativeCents) Text(stringResource(R.string.forecast_day_balance_income, formatMoneyCents(day.projectedCents, hideDecimals)),
            Modifier.padding(start = Spacing.xs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MonthGrid(today: LocalDate, selected: LocalDate?, byDate: Map<LocalDate, List<ForecastCommitment>>, onSelect: (LocalDate) -> Unit) = ActuaSectionCard {
    val locale = LocalConfiguration.current.locales[0]
    val month = YearMonth.from(today)
    val firstDay = WeekFields.of(locale).firstDayOfWeek
    val empty = (month.atDay(1).dayOfWeek.value - firstDay.value + 7) % 7
    val cells: List<LocalDate?> = List(empty) { null } + (1..month.lengthOfMonth()).map(month::atDay)
    Column(Modifier.padding(Spacing.md)) {
        Text(month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)).replaceFirstChar { it.titlecase(locale) },
            Modifier.fillMaxWidth().padding(bottom = Spacing.sm), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Row(Modifier.clearAndSetSemantics {}) {
            repeat(7) { index -> Text(firstDay.plus(index.toLong()).getDisplayName(TextStyle.NARROW, locale), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        cells.chunked(7).forEach { week ->
            Row {
                repeat(7) { index -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { week.getOrNull(index)?.let { DayCell(it, it == today, it == selected, byDate[it].orEmpty()) { onSelect(it) } } } }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, today: Boolean, selected: Boolean, commitments: List<ForecastCommitment>, onClick: () -> Unit) {
    val dateText = if (today) stringResource(R.string.widget_due_today) + ", " + formatDate(date) else formatDate(date)
    val description = if (commitments.isEmpty()) dateText else stringResource(R.string.forecast_day_with, dateText, commitments.size)
    Column(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.small)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .selectable(selected, onClick = onClick).semantics { contentDescription = description }.testTag("forecastDay_" + date.dayOfMonth),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text(date.dayOfMonth.toString(), Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.bodyMedium, fontWeight = if (today) FontWeight.Bold else null,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else if (today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (commitments.isEmpty()) Box(Modifier.size(6.dp))
            commitments.map { it.status }.distinct().forEach { Box(Modifier.size(6.dp).background(when (it) {
                CommitmentStatus.PLANNED -> MaterialTheme.colorScheme.primary
                CommitmentStatus.NEEDS_REVIEW -> MaterialTheme.colorScheme.tertiary
                CommitmentStatus.PAID -> MaterialTheme.colorScheme.success
            }, CircleShape)) }
        }
    }
}
