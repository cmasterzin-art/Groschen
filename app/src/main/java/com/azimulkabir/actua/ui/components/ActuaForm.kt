package com.azimulkabir.actua.ui.components

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.R
import com.azimulkabir.actua.util.PrivacyText
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.azimulkabir.actua.ui.accounts.AccountIconGlyph
import com.azimulkabir.actua.ui.accounts.customAccountIcon
import com.azimulkabir.actua.ui.accounts.accountIconSize
import com.azimulkabir.actua.ui.theme.AmountTypography
import com.azimulkabir.actua.ui.theme.Sizes
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.isFlatLayout
import com.azimulkabir.actua.ui.theme.LayoutStyle
import com.azimulkabir.actua.ui.theme.cardInset
import androidx.compose.ui.graphics.luminance

/**
 * Building blocks of the Add transaction design, shared so forms, grouped lists and sheets
 * across the app use the same cards, rows, amount hero and actions.
 */

/**
 * A page-level section of rows that follows the [LayoutStyle]: an [ActuaFormCard] inside the
 * screen margins in Card, and rows on the page between full-width dividers in Flat. Cards inside
 * sheets, dialogs and forms stay [ActuaFormCard]s so they remain distinguishable in both styles.
 */
@Composable
fun ActuaSectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    if (!isFlatLayout()) {
        ActuaFormCard(modifier.cardInset(), content)
        return
    }
    FlatSection(modifier, content)
}

/** Rows on the surface behind them between two full-width dividers: the Flat form of a card. */
@Composable
fun FlatSection(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        content()
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/**
 * A rounded, borderless group of [ActuaFormRow]s separated by [ActuaCardDivider]s. In
 * [LayoutStyle.Flat] it drops its fill and corners: the rows sit on the surface behind them
 * between two dividers, inside whatever margins the caller gives it.
 */
@Composable
fun ActuaFormCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    if (isFlatLayout()) {
        FlatSection(modifier, content)
        return
    }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(content = content)
    }
}

/**
 * The full-width band behind a section header in [LayoutStyle.Flat]: a step up from the page so
 * the band reads as a header in light and dark themes alike.
 */
@Composable
fun actuaFlatBandColor(): Color {
    val colors = MaterialTheme.colorScheme
    return if (colors.background.luminance() > 0.5f) colors.surfaceContainer else colors.surfaceContainerHighest
}

/** Divider between rows of a card, inset by [inset] so it lines up with the row text. */
@Composable
fun ActuaCardDivider(modifier: Modifier = Modifier, inset: Dp = Sizes.cardDividerInset) {
    HorizontalDivider(
        modifier = modifier.padding(start = inset),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/**
 * One field or setting as an icon row: label over value, an optional caption, and a trailing
 * value, switch ([checked]) or chevron. A null [value] shows [label] as the row's only line.
 */
@Composable
fun ActuaFormRow(
    icon: ImageVector,
    label: String,
    value: String?,
    modifier: Modifier = Modifier,
    valueIsPlaceholder: Boolean = false,
    caption: String? = null,
    supportingValue: String? = null,
    enabled: Boolean = true,
    checked: Boolean? = null,
    trailing: (@Composable () -> Unit)? = null,
    leadingEmoji: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val interaction = when {
        onClick == null || !enabled -> Modifier
        checked != null -> Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = { onClick() })
        else -> Modifier.clickable(role = Role.Button, onClick = onClick)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.formRowMinHeight)
            .then(interaction)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingEmoji == null) {
            Icon(icon, contentDescription = null, tint = if (enabled) muted else muted.copy(alpha = 0.6f))
        } else {
            val nameStyle = MaterialTheme.typography.bodyLarge
            AccountIconGlyph(customAccountIcon(leadingEmoji), nameStyle, accountIconSize(nameStyle))
        }
        Spacer(Modifier.width(Spacing.lg))
        Column(Modifier.weight(1f)) {
            if (value == null) {
                Text(label, style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(label, style = MaterialTheme.typography.labelMedium, color = muted)
                Text(
                    value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (valueIsPlaceholder || !enabled) muted else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            caption?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = muted) }
        }
        supportingValue?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
                maxLines = 1,
                modifier = Modifier.padding(start = Spacing.sm),
            )
        }
        when {
            checked != null -> Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                modifier = Modifier.padding(start = Spacing.sm),
            )
            trailing != null -> trailing()
            onClick != null && enabled -> Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = muted)
        }
    }
}

/**
 * A single-line text input styled as an [ActuaFormRow], for free-text fields such as a name
 * inside an [ActuaFormCard]. Tapping anywhere on the row focuses the input. An optional
 * [trailing] slot holds e.g. a show/hide password toggle.
 */
@Composable
fun ActuaFormTextField(
    icon: ImageVector,
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    enabled: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        enabled = enabled,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = if (enabled) MaterialTheme.colorScheme.onSurface else muted,
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.formRowMinHeight)
                    .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, tint = muted)
                Spacer(Modifier.width(Spacing.lg))
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = muted)
                    Box {
                        if (value.isEmpty()) {
                            Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = muted)
                        }
                        innerTextField()
                    }
                }
                trailing?.invoke()
            }
        },
    )
}

/** An [ActuaFormRow] that opens a menu of [choices] (label to value) under it. */
@Composable
fun <T> ActuaMenuRow(
    icon: ImageVector,
    label: String,
    value: String,
    choices: List<Pair<String, T>>,
    modifier: Modifier = Modifier,
    valueIsPlaceholder: Boolean = false,
    optionLabel: @Composable (String, T) -> Unit = { text, _ -> Text(text) },
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    // The menu spans the row, so its choices line up under the label rather than hugging the left edge.
    var rowWidth by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    Box(modifier.onSizeChanged { rowWidth = with(density) { it.width.toDp() } }) {
        ActuaFormRow(
            icon = icon,
            label = label,
            value = value,
            valueIsPlaceholder = valueIsPlaceholder,
            trailing = {
                Icon(
                    Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            onClick = { expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = if (rowWidth > 0.dp) Modifier.width(rowWidth) else Modifier,
        ) {
            choices.forEach { (text, choice) ->
                DropdownMenuItem(
                    text = { optionLabel(text, choice) },
                    onClick = { expanded = false; onSelect(choice) },
                )
            }
        }
    }
}

/** Quiet, navigable section heading shared by settings, forms and ledger groups. */
@Composable
fun ActuaGroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.semantics { heading() }.padding(top = Spacing.sectionGap, bottom = Spacing.sm, start = Spacing.xs),
    )
}

/** Where a row sits in an [ActuaGroupedItem] group; decides which corners are rounded. */
enum class GroupPosition {
    First, Middle, Last, Only;

    val isFirst: Boolean get() = this == First || this == Only
    val isLast: Boolean get() = this == Last || this == Only

    companion object {
        /** Position of the item at [index] in a group of [count] items. */
        fun of(index: Int, count: Int): GroupPosition {
            require(count > 0 && index in 0 until count) { "index $index is outside a group of $count" }
            return when {
                count == 1 -> Only
                index == 0 -> First
                index == count - 1 -> Last
                else -> Middle
            }
        }
    }
}

/** [base] with only the corners at the outside of a group rounded. */
internal fun groupedItemShape(position: GroupPosition, base: CornerBasedShape): CornerBasedShape = base.copy(
    topStart = if (position.isFirst) base.topStart else ZeroCornerSize,
    topEnd = if (position.isFirst) base.topEnd else ZeroCornerSize,
    bottomEnd = if (position.isLast) base.bottomEnd else ZeroCornerSize,
    bottomStart = if (position.isLast) base.bottomStart else ZeroCornerSize,
)

/**
 * One item of a card-styled group in a lazy list. A card can't wrap several lazy items, so each
 * item draws its own slice of the card: screen margins, card background, the rounded corners for
 * its [position] and a divider above it inset by [dividerInset] unless it is the first row.
 * In [LayoutStyle.Flat] the item is a full-width row on the page with the same divider, as in the
 * edge-to-edge Budget table.
 */
@Composable
fun ActuaGroupedItem(
    position: GroupPosition,
    modifier: Modifier = Modifier,
    dividerInset: Dp = Sizes.cardDividerInset,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (isFlatLayout()) {
        Column(modifier.fillMaxWidth()) {
            if (!position.isFirst) ActuaCardDivider(inset = dividerInset)
            content()
        }
        return
    }
    Column(
        modifier = modifier
            .padding(horizontal = Spacing.screenHorizontal)
            .fillMaxWidth()
            .clip(groupedItemShape(position, MaterialTheme.shapes.large))
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        if (!position.isFirst) ActuaCardDivider(inset = dividerInset)
        content()
    }
}

enum class ActuaHeroSize { Large, Medium }

/**
 * A centered amount with an optional [caption] above it, a [supportingText] line, an [action]
 * (e.g. a sign switch chip) and a [footnote] below it. [Large][ActuaHeroSize.Large] is for
 * editors; [Medium][ActuaHeroSize.Medium] is for overview screens that list content below.
 */
@Composable
fun ActuaHeroAmount(
    amount: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    amountColor: Color = MaterialTheme.colorScheme.onSurface,
    captionColor: Color = amountColor,
    size: ActuaHeroSize = ActuaHeroSize.Large,
    supportingText: String? = null,
    contentDescription: String = listOfNotNull(caption, amount).joinToString(" "),
    onClickLabel: String? = null,
    onClick: (() -> Unit)? = null,
    amountTrailing: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
    footnote: String? = null,
) {
    val style = when (size) {
        ActuaHeroSize.Large -> AmountTypography.heroAmount
        ActuaHeroSize.Medium -> AmountTypography.mediumHeroAmount
    }.let { base -> heroAmountFontSize(amount.length, size)?.let { base.copy(fontSize = it) } ?: base }
    // A caller may supply a verbose description; a masked display must never announce its
    // original amount. Editors that intentionally show an entered amount remain usable.
    val spokenAmount = if (amount == HIDDEN_AMOUNT) {
        stringResource(R.string.g080_theme_amount_hidden)
    } else PrivacyText.mask(contentDescription)
    val amountScroll = rememberScrollState()
    // Keep the newest characters (and the editing cursor beside them) in view when the text is
    // still wider than the row at the smallest size.
    LaunchedEffect(amount, amountScroll.maxValue) { amountScroll.scrollTo(amountScroll.maxValue) }
    Column(
        modifier = modifier.fillMaxWidth().padding(top = Spacing.sm, bottom = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        caption?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = captionColor) }
        Row(
            modifier = Modifier
                .clip(MaterialTheme.shapes.large)
                .then(
                    if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
                        .heightIn(min = Sizes.minimumTouchTarget)
                    else Modifier,
                )
                .padding(horizontal = Spacing.lg, vertical = Spacing.xs)
                .semantics(mergeDescendants = true) { this.contentDescription = spokenAmount },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                amount, style = style, color = amountColor, maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false).horizontalScroll(amountScroll),
            )
            amountTrailing?.invoke()
        }
        supportingText?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        action?.invoke()
        footnote?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Font size for a hero amount of [length] characters (sign and currency included), or null to
 * keep the style's own size. Longer amounts, such as calculator expressions, step down so they fit.
 */
internal fun heroAmountFontSize(length: Int, size: ActuaHeroSize): TextUnit? = when (size) {
    ActuaHeroSize.Large -> when {
        length <= 11 -> null
        length <= 14 -> 32.sp
        length <= 18 -> 26.sp
        length <= 24 -> 22.sp
        else -> 18.sp
    }
    ActuaHeroSize.Medium -> when {
        length <= 11 -> null
        length <= 14 -> 26.sp
        length <= 18 -> 22.sp
        else -> 18.sp
    }
}

/** The form's main action, full width and pinned at the bottom (above the keyboard). */
@Composable
fun ActuaPrimaryActionBar(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.md)
            .heightIn(min = Sizes.primaryButtonHeight),
        shape = MaterialTheme.shapes.large,
    ) {
        icon?.let { Icon(it, contentDescription = null) }
        Text(text, modifier = Modifier.padding(start = if (icon != null) Spacing.sm else Spacing.none))
    }
}

/** A full-width tonal action inside a form, e.g. "Split into multiple categories". */
@Composable
fun ActuaSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = Sizes.secondaryButtonHeight),
        shape = MaterialTheme.shapes.large,
    ) {
        icon?.let { Icon(it, contentDescription = null) }
        Text(text, modifier = Modifier.padding(start = if (icon != null) Spacing.sm else Spacing.none))
    }
}

/**
 * Body of a bottom sheet: an [ActuaSheetTitle] followed by [ActuaSheetCard]s. It scrolls so long
 * lists and large font scales still fit; the sheet's own content insets keep it above the
 * navigation bar.
 */
@Composable
fun ActuaSheetContent(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        content = content,
    )
}

/** A card of sheet rows, inset to the screen gutter. */
@Composable
fun ActuaSheetCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    ActuaSectionCard(modifier, content = content)
}

/** A sheet action row with an optional [icon]; [destructive] actions use the error color. */
@Composable
fun ActuaSheetAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    destructive: Boolean = false,
    categoryEmoji: String? = null,
    reserveCategoryIconSlot: Boolean = false,
) {
    val color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.compactRowMinHeight)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null,
                tint = if (destructive) color else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(Spacing.lg))
        }
        CategoryIconLabel(
            label, categoryEmoji, reserveCategoryIconSlot,
            style = MaterialTheme.typography.bodyLarge, color = color,
        )
    }
}

/**
 * An on/off option inside a [DropdownMenu], shown with a trailing [Switch]. Shared by the
 * overflow menus so they all present toggles the same way. The item is exposed to
 * accessibility as a single switch whose state follows [checked]; [onCheckedChange] receives
 * the new value when the item is tapped.
 */
@Composable
fun ActuaSwitchMenuItem(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    /** Sits under an [ActuaExpandableMenuItem], indented like [ActuaMenuItem]. */
    indented: Boolean = false,
) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = icon?.let { { Icon(it, contentDescription = null) } },
        trailingIcon = { Switch(checked = checked, onCheckedChange = null) },
        onClick = { onCheckedChange(!checked) },
        contentPadding = if (indented) androidx.compose.foundation.layout.PaddingValues(start = com.azimulkabir.actua.ui.theme.Spacing.xl, end = com.azimulkabir.actua.ui.theme.Spacing.md)
            else androidx.compose.material3.MenuDefaults.DropdownMenuItemContentPadding,
        modifier = modifier.semantics(mergeDescendants = true) {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
    )
}
