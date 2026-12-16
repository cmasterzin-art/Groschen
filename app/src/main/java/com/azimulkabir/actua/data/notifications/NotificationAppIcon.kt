package com.azimulkabir.actua.data.notifications

import android.content.Context
import android.graphics.Bitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.azimulkabir.actua.data.preferences.AppIcons

/**
 * The launcher icon the user chose, as a notification large icon. The status-bar small icon has to
 * stay a fixed monochrome glyph, so this is what lets notifications follow an alternate app icon.
 * Null (the system's default) if the icon can't be resolved.
 */
internal fun Context.notificationLargeIcon(): Bitmap? = runCatching {
    val drawable = ContextCompat.getDrawable(this, AppIcons(this).current().iconRes) ?: return null
    val size = resources.getDimensionPixelSize(android.R.dimen.notification_large_icon_width)
    drawable.toBitmap(size, size)
}.getOrNull()
