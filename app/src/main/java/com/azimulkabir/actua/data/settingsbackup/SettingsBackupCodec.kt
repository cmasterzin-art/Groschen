package com.azimulkabir.actua.data.settingsbackup

import com.azimulkabir.actua.data.budget.gdrive.EncryptedBackupArchive
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64

class UnsupportedSettingsBackupException : Exception("This settings backup was made by a newer version of Groschen")

class InvalidSettingsBackupException : Exception("This is not a valid Groschen settings backup")

/** One downloaded budget's derived encryption key, as stored by the key store. */
class BudgetKeyEntry(val fileId: String, val keyId: String, val key: ByteArray)

/** Server sign-in. Only present when the person chose to include it. */
class LoginSnapshot(
    val token: String,
    val customHeaders: Map<String, String>,
    val budgetKeys: List<BudgetKeyEntry>,
)

class SettingsSnapshot(
    val createdAt: String,
    /** File name to key to value. Values are String, Boolean, Int, Long, Float or Set of String. */
    val preferences: Map<String, Map<String, Any>>,
    val serverUrl: String,
    val fallbackServerUrl: String,
    val login: LoginSnapshot?,
)

/**
 * The settings backup file: JSON, encrypted with the same password-based container as the other backups.
 * Reading never trusts the file: only allowlisted preference files and keys are kept.
 */
object SettingsBackupCodec {
    const val VERSION = 1
    const val EXTENSION = "actuaset"
    const val MAX_FILE_BYTES = 2 * 1024 * 1024

    fun encode(snapshot: SettingsSnapshot, passphrase: CharArray): ByteArray {
        require(passphrase.isNotEmpty() && passphrase.any { !it.isWhitespace() }) { "A file password is required" }
        val plain = toJson(snapshot).toString().toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        try {
            require(plain.size <= MAX_FILE_BYTES) { "Settings backup is too large" }
            EncryptedBackupArchive.encrypt(ByteArrayInputStream(plain), out, passphrase)
            require(out.size() <= MAX_FILE_BYTES) { "Settings backup is too large" }
            return out.toByteArray()
        } finally {
            plain.fill(0)
        }
    }

    /** Throws [com.azimulkabir.actua.data.budget.gdrive.BackupEncryptionException] for a wrong password. */
    fun decode(bytes: ByteArray, passphrase: CharArray): SettingsSnapshot {
        if (bytes.size > MAX_FILE_BYTES) throw InvalidSettingsBackupException()
        val plain = ByteArrayOutputStream()
        EncryptedBackupArchive.decrypt(ByteArrayInputStream(bytes), plain, passphrase)
        return fromJson(plain.toByteArray().toString(Charsets.UTF_8))
    }

    internal fun toJson(snapshot: SettingsSnapshot): JSONObject {
        val prefs = JSONObject()
        snapshot.preferences.forEach { (file, values) ->
            if (file !in SettingsBackupPolicy.included) return@forEach
            val entries = JSONObject()
            values.forEach { (key, value) ->
                if (SettingsBackupPolicy.isIncluded(file, key)) encodeValue(value)?.let { entries.put(key, it) }
            }
            prefs.put(file, entries)
        }
        val root = JSONObject()
            .put("version", VERSION)
            .put("createdAt", snapshot.createdAt)
            .put("preferences", prefs)
            .put("serverUrl", snapshot.serverUrl)
            .put("fallbackServerUrl", snapshot.fallbackServerUrl)
        snapshot.login?.let { login ->
            root.put(
                "login",
                JSONObject()
                    .put("token", login.token)
                    .put("headers", JSONObject().also { h -> login.customHeaders.forEach { (k, v) -> h.put(k, v) } })
                    .put(
                        "budgetKeys",
                        JSONArray().also { array ->
                            login.budgetKeys.forEach {
                                array.put(
                                    JSONObject().put("fileId", it.fileId).put("keyId", it.keyId)
                                        .put("key", Base64.getEncoder().encodeToString(it.key)),
                                )
                            }
                        },
                    ),
            )
        }
        return root
    }

    internal fun fromJson(text: String): SettingsSnapshot {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: throw InvalidSettingsBackupException()
        if (!root.has("version")) throw InvalidSettingsBackupException()
        if (root.optInt("version", 0) > VERSION) throw UnsupportedSettingsBackupException()
        val prefs = LinkedHashMap<String, Map<String, Any>>()
        val source = root.optJSONObject("preferences") ?: JSONObject()
        for (file in source.keys()) {
            if (file !in SettingsBackupPolicy.included) continue
            val entries = source.optJSONObject(file) ?: continue
            val values = LinkedHashMap<String, Any>()
            for (key in entries.keys()) {
                if (!SettingsBackupPolicy.isIncluded(file, key)) continue
                decodeValue(entries.optJSONObject(key))?.let { values[key] = it }
            }
            prefs[file] = values
        }
        val login = root.optJSONObject("login")?.let { json ->
            val headers = json.optJSONObject("headers")?.let { h -> h.keys().asSequence().associateWith { h.getString(it) } }
                .orEmpty()
            val keys = json.optJSONArray("budgetKeys")?.let { array ->
                (0 until array.length()).mapNotNull { index ->
                    val item = array.optJSONObject(index) ?: return@mapNotNull null
                    runCatching {
                        BudgetKeyEntry(
                            item.getString("fileId"),
                            item.getString("keyId"),
                            Base64.getDecoder().decode(item.getString("key")),
                        )
                    }.getOrNull()
                }
            }.orEmpty()
            LoginSnapshot(json.optString("token"), headers, keys).takeIf { it.token.isNotBlank() }
        }
        return SettingsSnapshot(
            createdAt = root.optString("createdAt"),
            preferences = prefs,
            serverUrl = root.optString("serverUrl"),
            fallbackServerUrl = root.optString("fallbackServerUrl"),
            login = login,
        )
    }

    private fun encodeValue(value: Any): JSONObject? = when (value) {
        is String -> JSONObject().put("t", "s").put("v", value)
        is Boolean -> JSONObject().put("t", "b").put("v", value)
        is Int -> JSONObject().put("t", "i").put("v", value)
        is Long -> JSONObject().put("t", "l").put("v", value)
        is Float -> JSONObject().put("t", "f").put("v", value.toDouble())
        is Set<*> -> JSONObject().put("t", "set").put("v", JSONArray(value.filterIsInstance<String>().sorted()))
        else -> null
    }

    private fun decodeValue(json: JSONObject?): Any? {
        json ?: return null
        return runCatching {
            when (json.getString("t")) {
                "s" -> json.getString("v")
                "b" -> json.getBoolean("v")
                "i" -> json.getInt("v")
                "l" -> json.getLong("v")
                "f" -> json.getDouble("v").toFloat()
                "set" -> json.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
                else -> null
            }
        }.getOrNull()
    }
}
