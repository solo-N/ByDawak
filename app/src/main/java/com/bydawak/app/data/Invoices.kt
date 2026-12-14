package com.bydawak.app.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase

/** One saved bill as the invoices list shows it. */
data class InvoiceRow(
    val id: Long,
    val number: String,
    val customerName: String,
    val customerPhone: String,
    val createdAt: Long,
    val dueAt: Long,
    val totalCents: Long,
    val paidCents: Long,
    val status: String,
    val paymentMethod: String,
    val deliveryState: String,
    val lineCount: Int
) {
    val remainingCents: Long get() = (totalCents - paidCents).coerceAtLeast(0)
    val overdue: Boolean get() = remainingCents > 0 && dueAt > 0 && dueAt < System.currentTimeMillis()
}

/** What a customer still owes, and how long the oldest unpaid bill has been waiting. */
data class CustomerBalance(
    val name: String,
    val phone: String,
    val owedCents: Long,
    val oldestDays: Long,
    val billCount: Int
)

data class Payment(val id: Long, val invoiceId: Long, val amountCents: Long, val method: String, val createdAt: Long)

/**
 * The invoices side of the database: which bills exist, what they still owe,
 * and every payment recorded against them. A payment never edits a bill's lines
 * and a bill is never deleted, so the history always adds up.
 */
object Invoices {

    const val DELIVERY_NONE = "none"
    const val DELIVERY_PENDING = "pending"
    const val DELIVERY_DONE = "delivered"

    private val db: SQLiteDatabase get() = ByDawakDb.db

    /**
     * Saved bills, newest first. Every argument narrows the list; null or 0 means
     * that filter is not applied.
     */
    fun list(
        fromMs: Long? = null,
        toMs: Long? = null,
        status: String? = null,
        overdueOnly: Boolean = false,
        deliveryState: String? = null,
        search: String? = null,
        limit: Int = 200,
        now: Long = System.currentTimeMillis()
    ): List<InvoiceRow> {
        val where = StringBuilder("WHERE status <> ?")
        val args = ArrayList<String>()
        args.add(Bill.STATUS_DRAFT)
        fromMs?.let { where.append(" AND created_at >= ?"); args.add(it.toString()) }
        toMs?.let { where.append(" AND created_at <= ?"); args.add(it.toString()) }
        status?.let { where.append(" AND status = ?"); args.add(it) }
        if (overdueOnly) {
            where.append(" AND total_cents > paid_cents AND due_at > 0 AND due_at < ?")
            args.add(now.toString())
        }
        deliveryState?.let { where.append(" AND delivery_state = ?"); args.add(it) }
        if (!search.isNullOrBlank()) {
            val q = "%${search.trim()}%"
            where.append(" AND (number LIKE ? OR customer_name LIKE ? OR customer_phone LIKE ?)")
            args.add(q); args.add(q); args.add(q)
        }
        args.add(limit.toString())
        val out = ArrayList<InvoiceRow>()
        db.rawQuery(
            "SELECT id, number, customer_name, customer_phone, created_at, due_at, total_cents," +
                " paid_cents, status, payment_method, delivery_state," +
                " (SELECT COUNT(*) FROM invoice_line l WHERE l.invoice_id = invoice.id)" +
                " FROM invoice $where ORDER BY created_at DESC, id DESC LIMIT ?",
            args.toTypedArray()
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    InvoiceRow(
                        id = c.getLong(0),
                        number = c.getString(1) ?: "",
                        customerName = c.getString(2) ?: "",
                        customerPhone = c.getString(3) ?: "",
                        createdAt = c.getLong(4),
                        dueAt = c.getLong(5),
                        totalCents = c.getLong(6),
                        paidCents = c.getLong(7),
                        status = c.getString(8) ?: Bill.STATUS_OPEN,
                        paymentMethod = c.getString(9) ?: Bill.METHOD_CASH,
                        deliveryState = c.getString(10) ?: DELIVERY_NONE,
                        lineCount = c.getInt(11)
                    )
                )
            }
        }
        return out
    }

    /** What one bill still owes, straight from its own row. */
    fun owedOn(invoiceId: Long): Long {
        db.rawQuery("SELECT total_cents, paid_cents FROM invoice WHERE id = ?", arrayOf(invoiceId.toString())).use { c ->
            if (!c.moveToFirst()) return 0L
            return (c.getLong(0) - c.getLong(1)).coerceAtLeast(0)
        }
    }

    /**
     * Records a payment against a bill: one row in the payment history and the
     * running total moved on the bill itself, in one transaction, so the two can
     * never disagree. Paying more than is owed is refused rather than stored.
     */
    fun recordPayment(
        invoiceId: Long,
        amountCents: Long,
        method: String = Bill.METHOD_CASH,
        note: String = "",
        now: Long = System.currentTimeMillis()
    ): Boolean {
        if (amountCents <= 0) return false
        db.beginTransaction()
        try {
            var total = 0L
            var paid = 0L
            db.rawQuery("SELECT total_cents, paid_cents FROM invoice WHERE id = ?", arrayOf(invoiceId.toString())).use { c ->
                if (!c.moveToFirst()) return false
                total = c.getLong(0)
                paid = c.getLong(1)
            }
            val owed = (total - paid).coerceAtLeast(0)
            if (owed == 0L) return false
            val applied = if (amountCents > owed) owed else amountCents
            val newPaid = paid + applied
            val status = if (newPaid >= total) Bill.STATUS_PAID else Bill.STATUS_OPEN
            db.insertOrThrow("payment", null, ContentValues().apply {
                put("invoice_id", invoiceId)
                put("amount_cents", applied)
                put("method", method)
                put("note", note)
                put("created_at", now)
            })
            db.update(
                "invoice",
                ContentValues().apply {
                    put("paid_cents", newPaid)
                    put("status", status)
                    put("updated_at", now)
                },
                "id = ?",
                arrayOf(invoiceId.toString())
            )
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    fun paymentsFor(invoiceId: Long): List<Payment> {
        val out = ArrayList<Payment>()
        db.rawQuery(
            "SELECT id, invoice_id, amount_cents, method, created_at FROM payment WHERE invoice_id = ? ORDER BY created_at, id",
            arrayOf(invoiceId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(Payment(c.getLong(0), c.getLong(1), c.getLong(2), c.getString(3) ?: "", c.getLong(4)))
            }
        }
        return out
    }

    /** Who owes what, oldest unpaid bill first, so the list reads as a chase list. */
    fun balances(now: Long = System.currentTimeMillis()): List<CustomerBalance> {
        val out = ArrayList<CustomerBalance>()
        db.rawQuery(
            "SELECT CASE WHEN customer_name <> '' THEN customer_name ELSE customer_phone END AS who," +
                " customer_phone, SUM(total_cents - paid_cents) AS owed, MIN(created_at) AS oldest, COUNT(*) AS bills" +
                " FROM invoice WHERE status <> ? AND total_cents > paid_cents" +
                " GROUP BY who, customer_phone ORDER BY owed DESC",
            arrayOf(Bill.STATUS_DRAFT)
        ).use { c ->
            while (c.moveToNext()) {
                val oldest = c.getLong(3)
                val days = if (oldest > 0) (now - oldest) / (24 * 60 * 60 * 1000L) else 0L
                out.add(CustomerBalance(c.getString(0) ?: "", c.getString(1) ?: "", c.getLong(2), days, c.getInt(4)))
            }
        }
        return out
    }

    /** Owed money split by how long it has been owed. */
    fun ageing(now: Long = System.currentTimeMillis()): Map<String, Long> {
        val buckets = linkedMapOf("0-30" to 0L, "31-60" to 0L, "61-90" to 0L, "90+" to 0L)
        db.rawQuery(
            "SELECT created_at, total_cents - paid_cents FROM invoice" +
                " WHERE status <> ? AND total_cents > paid_cents",
            arrayOf(Bill.STATUS_DRAFT)
        ).use { c ->
            while (c.moveToNext()) {
                val days = if (c.getLong(0) > 0) (now - c.getLong(0)) / (24 * 60 * 60 * 1000L) else 0L
                val key = when {
                    days <= 30 -> "0-30"
                    days <= 60 -> "31-60"
                    days <= 90 -> "61-90"
                    else -> "90+"
                }
                buckets[key] = buckets.getValue(key) + c.getLong(1)
            }
        }
        return buckets
    }

    /** Sets when a bill is due and where its delivery stands. */
    fun setDueAndDelivery(invoiceId: Long, dueAt: Long?, deliveryState: String?) {
        val values = ContentValues()
        dueAt?.let { values.put("due_at", it) }
        deliveryState?.let { values.put("delivery_state", it) }
        if (values.size() == 0) return
        db.update("invoice", values, "id = ?", arrayOf(invoiceId.toString()))
    }
}
