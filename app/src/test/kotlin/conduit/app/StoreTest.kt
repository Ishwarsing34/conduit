package conduit.app

import androidx.test.core.app.ApplicationProvider
import conduit.engine.Bend
import conduit.engine.Conduit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], application = android.app.Application::class)
class StoreTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val store = Store(context, "test.db")

    @After fun close() { store.close(); context.deleteDatabase("test.db") }

    @Test fun startsWithTwoBendersAndKeepsChanges() {
        assertEquals(listOf(Conduit.EMT_1_2, Conduit.EMT_3_4), store.benders().map { it.conduit })
        val id = store.saveBender(0, "  My '); DROP TABLE bender;--  ", Conduit.RIGID_1, len("11-1/4"))
        store.saveBender(id, "Shop bender", Conduit.RIGID_1, len("11-1/8"))
        store.close()
        val again = Store(context, "test.db")
        assertEquals(Bender(id, "Shop bender", Conduit.RIGID_1, len("11-1/8")), again.benders().last())
        again.close()
        store.deleteBender(id)
        assertEquals(2, store.benders().size)
    }

    @Test fun keepsTheLastFiftyBends() {
        for (i in 1..60) store.addHistory(Bend.BackToBack(len("$i")), i.toLong())
        val h = store.history()
        assertEquals(50, h.size); assertEquals(Bend.BackToBack(len("60")), h.first().bend); assertEquals(11L, h.last().savedAt)
    }

    @Test fun namedBendsAreKept() {
        store.addHistory(Bend.BackToBack(len("7")), 1)
        store.saveJob(store.history().single().id, "  Shop\n north   wall'; DROP TABLE history;-- and a very long ending")
        for (i in 1..60) store.addHistory(Bend.BackToBack(len("$i")), i.toLong())
        val h = store.history()
        assertEquals(51, h.size); assertEquals("Shop north wall'; DROP TABLE history;--", h.last().job); assertEquals("", h.first().job)
        store.clearHistory(); assertEquals(0, store.history().size)
    }

    /** A phone that already has version 0.1 must keep its bends and benders. */
    @Test fun upgradesTheFirstDatabaseWithoutLosingAnything() {
        val file = context.getDatabasePath("old.db").apply { parentFile!!.mkdirs() }
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null).apply {
            execSQL("CREATE TABLE bender (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, conduit TEXT NOT NULL, take_up TEXT NOT NULL)")
            execSQL("CREATE TABLE history (id INTEGER PRIMARY KEY AUTOINCREMENT, saved_at INTEGER NOT NULL, bend TEXT NOT NULL, engine INTEGER NOT NULL)")
            execSQL("CREATE TABLE setting (name TEXT PRIMARY KEY, value TEXT NOT NULL)")
            execSQL("INSERT INTO bender (name, conduit, take_up) VALUES ('Mine', 'EMT_1', '33/4')")
            execSQL("INSERT INTO history (saved_at, bend, engine) VALUES (9, 'BACK|40/1|||', 1)")
            version = 1; close()
        }
        val old = Store(context, "old.db")
        assertEquals(SavedBend(1, 9, Bend.BackToBack(len("40")), 1, ""), old.history().single())
        assertEquals("Mine", old.benders().single().name)
        old.saveJob(1, "Shop"); assertEquals("Shop", old.history().single().job)
        old.close(); context.deleteDatabase("old.db")
    }

    @Test fun damagedRowsAreSkipped() {
        store.addHistory(Bend.BackToBack(len("5")), 1)
        store.writableDatabase.execSQL("INSERT INTO history (saved_at, bend, engine) VALUES (2, 'BACK|999/1|||', 1)")
        store.writableDatabase.execSQL("INSERT INTO bender (name, conduit, take_up) VALUES ('x', 'EMT_1_2', '0/1')")
        assertEquals(1, store.history().size); assertEquals(2, store.benders().size)
    }

    @Test fun deletedBendsLeaveNoTraceInTheFile() {
        store.addHistory(Bend.BackToBack(len("123.457")), 1)
        store.clearHistory(); store.close()
        val dir = context.getDatabasePath("test.db").parentFile!!
        for (f in dir.listFiles()!!.filter(File::isFile)) assertFalse(f.name, "123457/1000" in f.readText(Charsets.ISO_8859_1))
    }
}
