package com.bydawak.app.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase

/** Money is integer piastres everywhere; the till only ever formats it for the screen. */
object Money {
    fun format(cents: Long): String {
        val neg = cents < 0
        val v = if (neg) -cents else cents
        val whole = v / 100
        val frac = v % 100
        val s = "$whole.${if (frac < 10) "0$frac" else "$frac"}"
        return if (neg) "-$s" else s
    }

    /** "54", "54.5", "54.50" and "1,250" all read the way a person types them. */
    fun parse(text: String): Long? {
        val cleaned = text.trim().replace(",", "").replace("٫", ".")
        if (cleaned.isEmpty()) return 0L
        if (!Regex("^\\d{0,9}(\\.\\d{0,2})?$").matches(cleaned)) return null
        val parts = cleaned.split(".")
        val whole = parts[0].ifEmpty { "0" }.toLongOrNull() ?: return null
        val frac = if (parts.size > 1) parts[1].padEnd(2, '0').take(2).toLongOrNull() ?: 0L else 0L
        return whole * 100 + frac
    }
}

data class BillLine(
    val id: Long = 0,
    val medicineId: Long? = null,
    val name: String,
    val unitLabel: String = "علبة",
    val unitFactor: Int = 1,
    val qty: Int = 1,
    val unitPriceCents: Long = 0,
    val discountCents: Long = 0
) {
    val grossCents: Long get() = unitPriceCents * qty
    val totalCents: Long get() = (grossCents - discountCents).coerceAtLeast(0)
}

data class Bill(
    val id: Long = 0,
    val number: String = "",
    val status: String = Bill.STATUS_DRAFT,
    val customerName: String = "",
    val customerPhone: String = "",
    val customerAddress: String = "",
    val deliveryCents: Long = 0,
    val taxCents: Long = 0,
    val discountCents: Long = 0,
    val paidCents: Long = 0,
    val paymentMethod: String = Bill.METHOD_CASH,
    val note: String = "",
    val createdAt: Long = 0,
    val lineCount: Int = 0,
    val lines: List<BillLine> = emptyList()
) {
    /** Sum of the lines after their own discounts. */
    val subtotalCents: Long get() = lines.sumOf { it.totalCents }

    /** What the customer owes: lines, less the bill discount, plus delivery and tax. */
    val totalCents: Long get() = (subtotalCents - discountCents + deliveryCents + taxCents).coerceAtLeast(0)

    val remainingCents: Long get() = (totalCents - paidCents).coerceAtLeast(0)

    companion object {
        const val STATUS_DRAFT = "draft"
        const val STATUS_OPEN = "open"
        const val STATUS_PAID = "paid"
        const val METHOD_CASH = "cash"
        const val METHOD_CREDIT = "credit"
    }
}

data class UnitOption(val label: String, val factor: Int, val priceCents: Long)

/**
 * Bills as the database holds them: a draft tab and a saved bill are the same
 * row, told apart by status. Nothing here deletes a saved bill.
 */
object Bills {

    /** Draft numbers are placeholders; a bill is numbered for real when it is saved. */
    const val DRAFT_PREFIX = "tmp-"

    private val db: SQLiteDatabase get() = ByDawakDb.db

    fun openDrafts(): List<Bill> {
        val out = ArrayList<Bill>()
        db.rawQuery(
            "SELECT id, number, status, customer_name, customer_phone, customer_address," +
                " delivery_cents, tax_cents, discount_cents, paid_cents, payment_method, note," +
                " created_at, (SELECT COUNT(*) FROM invoice_line l WHERE l.invoice_id = invoice.id)" +
                " FROM invoice WHERE status = ? ORDER BY updated_at DESC, id DESC",
            arrayOf(Bill.STATUS_DRAFT)
        ).use { c ->
            while (c.moveToNext()) out.add(readHeader(c))
        }
        return out
    }

    fun createDraft(now: Long = System.currentTimeMillis()): Long {
        // The number column is unique, so a draft carries a placeholder until it is
        // saved and gets its real number. Two tabs open at once must both exist.
        val values = ContentValues().apply {
            put("number", DRAFT_PREFIX + now + "-" + System.nanoTime())
            put("created_at", now)
            put("updated_at", now)
            put("status", Bill.STATUS_DRAFT)
        }
        return db.insertOrThrow("invoice", null, values)
    }

    fun load(billId: Long): Bill? {
        db.rawQuery(
            "SELECT id, number, status, customer_name, customer_phone, customer_address," +
                " delivery_cents, tax_cents, discount_cents, paid_cents, payment_method, note," +
                " created_at FROM invoice WHERE id = ?",
            arrayOf(billId.toString())
        ).use { c ->
            if (!c.moveToFirst()) return null
            return readHeader(c).copy(lines = linesOf(billId))
        }
    }

    fun linesOf(billId: Long): List<BillLine> {
        val out = ArrayList<BillLine>()
        db.rawQuery(
            "SELECT id, medicine_id, name, unit_label, unit_factor, qty, unit_price_cents," +
                " discount_cents FROM invoice_line WHERE invoice_id = ? ORDER BY position, id",
            arrayOf(billId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    BillLine(
                        id = c.getLong(0),
                        medicineId = if (c.isNull(1)) null else c.getLong(1),
                        name = c.getString(2),
                        unitLabel = c.getString(3),
                        unitFactor = c.getInt(4),
                        qty = c.getInt(5),
                        unitPriceCents = c.getLong(6),
                        discountCents = c.getLong(7)
                    )
                )
            }
        }
        return out
    }

    /**
     * Writes the bill and its lines in one transaction. A saved bill keeps its
     * number; a draft is numbered the moment it is saved, from its own id, so
     * numbers never repeat and never get reissued.
     */
    fun save(bill: Bill, status: String, now: Long = System.currentTimeMillis()): Long = db.inTransaction {
        val id = if (bill.id != 0L) bill.id else createDraft(now)
        val number = if (bill.number.isNotEmpty() && !bill.number.startsWith(DRAFT_PREFIX)) bill.number
        else String.format("%05d", id)
        val values = ContentValues().apply {
            put("number", number)
            put("status", status)
            put("customer_name", bill.customerName)
            put("customer_phone", bill.customerPhone)
            put("customer_address", bill.customerAddress)
            put("subtotal_cents", bill.subtotalCents)
            put("discount_cents", bill.discountCents)
            put("delivery_cents", bill.deliveryCents)
            put("tax_cents", bill.taxCents)
            put("total_cents", bill.totalCents)
            put("paid_cents", bill.paidCents)
            put("payment_method", bill.paymentMethod)
            put("note", bill.note)
            put("updated_at", now)
        }
        db.update("invoice", values, "id = ?", arrayOf(id.toString()))
        db.delete("invoice_line", "invoice_id = ?", arrayOf(id.toString()))
        bill.lines.forEachIndexed { index, line ->
            val lv = ContentValues().apply {
                put("invoice_id", id)
                put("medicine_id", line.medicineId)
                put("name", line.name)
                put("unit_label", line.unitLabel)
                put("unit_factor", line.unitFactor)
                put("qty", line.qty)
                put("unit_price_cents", line.unitPriceCents)
                put("discount_cents", line.discountCents)
                put("line_total_cents", line.totalCents)
                put("position", index)
            }
            db.insertOrThrow("invoice_line", null, lv)
        }
        if (bill.customerName.isNotBlank() || bill.customerPhone.isNotBlank()) {
            // The bill has to point at the customer, or their balance and their bill
            // list can never be read back from the bill side.
            val customerId = rememberCustomer(bill.customerName, bill.customerPhone, bill.customerAddress)
            if (customerId > 0) {
                db.update("invoice", ContentValues().apply { put("customer_id", customerId) },
                    "id = ?", arrayOf(id.toString()))
            }
        }
        id
    }

    /** Drops an empty draft tab. Only ever a draft: a saved bill is never deleted. */
    fun discardDraft(billId: Long) {
        db.delete("invoice_line", "invoice_id = ? AND ? = (SELECT status FROM invoice WHERE id = ?)",
            arrayOf(billId.toString(), Bill.STATUS_DRAFT, billId.toString()))
        db.delete("invoice", "id = ? AND status = ?", arrayOf(billId.toString(), Bill.STATUS_DRAFT))
    }

    fun searchMedicines(query: String, limit: Int = 8): List<Medicine> {
        val q = query.trim()
        val out = ArrayList<Medicine>()
        val sql: String
        val args: Array<String>
        if (q.isEmpty()) {
            sql = "SELECT id, name, price_cents, price_source, price_flag FROM medicine" +
                " WHERE active = 1 ORDER BY name COLLATE NOCASE LIMIT ?"
            args = arrayOf(limit.toString())
        } else {
            sql = "SELECT id, name, price_cents, price_source, price_flag FROM medicine" +
                " WHERE active = 1 AND (barcode = ? OR name LIKE ? COLLATE NOCASE OR name_ar LIKE ?)" +
                " ORDER BY CASE WHEN barcode = ? THEN 0 WHEN name LIKE ? COLLATE NOCASE THEN 1 ELSE 2 END," +
                " name COLLATE NOCASE LIMIT ?"
            args = arrayOf(q, "%$q%", "%$q%", q, "$q%", limit.toString())
        }
        db.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                out.add(Medicine(c.getLong(0), c.getString(1), c.getLong(2), c.getString(3), c.getString(4)))
            }
        }
        return out
    }

    /** The units a medicine is sold in, box first, then strip, then tablet. */
    fun unitsFor(medicineId: Long, basePriceCents: Long): List<UnitOption> {
        val out = ArrayList<UnitOption>()
        db.rawQuery(
            "SELECT name, name_ar, factor, price_cents FROM medicine_unit WHERE medicine_id = ? ORDER BY level, factor DESC",
            arrayOf(medicineId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val price = if (c.getLong(3) > 0) c.getLong(3) else basePriceCents * c.getInt(2)
                // His rule: the chrome is Arabic, so the unit reads Arabic even though the
                // catalogue stores the English name too.
                val label = c.getString(1)?.takeIf { it.isNotBlank() } ?: c.getString(0)
                out.add(UnitOption(label, c.getInt(2), price))
            }
        }
        if (out.isEmpty()) out.add(UnitOption("علبة", 1, basePriceCents))
        return out
    }

    private fun rememberCustomer(name: String, phone: String, address: String): Long {
        if (phone.isNotBlank()) {
            db.rawQuery("SELECT id FROM customer WHERE phone = ? LIMIT 1", arrayOf(phone)).use { c ->
                if (c.moveToFirst()) {
                    val values = ContentValues().apply {
                        if (name.isNotBlank()) put("name", name)
                        if (address.isNotBlank()) put("note", address)
                    }
                    if (values.size() > 0) db.update("customer", values, "id = ?", arrayOf(c.getLong(0).toString()))
                    return c.getLong(0)
                }
            }
        } else {
            db.rawQuery("SELECT id FROM customer WHERE name = ? COLLATE NOCASE LIMIT 1", arrayOf(name)).use { c ->
                if (c.moveToFirst()) return c.getLong(0)
            }
        }
        val values = ContentValues().apply {
            put("name", if (name.isBlank()) phone else name)
            put("phone", phone)
            put("note", address)
            put("created_at", System.currentTimeMillis())
        }
        return db.insert("customer", null, values)
    }

    private fun readHeader(c: Cursor): Bill = Bill(
        id = c.getLong(0),
        number = c.getString(1) ?: "",
        status = c.getString(2) ?: Bill.STATUS_DRAFT,
        customerName = c.getString(3) ?: "",
        customerPhone = c.getString(4) ?: "",
        customerAddress = c.getString(5) ?: "",
        deliveryCents = c.getLong(6),
        taxCents = c.getLong(7),
        discountCents = c.getLong(8),
        paidCents = c.getLong(9),
        paymentMethod = c.getString(10) ?: Bill.METHOD_CASH,
        note = c.getString(11) ?: "",
        createdAt = c.getLong(12),
        lineCount = if (c.columnCount > 13) c.getInt(13) else 0
    )
}

/** SQLite has no nested-transaction helper on the raw API, so keep it small and explicit. */
private inline fun <T> SQLiteDatabase.inTransaction(block: () -> T): T {
    beginTransaction()
    try {
        val result = block()
        setTransactionSuccessful()
        return result
    } finally {
        endTransaction()
    }
}
