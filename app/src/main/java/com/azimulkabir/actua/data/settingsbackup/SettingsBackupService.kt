package com.azimulkabir.actua.data.settingsbackup

import android.content.Context
import com.azimulkabir.actua.data.security.BudgetEncryptionKeyStore
import com.azimulkabir.actua.data.security.CredentialStore
import com.azimulkabir.actua.data.sync.LoadedEncryptionKey
import java.time.Instant

/** What a restore changed, for the confirmation and the result message. */
data class SettingsRestoreSummary(
    val preferenceFiles: Int,
    val settings: Int,
    val serverUrlRestored: Boolean,
    val loginRestored: Boolean,
    val backupHadLogin: Boolean,
)

/**
 * Reads and writes the allowlisted device settings (see [SettingsBackupPolicy]). Budget data is never touched.
 */
class SettingsBackupService(context: Context) {
    private val appContext = context.applicationContext
    private val credentials = CredentialStore(appContext)
    private val keyStore = BudgetEncryptionKeyStore(appContext)

    fun capture(includeLogin: Boolean, now: Instant = Instant.now()): SettingsSnapshot {
        val prefs = LinkedHashMap<String, Map<String, Any>>()
        for (file in SettingsBackupPolicy.included.keys) {
            val all = appContext.getSharedPreferences(file, Context.MODE_PRIVATE).all
            val values = all.filter { (key, value) -> value != null && SettingsBackupPolicy.isIncluded(file, key) }
                .mapValues { it.value!! }
            if (values.isNotEmpty()) prefs[file] = values
        }
        val login = if (includeLogin) {
            val token = credentials.token()
            if (token == null) null else LoginSnapshot(
                token = token,
                customHeaders = credentials.customHeaders,
                budgetKeys = keyStore.fileIds().mapNotNull { id ->
                    keyStore.load(id)?.let { BudgetKeyEntry(id, it.keyId, it.key) }
                },
            )
        } else {
            null
        }
        return SettingsSnapshot(
            createdAt = now.toString(),
            preferences = prefs,
            serverUrl = credentials.serverUrl,
            fallbackServerUrl = credentials.fallbackServerUrl,
            login = login,
        )
    }

    /** Settings that restoring [snapshot] would write, without changing anything. */
    fun preview(snapshot: SettingsSnapshot, restoreLogin: Boolean): SettingsRestoreSummary = SettingsRestoreSummary(
        preferenceFiles = snapshot.preferences.count { it.value.isNotEmpty() },
        settings = snapshot.preferences.values.sumOf { it.size },
        serverUrlRestored = snapshot.serverUrl.isNotBlank(),
        loginRestored = restoreLogin && snapshot.login != null,
        backupHadLogin = snapshot.login != null,
    )

    fun restore(snapshot: SettingsSnapshot, restoreLogin: Boolean): SettingsRestoreSummary {
        for ((file, values) in snapshot.preferences) {
            if (file !in SettingsBackupPolicy.included) continue
            val editor = appContext.getSharedPreferences(file, Context.MODE_PRIVATE).edit()
            for ((key, value) in values) {
                if (!SettingsBackupPolicy.isIncluded(file, key)) continue
                when (value) {
                    is String -> editor.putString(key, value)
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Float -> editor.putFloat(key, value)
                    is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                }
            }
            editor.apply()
        }
        val login = snapshot.login.takeIf { restoreLogin }
        val applyLogin = login != null && snapshot.serverUrl.isNotBlank()
        val applyAddressOnly = snapshot.serverUrl.isNotBlank() && !applyLogin && credentials.token() == null
        if (login != null && snapshot.serverUrl.isNotBlank()) {
            credentials.saveConnection(snapshot.serverUrl, login.token, snapshot.fallbackServerUrl)
            credentials.customHeaders = login.customHeaders
            login.budgetKeys.forEach { keyStore.store(it.fileId, LoadedEncryptionKey(it.keyId, it.key)) }
        } else if (applyAddressOnly) {
            // Only fills in the address for a fresh sign-in. A connected phone keeps its own server.
            credentials.updateServerUrls(snapshot.serverUrl, snapshot.fallbackServerUrl)
        }
        return preview(snapshot, restoreLogin).copy(serverUrlRestored = applyLogin || applyAddressOnly, loginRestored = applyLogin)
    }
}
