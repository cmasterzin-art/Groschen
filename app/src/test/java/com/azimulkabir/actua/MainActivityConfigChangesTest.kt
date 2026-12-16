package com.azimulkabir.actua

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The transaction form is held in memory, so the main activity handles theme, rotation, screen size and keyboard
 * changes itself instead of being recreated and losing what was typed (#2160).
 */
class MainActivityConfigChangesTest {
    @Test
    fun mainActivityIsNotRecreatedWhenTheThemeOrScreenChanges() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val start = manifest.indexOf("android:name=\".MainActivity\"")
        assertTrue("the main activity is declared", start >= 0)
        val handled = Regex("android:configChanges=\"([^\"]*)\"")
            .find(manifest.substring(start, manifest.indexOf(">", start)))?.groupValues?.get(1).orEmpty().split("|")
        listOf("uiMode", "orientation", "screenSize", "smallestScreenSize", "screenLayout", "keyboard", "keyboardHidden")
            .forEach { assertTrue("MainActivity handles $it", it in handled) }
    }
}
