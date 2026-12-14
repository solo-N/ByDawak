package com.bydawak.app.data

import java.io.File

/**
 * A tiny record of what the database held the last time we saw it healthy.
 * If the database later comes back smaller or missing, the app stops and asks
 * instead of showing an empty till as if nothing happened.
 */
data class Witness(
    val schemaVersion: Int,
    val savedAt: Long,
    val medicines: Long,
    val invoices: Long,
    val customers: Long
) {
    fun encode(): String = buildString {
        append("schema=").append(schemaVersion).append('\n')
        append("saved_at=").append(savedAt).append('\n')
        append("medicines=").append(medicines).append('\n')
        append("invoices=").append(invoices).append('\n')
        append("customers=").append(customers).append('\n')
    }

    companion object {
        const val FILE_NAME = "db_witness.txt"

        fun read(file: File): Witness? {
            if (!file.exists()) return null
            return try {
                val map = file.readLines()
                    .mapNotNull { line ->
                        val i = line.indexOf('=')
                        if (i <= 0) null else line.substring(0, i) to line.substring(i + 1)
                    }
                    .toMap()
                Witness(
                    schemaVersion = map["schema"]?.toIntOrNull() ?: return null,
                    savedAt = map["saved_at"]?.toLongOrNull() ?: 0L,
                    medicines = map["medicines"]?.toLongOrNull() ?: 0L,
                    invoices = map["invoices"]?.toLongOrNull() ?: 0L,
                    customers = map["customers"]?.toLongOrNull() ?: 0L
                )
            } catch (e: Exception) {
                null
            }
        }

        fun write(file: File, witness: Witness) {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(witness.encode())
            if (!tmp.renameTo(file)) {
                file.writeText(witness.encode())
                tmp.delete()
            }
        }
    }
}
