package com.azimulkabir.actua.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Sizes
import com.azimulkabir.actua.ui.theme.Spacing

/**
 * The one dark slab of a screen: it carries the figure the screen is about, and nothing else on the
 * screen looks like it. Two on a screen would mean neither is the answer.
 */
@Composable
fun HeroSlab(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val light = scheme.background.luminance() > 0.5f
    Surface(
        modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it },
        shape = MaterialTheme.shapes.extraLarge,
        color = if (light) scheme.primary else scheme.primaryContainer,
        contentColor = if (light) scheme.onPrimary else scheme.onPrimaryContainer,
    ) { Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xs), content = content) }
}

/** A label over the slab's figure. */
@Composable
fun HeroFigure(label: String, amount: String, modifier: Modifier = Modifier) {
    Text(label, style = MaterialTheme.typography.titleSmall)
    Text(amount, style = AmountTypography.heroAmount, maxLines = 1, softWrap = false, modifier = modifier.fillMaxWidth(),
        autoSize = TextAutoSize.StepBased(minFontSize = 22.sp, maxFontSize = 40.sp))
}

/**
 * Something that waits for the user: copper, on one line of a list, never a filled box. [note] says what
 * it is about; the whole row opens it.
 */
@Composable
fun AttentionRow(title: String, note: String?, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {
    if (onClick != null) Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}) {
    Row(
        modifier.fillMaxWidth().let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
            .heightIn(min = 56.dp).padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

/** An [AttentionRow] on its own sheet. */
@Composable
fun AttentionSheet(title: String, note: String?, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) { AttentionRow(title, note, onClick = onClick) }

/**
 * In-sheet action with a real, non-overlapping 48dp touch target. Keep the text on the ledger
 * gutter without removing space from the hit area reported to accessibility services.
 */
@Composable
fun SheetAction(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) = TextButton(
    onClick = onClick, enabled = enabled, contentPadding = PaddingValues(horizontal = 0.dp), content = content,
    modifier = modifier.sizeIn(minWidth = Sizes.minimumTouchTarget, minHeight = Sizes.minimumTouchTarget),
)
