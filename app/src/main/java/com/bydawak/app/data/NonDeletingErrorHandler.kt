package com.bydawak.app.data

import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Android's default handler DELETES a database it thinks is corrupt and retries
 * the open, which silently gives the app an empty database. This one never
 * deletes: it copies whatever is on disk aside, then throws so the app stops and
 * tells the user, and a human can decide.
 */
class NonDeletingErrorHandler(
    private val context: Context,
    private val dbFile: File
) : DatabaseErrorHandler {

    override fun onCorruption(dbObj: SQLiteDatabase) {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val dir = File(context.filesDir, "corruption").apply { mkdirs() }
        val saved = ArrayList<String>()
        for (suffix in listOf("", "-wal", "-shm", "-journal")) {
            val src = File(dbFile.path + suffix)
            if (src.exists() && src.length() > 0) {
                val dst = File(dir, "bydawak-$stamp.db$suffix")
                try {
                    src.copyTo(dst, overwrite = true)
                    saved.add(dst.name)
                } catch (e: Exception) {
                    // keep going: preserving one file is better than none
                }
            }
        }
        throw SQLiteException(
            "Database reported as corrupt. Nothing was deleted. Preserved: " +
                if (saved.isEmpty()) "nothing (copy failed)" else saved.joinToString(", ")
        )
    }
}
