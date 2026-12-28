package com.azimulkabir.actua.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Sizes
import com.azimulkabir.actua.ui.theme.Spacing

/**
 * Shared screen-title header used by top-level and drilled-in screens alike,
 * so the app bar spacing/typography/back-button treatment is one thing
 * rather than a slightly different Row on every screen.
 */
@Composable
fun ActuaScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    titleEmoji: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = if (onBack != null) Spacing.xs else Spacing.screenHorizontal,
                end = Spacing.sm,
                top = Spacing.sm,
                bottom = Spacing.sm,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.fs_back))
            }
        }
        CategoryIconLabel(
            title,
            emoji = titleEmoji,
            reserveSlot = titleEmoji != null,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) { heading() }
                .padding(start = if (onBack != null) Spacing.xs else Spacing.none),
        )
        actions()
    }
}

/**
 * Shared section-heading style for grouped content (settings pages, manage screens, etc.): a
 * neutral ledger label, so the action color remains reserved for things you can do.
 */
@Composable
fun ActuaSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    showDividerAbove: Boolean = false,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (showDividerAbove) HorizontalDivider()
        ActuaGroupLabel(title, Modifier.padding(horizontal = Spacing.screenHorizontal))
    }
}

/**
 * Shared list-row layout for transactions, accounts, categories, settings
 * and Manage screens: a fixed horizontal margin, an optional leading area,
 * a title/subtitle column and a trailing area, so row height, insets and
 * click targets stay consistent wherever this appears.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ActuaListRow(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val clickable = onClick != null || onLongClick != null
    Row(
        modifier = modifier
            .fillMaxWidth()
            .let {
                if (clickable) {
                    it.combinedClickable(enabled = enabled, onClick = onClick ?: {}, onLongClick = onLongClick)
                        .heightIn(min = Sizes.minimumTouchTarget)
                } else it
            }
            .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.rowVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            Box(modifier = Modifier.padding(end = Spacing.md)) { leading() }
        }
        Column(modifier = Modifier.weight(1f)) {
            title()
            subtitle?.invoke()
        }
        trailing?.invoke(this)
    }
}

/**
 * Shared title for bottom sheets and similar transient surfaces (action
 * sheets, pickers), so every sheet's heading uses the same type/padding
 * instead of a one-off Text() at each call site.
 */
@Composable
fun ActuaSheetTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        modifier = modifier.semantics { heading() }.padding(horizontal = Spacing.xl, vertical = Spacing.md),
    )
}

/**
 * Consistent monetary text: tabular figures so amounts don't jitter in
 * lists, and the same positive/negative/zero coloring used everywhere an
 * amount is shown.
 */
@Composable
fun MonetaryText(
    amountCents: Long,
    hideDecimalPlaces: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = AmountTypography.rowAmount,
    color: Color? = null,
) {
    // Masking the digits but leaving them green/red would still reveal the direction.
    val resolvedColor = if (BalanceVisibility.hidden) MaterialTheme.colorScheme.onSurfaceVariant else color ?: when {
        amountCents > 0 -> MaterialTheme.colorScheme.primary
        amountCents < 0 -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(formatMoneyCents(amountCents, hideDecimalPlaces), style = style, color = resolvedColor, modifier = modifier)
}
