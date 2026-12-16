package com.azimulkabir.actua.ui.components

import com.azimulkabir.actua.ui.theme.layoutAwareShape
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.azimulkabir.actua.data.preferences.EMOJI_ICON_SOURCE
import com.azimulkabir.actua.data.preferences.LUCIDE_ICON_SOURCE
import com.azimulkabir.actua.data.preferences.lucideIconName
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.preferences.CategoryIcon
import com.azimulkabir.actua.data.preferences.isCategoryEmoji
import com.azimulkabir.actua.ui.theme.Spacing

internal class CategoryIconEditor(
    val emojis: Map<String, String>,
    val set: (categoryId: String, key: String?) -> Unit,
    val showIcons: Boolean = false,
    val isSupporter: Boolean = false,
    val openSupport: () -> Unit = {},
)

internal val LocalCategoryIconEditor = compositionLocalOf<CategoryIconEditor?> { null }

@Composable
internal fun EditCategoryIconSheet(categoryId: String, onDismiss: () -> Unit) {
    val editor = LocalCategoryIconEditor.current ?: return
    EmojiIconPicker(
        currentEmoji = editor.emojis[categoryId],
        onDismiss = onDismiss,
        onSelect = { key ->
            editor.set(categoryId, key)
            onDismiss()
        },
        isSupporter = editor.isSupporter,
        onOpenSupport = { onDismiss(); editor.openSupport() },
    )
}

private val curatedEmoji = listOf(
    "🏦", "💵", "💳", "💰", "🪙", "👛", "💸", "🧾", "📈", "📉",
    "💼", "🏧", "💶", "💷", "💴", "💱",
    "🍕", "🍎", "☕", "🍔", "🛒", "🏠", "🚗", "🚌", "🚲", "✈️",
    "⛽", "💡", "💧", "📱", "💻", "🎮", "🎬", "🎵", "📚", "🎓",
    "👕", "👟", "💊", "🏥", "🐶", "🐱", "🎁", "🎉", "🛠️", "🛡️",
    "🏨", "🧳", "🅿️", "🧺", "🏋️", "🌱", "👶", "🐾", "🏖️", "🍽️",
)

private enum class IconPickerTab { Emoji, Lucide, None }

/**
 * The device-local icon picker: an emoji, a bundled Lucide icon, or none. Everyone can browse the
 * Lucide tab; only a supporter can choose from it, and a tap from anyone else calls [onOpenSupport].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EmojiIconPicker(
    currentEmoji: String?,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
    @StringRes title: Int = R.string.category_icon,
    @StringRes resetTab: Int = R.string.category_icon_none,
    @StringRes resetAction: Int = R.string.category_icon_remove,
    isSupporter: Boolean = false,
    onOpenSupport: () -> Unit = {},
) {
    val currentLucide = lucideIconName(currentEmoji)
    var tab by rememberSaveable { mutableStateOf(if (currentLucide != null) IconPickerTab.Lucide else IconPickerTab.Emoji) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = Spacing.lg)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
            PrimaryTabRow(selectedTabIndex = tab.ordinal) {
                Tab(selected = tab == IconPickerTab.Emoji, onClick = { tab = IconPickerTab.Emoji }, text = { Text(stringResource(R.string.category_icon_emoji)) })
                Tab(selected = tab == IconPickerTab.Lucide, onClick = { tab = IconPickerTab.Lucide }, text = { Text(stringResource(R.string.category_icon_lucide)) })
                Tab(selected = tab == IconPickerTab.None, onClick = { tab = IconPickerTab.None }, text = { Text(stringResource(resetTab)) })
            }
            when (tab) {
                IconPickerTab.Emoji -> EmojiTab(currentEmoji.takeIf { currentLucide == null }, onSelect)
                IconPickerTab.Lucide -> LucideTab(currentLucide, isSupporter, onSelect, onOpenSupport)
                IconPickerTab.None -> TextButton(onClick = { onSelect(null) }) { Text(stringResource(resetAction)) }
            }
        }
    }
}

@Composable
private fun EmojiTab(currentEmoji: String?, onSelect: (String?) -> Unit) {
    var input by rememberSaveable(currentEmoji) { mutableStateOf(currentEmoji.orEmpty()) }
    val valid = remember(input) { isCategoryEmoji(input) }
    val invalid = input.isNotEmpty() && !valid
    Column(Modifier.imePadding().verticalScroll(rememberScrollState())) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.md),
            singleLine = true,
            isError = invalid,
            label = { Text(stringResource(R.string.category_icon_enter_emoji)) },
            supportingText = if (invalid) {
                { Text(stringResource(R.string.category_icon_invalid_emoji)) }
            } else null,
        )
        TextButton(enabled = valid, onClick = { onSelect(CategoryIcon(EMOJI_ICON_SOURCE, input).toString()) }) {
            Text(stringResource(R.string.category_icon_use_emoji))
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = (maxWidth / 52.dp).toInt().coerceIn(1, 6)
            Column {
                curatedEmoji.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { emoji ->
                            TextButton(
                                onClick = { onSelect(CategoryIcon(EMOJI_ICON_SOURCE, emoji).toString()) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) { Text(emoji, style = MaterialTheme.typography.titleLarge) }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

internal const val LUCIDE_PICKER_GRID_TAG = "lucide-picker-grid"

@Composable
private fun LucideTab(current: String?, isSupporter: Boolean, onSelect: (String?) -> Unit, onOpenSupport: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val icons = remember(query) { filterLucideIcons(lucideIcons, query) { it.name to it.keywords } }
    val lockedLabel = stringResource(R.string.settings_supporter_extras_marker)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(52.dp),
        modifier = Modifier.fillMaxWidth().imePadding().testTag(LUCIDE_PICKER_GRID_TAG),
        contentPadding = PaddingValues(bottom = Spacing.lg),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                if (!isSupporter) {
                    Row(Modifier.padding(top = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            lockedLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(Spacing.sm))
                        Text(
                            stringResource(R.string.category_icon_lucide_locked),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.md),
                    singleLine = true,
                    label = { Text(stringResource(R.string.category_icon_search)) },
                )
                if (icons.isEmpty()) Text(
                    stringResource(R.string.category_icon_no_results),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(icons, key = { it.name }) { icon ->
            val selected = icon.name == current
            val description = if (isSupporter) icon.name else "${icon.name}, $lockedLabel"
            Box(
                Modifier
                    .heightIn(min = 52.dp)
                    .clip(layoutAwareShape(12.dp))
                    .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                    .clickable(role = Role.Button) {
                        if (isSupporter) onSelect(CategoryIcon(LUCIDE_ICON_SOURCE, icon.name).toString()) else onOpenSupport()
                    }
                    .semantics { contentDescription = description; this.selected = selected },
                contentAlignment = Alignment.Center,
            ) {
                LucideIconGlyph(
                    icon, 26.dp,
                    tint = if (isSupporter) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
