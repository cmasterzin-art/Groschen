package com.azimulkabir.actua.data.budget

import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.UUID

class ActualTagWriterTest {
    private val CrdtValueOne = com.azimulkabir.actua.data.sync.CrdtValue.serialize(1)

    @Test
    fun createUpdateAndDeleteUseCanonicalTagsDataset() {
        withDatabase { database, file ->
            var pushes = 0
            val writer = ActualTagWriter(
                database,
                nodeId = "aaaaaaaaaaaaaaaa",
                idFactory = { "tag-1" },
                onWrite = { pushes++ },
            )

            val id = writer.create("school", "#6A1B9A", "School expenses")
            assertEquals("tag-1", id)
            assertTag(file, "school", "#6A1B9A", "School expenses", hidden = false, tombstone = false)

            writer.update(
                id,
                color = "#123456",
                description = null,
                hidden = true,
                updateColor = true,
                updateDescription = true,
            )
            assertTag(file, "school", "#123456", null, hidden = true, tombstone = false)

            writer.update(id, tag = "education")
            assertTag(file, "education", "#123456", null, hidden = true, tombstone = false)

            writer.delete(id)
            assertTag(file, "education", "#123456", null, hidden = true, tombstone = true)
            assertEquals(4, pushes)

            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { readable ->
                assertTrue(readTags(readable).tags.isEmpty())
            }
        }
    }

    @Test
    fun recreatingADeletedTagReusesItsRowLikeActual() {
        withDatabase { database, file ->
            var next = 0
            val writer = ActualTagWriter(database, nodeId = "cccccccccccccccc", idFactory = { "tag-${++next}" })
            val id = writer.create("school", "#6A1B9A")
            writer.delete(id)

            assertEquals(id, writer.create("school", "#123456", "Back again"))
            assertTag(file, "school", "#123456", "Back again", hidden = false, tombstone = false)
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                // tags.tag is UNIQUE: one row, and no synced message names a second row.
                db.rawQuery("SELECT COUNT(*) FROM tags", null).use { assertTrue(it.moveToFirst()); assertEquals(1, it.getInt(0)) }
                db.rawQuery("SELECT COUNT(DISTINCT row) FROM messages_crdt WHERE dataset = 'tags'", null)
                    .use { assertTrue(it.moveToFirst()); assertEquals(1, it.getInt(0)) }
            }
        }
    }

    @Test
    fun renameRejectsANameHeldByADeletedTag() {
        withDatabase { database, _ ->
            var next = 0
            val writer = ActualTagWriter(database, nodeId = "dddddddddddddddd", idFactory = { "tag-${++next}" })
            writer.delete(writer.create("old"))
            val current = writer.create("new")

            assertFailure { writer.update(current, tag = "old") }
            writer.update(current, tag = "new")
        }
    }

    @Test
    fun renameRewritesEveryLiveRowIncludingSplitLinesInOneBatch() {
        withDatabase(seed = { db ->
            db.execSQL("INSERT INTO transactions (id, notes) VALUES ('parent', 'Trip #work')")
            db.execSQL("INSERT INTO transactions (id, notes, isChild, parent_id) VALUES ('child', 'Taxi #work ##work', 1, 'parent')")
            db.execSQL("INSERT INTO transactions (id, notes, tombstone) VALUES ('deleted', '#work', 1)")
            db.execSQL("INSERT INTO transactions (id, notes) VALUES ('other', '#work2')")
        }) { database, file ->
            var pushes = 0
            val writer = ActualTagWriter(database, nodeId = "eeeeeeeeeeeeeeee", idFactory = { "tag-1" }, onWrite = { pushes++ })
            val id = writer.create("work")

            writer.rename(id, "work", "office")

            assertEquals(2, pushes) // create, then one batch for the rename
            assertTag(file, "office", null, null, hidden = false, tombstone = false)
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                fun notes(id: String) = db.rawQuery("SELECT notes FROM transactions WHERE id = ?", arrayOf(id))
                    .use { assertTrue(it.moveToFirst()); it.getString(0) }
                assertEquals("Trip #office", notes("parent"))
                assertEquals("Taxi #office ##work", notes("child"))
                assertEquals("#work", notes("deleted"))
                assertEquals("#work2", notes("other"))
            }
        }
    }

    @Test
    fun discoverAddsOnlyUnmanagedTagsInOneBatchLikeActual() {
        withDatabase(seed = { db ->
            db.execSQL("INSERT INTO transactions (id, notes) VALUES ('t1', 'Trip #work #Work #new')")
            db.execSQL("INSERT INTO transactions (id, notes, isChild, parent_id) VALUES ('t2', 'Taxi #split ##no #new', 1, 't1')")
            db.execSQL("INSERT INTO transactions (id, notes, tombstone) VALUES ('t3', '#gone', 1)")
            db.execSQL("INSERT INTO transactions (id, notes) VALUES ('t4', '#back')")
        }) { database, file ->
            var next = 0
            var pushes = 0
            val writer = ActualTagWriter(database, nodeId = "ffffffffffffffff", idFactory = { "tag-${++next}" }, onWrite = { pushes++ })
            val work = writer.create("work", "#123456", "Mine")
            writer.update(work, hidden = true)
            writer.delete(writer.create("back"))
            pushes = 0

            val added = writer.discover()

            assertEquals(listOf("Work", "new", "split", "back"), added)
            assertEquals(1, pushes)
            assertTagNamed(file, "work", "#123456", "Mine", hidden = true, tombstone = false)
            assertTagNamed(file, "Work", null, null, hidden = false, tombstone = false)
            assertTagNamed(file, "back", null, null, hidden = false, tombstone = false)
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                db.rawQuery("SELECT tag FROM tags WHERE tombstone = 0 ORDER BY tag", null).use {
                    val names = buildList { while (it.moveToNext()) add(it.getString(0)) }
                    assertEquals(listOf("Work", "back", "new", "split", "work"), names)
                }
                db.rawQuery("SELECT COUNT(*) FROM tags", null).use { assertTrue(it.moveToFirst()); assertEquals(5, it.getInt(0)) }
            }

            assertEquals(emptyList<String>(), writer.discover())
            assertEquals(1, pushes)
        }
    }

    @Test
    fun tagNamesFollowActualValidation() {
        withDatabase { database, _ ->
            val writer = ActualTagWriter(database, nodeId = "bbbbbbbbbbbbbbbb")
            assertFailure { writer.create("") }
            assertFailure { writer.create("two words") }
            assertFailure { writer.create("#school") }
        }
    }

    @Test
    fun bulkHideShowAndDeleteWriteTheSameRowsAsActualInOneBatchEach() {
        withDatabase { database, file ->
            var next = 0
            var pushes = 0
            val writer = ActualTagWriter(
                database, nodeId = "dddddddddddddddd", idFactory = { "bulk-${++next}" }, onWrite = { pushes++ },
            )
            val a = writer.create("food")
            val b = writer.create("travel")
            val c = writer.create("gifts")
            writer.update(b, hidden = true)
            pushes = 0
            fun state(id: String): Pair<Int, Int> =
                SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                    db.rawQuery("SELECT hidden, tombstone FROM tags WHERE id = ?", arrayOf(id)).use {
                        assertTrue(it.moveToFirst())
                        it.getInt(0) to it.getInt(1)
                    }
                }
            fun messages(column: String): Map<String, String> =
                SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                    db.rawQuery(
                        "SELECT row, value FROM messages_crdt WHERE dataset = 'tags' AND column = ? ORDER BY timestamp",
                        arrayOf(column),
                    ).use { cursor ->
                        buildMap { while (cursor.moveToNext()) put(cursor.getString(0), cursor.getString(1)) }
                    }
                }

            // tags-hide-all: hidden = 1 on every id passed, the already hidden one too, and nothing else.
            writer.setHiddenAll(listOf(a, b, a), hidden = true)
            assertEquals(1 to 0, state(a))
            assertEquals(1 to 0, state(b))
            assertEquals(0 to 0, state(c))
            assertEquals(setOf(a, b), messages("hidden").filterValues { it == CrdtValueOne }.keys)

            // tags-unhide-all: hidden = 0.
            writer.setHiddenAll(listOf(a, c), hidden = false)
            assertEquals(0 to 0, state(a))
            assertEquals(1 to 0, state(b))
            assertEquals(0 to 0, state(c))

            // tags-delete-all: tombstone = 1; the other columns stay.
            writer.deleteAll(listOf(a, b))
            assertEquals(0 to 1, state(a))
            assertEquals(1 to 1, state(b))
            assertEquals(0 to 0, state(c))
            assertEquals(setOf(a, b), messages("tombstone").filterValues { it == CrdtValueOne }.keys)

            assertEquals("each bulk action is one write", 3, pushes)
            assertFailure { writer.deleteAll(emptyList()) }
            assertFailure { writer.setHiddenAll(listOf(""), hidden = true) }
        }
    }

    private fun assertFailure(block: () -> Unit) {
        var failed = false
        try { block() } catch (_: IllegalArgumentException) { failed = true }
        assertTrue(failed)
    }

    private fun assertTagNamed(
        file: File,
        name: String,
        color: String?,
        description: String?,
        hidden: Boolean,
        tombstone: Boolean,
    ) = assertTagRow(file, "tag = ?", name, color, description, hidden, tombstone)

    private fun assertTag(
        file: File,
        name: String,
        color: String?,
        description: String?,
        hidden: Boolean,
        tombstone: Boolean,
    ) = assertTagRow(file, "id = ?", "tag-1", color, description, hidden, tombstone, expectedName = name)

    private fun assertTagRow(
        file: File,
        where: String,
        arg: String,
        color: String?,
        description: String?,
        hidden: Boolean,
        tombstone: Boolean,
        expectedName: String = arg,
    ) {
        val name = expectedName
        SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery(
                "SELECT tag, color, description, hidden, tombstone FROM tags WHERE $where",
                arrayOf(arg),
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(name, cursor.getString(0))
                assertEquals(color, if (cursor.isNull(1)) null else cursor.getString(1))
                assertEquals(description, if (cursor.isNull(2)) null else cursor.getString(2))
                assertEquals(hidden, cursor.getInt(3) == 1)
                assertEquals(tombstone, cursor.getInt(4) == 1)
            }
        }
    }

    private fun withDatabase(seed: (SQLiteDatabase) -> Unit = {}, block: (ActualBudgetDatabase, File) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "tags-writer-${UUID.randomUUID()}.sqlite")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            // ActualBudgetDatabase validates the canonical core tables before it
            // exposes writers. This fixture only needs their structure, not data.
            db.execSQL("CREATE TABLE accounts (id TEXT PRIMARY KEY)")
            db.execSQL("CREATE TABLE categories (id TEXT PRIMARY KEY)")
            db.execSQL("CREATE TABLE category_groups (id TEXT PRIMARY KEY)")
            db.execSQL("CREATE TABLE payee_mapping (id TEXT PRIMARY KEY)")
            db.execSQL("CREATE TABLE payees (id TEXT PRIMARY KEY)")
            db.execSQL("CREATE TABLE transactions (id TEXT PRIMARY KEY, notes TEXT, tombstone INTEGER DEFAULT 0, isChild INTEGER DEFAULT 0, parent_id TEXT)")
            db.execSQL("CREATE TABLE zero_budgets (id TEXT PRIMARY KEY)")
            db.execSQL("CREATE TABLE tags (id TEXT PRIMARY KEY, tag TEXT UNIQUE, color TEXT, description TEXT, hidden INTEGER DEFAULT 0, tombstone INTEGER DEFAULT 0)")
            db.execSQL("CREATE TABLE messages_clock (id INTEGER PRIMARY KEY, clock TEXT)")
            db.execSQL("CREATE TABLE messages_crdt (id INTEGER PRIMARY KEY, timestamp TEXT NOT NULL UNIQUE, dataset TEXT NOT NULL, row TEXT NOT NULL, column TEXT NOT NULL, value BLOB NOT NULL)")
            seed(db)
        }
        try {
            ActualBudgetDatabase.open(file).use { block(it, file) }
        } finally {
            file.delete()
        }
    }
}
