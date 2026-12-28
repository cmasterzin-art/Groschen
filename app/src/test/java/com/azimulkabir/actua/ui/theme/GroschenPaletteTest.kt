package com.azimulkabir.actua.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class GroschenPaletteTest {
    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double {
            val v = value.toDouble()
            return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    private fun contrast(a: Color, b: Color): Double {
        val (light, dark) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (light + 0.05) / (dark + 0.05)
    }

    @Test fun defaultIsGroschen() {
        assertEquals(AccentPalette.Groschen, AccentPalette.fromName(null))
        assertEquals(AccentPalette.Groschen, AccentPalette.fromName("Chartreuse"))
        assertEquals(AccentPalette.Violet, AccentPalette.fromName("Violet"))
    }

    @Test fun groschenSeedsAreTheDesignedOnes() {
        val light = AccentPalette.Groschen.colorScheme(darkTheme = false)
        assertEquals(Color(0xFF1E6B50), light.primary)
        assertEquals(Color(0xFF9A4F24), light.tertiary)
        val dark = AccentPalette.Groschen.colorScheme(darkTheme = true)
        assertEquals(Color(0xFF8FD5B4), dark.primary)
        assertEquals(Color(0xFFFFB68E), dark.tertiary)
    }

    @Test fun contrastAA() {
        for (dark in listOf(false, true)) {
            val s = AccentPalette.Groschen.colorScheme(dark)
            mapOf(
                "primary" to (s.onPrimary to s.primary),
                "primaryContainer" to (s.onPrimaryContainer to s.primaryContainer),
                "secondary" to (s.onSecondary to s.secondary),
                "secondaryContainer" to (s.onSecondaryContainer to s.secondaryContainer),
                "tertiary" to (s.onTertiary to s.tertiary),
                "tertiaryContainer" to (s.onTertiaryContainer to s.tertiaryContainer),
                "surface" to (s.onSurface to s.surface),
                "background" to (s.onBackground to s.background),
                "error" to (s.onError to s.error),
                "surfaceVariant" to (s.onSurfaceVariant to s.surfaceVariant),
                "surfaceContainerHighest" to (s.onSurfaceVariant to s.surfaceContainerHighest),
            ).forEach { (role, pair) ->
                val ratio = contrast(pair.first, pair.second)
                assertTrue("${if (dark) "dark" else "light"} $role is $ratio:1", ratio >= 4.5)
            }
        }
    }

    @Test fun dueDateInkRemainsReadableOnPagesAndCardsAcrossPresets() {
        val palettes = AccentPalette.entries.map { it to null } +
            listOf(0xFFFAF0A0.toInt(), 0xFF40105A.toInt(), 0xFF101010.toInt()).map { AccentPalette.Custom to it }
        for ((palette, custom) in palettes) for (dark in listOf(false, true)) {
            val s = palette.colorScheme(dark, custom)
            val ink = if (dark) WarningAmberDark else WarningAmberLight
            for (surface in listOf(s.background, s.surfaceContainerLow, s.surfaceContainer, s.surfaceContainerHigh, s.surfaceContainerHighest)) {
                assertTrue("$palette $dark: due text must be readable", contrast(ink, surface) >= 4.5)
                assertTrue("$palette $dark: section titles must be readable", contrast(s.onSurfaceVariant, surface) >= 4.5)
            }
        }
    }

    @Test fun moneyDigitsAreTabular() {
        listOf(
            Typography.bodyLarge, Typography.bodyMedium, Typography.bodySmall, Typography.titleLarge,
            Typography.titleMedium, Typography.headlineMedium, Typography.headlineSmall, Typography.labelLarge,
        ).forEach { assertEquals("tnum", it.fontFeatureSettings) }
    }
}
