package com.azimulkabir.actua.data.preferences

internal data class CategoryIcon(val source: String, val value: String) {
    override fun toString(): String = "$source:$value"

    companion object {
        fun parse(key: String): CategoryIcon? {
            val separator = key.indexOf(':')
            if (separator <= 0 || separator == key.lastIndex) return null
            val source = key.substring(0, separator)
            val value = key.substring(separator + 1)
            if (source.isBlank() || value.isBlank()) return null
            return CategoryIcon(source, value)
        }
    }
}

internal fun reservesCategoryIconSlot(icons: Map<String, String>, visibleIds: Sequence<String?>): Boolean =
    icons.isNotEmpty() && visibleIds.any { it in icons }

internal const val EMOJI_ICON_SOURCE = "emoji"
internal const val LUCIDE_ICON_SOURCE = "lucide"
private const val LUCIDE_TOKEN_PREFIX = "$LUCIDE_ICON_SOURCE:"

/**
 * What a stored icon key shows on this device: the emoji itself, `lucide:<name>` for a bundled Lucide
 * icon, or null for nothing. Lucide icons are a Supporter extra, so they show only while [isSupporter];
 * a lapsed supporter's stored choice is kept and shows again once the status returns.
 */
internal fun displayedIconToken(key: String?, isSupporter: Boolean, lucideNames: Set<String>): String? {
    val icon = key?.let(CategoryIcon::parse) ?: return null
    return when (icon.source) {
        EMOJI_ICON_SOURCE -> icon.value
        LUCIDE_ICON_SOURCE -> icon.takeIf { isSupporter && it.value in lucideNames }?.toString()
        else -> null
    }
}

/** The Lucide icon name in a displayed icon token, or null when the token is an emoji. */
internal fun lucideIconName(token: String?): String? =
    token?.takeIf { it.startsWith(LUCIDE_TOKEN_PREFIX) }?.substring(LUCIDE_TOKEN_PREFIX.length)
