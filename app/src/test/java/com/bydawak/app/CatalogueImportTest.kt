package com.bydawak.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.bydawak.app.data.ByDawakDb
import com.bydawak.app.data.CatalogueImporter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The catalogue import, measured and checked: exact row counts, no zero prices,
 * every seeded price marked as unchecked, a second import doing nothing, and a
 * shop-set price surviving a later catalogue.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CatalogueImportTest {

    @After
    fun tearDown() = ByDawakDb.closeForTesting()

    private fun count(db: SQLiteDatabase, sql: String): Long =
        db.rawQuery(sql, null).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }

    @Test
    fun importsOnceAndNeverOverwritesAShopPrice() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ByDawakDb.open(context)
        val db = ByDawakDb.db

        val started = System.nanoTime()
        val result = CatalogueImporter.import(context, db) { _, _ -> }
        val wallMs = (System.nanoTime() - started) / 1_000_000

        assertEquals("every medicine in the starter catalogue", 25069, result.medicines)
        assertEquals("every unit row in the starter catalogue", 33637, result.units)
        assertEquals(25069L, count(db, "SELECT COUNT(*) FROM medicine"))
        assertEquals(33637L, count(db, "SELECT COUNT(*) FROM medicine_unit"))
        assertEquals("no medicine may land with a zero price", 0L, count(db, "SELECT COUNT(*) FROM medicine WHERE price_cents <= 0"))
        assertEquals("prices sourced from the dated eg-drugs fetch", 20732L, count(db, "SELECT COUNT(*) FROM medicine WHERE price_source = 'eg-drugs' AND price_checked_at IS NOT NULL"))
        assertEquals("prices that could not be matched stay unchecked", 4197L, count(db, "SELECT COUNT(*) FROM medicine WHERE price_source = 'seed' AND price_checked_at IS NULL AND price_flag <> 'review'"))
        assertEquals("implausible prices are held for review", 140L, count(db, "SELECT COUNT(*) FROM medicine WHERE price_flag = 'review'"))
        assertEquals("barcodes filled from eg-drugs", 8410L, count(db, "SELECT COUNT(*) FROM medicine WHERE barcode IS NOT NULL AND barcode <> ''"))
        assertEquals("a sourced price carries its date", "2026-12-13", db.rawQuery("SELECT MAX(price_source_date) FROM medicine", null).use { c -> c.moveToFirst(); c.getString(0) })

        val dbBytes = File(db.path).length()
        println("CATALOGUE_IMPORT_WALL_MS=$wallMs DB_BYTES=$dbBytes")

        // The shop edits one price; a later catalogue must not touch it.
        val id = db.rawQuery("SELECT id FROM medicine ORDER BY name LIMIT 1", null).use { c -> c.moveToFirst(); c.getLong(0) }
        ByDawakDb.setShopPrice(id, 12345)
        db.execSQL("DELETE FROM app_meta WHERE key = ?", arrayOf(CatalogueImporter.META_SEEDED))

        val second = CatalogueImporter.import(context, db) { _, _ -> }
        assertEquals("a second import must add nothing", 0, second.medicines)
        db.rawQuery("SELECT price_cents, price_source, price_checked_at FROM medicine WHERE id = ?", arrayOf(id.toString())).use { c ->
            c.moveToFirst()
            assertEquals(12345L, c.getLong(0))
            assertEquals("shop", c.getString(1))
            assertTrue("a checked price has a timestamp", c.getLong(2) > 0)
        }
        assertTrue(CatalogueImporter.isSeeded(db))
    }
}
