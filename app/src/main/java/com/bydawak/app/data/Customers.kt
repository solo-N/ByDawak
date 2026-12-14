package com.bydawak.app.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase

/** A customer as the list shows them, with what they owe worked out from their bills. */
data class CustomerRow(
    val id: Long,
    val name: String,
    val phone: String,
    val note: String,
    val bills: Int,
    val owedCents: Long,
    val oldestDays: Long
) {
    val display: String get() = if (name.isNotBlank()) name else phone
}

/**
 * The customers behind the bills. A customer is only ever added or renamed here;
 * nothing removes one, because a saved bill points at them.
 */
object Customers {

    private val db: SQLiteDatabase get() = ByDawakDb.db

    /**
     * Everyone on file, with their bill count and what they still owe. Search
     * matches the name, the phone or the note, so a counter can find someone by
     * either.
     */
    fun list(search: String = "", now: Long = System.currentTimeMillis()): List<CustomerRow> {
        val out = ArrayList<CustomerRow>()
        val args = ArrayList<String>()
        val where = StringBuilder("WHERE 1 = 1")
        if (search.isNotBlank()) {
            val q = "%${search.trim()}%"
            where.append(" AND (c.name LIKE ? OR c.phone LIKE ? OR c.note LIKE ?)")
            args.add(q); args.add(q); args.add(q)
        }
        db.rawQuery(
            "SELECT c.id, c.name, COALESCE(c.phone, ''), COALESCE(c.note, '')," +
                " (SELECT COUNT(*) FROM invoice i WHERE i.customer_id = c.id AND i.status <> ?) AS bills," +
                " (SELECT COALESCE(SUM(i.total_cents - i.paid_cents), 0) FROM invoice i" +
                "   WHERE i.customer_id = c.id AND i.status <> ? AND i.total_cents > i.paid_cents) AS owed," +
                " (SELECT COALESCE(MIN(i.created_at), 0) FROM invoice i" +
                "   WHERE i.customer_id = c.id AND i.status <> ? AND i.total_cents > i.paid_cents) AS oldest" +
                " FROM customer c $where ORDER BY owed DESC, c.name COLLATE NOCASE",
            arrayOf(Bill.STATUS_DRAFT, Bill.STATUS_DRAFT, Bill.STATUS_DRAFT).plus(args)
        ).use { c ->
            while (c.moveToNext()) {
                val oldest = c.getLong(6)
                val days = if (oldest > 0) (now - oldest) / (24 * 60 * 60 * 1000L) else 0L
                out.add(
                    CustomerRow(
                        id = c.getLong(0),
                        name = c.getString(1) ?: "",
                        phone = c.getString(2) ?: "",
                        note = c.getString(3) ?: "",
                        bills = c.getInt(4),
                        owedCents = c.getLong(5),
                        oldestDays = days
                    )
                )
            }
        }
        return out
    }

    /** The bills of one customer, newest first. */
    fun billsFor(customerId: Long, limit: Int = 100): List<InvoiceRow> {
        val phone = phoneOf(customerId)
        if (phone.isBlank()) {
            return Invoices.list(limit = limit).filter { row ->
                db.rawQuery("SELECT 1 FROM invoice WHERE id = ? AND customer_id = ?",
                    arrayOf(row.id.toString(), customerId.toString())).use { it.moveToFirst() }
            }
        }
        return Invoices.list(search = phone, limit = limit)
    }

    fun phoneOf(customerId: Long): String {
        db.rawQuery("SELECT COALESCE(phone, '') FROM customer WHERE id = ?", arrayOf(customerId.toString())).use { c ->
            return if (c.moveToFirst()) c.getString(0) ?: "" else ""
        }
    }

    /** Adds a customer, or renames the one already on that phone number. */
    fun save(name: String, phone: String, note: String, now: Long = System.currentTimeMillis()): Long {
        val trimmedName = name.trim()
        val trimmedPhone = phone.trim()
        if (trimmedName.isBlank() && trimmedPhone.isBlank()) return 0L
        if (trimmedPhone.isNotBlank()) {
            db.rawQuery("SELECT id FROM customer WHERE phone = ? LIMIT 1", arrayOf(trimmedPhone)).use { c ->
                if (c.moveToFirst()) {
                    val id = c.getLong(0)
                    db.update("customer", ContentValues().apply {
                        if (trimmedName.isNotBlank()) put("name", trimmedName)
                        put("phone", trimmedPhone)
                        put("note", note)
                    }, "id = ?", arrayOf(id.toString()))
                    return id
                }
            }
        }
        val values = ContentValues().apply {
            put("name", if (trimmedName.isBlank()) trimmedPhone else trimmedName)
            put("phone", trimmedPhone)
            put("note", note)
            put("created_at", now)
        }
        return db.insert("customer", null, values)
    }

    /** The customer behind a phone number, if the shop already has one. */
    fun findByPhone(phone: String): CustomerRow? {
        if (phone.isBlank()) return null
        return list(search = phone).firstOrNull { it.phone == phone }
    }
}
