package com.azimulkabir.actua.data.bank.pluggy

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The user's own Pluggy credentials. Do not expose even identifiers in logs, reports or diagnostics. */
data class PluggyCredentials(
    val clientId: String,
    val clientSecret: String,
    val itemIds: List<String>,
) {
    override fun toString(): String = "PluggyCredentials(redacted, itemCount=${itemIds.size})"
}

enum class PluggyProfileConflict { DUPLICATE_CLIENT_ID, DUPLICATE_ITEM_ID, UNREADABLE_OTHER_PROFILE }

/** Fixed codes allow safe, localized UI feedback without echoing credentials or Item IDs. */
class PluggyProfileConflictException(val reason: PluggyProfileConflict) : IllegalArgumentException(
    when (reason) {
        PluggyProfileConflict.DUPLICATE_CLIENT_ID -> "Este Client ID já está no outro perfil. Adicione os Item IDs nele."
        PluggyProfileConflict.DUPLICATE_ITEM_ID -> "Um dos Item IDs já está no outro perfil."
        PluggyProfileConflict.UNREADABLE_OTHER_PROFILE -> "O outro perfil está ilegível. Confira ou remova esse perfil antes de continuar."
    },
)

/**
 * Two independent, device-only Pluggy applications. Slot 1 uses the original 0.6.0 payload, IV
 * and keystore alias in place, so updating does not require retyping credentials or relinking.
 * Neither record is included in Android backup, device transfer or Groschen settings exports.
 */
class PluggyCredentialStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Treat an unreadable local record as present. A lost keystore key must not switch this device
    // to the server-backed provider behind the user's back.
    val configured: Boolean
        get() = synchronized(LOCK) { PluggyProfileSlot.entries.any(::present) }

    val configuredSlots: Set<PluggyProfileSlot>
        get() = synchronized(LOCK) { PluggyProfileSlot.entries.filterTo(linkedSetOf(), ::present) }

    // Immutable baseline of the *pre-upgrade* primary. Never assign an old raw link to the
    // first new credentials supplied after upgrading, even if another budget is opened later.
    internal fun legacyPrimary(): String = synchronized(LOCK) {
        preferences.getString(LEGACY_ORIGIN, null) ?: if (!present(PluggyProfileSlot.PRIMARY))
            PluggyOrigins.NO_OLD_PRIMARY else readRecord(PluggyProfileSlot.PRIMARY)?.let {
                PluggyProfileIds.applicationTag(it.clientId)
            } ?: PluggyOrigins.UNKNOWN
    }

    private fun rememberLegacyPrimary() {
        if (!preferences.contains(LEGACY_ORIGIN)) check(preferences.edit().putString(LEGACY_ORIGIN, legacyPrimary()).commit()) {
            "Não foi possível preservar a origem dos vínculos Pluggy."
        }
    }

    private fun payload(slot: PluggyProfileSlot) = if (slot == PluggyProfileSlot.PRIMARY) "payload" else "payload_secondary"
    private fun iv(slot: PluggyProfileSlot) = if (slot == PluggyProfileSlot.PRIMARY) "iv" else "iv_secondary"
    private fun present(slot: PluggyProfileSlot) = preferences.contains(payload(slot)) || preferences.contains(iv(slot))

    fun save(clientId: String, clientSecret: String, itemIds: List<String>, slot: PluggyProfileSlot = PluggyProfileSlot.PRIMARY) {
        val id = clientId.trim()
        val secret = clientSecret.trim()
        val items = itemIds.map(String::trim).filter(String::isNotEmpty).distinctBy { it.lowercase(Locale.ROOT) }
        require(id.isNotEmpty() && secret.isNotEmpty() && items.isNotEmpty()) { "Informe Client ID, Client Secret e pelo menos um Item ID." }
        synchronized(LOCK) {
            val otherSlot = if (slot == PluggyProfileSlot.PRIMARY) PluggyProfileSlot.SECONDARY else PluggyProfileSlot.PRIMARY
            if (present(otherSlot)) {
                val other = readRecord(otherSlot)
                    ?: throw PluggyProfileConflictException(PluggyProfileConflict.UNREADABLE_OTHER_PROFILE)
                if (id.equals(other.clientId.trim(), ignoreCase = true)) {
                    throw PluggyProfileConflictException(PluggyProfileConflict.DUPLICATE_CLIENT_ID)
                }
                val otherItems = other.itemIds.mapTo(hashSetOf()) { it.trim().lowercase(Locale.ROOT) }
                if (items.any { it.lowercase(Locale.ROOT) in otherItems }) {
                    throw PluggyProfileConflictException(PluggyProfileConflict.DUPLICATE_ITEM_ID)
                }
            }
            rememberLegacyPrimary()
            val json = JSONObject().put("clientId", id).put("clientSecret", secret).put("itemIds", JSONArray(items))
            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, wrappingKey(create = true))
                bindSecondary(this, slot)
            }
            val encrypted = cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))
            check(preferences.edit()
                .putString(payload(slot), Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(iv(slot), Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .commit()) { "Não foi possível salvar o perfil Pluggy." }
        }
    }

    fun load(slot: PluggyProfileSlot = PluggyProfileSlot.PRIMARY): PluggyCredentials? = synchronized(LOCK) { readRecord(slot) }

    fun loadProfiles(): Map<PluggyProfileSlot, PluggyCredentials> = synchronized(LOCK) {
        buildMap { for (slot in PluggyProfileSlot.entries) readRecord(slot)?.let { put(slot, it) } }
    }

    private fun readRecord(slot: PluggyProfileSlot): PluggyCredentials? {
        if (!present(slot)) return null
        return try {
            val payload = preferences.getString(payload(slot), null) ?: return null
            val iv = preferences.getString(iv(slot), null) ?: return null
            val key = wrappingKey(create = false) ?: return null
            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
                bindSecondary(this, slot)
            }
            val json = JSONObject(String(cipher.doFinal(Base64.decode(payload, Base64.NO_WRAP)), Charsets.UTF_8))
            val ids = json.optJSONArray("itemIds") ?: return null
            val creds = PluggyCredentials(
                clientId = json.getString("clientId"),
                clientSecret = json.getString("clientSecret"),
                itemIds = (0 until ids.length()).map { ids.getString(it).trim() }.filter(String::isNotEmpty).distinct(),
            )
            creds.takeIf { it.clientId.isNotBlank() && it.clientSecret.isNotBlank() && it.itemIds.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    fun clear(slot: PluggyProfileSlot) {
        synchronized(LOCK) {
            rememberLegacyPrimary()
            check(preferences.edit().remove(payload(slot)).remove(iv(slot)).commit()) { "Não foi possível remover o perfil Pluggy." }
        }
    }

    /** Explicit device-wide teardown; ordinary settings use [clear] with the slot. */
    fun clear() {
        synchronized(LOCK) { check(preferences.edit().clear().commit()) { "Não foi possível remover os perfis Pluggy." } }
    }

    private fun bindSecondary(cipher: Cipher, slot: PluggyProfileSlot) {
        // A primary 0.6.0 record has no associated data; keep that format indefinitely.
        if (slot == PluggyProfileSlot.SECONDARY) cipher.updateAAD(SECONDARY_AAD)
    }

    private fun wrappingKey(create: Boolean): SecretKey? {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        if (!create) return null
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
        private const val LEGACY_ORIGIN = "legacy_primary_origin_v1"
        private const val KEY_ALIAS = "groschen_pluggy_secret"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private val LOCK = Any()
        private val SECONDARY_AAD = "groschen_pluggy:secondary:v1".toByteArray(Charsets.UTF_8)
    }
}
