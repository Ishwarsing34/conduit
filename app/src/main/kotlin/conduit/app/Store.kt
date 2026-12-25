package conduit.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import conduit.engine.Bend
import conduit.engine.BendEngine
import conduit.engine.Conduit
import conduit.engine.Length

data class Bender(val id: Long, val name: String, val conduit: Conduit, val takeUp: Length)

data class SavedBend(val id: Long, val savedAt: Long, val bend: Bend, val engineVersion: Int, val job: String = "")

/** All saved data. Private to the app; every value is checked again when read. Call it off the main thread. */
class Store(context: Context, name: String? = "conduit.db") : SQLiteOpenHelper(context, name, null, 2) {
    override fun onConfigure(db: SQLiteDatabase) {
        // Overwrite deleted rows instead of leaving them readable in the file.
        db.rawQuery("PRAGMA secure_delete = ON", null).use { it.moveToFirst() }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE bender (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, conduit TEXT NOT NULL, take_up TEXT NOT NULL)")
        db.execSQL("CREATE TABLE history (id INTEGER PRIMARY KEY AUTOINCREMENT, saved_at INTEGER NOT NULL, bend TEXT NOT NULL, engine INTEGER NOT NULL, $JOB_COLUMN)")
        db.execSQL("CREATE TABLE setting (name TEXT PRIMARY KEY, value TEXT NOT NULL)")
        for (c in listOf(Conduit.EMT_1_2, Conduit.EMT_3_4)) db.insertOrThrow("bender", null, benderValues("${c.label} hand bender", c, c.takeUp))
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE history ADD COLUMN $JOB_COLUMN")
    }

    private fun benderValues(name: String, conduit: Conduit, takeUp: Length) = ContentValues().apply {
        put("name", name); put("conduit", conduit.name); put("take_up", takeUp.code())
    }

    fun benders(): List<Bender> = readableDatabase.rawQuery("SELECT id, name, conduit, take_up FROM bender ORDER BY id", null).use { c ->
        buildList {
            while (c.moveToNext()) {
                val conduit = Conduit.entries.find { it.name == c.getString(2) } ?: continue
                add(Bender(c.getLong(0), c.getString(1), conduit, decodeLength(c.getString(3)) ?: continue))
            }
        }
    }

    /** Adds the bender when [id] is 0, otherwise changes it. Returns its id. */
    fun saveBender(id: Long, name: String, conduit: Conduit, takeUp: Length): Long {
        val values = benderValues(name.trim().take(MAX_NAME).ifEmpty { conduit.label }, conduit, takeUp)
        if (id == 0L) return writableDatabase.insertOrThrow("bender", null, values)
        writableDatabase.update("bender", values, "id = ?", arrayOf("$id"))
        return id
    }

    fun deleteBender(id: Long) { writableDatabase.delete("bender", "id = ?", arrayOf("$id")) }

    fun history(): List<SavedBend> = readableDatabase.rawQuery("SELECT id, saved_at, bend, engine, job FROM history ORDER BY id DESC", null).use { c ->
        buildList { while (c.moveToNext()) add(SavedBend(c.getLong(0), c.getLong(1), decodeBend(c.getString(2)) ?: continue, c.getInt(3), c.getString(4))) }
    }

    fun addHistory(bend: Bend, now: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.insertOrThrow("history", null, ContentValues().apply { put("saved_at", now); put("bend", bend.encode()); put("engine", BendEngine.VERSION) })
            // Bends with a job name were kept on purpose, so only unnamed ones make room for new ones.
            db.execSQL("DELETE FROM history WHERE job = '' AND id NOT IN (SELECT id FROM history WHERE job = '' ORDER BY id DESC LIMIT $MAX_HISTORY)")
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun saveJob(id: Long, job: String) {
        writableDatabase.update("history", ContentValues().apply { put("job", cleanJob(job)) }, "id = ?", arrayOf("$id"))
    }

    fun deleteHistory(id: Long) { writableDatabase.delete("history", "id = ?", arrayOf("$id")) }
    fun clearHistory() { writableDatabase.delete("history", null, null) }

    fun setting(name: String): String? =
        readableDatabase.rawQuery("SELECT value FROM setting WHERE name = ?", arrayOf(name)).use { if (it.moveToFirst()) it.getString(0) else null }

    fun saveSetting(name: String, value: String) {
        writableDatabase.insertWithOnConflict(
            "setting", null, ContentValues().apply { put("name", name); put("value", value) }, SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    companion object {
        const val MAX_HISTORY = 50
        const val MAX_NAME = 40
        private const val JOB_COLUMN = "job TEXT NOT NULL DEFAULT ''"

        private var shared: Pair<Context, Store>? = null

        /** One open database for as long as the app runs, so a late save never meets a closed one. */
        @Synchronized
        fun shared(app: Context): Store = shared?.takeIf { it.first === app }?.second ?: Store(app).also { shared = app to it }
    }
}
