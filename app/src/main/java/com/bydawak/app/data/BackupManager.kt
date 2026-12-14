package com.bydawak.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileChannel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Automatic, verified, rolling backups. A copy is only kept if it opens and
 * passes SQLite's quick_check and its row count matches the live database, so a
 * backup that exists is a backup that works.
 */
object BackupManager {

    const val KEEP = 14

    fun dir(context: Context): File = File(context.filesDir, "backups").apply { mkdirs() }

    fun latest(context: Context): File? =
        dir(context).listFiles { f -> f.isFile && f.name.endsWith(".db") }
            ?.maxByOrNull { it.name }

    fun lastBackupAgeMs(context: Context): Long {
        val f = latest(context) ?: return Long.MAX_VALUE
        return System.currentTimeMillis() - f.lastModified()
    }

    fun backup(context: Context, db: SQLiteDatabase, reason: String): File? {
        val src = File(db.path)
        if (!src.exists()) return null

        // Fold the write-ahead log back into the main file so the copy is complete.
        try {
            db.rawQuery("PRAGMA wal_checkpoint(FULL)", null).use { it.moveToFirst() }
        } catch (e: Exception) {
            return null
        }

        val liveMedicines = count(db, "medicine")
        val liveInvoices = count(db, "invoice")

        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val dst = File(dir(context), "bydawak-$stamp-$reason.db")
        if (!copy(src, dst)) {
            dst.delete()
            return null
        }
        if (!verify(dst, liveMedicines, liveInvoices)) {
            dst.delete()
            return null
        }
        prune(context)
        return dst
    }

    private fun count(db: SQLiteDatabase, table: String): Long =
        db.rawQuery("SELECT COUNT(*) FROM $table", null).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }

    private fun copy(src: File, dst: File): Boolean = try {
        RandomAccessFile(src, "r").use { input ->
            RandomAccessFile(dst, "rw").use { output ->
                output.setLength(0)
                val inCh = input.channel
                val outCh = output.channel
                var pos = 0L
                val size = inCh.size()
                while (pos < size) {
                    val moved = inCh.transferTo(pos, size - pos, outCh)
                    if (moved <= 0) break
                    pos += moved
                }
                outCh.force(true)
                pos == size
            }
        }
    } catch (e: Exception) {
        false
    }

    private fun verify(file: File, expectedMedicines: Long, expectedInvoices: Long): Boolean {
        var db: SQLiteDatabase? = null
        return try {
            db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
            val ok = db.rawQuery("PRAGMA quick_check", null).use { c -> c.moveToFirst() && c.getString(0) == "ok" }
            ok && count(db, "medicine") == expectedMedicines && count(db, "invoice") == expectedInvoices
        } catch (e: SQLiteException) {
            false
        } finally {
            db?.close()
        }
    }

    private fun prune(context: Context) {
        val all = dir(context).listFiles { f -> f.isFile && f.name.endsWith(".db") } ?: return
        if (all.size <= KEEP) return
        all.sortedBy { it.name }.dropLast(KEEP).forEach { it.delete() }
    }
}
