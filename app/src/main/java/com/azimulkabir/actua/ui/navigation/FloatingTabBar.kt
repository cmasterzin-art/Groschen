package com.azimulkabir.actua.ui.navigation

import com.azimulkabir.actua.ui.theme.layoutAwareShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.remember
import androidx.compose.material3.ripple
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.azimulkabir.actua.ui.theme.isFlatLayout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Height of the pill with labels under the icons, and without them. */
internal val FloatingTabBarLabeledHeight = 64.dp
internal val FloatingTabBarIconOnlyHeight = 56.dp
private val FloatingTabBarSideMargin = 8.dp
private const val MaxLabelFontScale = 1.3f
private val FloatingTabBarBottomMargin = 4.dp
/** The regular bar's height without labels; with them it keeps Material's own. */
private val RegularTabBarIconOnlyHeight = 56.dp

private val TransactionFabSize = 56.dp

/** The accent container stays strong enough under blur that the icon keeps its contrast. */
private const val TransactionFabBlurredFillAlpha = 0.7f

internal val LocalFloatingTabBar = staticCompositionLocalOf { true }


/**
 * The Scaffold's live bottom inset: the tab bar's real height plus the system navigation inset while the bar shows,
 * or just the navigation inset while it is hidden. Provided by the Scaffold content slot, so it follows the label
 * setting, font scale, insets and the bar sliding away without any height being recomputed here.
 */
internal val LocalScaffoldBottomInset = compositionLocalOf { 0.dp }

/** Breathing room between a list's last row and the floating pill when no Transaction button is shown. */
private val FloatingBarListGap = 8.dp

/**
 * Bottom padding a scrolling screen needs so its last row clears the floating pill. Root screens
 * draw behind the (transparent) area around the pill, so they pad for the Scaffold's bottom inset themselves;
 * with the regular bar the Scaffold padding is already applied to the content.
 */
@Composable
fun floatingBarClearance(): Dp {
    if (!LocalFloatingTabBar.current) return 0.dp
    return LocalScaffoldBottomInset.current + FloatingBarListGap
}

/** Gap Material's Scaffold leaves between a floating button and the bottom bar or inset below it (its private FabSpacing). */
private val TransactionFabGap = 16.dp

/**
 * Space above the tab bar's top edge that a scrolling screen reserves for the Transaction button: the button's
 * own gap above the bar, the button, and the same gap above it, so the last row never touches it.
 */
internal val TransactionFabClearance: Dp = TransactionFabGap + TransactionFabSize + TransactionFabGap

/**
 * Bottom padding for a root scrolling screen. Without the Transaction button this is the plain tab bar clearance.
 * With it, the list reserves [TransactionFabClearance] above the bar, while the Scaffold keeps [TransactionFabGap]
 * below the button, for either tab bar style.
 */
@Composable
fun bottomContentInset(hasFab: Boolean): Dp {
    if (!hasFab) return floatingBarClearance()
    val bar = if (LocalFloatingTabBar.current) LocalScaffoldBottomInset.current else 0.dp
    return bar + TransactionFabClearance
}

/**
 * A rounded pill that floats above the system navigation area, in place of a full-width bar.
 * Items are laid out by [FloatingNavigationBarItem], so the tab list, its order and the Add item
 * come from the caller (Customize tab bar) exactly as they did with Material's `NavigationBar`.
 *
 * The bar sits in the Scaffold's bottom slot, so screens end above it; the area around the pill is
 * transparent and shows the screen background.
 */
@Composable
internal fun FloatingNavigationBar(
    showLabels: Boolean,
    modifier: Modifier = Modifier,
    /** The screen content behind the bar; when set (and the device can blur) the bar blurs it. */
    backdrop: TabBarBackdrop? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val blurring = backdrop != null && BackdropBlurSupported
    val fill = MaterialTheme.colorScheme.surfaceContainer
    val height: Dp = if (showLabels) FloatingTabBarLabeledHeight else FloatingTabBarIconOnlyHeight
    // The pill has a fixed height, so its labels stop growing past 130% font scale; at 200% they
    // would overflow it. The labels remain the accessibility names regardless of size.
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, MaxLabelFontScale))) {
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(start = FloatingTabBarSideMargin, end = FloatingTabBarSideMargin, bottom = FloatingTabBarBottomMargin),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().height(height),
            shape = layoutAwareShape(height / 2),
            // With the blur the fill is see-through glass over the blurred screen; without it the bar is opaque,
            // so text scrolling under it never ghosts through. The bar casts a shadow either way in Card layout.
            color = if (blurring) Color.Transparent else fill,
            tonalElevation = 0.dp,
            shadowElevation = if (isFlatLayout()) 0.dp else 6.dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                Modifier.fillMaxWidth().fillMaxHeight()
                    .then(if (blurring) Modifier.blurredBackdrop(backdrop!!, fill.copy(alpha = FloatingTabBarBlurredFillAlpha)) else Modifier)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
    }
}

/**
 * One tab of the [FloatingNavigationBar]. Same contract as Material's `NavigationBarItem`: a
 * selectable tab with an icon and an optional label; the selected tab sits in a highlight capsule.
 * Unlabeled items keep their accessibility name through the icon's content description.
 */
@Composable
internal fun RowScope.FloatingNavigationBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    label: (@Composable () -> Unit)?,
    /** False for an icon that draws its own round background, which the highlight frame would squash. */
    framed: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val accent = floatingAccent()
    val interaction = remember { MutableInteractionSource() }
    val highlightShape = layoutAwareShape(FloatingTabHighlightHeight / 2)
    // Like the regular bar, only the icon sits in the highlight; the label stays below it, so a wide
    // label such as "Transactions" is never clipped by the highlight.
    Box(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .padding(vertical = 4.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab, interactionSource = interaction, indication = null),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (!framed) {
                // The press ripple follows the icon's own circle.
                Box(Modifier.clip(CircleShape).indication(interaction, ripple())) { icon() }
            } else Box(
                Modifier
                    .size(width = FloatingTabHighlightWidth, height = FloatingTabHighlightHeight)
                    // The press ripple is drawn on the highlight only, in the layout style's shape, while the
                    // whole tab stays tappable and the label keeps the tab's full width.
                    .clip(highlightShape)
                    .background(if (selected) accent.container else Color.Transparent)
                    .indication(interaction, ripple()),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalContentColor provides if (selected) accent.content else colors.onSurfaceVariant) { icon() }
            }
            if (label != null) {
                CompositionLocalProvider(LocalContentColor provides if (selected) colors.onSurface else colors.onSurfaceVariant) { label() }
            }
        }
    }
}

private val FloatingTabHighlightWidth = 56.dp
private val FloatingTabHighlightHeight = 32.dp


internal class FloatingAccent(val container: Color, val content: Color)

/**
 * The accent shared by the selected tab and the Transaction button. In dark themes the primary container is the
 * saturated tone; in light themes it is a pale tint, so the deeper primary is used instead.
 */
@Composable
internal fun floatingAccent(): FloatingAccent {
    val colors = MaterialTheme.colorScheme
    return FloatingAccent(colors.secondaryContainer, colors.onSecondaryContainer)
}

/** The fill's opacity over the blurred content, which the blur already softens. */
private const val FloatingTabBarBlurredFillAlpha = 0.6f

/**
 * The floating Transaction button: an icon-only + drawn like [FloatingNavigationBar] so the two read as one set.
 * With [backdrop] (and a device that can blur) it is see-through glass; otherwise it is opaque. In Card layout it
 * casts a shadow either way. In Flat layout it takes flat corners and a thin outline, and never casts a shadow.
 */
@Composable
internal fun TransactionFab(
    onClick: () -> Unit,
    contentDescription: String,
    backdrop: TabBarBackdrop?,
    modifier: Modifier = Modifier,
) {
    val blurring = backdrop != null && BackdropBlurSupported
    val flat = isFlatLayout()
    val fill = MaterialTheme.colorScheme.primaryContainer
    val shape = layoutAwareShape(16.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.size(TransactionFabSize).semantics { this.contentDescription = contentDescription },
        shape = shape,
        color = if (blurring) Color.Transparent else fill,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        tonalElevation = 0.dp,
        shadowElevation = if (flat) 0.dp else 6.dp,
        // Flat casts no shadow, so the edge is drawn, as on the tab bar.
        border = if (flat) BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant) else null,
    ) {
        Box(
            Modifier.fillMaxSize().clip(shape)
                .then(if (blurring) Modifier.blurredBackdrop(backdrop!!, fill.copy(alpha = TransactionFabBlurredFillAlpha)) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null)
        }
    }
}

@Composable
internal fun BottomTabBar(
    regular: Boolean,
    showLabels: Boolean,
    backdrop: TabBarBackdrop?,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    if (regular) {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, MaxLabelFontScale))) {
            NavigationBar(
                modifier = modifier
                    .background(NavigationBarDefaults.containerColor)
                    .windowInsetsPadding(NavigationBarDefaults.windowInsets)
                    .then(if (showLabels) Modifier else Modifier.height(RegularTabBarIconOnlyHeight)),
                windowInsets = WindowInsets(0),
                content = content,
            )
        }
    } else {
        FloatingNavigationBar(showLabels = showLabels, modifier = modifier, backdrop = backdrop, content = content)
    }
}

@Composable
internal fun RowScope.BottomTabBarItem(
    regular: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    label: (@Composable () -> Unit)?,
    framed: Boolean = true,
) {
    if (regular) NavigationBarItem(selected = selected, onClick = onClick, icon = icon, label = label)
    else FloatingNavigationBarItem(selected = selected, onClick = onClick, icon = icon, label = label, framed = framed)
}
