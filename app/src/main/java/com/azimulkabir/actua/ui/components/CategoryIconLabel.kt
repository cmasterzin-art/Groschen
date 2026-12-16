package com.azimulkabir.actua.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.azimulkabir.actua.data.preferences.displayedIconToken

/** Category icons shown on this device by category ID: an emoji, or `lucide:<name>` (see [displayedIconToken]). */
internal val LocalCategoryEmojis = compositionLocalOf<Map<String, String>> { emptyMap() }

@Composable
internal fun CategoryIconLabel(
    text: String,
    emoji: String?,
    reserveSlot: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    if (!reserveSlot) {
        Text(text, modifier, color = color, style = style, maxLines = maxLines, overflow = overflow)
        return
    }
    val nameSize = style.nameFontSize()
    val fontSize = nameSize * 1.15f
    val (width, gap) = iconSlot(style)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(width).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            val lucide = lucideIconFor(emoji)
            if (lucide != null) {
                LucideIconGlyph(lucide, with(LocalDensity.current) { fontSize.toDp() }, tint = color.takeOrElse { style.color })
            } else if (emoji != null) Text(
                emoji,
                fontSize = fontSize,
                style = style.copy(lineHeight = TextUnit.Unspecified, letterSpacing = 0.sp),
                maxLines = 1,
                softWrap = false,
            )
        }
        Spacer(Modifier.width(gap))
        Text(text, color = color, style = style, maxLines = maxLines, overflow = overflow)
    }
}

@Composable
private fun TextStyle.nameFontSize(): TextUnit = fontSize.takeIf { it.isSpecified } ?: MaterialTheme.typography.bodyLarge.fontSize

/** The icon slot's width and the gap after it, for a name drawn in [style]. */
@Composable
private fun iconSlot(style: TextStyle): Pair<Dp, Dp> {
    val nameSize = style.nameFontSize()
    // Color emoji glyphs can have a wider advance than their nominal font size.
    return with(LocalDensity.current) { (nameSize * 1.15f * 1.3f).toDp() to (nameSize * 0.3f).toDp() }
}

/** How far a reserved icon slot pushes the name in [CategoryIconLabel], so lines below can start with it. */
@Composable
internal fun categoryIconSlotWidth(style: TextStyle): Dp = iconSlot(style).let { (width, gap) -> width + gap }
