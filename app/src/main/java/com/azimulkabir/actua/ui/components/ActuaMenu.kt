package com.azimulkabir.actua.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.ui.theme.Spacing

/**
 * A toolbar dropdown in the style of the Budget menu: a raised colour, an outline and a shadow so it
 * stands apart from the list behind it. Shared by the Budget and Accounts menus.
 */
@Composable
internal fun ActuaRaisedDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        content = content,
    )
}

/** A row that folds a group of items away; announced as expandable, with its state, by TalkBack. */
@Composable
internal fun ActuaExpandableMenuItem(label: String, icon: ImageVector, expanded: Boolean, onToggle: () -> Unit) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "menuSectionChevron")
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = { Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.rotate(rotation)) },
        onClick = onToggle,
        modifier = Modifier.semantics {
            if (expanded) collapse { onToggle(); true } else expand { onToggle(); true }
        },
    )
}

/** A menu row with a leading icon; [indented] rows sit under an [ActuaExpandableMenuItem]. */
@Composable
internal fun ActuaMenuItem(label: String, icon: ImageVector, indented: Boolean = false, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        onClick = onClick,
        contentPadding = if (indented) PaddingValues(start = Spacing.xl, end = Spacing.md) else MenuDefaults.DropdownMenuItemContentPadding,
    )
}
