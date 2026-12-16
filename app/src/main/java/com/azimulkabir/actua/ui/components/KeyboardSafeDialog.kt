package com.azimulkabir.actua.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties
import com.azimulkabir.actua.ui.theme.Spacing

/**
 * For a tall dialog with a text field. The platform's dialog window does not shrink for the keyboard, which
 * then covers the buttons. Pass both to the dialog: the window draws edge to edge and the modifier keeps the
 * content clear of the keyboard and system bars, so the scrolling body gives up the height instead.
 */
internal val KeyboardSafeDialogProperties = DialogProperties(decorFitsSystemWindows = false)

internal fun Modifier.keyboardSafeDialog(): Modifier = safeDrawingPadding().padding(vertical = Spacing.md)
