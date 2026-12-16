package com.azimulkabir.actua.data.navigation

import java.net.URLDecoder

/**
 * The `groschen://` links that open a list from outside the app (Tasker, shortcuts, notifications):
 * `groschen://uncategorized` and `groschen://tag/<name>`. A link only navigates. It carries no token or amount,
 * and anything else (other hosts, extra path, malformed text) is ignored so it can never reach data.
 */
object DeepLink {
    const val ACTION = "com.azimulkabir.actua.action.DEEP_LINK"

    private const val SCHEME = "groschen"
    private const val UNCATEGORIZED = "uncategorized"
    private const val TAG = "tag"

    sealed interface Target {
        data object Uncategorized : Target
        data class Tag(val name: String) : Target
    }

    /** Parses the raw link text, or returns null for anything that is not one of the routes above. */
    fun parse(link: String?): Target? {
        val text = link?.trim().orEmpty()
        if (!text.startsWith("$SCHEME://", ignoreCase = true)) return null
        // Kept as text rather than a Uri: a hand-typed `groschen://tag/#holiday` puts the tag in the URI fragment.
        val rest = text.substring(SCHEME.length + 3)
        val host = rest.takeWhile { it != '/' && it != '?' }
        val path = rest.substring(host.length).substringBefore('?').trim('/')
        return when (host.lowercase()) {
            UNCATEGORIZED -> if (path.isEmpty()) Target.Uncategorized else null
            TAG -> tagName(path)?.let(Target::Tag)
            else -> null
        }
    }

    /** The tag name from the path: percent-decoded, one leading `#` dropped (`%23holiday` and `holiday` match). */
    private fun tagName(path: String): String? {
        if (path.isEmpty() || '/' in path) return null
        val decoded = runCatching { URLDecoder.decode(path.replace("+", "%2B"), "UTF-8") }.getOrNull() ?: return null
        val name = decoded.trim().removePrefix("#")
        return name.takeIf { it.isNotEmpty() && name.none { c -> c == '#' || c == '/' || c.isWhitespace() } }
    }

    /** The stored tag a link's [name] refers to: an exact match first, otherwise the first case-insensitive one. */
    fun resolveTag(name: String, storedTags: List<String>): String? =
        storedTags.firstOrNull { it == name } ?: storedTags.firstOrNull { it.equals(name, ignoreCase = true) }
}
