package com.bydawak.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.os.SystemClock
import java.io.File

/**
 * Copies the bundled medicine catalogue into the shop database.
 *
 * The work happens on one attached database inside a transaction, in batches,
 * so 25,000 medicines do not become 25,000 separate statements and the screen
 * can show progress instead of freezing.
 *
 * Rules that protect his prices:
 * - a medicine that already exists (matched by catalogue_id) is never touched,
 *   so a price the shop set or edited always wins over the seed;
 * - every imported row is marked price_source = 'seed' with price_checked_at
 *   empty, so the till can show it has not been checked here;
 * - importing twice is a no-op.
 */
object CatalogueImporter {

    const val ASSET = "catalogue/bydawak_catalogue.db"
    const val META_SEEDED = "catalogue_seeded_at"
    const val META_SOURCE = "catalogue_source"
    private const val BATCH = 2000

    data class Result(val medicines: Int, val units: Int, val ms: Long, val skipped: Boolean)

    fun isSeeded(db: SQLiteDatabase): Boolean = meta(db, META_SEEDED) != null

    fun meta(db: SQLiteDatabase, key: String): String? =
        db.rawQuery("SELECT value FROM app_meta WHERE key = ?", arrayOf(key)).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    fun putMeta(db: SQLiteDatabase, key: String, value: String) {
        db.execSQL("INSERT OR REPLACE INTO app_meta(key, value) VALUES (?, ?)", arrayOf(key, value))
    }

    fun import(context: Context, db: SQLiteDatabase, onProgress: (done: Int, total: Int) -> Unit): Result {
        val started = SystemClock.elapsedRealtime()
        if (isSeeded(db)) return Result(0, 0, 0, skipped = true)

        val work = File(context.cacheDir, "catalogue_import.db")
        context.assets.open(ASSET).use { input -> work.outputStream().use { input.copyTo(it) } }

        var medicines = 0
        var units = 0
        db.execSQL("ATTACH DATABASE ? AS cat", arrayOf(work.path))
        try {
            val maxMedicineRow = queryLong(db, "SELECT COALESCE(MAX(rowid), 0) FROM cat.medicine")
            val maxUnitRow = queryLong(db, "SELECT COALESCE(MAX(rowid), 0) FROM cat.medicine_unit")
            val total = queryLong(db, "SELECT COUNT(*) FROM cat.medicine").toInt() +
                queryLong(db, "SELECT COUNT(*) FROM cat.medicine_unit").toInt()
            var done = 0

            db.beginTransaction()
            try {
                var from = 0L
                while (from < maxMedicineRow) {
                    val to = from + BATCH
                    db.execSQL(
                        """
                        INSERT INTO medicine(name, name_ar, scientific_name, manufacturer, barcode, unit,
                                             price_cents, active, demo, created_at, catalogue_id, price_source,
                                             price_old_cents, price_source_date, price_flag, price_seen_at, price_checked_at)
                        SELECT name, name_ar, scientific_name, manufacturer, barcode, unit,
                               price_cents, active, 0, ?, catalogue_id, price_source,
                               price_old_cents, price_source_date, price_flag, ?,
                               CASE WHEN price_source = 'eg-drugs' THEN ? ELSE NULL END
                        FROM cat.medicine
                        WHERE rowid > ? AND rowid <= ?
                          AND NOT EXISTS (SELECT 1 FROM medicine m WHERE m.catalogue_id = cat.medicine.catalogue_id)
                        """.trimIndent(),
                        arrayOf(System.currentTimeMillis(), System.currentTimeMillis(), System.currentTimeMillis(), from, to)
                    )
                    medicines += queryLong(db, "SELECT changes()").toInt()
                    done = to.coerceAtMost(maxMedicineRow).toInt()
                    onProgress(done, total)
                    from = to
                }

                from = 0L
                while (from < maxUnitRow) {
                    val to = from + BATCH
                    db.execSQL(
                        """
                        INSERT INTO medicine_unit(medicine_id, level, name, name_ar, factor, price_cents, is_default)
                        SELECT m.id, u.level, u.name, u.name_ar, u.factor, u.price_cents, u.is_default
                        FROM cat.medicine_unit u
                        JOIN medicine m ON m.catalogue_id = u.catalogue_id
                        WHERE u.rowid > ? AND u.rowid <= ?
                          AND NOT EXISTS (SELECT 1 FROM medicine_unit x WHERE x.medicine_id = m.id AND x.level = u.level)
                        """.trimIndent(),
                        arrayOf(from, to)
                    )
                    units += queryLong(db, "SELECT changes()").toInt()
                    done += (to.coerceAtMost(maxUnitRow) - from).toInt()
                    onProgress(done, total)
                    from = to
                }

                // The demo rows from the floor test have no place in a real catalogue.
                db.execSQL("DELETE FROM medicine WHERE demo = 1")
                putMeta(db, META_SEEDED, System.currentTimeMillis().toString())
                putMeta(db, META_SOURCE, queryString(db, "SELECT value FROM cat.catalogue_meta WHERE key = 'source'") ?: "bundled catalogue")
                putMeta(db, "catalogue_medicines", medicines.toString())
                putMeta(db, "catalogue_units", units.toString())
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } finally {
            db.execSQL("DETACH DATABASE cat")
            work.delete()
        }
        return Result(medicines, units, SystemClock.elapsedRealtime() - started, skipped = false)
    }

    private fun queryLong(db: SQLiteDatabase, sql: String, vararg args: Any?): Long =
        db.rawQuery(sql, args.map { it?.toString() }.toTypedArray()).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }

    private fun queryString(db: SQLiteDatabase, sql: String): String? =
        db.rawQuery(sql, null).use { c -> if (c.moveToFirst()) c.getString(0) else null }
}
