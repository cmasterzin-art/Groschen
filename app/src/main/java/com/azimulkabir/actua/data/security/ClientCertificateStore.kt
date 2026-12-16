package com.azimulkabir.actua.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.KeyChain
import android.util.Base64
import com.azimulkabir.actua.data.network.ClientCertificateInfo
import com.azimulkabir.actua.data.network.ClientCertificateException
import com.azimulkabir.actua.data.network.ClientCertificateProblem
import com.azimulkabir.actua.data.network.ClientIdentity
import com.azimulkabir.actua.data.network.SystemKeyManager
import com.azimulkabir.actua.data.network.SystemKeySource
import com.azimulkabir.actua.data.network.loadClientIdentity
import org.json.JSONObject
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.CertificateExpiredException
import java.security.cert.CertificateNotYetValidException
import java.security.cert.X509Certificate
import java.util.Date
import javax.net.ssl.KeyManager
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The client certificate for servers that require mutual TLS: either a PKCS#12 file the user imported
 * (the archive and its password are encrypted with an Android Keystore AES key) or one chosen from the
 * Android system keystore (only its alias and display details are kept). Both are kept out of settings
 * backups. Importing validates the certificate first, so a failed import stores nothing.
 */
class ClientCertificateStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    val isInstalled: Boolean get() = preferences.contains(PAYLOAD) || preferences.contains(SYSTEM_ALIAS)

    /** True when the certificate lives in the Android system keystore and only its alias is kept here. */
    val isSystemKeystore: Boolean get() = preferences.contains(SYSTEM_ALIAS)

    /** Describes the stored certificate, or null when none is stored or it can no longer be read. */
    fun info(): ClientCertificateInfo? {
        if (isSystemKeystore) {
            val subject = preferences.getString(SYSTEM_SUBJECT, null) ?: return null
            return ClientCertificateInfo(
                subject = subject,
                issuer = preferences.getString(SYSTEM_ISSUER, "").orEmpty(),
                validUntil = Date(preferences.getLong(SYSTEM_VALID_UNTIL, 0L)),
            )
        }
        return identity()?.info
    }

    /**
     * Uses the certificate the user picked from the Android system keystore ([alias] from
     * `KeyChain.choosePrivateKeyAlias`). Only the alias and display details are kept; the private
     * key stays in the system keystore. Blocking: call off the main thread.
     */
    fun useSystemCertificate(alias: String): ClientCertificateInfo {
        val chain = runCatching { SystemKeychain.certificateChain(appContext, alias) }.getOrNull()
        val certificate = chain?.firstOrNull() ?: throw ClientCertificateException(ClientCertificateProblem.NoPrivateKey)
        if (runCatching { SystemKeychain.privateKey(appContext, alias) }.getOrNull() == null) {
            throw ClientCertificateException(ClientCertificateProblem.NoPrivateKey)
        }
        try {
            certificate.checkValidity()
        } catch (failure: CertificateExpiredException) {
            throw ClientCertificateException(ClientCertificateProblem.Expired, failure)
        } catch (failure: CertificateNotYetValidException) {
            throw ClientCertificateException(ClientCertificateProblem.NotYetValid, failure)
        }
        val info = ClientCertificateInfo(
            subject = certificate.subjectX500Principal.name,
            issuer = certificate.issuerX500Principal.name,
            validUntil = certificate.notAfter,
        )
        preferences.edit().clear()
            .putString(SYSTEM_ALIAS, alias)
            .putString(SYSTEM_SUBJECT, info.subject)
            .putString(SYSTEM_ISSUER, info.issuer)
            .putLong(SYSTEM_VALID_UNTIL, info.validUntil.time)
            .apply()
        cached = null
        return info
    }

    /** Throws [com.azimulkabir.actua.data.network.ClientCertificateException] when the file is not usable. */
    fun import(pkcs12: ByteArray, password: CharArray): ClientCertificateInfo {
        val identity = loadClientIdentity(pkcs12, password)
        val payload = JSONObject()
            .put("p12", Base64.encodeToString(pkcs12, Base64.NO_WRAP))
            .put("password", String(password))
            .toString()
        val (encrypted, iv) = encrypt(payload)
        preferences.edit().clear().putString(PAYLOAD, encrypted).putString(PAYLOAD_IV, iv).apply()
        cached = null
        return identity.info
    }

    fun remove() {
        preferences.edit().clear().apply()
        cached = null
    }

    /** Null when no certificate is stored, so requests behave exactly as before. */
    fun keyManagers(): Array<KeyManager>? {
        preferences.getString(SYSTEM_ALIAS, null)?.let { alias ->
            return arrayOf(SystemKeyManager(alias, object : SystemKeySource {
                override fun privateKey(alias: String) = SystemKeychain.privateKey(appContext, alias)
                override fun certificateChain(alias: String) = SystemKeychain.certificateChain(appContext, alias)
            }))
        }
        return identity()?.keyManagers()
    }

    private fun identity(): ClientIdentity? {
        val encrypted = preferences.getString(PAYLOAD, null) ?: return null
        val iv = preferences.getString(PAYLOAD_IV, null) ?: return null
        cached?.takeIf { it.first == encrypted }?.let { return it.second }
        // Unreadable after a device transfer because the Keystore key stays behind.
        return runCatching {
            val json = JSONObject(decrypt(encrypted, iv))
            loadClientIdentity(Base64.decode(json.getString("p12"), Base64.NO_WRAP), json.getString("password").toCharArray())
        }.getOrNull()?.also { cached = encrypted to it }
    }

    private fun encrypt(plaintext: String): Pair<String, String> {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, secretKey()) }
        val encrypted = cipher.doFinal(plaintext.toByteArray())
        return Base64.encodeToString(encrypted, Base64.NO_WRAP) to Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
    }

    private fun decrypt(encrypted: String, iv: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        }
        return cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)).toString(Charsets.UTF_8)
    }

    private fun secretKey(): SecretKey = synchronized(keyLock) {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
            generateKey()
        }
    }

    /** Thin wrapper over `KeyChain`; these calls block and must not run on the main thread. */
    private object SystemKeychain {
        fun privateKey(context: Context, alias: String): PrivateKey? = KeyChain.getPrivateKey(context, alias)
        fun certificateChain(context: Context, alias: String): Array<X509Certificate>? = KeyChain.getCertificateChain(context, alias)
    }

    companion object {
        private const val SYSTEM_ALIAS = "system_alias"
        private const val SYSTEM_SUBJECT = "system_subject"
        private const val SYSTEM_ISSUER = "system_issuer"
        private const val SYSTEM_VALID_UNTIL = "system_valid_until"
        private const val PREFERENCES = "client_certificate"
        private const val PAYLOAD = "payload"
        private const val PAYLOAD_IV = "payload_iv"
        private const val KEY_ALIAS = "actua_client_certificate"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private val keyLock = Any()

        @Volatile private var cached: Pair<String, ClientIdentity>? = null
    }
}
