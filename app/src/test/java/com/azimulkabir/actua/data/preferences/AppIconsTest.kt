package com.azimulkabir.actua.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIconsTest {

    private class FakeComponents(initial: AppIcon = AppIcon.Default) : AppIconComponents {
        val enabled = AppIcon.entries.associateWith { it == initial }.toMutableMap()
        val changes = mutableListOf<Pair<AppIcon, Boolean>>()
        override var pending: AppIcon? = null

        override fun isEnabled(icon: AppIcon) = enabled.getValue(icon)

        override fun setEnabled(icon: AppIcon, enabled: Boolean) {
            this.enabled[icon] = enabled
            changes += icon to enabled
        }
    }

    @Test
    fun theDefaultAliasIsCurrentUntilAnotherIsChosen() {
        assertEquals(AppIcon.Default, AppIcons(FakeComponents()).current())
    }

    @Test
    fun choosingAnIconChangesNothingUntilItIsApplied() {
        val components = FakeComponents()
        val icons = AppIcons(components)

        icons.choose(AppIcon.Dark)

        assertTrue(components.changes.isEmpty())
        assertEquals(AppIcon.Dark, icons.current())
        assertTrue(icons.hasPending)
    }

    @Test
    fun applyingEnablesTheNewAliasBeforeDisablingTheOldOne() {
        val components = FakeComponents()
        val icons = AppIcons(components)
        icons.choose(AppIcon.Dark)

        icons.applyPending()

        assertEquals(listOf(AppIcon.Dark to true, AppIcon.Default to false), components.changes)
        assertEquals(AppIcon.Dark, icons.current())
        assertEquals(1, components.enabled.values.count { it })
        assertFalse(icons.hasPending)
    }

    @Test
    fun choosingTheEnabledIconAgainCancelsAPendingChoice() {
        val components = FakeComponents(AppIcon.Mono)
        val icons = AppIcons(components)
        icons.choose(AppIcon.Light)

        icons.choose(AppIcon.Mono)
        icons.applyPending()

        assertNull(components.pending)
        assertTrue(components.changes.isEmpty())
        assertEquals(AppIcon.Mono, icons.current())
    }

    @Test
    fun applyingWithNothingPendingChangesNothing() {
        val components = FakeComponents(AppIcon.Light)
        AppIcons(components).applyPending()
        assertTrue(components.changes.isEmpty())
    }

    @Test
    fun choosingTheDefaultRestoresItOnceApplied() {
        val components = FakeComponents(AppIcon.Light)
        val icons = AppIcons(components)

        icons.choose(AppIcon.Default)
        assertEquals(AppIcon.Default, icons.current())
        icons.applyPending()

        assertEquals(listOf(AppIcon.Default to true, AppIcon.Light to false), components.changes)
    }

    @Test
    fun everyIconColourHasAClassicVariant() {
        val cutout = AppIcon.entries.filter { !it.classic }
        val classic = AppIcon.entries.filter { it.classic }
        assertEquals(cutout.map { it.labelRes }.toSet() - AppIcon.Default.labelRes + AppIcon.Classic.labelRes, classic.map { it.labelRes }.toSet())
    }

    @Test
    fun theToolbarGlyphFollowsTheIconFamily() {
        AppIcon.entries.forEach { icon ->
            val expected = if (icon.classic) com.azimulkabir.actua.R.drawable.actua_launcher_classic_monochrome
                else com.azimulkabir.actua.R.drawable.actua_launcher_monochrome
            assertEquals(icon.name, expected, icon.monochromeRes)
        }
    }

    @Test
    fun everyIconHasAMatchingLauncherAliasInTheManifest() {
        for (flavor in listOf("main")) {
            val manifest = listOf(java.io.File("src/$flavor/AndroidManifest.xml"), java.io.File("app/src/$flavor/AndroidManifest.xml"))
                .first { it.exists() }.readText()
            val aliases = Regex("""<activity-alias\b[^>]*?android:name="\.(Launcher\w+)"[^>]*?android:icon="@mipmap/(\w+)"""")
                .findAll(manifest).associate { it.groupValues[1] to it.groupValues[2] }
            assertEquals("$flavor aliases", AppIcon.entries.map { it.aliasName }.toSet(), aliases.keys)
            for (icon in AppIcon.entries) {
                val mipmap = aliases.getValue(icon.aliasName)
                val adaptive = listOf(java.io.File("src/main/res/mipmap-anydpi/$mipmap.xml"), java.io.File("app/src/main/res/mipmap-anydpi/$mipmap.xml"))
                    .first { it.exists() }.readText()
                assertTrue("$flavor ${icon.name} has a themed icon layer", "<monochrome" in adaptive)
            }
        }
    }

    @Test
    fun everyIconIsSelectableWithoutSupport() {
        val chosen = AppIcon.entries.filter { it != AppIcon.Default }
        chosen.forEach { icon ->
            val components = FakeComponents(AppIcon.Default)
            val icons = AppIcons(components)
            icons.choose(icon)
            icons.applyPending()
            assertEquals(icon, icons.current())
        }
        assertTrue(Class.forName("com.azimulkabir.actua.data.preferences.AppIconKt").declaredMethods.none { it.name == "lockedFor" || it.name == "shownFor" })
    }
}
