package com.azimulkabir.actua.data.budget

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.annotation.StringRes
import com.azimulkabir.actua.data.preferences.withAppLanguage
import com.azimulkabir.actua.data.receipts.ReceiptPhotoStore
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

sealed class BudgetFileException(message: String) : Exception(message) {
    data object InvalidArchive : BudgetFileException("The budget is not a valid ZIP archive")
    data object MissingDatabase : BudgetFileException("The budget archive is missing db.sqlite")
    data object MissingMetadata : BudgetFileException("The budget archive is missing metadata.json")
    data object InvalidMetadata : BudgetFileException("The budget metadata is invalid")
    data object IncompatibleBudget : BudgetFileException("This backup belongs to a different budget")
    class InvalidBudgetData(reason: String) : BudgetFileException(reason)
    class UnsafeArchive(reason: String) : BudgetFileException("Unsafe budget archive: $reason")
}

/** Actual's server-side identity for a downloaded file, which overrides the archive's metadata. */
data class CloudFileIdentity(val fileId: String, val groupId: String?, val encryptKeyId: String?)

/**
 * Owns Actual-compatible budget directories and ZIP archives. It deliberately
 * does not know about Compose or the prototype database.
 */
class BudgetFileManager(context: Context) {
    private val root = File(context.applicationContext.filesDir, "Budgets")
    private val localizedContext = context.applicationContext.withAppLanguage()
    private val receiptPhotos = ReceiptPhotoStore(context)

    init {
        check(root.mkdirs() || root.isDirectory) { "Unable to create the budgets directory" }
    }

    /** A schema-readability check for background callers; no migrations, repository or full probe. */
    fun hasReadableActiveBudget(): Boolean {
        val budgetId = ActiveBudgetStore(localizedContext).budgetId ?: return false
        return runCatching {
            if (metadata(budgetId) == null) return@runCatching false
            ActualBudgetDatabase.validate(databaseFile(budgetId))
            true
        }.getOrDefault(false)
    }

    fun budgetDirectory(budgetId: String): File = File(root, safeBudgetId(budgetId))
    fun databaseFile(budgetId: String): File = File(budgetDirectory(budgetId), DATABASE_NAME)
    fun metadataFile(budgetId: String): File = File(budgetDirectory(budgetId), METADATA_NAME)
    internal fun localizedString(@StringRes id: Int): String = localizedContext.getString(id)
    fun metadata(budgetId: String): BudgetMetadata? = runCatching {
        val file = metadataFile(budgetId)
        if (file.isFile) BudgetMetadata.fromJson(JSONObject(file.readText())) else null
    }.getOrNull()
    fun backupsDirectory(budgetId: String): File = File(budgetDirectory(budgetId), "backups").also {
        check(it.mkdirs() || it.isDirectory) { "Unable to create the backups directory" }
    }
    fun latestDatabaseFile(budgetId: String): File = File(budgetDirectory(budgetId), "db.latest.sqlite")
    fun latestMetadataFile(budgetId: String): File = File(budgetDirectory(budgetId), "metadata.latest.json")

    fun createBudget(name: String): BudgetMetadata {
        val sanitized = name.map { if (it.isLetterOrDigit() && it.code < 128) it else '-' }.joinToString("")
        val base = "$sanitized-${UUID.randomUUID().toString().take(7)}"
        var id = base
        var suffix = 0
        while (budgetDirectory(id).exists()) id = "$base${++suffix}"
        val directory = budgetDirectory(id)
        try {
            check(directory.mkdirs()) { "Unable to create budget directory" }
            // Groschen: budgets created here start in tracking mode. Imported ones keep their type.
            BlankBudgetFactory.create(
                databaseFile(id), ActualBudgetDatabase.BUDGET_TYPE_TRACKING,
                brazilian = com.azimulkabir.actua.data.preferences.BudgetDisplayFormats.isBrazilian(localizedContext.resources.configuration.locales[0]),
            )
            metadataFile(id).writeText(JSONObject().put("id", id).put("budgetName", name).toString())
            return BudgetMetadata.fromJson(JSONObject(metadataFile(id).readText()))
        } catch (error: Exception) {
            directory.deleteRecursively()
            throw error
        }
    }

    fun uploadArchive(budgetId: String): ByteArray {
        val original = JSONObject(metadataFile(budgetId).readText())
        val temporary = File.createTempFile("actua-upload-", ".json", root)
        return try {
            temporary.writeText(original.put("resetClock", true).toString())
            ByteArrayOutputStream().use { output ->
                ZipOutputStream(BufferedOutputStream(output)).use { zip ->
                    zip.writeFile(DATABASE_NAME, databaseFile(budgetId))
                    zip.writeFile(METADATA_NAME, temporary)
                }
                output.toByteArray()
            }
        } finally {
            temporary.delete()
        }
    }

    fun saveCloudRegistration(budgetId: String, cloudFileId: String, groupId: String) {
        val file = metadataFile(budgetId)
        val json = JSONObject(file.readText())
            .put("cloudFileId", cloudFileId)
            .put("groupId", groupId)
            .put("lastUploaded", java.time.LocalDate.now().toString())
        file.writeText(json.toString())
    }

    /**
     * Sets `budgetName` in the budget's metadata and keeps every other key, as Actual's `savePrefs` does.
     * The file is replaced in one rename, so a failure leaves the old metadata intact.
     */
    fun renameBudget(budgetId: String, name: String): BudgetMetadata {
        val file = metadataFile(budgetId)
        val json = JSONObject(file.readText()).put("budgetName", name)
        val temporary = File(file.parentFile, "${file.name}.tmp")
        try {
            temporary.writeText(json.toString())
            check(temporary.renameTo(file)) { "Unable to save the budget name" }
        } finally {
            temporary.delete()
        }
        return BudgetMetadata.fromJson(json)
    }

    fun deleteBudget(budgetId: String) {
        BudgetOpenProbe.invalidate(databaseFile(budgetId))
        if (DemoBudgetManager.isDemoBudget(budgetId)) DemoBudgetManager.invalidateSchemaCheck()
        val directory = budgetDirectory(budgetId)
        require(directory.isDirectory) { "Budget no longer exists on this device" }
        check(directory.deleteRecursively()) { "Unable to remove budget from this device" }
        // Receipt photos are local to this device and belong to the budget; they go with it.
        receiptPhotos.deleteAll(budgetId)
    }

    fun listLocalBudgets(): List<BudgetMetadata> = root.listFiles()
        .orEmpty()
        .asSequence()
        .filter(File::isDirectory)
        .mapNotNull { directory ->
            runCatching {
                BudgetMetadata.fromJson(JSONObject(File(directory, METADATA_NAME).readText()))
            }.getOrNull()
        }
        .sortedBy { it.budgetName?.lowercase() ?: it.id }
        .toList()

    /**
     * Imports the same two-root-entry archive Actual and Actuali use. Cloud
     * identity is supplied by the server response, while unknown metadata keys
     * are preserved verbatim. With [targetBudgetId] the files replace that existing
     * local budget instead of the id the archive carries; the archive is fully
     * extracted and validated first, and a failed install restores the previous files.
     */
    fun importBudget(
        archive: InputStream,
        cloud: CloudFileIdentity? = null,
        targetBudgetId: String? = null,
    ): BudgetMetadata {
        val staging = File(root, ".import-${UUID.randomUUID()}")
        check(staging.mkdirs()) { "Unable to create import staging directory" }
        try {
            val extracted = extractArchive(archive, staging)
            BudgetOpenProbe.validate(extracted.database)

            val json = JSONObject(extracted.metadata.readText())
            val original = BudgetMetadata.fromJson(json)
            // An archive's own id is never trusted as a destination: it would replace an unrelated
            // local budget that happens to carry the same id (Actual 26.11 `importBuffer`). It is kept
            // only when it is free or already belongs to this same server file.
            val installId = targetBudgetId ?: if (isOccupiedByOther(original.id, cloud?.fileId)) {
                UUID.randomUUID().toString().also { json.put("id", it) }
            } else original.id
            if (targetBudgetId != null) json.put("id", targetBudgetId)
            // Same keys Actual's importBuffer overwrites, including an explicit null key id.
            if (cloud != null) {
                json.put("cloudFileId", cloud.fileId)
                    .put("groupId", cloud.groupId ?: JSONObject.NULL)
                    .put("lastUploaded", java.time.LocalDate.now().toString())
                    .put("encryptKeyId", cloud.encryptKeyId ?: JSONObject.NULL)
            }
            extracted.metadata.writeText(json.toString())
            val updated = BudgetMetadata.fromJson(json)

            installLiveFiles(installId, extracted)
            return updated
        } finally {
            if (staging.exists()) staging.deleteRecursively()
        }
    }

    /** True when a local budget already uses [id] and is not the copy of server file [cloudFileId]. */
    private fun isOccupiedByOther(id: String, cloudFileId: String?): Boolean {
        if (!budgetDirectory(id).exists()) return false
        val existing = listLocalBudgets().firstOrNull { it.id == id }
        return existing == null || cloudFileId == null || existing.cloudFileId != cloudFileId
    }

    /**
     * Imports an archive as a standalone on-device budget. Strips server fields,
     * validates database and metadata, and generates a new ID if a collision occurs.
     */
    fun importLocalBudget(
        archive: InputStream,
        nameOverride: String? = null,
    ): BudgetMetadata {
        val staging = File(root, ".import-local-${UUID.randomUUID()}")
        check(staging.mkdirs()) { "Unable to create import staging directory" }
        try {
            val extracted = extractArchive(archive, staging)
            BudgetOpenProbe.validate(extracted.database)

            val json = JSONObject(extracted.metadata.readText())
            val original = BudgetMetadata.fromJson(json)

            var targetId = original.id
            if (budgetDirectory(targetId).exists()) {
                val base = "${original.id}-${UUID.randomUUID().toString().take(7)}"
                var candidate = base
                var suffix = 0
                while (budgetDirectory(candidate).exists()) candidate = "$base${++suffix}"
                targetId = candidate
            }

            json.put("id", targetId)
            json.put("resetClock", true)
            json.remove("cloudFileId")
            json.remove("groupId")
            json.remove("lastUploaded")
            json.remove("encryptKeyId")
            json.remove("demo")
            if (!nameOverride.isNullOrBlank()) {
                json.put("budgetName", nameOverride)
            } else if (json.optString("budgetName").isNullOrBlank()) {
                json.put("budgetName", "Imported Budget")
            }
            extracted.metadata.writeText(json.toString())
            val imported = BudgetMetadata.fromJson(json)

            installLiveFiles(targetId, extracted)
            return imported
        } finally {
            if (staging.exists()) staging.deleteRecursively()
        }
    }

    fun writeArchive(budgetId: String, output: OutputStream) {
        val database = databaseFile(budgetId)
        val metadata = metadataFile(budgetId)
        require(database.isFile) { "Budget database does not exist" }
        require(metadata.isFile) { "Budget metadata does not exist" }
        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            zip.writeFile(DATABASE_NAME, database)
            zip.writeFile(METADATA_NAME, metadata)
        }
    }

    internal fun writeArchive(database: File, metadata: File, destination: File) {
        require(database.isFile && metadata.isFile)
        val temporary = File(destination.parentFile, "${destination.name}.tmp")
        temporary.delete()
        try {
            FileOutputStream(temporary).use { output ->
                ZipOutputStream(BufferedOutputStream(output)).use { zip ->
                    zip.writeFile(DATABASE_NAME, database)
                    zip.writeFile(METADATA_NAME, metadata)
                }
            }
            destination.delete()
            check(temporary.renameTo(destination)) { "Unable to install backup archive" }
        } finally {
            temporary.delete()
        }
    }

    internal fun extractBackup(archive: File): Pair<File, BudgetMetadata> {
        require(archive.isFile)
        val staging = File(root, ".restore-${UUID.randomUUID()}")
        check(staging.mkdirs())
        try {
            val extracted = FileInputStream(archive).use { extractArchive(it, staging) }
            ActualBudgetDatabase.validate(extracted.database)
            val metadata = BudgetMetadata.fromJson(JSONObject(extracted.metadata.readText()))
            val detached = File(root, "actua-restore-${UUID.randomUUID()}.sqlite")
            check(extracted.database.renameTo(detached))
            return detached to metadata
        } finally {
            staging.deleteRecursively()
        }
    }

    /**
     * Swaps [database] and [metadata] in as [budgetId]'s live files by rename, never by copying over
     * the live database. The old database is checkpointed first, and its files (with any `-wal`,
     * `-shm` or `-journal` sidecar) are moved aside rather than deleted, so a failure at any step puts
     * every original file back. [database] and [metadata] must be on the same filesystem as the
     * budget directory; they are consumed on success. Callers must hold the sync pause and close any
     * open handle on the budget first.
     */
    internal fun replaceLiveFiles(
        budgetId: String,
        database: File,
        metadata: File,
        // Tests fail individual steps through this; production always renames.
        rename: (File, File) -> Boolean = { from, to -> from.renameTo(to) },
    ) {
        val directory = budgetDirectory(budgetId)
        val liveDatabase = databaseFile(budgetId)
        BudgetOpenProbe.invalidate(liveDatabase)
        val liveMetadata = metadataFile(budgetId)
        checkpoint(liveDatabase)

        val tag = UUID.randomUUID()
        val originals = listOf(liveMetadata, liveDatabase) +
            DATABASE_SIDECARS.map { File(liveDatabase.path + it) }
        val movedAside = mutableListOf<Pair<File, File>>()
        var installedMetadata = false
        var installedDatabase = false
        try {
            for (original in originals.filter(File::exists)) {
                val aside = File(directory, ".previous-$tag-${original.name}")
                check(rename(original, aside)) { "Unable to move ${original.name} aside" }
                movedAside += original to aside
            }
            // Metadata first: if the process dies between the two renames, the old database is left
            // disconnected from sync (the restored metadata has no group) rather than the restored
            // database pulling the server's changes in under the old group.
            check(rename(metadata, liveMetadata)) { "Unable to install $METADATA_NAME" }
            installedMetadata = true
            check(rename(database, liveDatabase)) { "Unable to install $DATABASE_NAME" }
            installedDatabase = true
        } catch (error: Exception) {
            if (installedDatabase) liveDatabase.delete()
            if (installedMetadata) liveMetadata.delete()
            movedAside.asReversed().forEach { (original, aside) -> if (!original.exists()) aside.renameTo(original) }
            throw error
        }
        movedAside.forEach { (_, aside) -> aside.delete() }
    }

    /** Folds any WAL into the database so moving its sidecars can't lose committed data. Best effort. */
    private fun checkpoint(database: File) {
        if (!database.isFile) return
        runCatching {
            SQLiteDatabase.openDatabase(database.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
            }
        }
    }

    private fun installLiveFiles(budgetId: String, extracted: ExtractedBudget) {
        val destination = budgetDirectory(budgetId)
        check(destination.mkdirs() || destination.isDirectory) { "Unable to create the budget directory" }
        // Same swap as a backup restore: the old database is checkpointed and moved aside with its
        // sidecars, and a failure at any step puts every original file back (#1528).
        replaceLiveFiles(budgetId, extracted.database, extracted.metadata)
        // A new copy replaces the budget, so a pre-restore revert point no longer applies. Cleared
        // only once the swap succeeded, so a failed download keeps it.
        latestDatabaseFile(budgetId).delete()
        latestMetadataFile(budgetId).delete()
    }

    private fun extractArchive(input: InputStream, staging: File): ExtractedBudget {
        var database: File? = null
        var metadata: File? = null
        val seen = mutableSetOf<String>()
        val requiredEntries = mutableSetOf<String>()
        var totalBytes = 0L
        try {
            ZipInputStream(BufferedInputStream(input)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    BudgetArchivePolicy.validateEntryName(entry.name, entry.size)
                    if (!seen.add(entry.name.lowercase())) {
                        throw BudgetFileException.UnsafeArchive("duplicate entry ${entry.name}")
                    }
                    if (entry.isDirectory) continue
                    val baseName = entry.name.substringAfterLast('/')
                    if (baseName in setOf(DATABASE_NAME, METADATA_NAME) && !requiredEntries.add(baseName)) {
                        throw BudgetFileException.UnsafeArchive("duplicate entry $baseName")
                    }
                    val target = when (baseName) {
                        DATABASE_NAME -> File(staging, DATABASE_NAME).also { database = it }
                        METADATA_NAME -> File(staging, METADATA_NAME).also { metadata = it }
                        else -> null
                    }
                    if (target != null) {
                        FileOutputStream(target).use { output ->
                            totalBytes = copyCapped(zip, output, totalBytes)
                        }
                    } else {
                        totalBytes = copyCapped(zip, DISCARD_OUTPUT, totalBytes)
                    }
                    zip.closeEntry()
                }
            }
        } catch (error: BudgetFileException) {
            throw error
        } catch (error: Exception) {
            throw BudgetFileException.InvalidArchive
        }
        return ExtractedBudget(
            database = database ?: throw BudgetFileException.MissingDatabase,
            metadata = metadata ?: throw BudgetFileException.MissingMetadata,
        )
    }

    private fun copyCapped(input: InputStream, output: OutputStream, initial: Long): Long {
        var total = initial
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > BudgetArchivePolicy.MAX_ARCHIVE_BYTES) {
                throw BudgetFileException.UnsafeArchive("uncompressed data exceeds 500 MB")
            }
            output.write(buffer, 0, count)
        }
        return total
    }

    private fun safeBudgetId(id: String): String {
        require(id.isNotBlank() && id != "." && id != ".." && '/' !in id && '\\' !in id) {
            "Invalid budget id"
        }
        return id
    }

    private fun ZipOutputStream.writeFile(name: String, file: File) {
        putNextEntry(ZipEntry(name))
        FileInputStream(file).use { it.copyTo(this) }
        closeEntry()
    }

    private data class ExtractedBudget(val database: File, val metadata: File)

    companion object {
        private const val DATABASE_NAME = "db.sqlite"
        private const val METADATA_NAME = "metadata.json"
        private val DATABASE_SIDECARS = listOf("-wal", "-shm", "-journal")
        private val DISCARD_OUTPUT = object : OutputStream() {
            override fun write(value: Int) = Unit
            override fun write(buffer: ByteArray, offset: Int, length: Int) = Unit
        }
    }
}
