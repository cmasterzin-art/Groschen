package com.azimulkabir.actua.ui.bankpanel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.bank.institution.EvolutionPoint
import com.azimulkabir.actua.data.bank.institution.EvolutionRange
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.formatDate
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.Spacing
import java.time.temporal.ChronoUnit

private fun EvolutionRange.label(): Int = when (this) {
    EvolutionRange.WEEK -> R.string.pot_range_week
    EvolutionRange.MONTH -> R.string.pot_range_month
    EvolutionRange.QUARTER -> R.string.pot_range_quarter
    EvolutionRange.HALF_YEAR -> R.string.pot_range_half
    EvolutionRange.YEAR -> R.string.pot_range_year
    EvolutionRange.ALL -> R.string.pot_range_all
}

/** The balance over time with its period chips. Without two dates there is no line, and it says so. */
@Composable
internal fun EvolutionCard(hideDecimals: Boolean, points: (EvolutionRange) -> List<EvolutionPoint>) {
    var rangeName by rememberSaveable { mutableStateOf(EvolutionRange.ALL.name) }
    val shown = points(EvolutionRange.valueOf(rangeName))
    PanelCard {
        PanelTitle(stringResource(R.string.pot_evolution_title))
        if (points(EvolutionRange.ALL).map { it.date }.distinct().size < 2) {
            PanelNote(stringResource(R.string.pot_no_history))
            return@PanelCard
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            // The default first, so the chosen period is on the screen.
            (listOf(EvolutionRange.ALL) + (EvolutionRange.entries - EvolutionRange.ALL)).forEach { FilterChip(selected = it.name == rangeName, onClick = { rangeName = it.name }, label = { Text(stringResource(it.label())) }) }
        }
        EvolutionLine(shown, hideDecimals)
        if (shown.any { it.estimated }) PanelNote(stringResource(R.string.pot_estimated_note))
    }
}

/** A stepped line: a balance holds until the next one that is known, so nothing between two readings is invented. */
@Composable
private fun EvolutionLine(points: List<EvolutionPoint>, hideDecimals: Boolean) {
    if (points.isEmpty()) return
    val high = points.maxOf { it.cents }
    val low = minOf(0, points.minOf { it.cents })
    val first = points.first()
    val last = points.last()
    val text = "${formatDate(first.date)}: ${formatMoneyCents(first.cents, hideDecimals)}. ${formatDate(last.date)}: ${formatMoneyCents(last.cents, hideDecimals)}"
    val color = MaterialTheme.colorScheme.primary
    val base = MaterialTheme.colorScheme.outlineVariant
    // With the amounts hidden the shape would still tell how they moved.
    val hidden = BalanceVisibility.hidden
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        PanelNote(formatMoneyCents(high, hideDecimals))
        Canvas(Modifier.fillMaxWidth().height(112.dp).semantics { contentDescription = text }) {
            val days = ChronoUnit.DAYS.between(first.date, last.date).coerceAtLeast(1).toFloat()
            val span = (high - low).coerceAtLeast(1).toFloat()
            val pad = 2.dp.toPx()
            fun x(point: EvolutionPoint) = ChronoUnit.DAYS.between(first.date, point.date) / days * size.width
            fun y(point: EvolutionPoint) = pad + (high - point.cents) / span * (size.height - 2 * pad)
            drawLine(base, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            if (hidden) return@Canvas
            points.zipWithNext { a, b ->
                val path = Path().apply { moveTo(x(a), y(a)); lineTo(x(b), y(a)); lineTo(x(b), y(b)) }
                drawPath(path, color.copy(alpha = if (a.estimated) 0.4f else 1f), style = Stroke(2.dp.toPx()))
            }
            if (points.size == 1) drawLine(color, Offset(0f, y(first)), Offset(size.width, y(first)), 2.dp.toPx())
        }
        Row(Modifier.fillMaxWidth()) {
            PanelNote(formatDate(first.date))
            Spacer(Modifier.weight(1f))
            PanelNote(formatDate(last.date))
        }
    }
}
