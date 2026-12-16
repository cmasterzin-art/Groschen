package com.azimulkabir.actua.data.bank.pluggy

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The user's own Pluggy (Meu Pluggy) credentials. [toString] never shows the secret. */
data class PluggyCredentials(
    val clientId: String,
    val clientSecret: String,
    val itemIds: List<String>,
) {
    override fun toString(): String = "PluggyCredentials(clientId=$clientId, clientSecret=***, itemIds=$itemIds)"
}

/**
 * Keeps the Pluggy credentials on this device only, encrypted with an Android Keystore key.
 * The preference file is excluded from Android backup, device transfer and the settings backup.
 */
class PluggyCredentialStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val configured: Boolean
        get() = load() != null

    fun save(clientId: String, clientSecret: String, itemIds: List<String>) {
        val json = JSONObject()
            .put("clientId", clientId.trim())
            .put("clientSecret", clientSecret.trim())
            .put("itemIds", JSONArray(itemIds))
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, wrappingKey()) }
        val encrypted = cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))
        preferences.edit()
            .putString("payload", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .commit()
    }

    fun load(): PluggyCredentials? = runCatching {
        val payload = preferences.getString("payload", null) ?: return null
        val iv = preferences.getString("iv", null) ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, wrappingKey(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        }
        val json = JSONObject(String(cipher.doFinal(Base64.decode(payload, Base64.NO_WRAP)), Charsets.UTF_8))
        val ids = json.optJSONArray("itemIds") ?: JSONArray()
        PluggyCredentials(
            clientId = json.getString("clientId"),
            clientSecret = json.getString("clientSecret"),
            itemIds = (0 until ids.length()).map(ids::getString),
        ).takeIf { it.clientId.isNotBlank() && it.clientSecret.isNotBlank() }
    }.getOrNull()

    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun wrappingKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
            generateKey()
        }
    }

    companion object {
        const val PREFS_NAME = "groschen_pluggy"
        private const val KEY_ALIAS = "groschen_pluggy_secret"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
