package com.bydawak.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.os.SystemClock
import java.io.File
import java.util.concurrent.Executors

class DataMissingException(val reason: FailReason, message: String) : IllegalStateException(message)

data class Medicine(val id: Long, val name: String, val priceCents: Long, val priceSource: String, val priceFlag: String)

data class Counts(val medicines: Long, val invoices: Long, val customers: Long)

data class OpenReport(
    val openMs: Long,
    val decision: String,
    val dbPath: String,
    val sizeBytes: Long,
    val counts: Counts,
    val backupMs: Long,
    val backupName: String?
)

/**
 * Single owner of the database. Opened exactly once, off the main thread, with
 * a handler that never deletes, a schema version that only moves forward inside
 * a transaction, a witness that remembers what the data looked like, and a
 * verified backup after every open that needs one.
 */
object ByDawakDb {

    const val DB_NAME = "bydawak.db"
    private const val BACKUP_EVERY_MS = 6 * 60 * 60 * 1000L

    private val lock = Any()
    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "bydawak-db").apply { isDaemon = true } }

    @Volatile private var database: SQLiteDatabase? = null
    @Volatile private var lastReport: OpenReport? = null

    val db: SQLiteDatabase get() = database ?: throw IllegalStateException("database is not open")
    val report: OpenReport? get() = lastReport

    fun runInBackground(block: () -> Unit) { io.execute(block) }

    fun open(context: Context): OpenReport = synchronized(lock) {
        lastReport?.let { return it }
        val started = SystemClock.elapsedRealtime()

        val file = context.getDatabasePath(DB_NAME)
        file.parentFile?.mkdirs()
        val existedBefore = file.exists() && file.length() > 0L
        val witnessFile = File(context.filesDir, Witness.FILE_NAME)
        val witness = Witness.read(witnessFile)

        // Refuse before opening: openDatabase would create a blank file on disk.
        val preCheck = SchemaPolicy.decide(existedBefore, witness != null, 0, Schema.VERSION)
        if (preCheck is OpenDecision.Fail) throw DataMissingException(preCheck.reason, failMessage(preCheck.reason, preCheck.version))

        // openOrCreate only ever creates the file here, after the check above
        // proved there is no witness saying data used to be here.
        val opened = SQLiteDatabase.openOrCreateDatabase(
            file.path, null, NonDeletingErrorHandler(context, file)
        )

        try {
            opened.setForeignKeyConstraintsEnabled(true)
            readPragma(opened, "PRAGMA journal_mode=WAL")
            readPragma(opened, "PRAGMA synchronous=FULL")

            val version = opened.version
            val decision = SchemaPolicy.decide(true, witness != null, version, Schema.VERSION)
            val decisionText = when (decision) {
                is OpenDecision.Fresh -> {
                    migrate(opened, 0)
                    "fresh install (schema v${Schema.VERSION} created)"
                }
                is OpenDecision.Migrate -> {
                    migrate(opened, decision.from)
                    "migrated from v${decision.from} to v${Schema.VERSION}"
                }
                is OpenDecision.Current -> "existing database, schema v${version}"
                is OpenDecision.Fail -> throw DataMissingException(decision.reason, failMessage(decision.reason, decision.version))
            }

            val counts = countsOf(opened)
            val openMs = SystemClock.elapsedRealtime() - started

            var backupMs = 0L
            var backupName: String? = null
            val hasData = counts.medicines + counts.invoices + counts.customers > 0L
            if (hasData && BackupManager.lastBackupAgeMs(context) > BACKUP_EVERY_MS) {
                val t = SystemClock.elapsedRealtime()
                val made = BackupManager.backup(context, opened, "open")
                backupMs = SystemClock.elapsedRealtime() - t
                backupName = made?.name
            }

            Witness.write(
                witnessFile,
                Witness(
                    schemaVersion = Schema.VERSION,
                    savedAt = System.currentTimeMillis(),
                    medicines = counts.medicines,
                    invoices = counts.invoices,
                    customers = counts.customers
                )
            )

            val report = OpenReport(
                openMs = openMs,
                decision = decisionText,
                dbPath = file.path,
                sizeBytes = file.length(),
                counts = counts,
                backupMs = backupMs,
                backupName = backupName
            )
            database = opened
            lastReport = report
            report
        } catch (e: Throwable) {
            opened.close()
            throw e
        }
    }

    private fun failMessage(reason: FailReason, version: Int): String = when (reason) {
        FailReason.MISSING_WITH_WITNESS ->
            "The database file is missing but this app has seen data before. Nothing was deleted by this app."
        FailReason.EMPTY_WITH_WITNESS ->
            "The database file is empty but this app has seen data before. Nothing was deleted by this app."
        FailReason.FUTURE_VERSION ->
            "This database was written by a newer version of the app (v$version)."
    }

    /** Test-only: forget the open handle so a test can start from a clean slate. */
    fun closeForTesting() {
        synchronized(lock) {
            try { database?.close() } catch (e: Exception) { }
            database = null
            lastReport = null
        }
    }

    private fun readPragma(db: SQLiteDatabase, sql: String) {
        db.rawQuery(sql, null).use { it.moveToFirst() }
    }

    private fun migrate(db: SQLiteDatabase, from: Int) {
        val statements = Schema.statementsAfter(from)
        db.beginTransaction()
        try {
            statements.forEach { db.execSQL(it) }
            db.version = Schema.VERSION
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun counts(): Counts = countsOf(db)

    private fun countsOf(d: SQLiteDatabase): Counts = Counts(
        medicines = countOf(d, "medicine"),
        invoices = countOf(d, "invoice"),
        customers = countOf(d, "customer")
    )

    private fun countOf(db: SQLiteDatabase, table: String): Long =
        db.rawQuery("SELECT COUNT(*) FROM $table", null).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }

    /** Returns the time the query and mapping took, in milliseconds. */
    fun loadMedicines(limit: Int): Pair<List<Medicine>, Long> {
        val started = SystemClock.elapsedRealtime()
        val rows = ArrayList<Medicine>(minOf(limit, 5000))
        db.rawQuery(
            "SELECT id, name, price_cents, price_source, price_flag FROM medicine WHERE active = 1 " +
                "ORDER BY name COLLATE NOCASE LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) rows.add(Medicine(c.getLong(0), c.getString(1), c.getLong(2), c.getString(3), c.getString(4)))
        }
        return rows to (SystemClock.elapsedRealtime() - started)
    }

    data class CatalogueStats(
        val medicines: Long,
        val units: Long,
        val uncheckedPrices: Long,
        val reviewPrices: Long,
        val sourcedPrices: Long,
        val withBarcode: Long,
        val sourceDate: String?,
        val dbSizeBytes: Long
    )

    fun catalogueStats(): CatalogueStats {
        val d = db
        return CatalogueStats(
            medicines = countOf(d, "medicine"),
            units = countOf(d, "medicine_unit"),
            uncheckedPrices = d.rawQuery("SELECT COUNT(*) FROM medicine WHERE price_source = 'seed' AND price_flag <> 'review'", null)
                .use { c -> if (c.moveToFirst()) c.getLong(0) else 0L },
            reviewPrices = d.rawQuery("SELECT COUNT(*) FROM medicine WHERE price_flag = 'review'", null)
                .use { c -> if (c.moveToFirst()) c.getLong(0) else 0L },
            sourcedPrices = d.rawQuery("SELECT COUNT(*) FROM medicine WHERE price_source = 'eg-drugs'", null)
                .use { c -> if (c.moveToFirst()) c.getLong(0) else 0L },
            withBarcode = d.rawQuery("SELECT COUNT(*) FROM medicine WHERE barcode IS NOT NULL AND barcode <> ''", null)
                .use { c -> if (c.moveToFirst()) c.getLong(0) else 0L },
            sourceDate = d.rawQuery("SELECT MAX(price_source_date) FROM medicine", null)
                .use { c -> if (c.moveToFirst()) c.getString(0) else null },
            dbSizeBytes = File(d.path).length()
        )
    }

    /** Record what the data looks like now, so a later empty database is recognised as wrong. */
    fun refreshWitness(context: Context) {
        val c = countsOf(db)
        Witness.write(
            File(context.filesDir, Witness.FILE_NAME),
            Witness(Schema.VERSION, System.currentTimeMillis(), c.medicines, c.invoices, c.customers)
        )
    }

    /** A price the shop sets is theirs from then on: it is marked checked and never overwritten by a seed. */
    fun setShopPrice(medicineId: Long, priceCents: Long) {
        db.execSQL(
            "UPDATE medicine SET price_cents = ?, price_source = 'shop', price_checked_at = ? WHERE id = ?",
            arrayOf(priceCents, System.currentTimeMillis(), medicineId)
        )
    }

}
