package com.azimulkabir.actua.ui.settings

import com.azimulkabir.actua.ui.theme.layoutAwareShape
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.preferences.AppIcon
import com.azimulkabir.actua.data.preferences.AppIcons
import com.azimulkabir.actua.data.preferences.lockedFor
import com.azimulkabir.actua.data.preferences.shownFor
import com.azimulkabir.actua.ui.theme.Spacing
import kotlin.math.roundToInt

private val appIconRows = AppIcon.entries.sortedBy { it.lockedFor(isSupporter = false) }.chunked(2)

/** Previews the launcher icons and routes locked choices to Support Actua. */
@Composable
internal fun AppIconSettings(isSupporter: Boolean, onOpenSupport: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val appIcons = remember { AppIcons(context) }
    var chosen by remember { mutableStateOf(appIcons.current()) }
    val selected = chosen.shownFor(isSupporter)
    Column(
        modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        appIconRows.forEach { rowIcons ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                rowIcons.forEach { icon ->
                    val locked = icon.lockedFor(isSupporter)
                    AppIconTile(
                        icon = icon,
                        selected = icon == selected,
                        locked = locked,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (locked) {
                                onOpenSupport()
                            } else {
                                chosen = icon
                                appIcons.choose(icon)
                            }
                        },
                    )
                }
            }
        }
        Text(
            stringResource(R.string.settings_app_icon_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.xs),
        )
    }
}

@Composable
private fun AppIconTile(icon: AppIcon, selected: Boolean, locked: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val label = icon.displayLabel()
    Surface(
        modifier = modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = layoutAwareShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            AppIconPreview(icon, Modifier.size(72.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (selected) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
                Text(label, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            }
            if (locked) {
                Text(
                    stringResource(R.string.settings_supporter_extras_marker),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** Render the adaptive layers into the picker shape before the launcher applies its mask. */
@Composable
private fun AppIconPreview(icon: AppIcon, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val drawable = remember(context, icon) { ContextCompat.getDrawable(context, icon.iconRes)?.mutate() }
    val shape = layoutAwareShape(24.dp)
    Box(
        modifier.clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .drawWithCache {
                val width = size.width.roundToInt()
                val height = size.height.roundToInt()
                drawable?.setBounds(0, 0, width, height)
                val adaptive = drawable as? AdaptiveIconDrawable
                onDrawBehind {
                    drawIntoCanvas { canvas ->
                        if (adaptive != null) {
                            // AdaptiveIconDrawable sizes its layers with the normal launcher inset.
                            adaptive.background?.draw(canvas.nativeCanvas)
                            adaptive.foreground?.draw(canvas.nativeCanvas)
                        } else {
                            drawable?.draw(canvas.nativeCanvas)
                        }
                    }
                }
            },
    )
}

/** The icon's name; Classic colour variants read "Classic · Dark" so they sort apart from the Cutout set. */
@Composable
internal fun AppIcon.displayLabel(): String =
    if (this.classic && this != AppIcon.Classic) {
        stringResource(R.string.settings_app_icon_classic_variant, stringResource(R.string.settings_app_icon_classic), stringResource(labelRes))
    } else {
        stringResource(labelRes)
    }
