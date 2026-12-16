package com.azimulkabir.actua.data.preferences

import android.content.Context

/**
 * The last exchange rate the user entered for each foreign currency, the last currency used, and whether
 * foreign entry is on, so a traveler sets the rate once per trip (issue #1377). Device-local and never synced: rates are kept
 * as the plain decimal text the user typed, keyed by three-letter currency code.
 */
class ForeignRatePreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** The currency of the last conversion, or null before the first one. */
    val lastCurrency: String? get() = preferences.getString(LAST_CURRENCY, null)

    /** Whether new transactions start with foreign entry on, until the user turns it off. */
    var active: Boolean
        get() = preferences.getBoolean(ACTIVE, false)
        set(value) {
            preferences.edit().putBoolean(ACTIVE, value).apply()
        }

    /** The rate last used for [currency], as typed, or null when there is none. */
    fun rate(currency: String): String? = preferences.getString(RATE_PREFIX + currency, null)

    /** Remembers [rate] for [currency] and makes [currency] the one the next conversion starts with. */
    fun remember(currency: String, rate: String) {
        preferences.edit().putString(RATE_PREFIX + currency, rate).putString(LAST_CURRENCY, currency).apply()
    }

    companion object {
        internal const val PREFERENCES_NAME = "foreign_rate_preferences"
        private const val LAST_CURRENCY = "last_currency"
        private const val ACTIVE = "active"
        private const val RATE_PREFIX = "rate_"
    }
}
