package com.azimulkabir.actua.ui.settings

import com.azimulkabir.actua.ui.theme.layoutAwareShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.components.actuaFlatBandColor
import com.azimulkabir.actua.ui.theme.LayoutStyle
import com.azimulkabir.actua.ui.theme.Spacing

internal fun layoutStyleOptionTag(style: LayoutStyle) = "layout-style-${style.stored}"

/**
 * The app-wide Card / Flat choice on Appearance: both styles side by side, each previewing the
 * same sample section so the difference is visible before choosing. Free for everyone.
 */
@Composable
internal fun LayoutStylePicker(selected: LayoutStyle, onSelect: (LayoutStyle) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
        Text(stringResource(R.string.settings_layout_style), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(R.string.settings_layout_style_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.md).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            LayoutStyle.entries.forEach { style ->
                LayoutStyleOption(style, selected = style == selected, modifier = Modifier.weight(1f)) { onSelect(style) }
            }
        }
    }
}

@Composable
private fun LayoutStyleOption(style: LayoutStyle, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(Spacing.sm)
            .testTag(layoutStyleOptionTag(style)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LayoutStyleSample(style)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Spacing.xs)) {
            RadioButton(selected = selected, onClick = null)
            Text(
                stringResource(
                    when (style) {
                        LayoutStyle.Card -> R.string.settings_layout_style_card
                        LayoutStyle.Flat -> R.string.settings_layout_style_flat
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** The same decorative section in either style: a header and two divided rows on the page background. */
@Composable
private fun LayoutStyleSample(style: LayoutStyle) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(colors.background)
            .border(1.dp, colors.outlineVariant, MaterialTheme.shapes.small)
            .padding(vertical = Spacing.sm)
            .clearAndSetSemantics {},
    ) {
        when (style) {
            LayoutStyle.Card -> {
                SampleHeader(Modifier.padding(horizontal = Spacing.sm + Spacing.xs, vertical = Spacing.sm))
                Column(
                    Modifier.padding(horizontal = Spacing.sm).fillMaxWidth()
                        .clip(layoutAwareShape(8.dp)).background(colors.surfaceContainer),
                ) { SampleRows(dividerStart = Spacing.sm) }
            }
            LayoutStyle.Flat -> {
                SampleHeader(Modifier.fillMaxWidth().background(actuaFlatBandColor()).padding(Spacing.sm))
                SampleRows(dividerStart = Spacing.sm)
            }
        }
    }
}

@Composable
private fun SampleHeader(modifier: Modifier) {
    Box(modifier) { SampleBar(28.dp, MaterialTheme.colorScheme.primary) }
}

@Composable
private fun SampleRows(dividerStart: Dp) {
    SampleRow(nameWidth = 0.55f)
    HorizontalDivider(Modifier.padding(start = dividerStart), color = MaterialTheme.colorScheme.outlineVariant)
    SampleRow(nameWidth = 0.4f)
}

@Composable
private fun SampleRow(nameWidth: Float) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(24.dp).padding(horizontal = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(colors.onSurfaceVariant.copy(alpha = 0.5f)))
        Spacer(Modifier.width(Spacing.xs + 2.dp))
        Box(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth(nameWidth).height(6.dp).clip(CircleShape).background(colors.onSurface.copy(alpha = 0.3f)))
        }
        SampleBar(20.dp, colors.onSurfaceVariant.copy(alpha = 0.6f))
    }
}

@Composable
private fun SampleBar(width: Dp, color: androidx.compose.ui.graphics.Color) {
    Box(Modifier.width(width).height(6.dp).clip(CircleShape).background(color))
}
