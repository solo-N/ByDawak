package com.bydawak.app

import com.bydawak.app.data.Bill
import com.bydawak.app.data.BillLine
import com.bydawak.app.data.Bills
import com.bydawak.app.data.ByDawakDb
import com.bydawak.app.data.Customers
import com.bydawak.app.data.Invoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Customers and what they owe, on a real database. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CustomersTest {

    private val day = 24L * 60 * 60 * 1000

    @Test
    fun aSavedBillPutsTheCustomerOnFileWithWhatTheyOwe() {
        ByDawakDb.open(RuntimeEnvironment.getApplication())
        val now = System.currentTimeMillis()
        val draft = Bills.load(Bills.createDraft(now - 5 * day))!!
        Bills.save(
            draft.copy(
                customerName = "أ. محمود السيد",
                customerPhone = "+201001234567",
                lines = listOf(BillLine(name = "PANADOL EXTRA 24 F.C. TABS", qty = 1, unitPriceCents = 10000))
            ),
            Bill.STATUS_OPEN,
            now - 5 * day
        )
        val found = Customers.findByPhone("+201001234567")
        assertNotNull("the customer should be on file after the bill", found)
        assertEquals("أ. محمود السيد", found!!.name)
        assertEquals(1, found.bills)
        assertEquals(10000, found.owedCents)
        assertTrue("oldest unpaid bill should be about five days", found.oldestDays >= 4)
    }

    @Test
    fun payingClearsTheBalanceAndTheCustomerStays() {
        ByDawakDb.open(RuntimeEnvironment.getApplication())
        val now = System.currentTimeMillis()
        val id = Bills.save(
            Bills.load(Bills.createDraft(now))!!.copy(
                customerName = "أ. سامي فؤاد",
                customerPhone = "+201009876543",
                lines = listOf(BillLine(name = "CONCOR 5 MG 30 F.C. TABS", qty = 1, unitPriceCents = 7200))
            ),
            Bill.STATUS_OPEN,
            now
        )
        Invoices.recordPayment(id, 7200)
        val found = Customers.findByPhone("+201009876543")
        assertNotNull(found)
        assertEquals(0, found!!.owedCents)
        assertEquals(1, found.bills)
    }

    @Test
    fun savingTwiceOnTheSamePhoneDoesNotDuplicate() {
        ByDawakDb.open(RuntimeEnvironment.getApplication())
        val first = Customers.save("اسم أول", "+201110001111", "طنطا")
        val second = Customers.save("اسم ثاني", "+201110001111", "طنطا")
        assertEquals(first, second)
        assertEquals(1, Customers.list(search = "+201110001111").count { it.phone == "+201110001111" })
    }
}
