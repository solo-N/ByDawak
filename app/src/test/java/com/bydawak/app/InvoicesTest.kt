package com.bydawak.app

import com.bydawak.app.data.Bill
import com.bydawak.app.data.BillLine
import com.bydawak.app.data.Bills
import com.bydawak.app.data.ByDawakDb
import com.bydawak.app.data.Invoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The invoices list, its filters, and payments against a bill, on a real database. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InvoicesTest {

    private val day = 24L * 60 * 60 * 1000

    private fun savedBill(name: String, phone: String, cents: Long, createdAt: Long): Long {
        ByDawakDb.open(RuntimeEnvironment.getApplication())
        val id = Bills.createDraft(createdAt)
        val draft = Bills.load(id)!!
        return Bills.save(
            draft.copy(
                customerName = name,
                customerPhone = phone,
                lines = listOf(BillLine(name = "PANADOL EXTRA 24 F.C. TABS", qty = 1, unitPriceCents = cents))
            ),
            Bill.STATUS_OPEN,
            createdAt
        )
    }

    @Test
    fun aPaymentMovesTheBillToPaidAndIsKept() {
        val id = savedBill("أ. محمود السيد", "+201001234567", 20000, System.currentTimeMillis())
        assertTrue(Invoices.recordPayment(id, 5000))
        assertEquals(15000, Invoices.owedOn(id))
        assertEquals(Bill.STATUS_OPEN, Invoices.list().first { it.id == id }.status)
        assertTrue(Invoices.recordPayment(id, 15000))
        assertEquals(0, Invoices.owedOn(id))
        assertEquals(Bill.STATUS_PAID, Invoices.list().first { it.id == id }.status)
        assertEquals(2, Invoices.paymentsFor(id).size)
        assertEquals(20000, Invoices.paymentsFor(id).sumOf { it.amountCents })
    }

    @Test
    fun payingMoreThanIsOwedStopsAtTheTotal() {
        val id = savedBill("أ. سامي", "+201009999999", 10000, System.currentTimeMillis())
        assertTrue(Invoices.recordPayment(id, 25000))
        assertEquals(0, Invoices.owedOn(id))
        assertEquals(10000, Invoices.paymentsFor(id).single().amountCents)
        assertTrue(!Invoices.recordPayment(id, 500))
    }

    @Test
    fun filtersAndAgeingReadTheSameRows() {
        val now = System.currentTimeMillis()
        val old = savedBill("أ. قديم", "+201000000001", 30000, now - 100 * day)
        val recent = savedBill("أ. جديد", "+201000000002", 12000, now - 5 * day)
        Invoices.setDueAndDelivery(old, now - 10 * day, Invoices.DELIVERY_PENDING)

        val overdue = Invoices.list(overdueOnly = true)
        assertTrue(overdue.any { it.id == old })
        assertTrue(overdue.none { it.id == recent })

        assertTrue(Invoices.list(deliveryState = Invoices.DELIVERY_PENDING).any { it.id == old })
        assertTrue(Invoices.list(search = "جديد").any { it.id == recent })
        assertTrue(Invoices.list(search = "+201000000001").any { it.id == old })

        val buckets = Invoices.ageing(now)
        assertEquals(30000L, buckets["90+"])
        assertEquals(12000L, buckets["0-30"])

        val balances = Invoices.balances(now)
        assertTrue(balances.any { it.name == "أ. قديم" && it.owedCents == 30000L && it.oldestDays >= 99 })
    }
}
