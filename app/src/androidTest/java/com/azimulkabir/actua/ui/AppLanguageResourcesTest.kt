package com.azimulkabir.actua.ui

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppLanguageResourcesTest {
    @Test
    fun canadianEnglishUsesRegionalWordingAndInheritsCommonStrings() {
        val canadian = contextFor("en-CA")
        val american = contextFor("en-US")
        val english = contextFor("en")

        assertEquals("Accent colour", canadian.getString(R.string.settings_accent_color))
        assertEquals("Accent color", american.getString(R.string.settings_accent_color))
        assertEquals("Accent color", english.getString(R.string.settings_accent_color))
        assertEquals("Everyday Chequing", canadian.getString(R.string.demo_account_checking))
        assertEquals("Everyday Checking", american.getString(R.string.demo_account_checking))
        assertEquals("Chequing", canadian.getString(R.string.widget_sample_account_1))
        assertEquals("English (Canada)", canadian.getString(R.string.settings_language_english_canada))
        assertEquals("Visa payment due tomorrow", canadian.getString(R.string.credit_card_notification_title, "Visa", "tomorrow"))
        assertEquals("Anglais (Canada)", contextFor("fr-CA").getString(R.string.settings_language_english_canada))
    }

    private fun contextFor(languageTags: String): Context {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = Configuration(context.resources.configuration).apply {
            setLocales(LocaleList.forLanguageTags(languageTags))
        }
        return context.createConfigurationContext(configuration)
    }
}
