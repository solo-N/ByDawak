package com.bydawak.app

import android.app.Activity
import android.os.Looper
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import com.bydawak.app.data.ByDawakDb
import com.bydawak.app.data.Witness
import com.bydawak.app.ui.FloorActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/**
 * Starts the real Activity on a real Android runtime and checks it opens the
 * database, seeds, queries and shows rows without crashing - and that it stops
 * instead of showing a blank till when the database file has gone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FloorActivityTest {

    @After
    fun tearDown() {
        ByDawakDb.closeForTesting()
    }

    @Test
    fun startsLoadsRowsAndWritesAWitness() {
        val controller = Robolectric.buildActivity(FloorActivity::class.java).setup()
        val activity = controller.get()

        val rows = awaitRows(activity)
        assertEquals("list should hold the first page of the catalogue", 1000, rows)

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = context.getDatabasePath(ByDawakDb.DB_NAME)
        assertTrue("database file should exist", db.exists())
        assertTrue("database file should not be empty", db.length() > 0)
        // Read the bytes on disk with an independent SQLite connection.
        Class.forName("org.sqlite.JDBC")
        java.sql.DriverManager.getConnection("jdbc:sqlite:" + db.path).use { c ->
            c.createStatement().use { st ->
                st.executeQuery("SELECT COUNT(*) FROM medicine").use { rs ->
                    rs.next()
                    assertEquals(25069, rs.getInt(1))
                }
            }
        }

        val witness = Witness.read(File(context.filesDir, Witness.FILE_NAME))
        assertTrue("witness should record the whole catalogue", witness != null && witness.medicines == 25069L)

        val report = activity.findViewById<android.widget.TextView>(R.id.report).text.toString()
        assertTrue("report should show a cold start number: $report", report.contains("cold start to first frame"))
        assertFalse("nothing should have stopped: $report", report.contains("STOPPED"))
        assertTrue("the catalogue count should be on screen: $report", report.contains("25069 medicines"))
        assertTrue("sourced prices must show their date: $report", report.contains("prices from eg-drugs (fetched 2026-12-13): 20732"))
        assertTrue("unmatched prices must stay marked unchecked: $report", report.contains("prices still unchecked: 4197"))
    }

    @Test
    fun refusesToStartOnABlankDatabaseWhenDataWasSeen() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()

        // First run creates the database and the witness.
        ByDawakDb.open(context)
        ByDawakDb.closeForTesting()
        val db = context.getDatabasePath(ByDawakDb.DB_NAME)
        assertTrue(db.exists())

        // Simulate the disaster: the file disappears while the witness remembers data.
        db.delete()
        File(db.path + "-wal").delete()
        File(db.path + "-shm").delete()
        assertFalse(db.exists())

        val controller = Robolectric.buildActivity(FloorActivity::class.java).setup()
        val activity = controller.get()
        val text = awaitText(activity, "STOPPED")

        assertTrue("should have stopped: $text", text.contains("STOPPED"))
        assertTrue("should explain the file is missing: $text", text.contains("missing"))
        assertFalse("must not recreate a blank database", db.exists())
    }

    private fun awaitRows(activity: Activity): Int {
        val list = activity.findViewById<RecyclerView>(R.id.list)
        val deadline = System.currentTimeMillis() + 240_000
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            val count = list.adapter?.itemCount ?: 0
            if (count > 0) return count
            Thread.sleep(20)
        }
        return 0
    }

    private fun awaitText(activity: Activity, needle: String): String {
        val view = activity.findViewById<android.widget.TextView>(R.id.report)
        val deadline = System.currentTimeMillis() + 240_000
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            val text = view.text.toString()
            if (text.contains(needle)) return text
            Thread.sleep(20)
        }
        return view.text.toString()
    }
}
