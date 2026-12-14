package com.bydawak.app

import android.content.ContentValues
import com.bydawak.app.data.Bill
import com.bydawak.app.data.BillLine
import com.bydawak.app.data.Bills
import com.bydawak.app.data.ByDawakDb
import com.bydawak.app.data.Invoices
import com.bydawak.app.data.Money
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The pack and the loose unit, priced the way his catalogue prices them, run
 * through the same code the till uses. Prints every number so the report can
 * quote the arithmetic instead of a verdict.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UnitsArithmeticTest {

    private val now = 1_766_000_000_000L

    private fun seedVildagluse(tabletPriceCents: Long): Long {
        ByDawakDb.open(RuntimeEnvironment.getApplication())
        val db = ByDawakDb.db
        val id = db.insertOrThrow("medicine", null, ContentValues().apply {
            put("name", "VILDAGLUSE PLUS 50/850 MG 30 TABS.")
            put("unit", "box")
            put("price_cents", 13650L)
            put("price_source", "seed")
            put("price_source_date", "2026-12-13")
            put("created_at", now)
        })
        db.insertOrThrow("medicine_unit", null, ContentValues().apply {
            put("medicine_id", id); put("level", 0); put("name", "tablet"); put("name_ar", "قرص")
            put("factor", 1); put("price_cents", tabletPriceCents); put("is_default", 0)
        })
        db.insertOrThrow("medicine_unit", null, ContentValues().apply {
            put("medicine_id", id); put("level", 1); put("name", "box"); put("name_ar", "علبة")
            put("factor", 30); put("price_cents", 13650L); put("is_default", 1)
        })
        return id
    }

    private fun dump(label: String, billId: Long) {
        println("---- $label")
        val db = ByDawakDb.db
        db.rawQuery(
            "SELECT number, subtotal_cents, discount_cents, delivery_cents, tax_cents, total_cents, paid_cents, status FROM invoice WHERE id = ?",
            arrayOf(billId.toString())
        ).use { c ->
            if (c.moveToFirst()) println("invoice ${c.getString(0)} subtotal=${Money.format(c.getLong(1))} discount=${Money.format(c.getLong(2))} delivery=${Money.format(c.getLong(3))} tax=${Money.format(c.getLong(4))} total=${Money.format(c.getLong(5))} paid=${Money.format(c.getLong(6))} status=${c.getString(7)}")
        }
        db.rawQuery(
            "SELECT name, unit_label, unit_factor, qty, unit_price_cents, discount_cents, line_total_cents FROM invoice_line WHERE invoice_id = ? ORDER BY position",
            arrayOf(billId.toString())
        ).use { c ->
            while (c.moveToNext()) println("line ${c.getString(0)} unit=${c.getString(1)} factor=${c.getInt(2)} qty=${c.getInt(3)} price=${Money.format(c.getLong(4))} disc=${Money.format(c.getLong(5))} total=${Money.format(c.getLong(6))}")
        }
        db.rawQuery("SELECT amount_cents, method FROM payment WHERE invoice_id = ? ORDER BY id", arrayOf(billId.toString())).use { c ->
            while (c.moveToNext()) println("payment ${Money.format(c.getLong(0))} ${c.getString(1)}")
        }
        println("owed now: ${Money.format(Invoices.owedOn(billId))}")
    }

    @Test
    fun packAndLooseAsHisCataloguePricesThem() {
        val medicineId = seedVildagluse(tabletPriceCents = 13650)
        val units = Bills.unitsFor(medicineId, 13650)
        println("---- units the till offers for VILDAGLUSE")
        units.forEach { println("option ${it.label} factor=${it.factor} price=${Money.format(it.priceCents)}") }

        val draft = Bills.load(Bills.createDraft(now))!!
        val id = Bills.save(
            draft.copy(
                customerName = "أ. محمود السيد",
                customerPhone = "+201001234567",
                lines = listOf(
                    BillLine(medicineId = medicineId, name = "VILDAGLUSE PLUS 50/850 MG 30 TABS.", unitLabel = "علبة", unitFactor = 30, qty = 1, unitPriceCents = 13650),
                    BillLine(medicineId = medicineId, name = "VILDAGLUSE PLUS 50/850 MG 30 TABS.", unitLabel = "قرص", unitFactor = 1, qty = 2, unitPriceCents = units.first { it.label == "قرص" }.priceCents)
                )
            ),
            Bill.STATUS_OPEN,
            now
        )
        val bill = Bills.load(id)!!
        println("bill subtotal=${Money.format(bill.subtotalCents)} total=${Money.format(bill.totalCents)}")
        Invoices.recordPayment(id, 10000, Bill.METHOD_CASH, now = now)
        dump("pack 1 + loose 2 at the catalogue's own loose price", id)
        assertEquals(13650L + 2 * 13650L, bill.subtotalCents)
    }

    @Test
    fun packAndLooseWithTheLoosePriceWorkedOutFromThePack() {
        val medicineId = seedVildagluse(tabletPriceCents = 455)
        val units = Bills.unitsFor(medicineId, 13650)
        println("---- units, loose price 136.50 / 30")
        units.forEach { println("option ${it.label} factor=${it.factor} price=${Money.format(it.priceCents)}") }

        val draft = Bills.load(Bills.createDraft(now))!!
        val id = Bills.save(
            draft.copy(
                customerName = "أ. سامي فؤاد",
                customerPhone = "+201009876543",
                discountCents = 500,
                deliveryCents = 1000,
                taxCents = 200,
                lines = listOf(
                    BillLine(medicineId = medicineId, name = "VILDAGLUSE PLUS 50/850 MG 30 TABS.", unitLabel = "علبة", unitFactor = 30, qty = 1, unitPriceCents = 13650),
                    BillLine(medicineId = medicineId, name = "VILDAGLUSE PLUS 50/850 MG 30 TABS.", unitLabel = "قرص", unitFactor = 1, qty = 3, unitPriceCents = 455, discountCents = 65)
                )
            ),
            Bill.STATUS_OPEN,
            now
        )
        val bill = Bills.load(id)!!
        println("bill subtotal=${Money.format(bill.subtotalCents)} total=${Money.format(bill.totalCents)}")
        Invoices.recordPayment(id, 10000, Bill.METHOD_CASH, now = now)
        dump("pack 1 + loose 3, with a bill discount, delivery, tax and a part payment", id)
        assertEquals(13650L + (3 * 455 - 65), bill.subtotalCents)
    }
}
