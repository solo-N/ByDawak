package com.bydawak.app

import com.bydawak.app.data.Bill
import com.bydawak.app.data.BillLine
import com.bydawak.app.data.Bills
import com.bydawak.app.data.ByDawakDb
import com.bydawak.app.data.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The till's own contract, run against a real SQLite database: two bills can be
 * open at once, both save, and the money on the bill is what the lines say.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BillsTest {

    private fun open() {
        ByDawakDb.open(RuntimeEnvironment.getApplication())
    }

    @Test
    fun twoDraftsCanBeOpenAtOnce() {
        open()
        val first = Bills.createDraft()
        val second = Bills.createDraft()
        assertTrue(first != second)
        assertEquals(2, Bills.openDrafts().count { it.id == first || it.id == second })
    }

    @Test
    fun savingKeepsLinesAndMoney() {
        open()
        val id = Bills.createDraft()
        val draft = Bills.load(id)
        assertNotNull(draft)
        val saved = Bills.save(
            draft!!.copy(
                customerName = "أ. محمود السيد",
                customerPhone = "+20 100 123 4567",
                deliveryCents = 2500,
                taxCents = 500,
                lines = listOf(
                    BillLine(name = "PANADOL EXTRA 24 F.C. TABS", qty = 2, unitPriceCents = 5400),
                    BillLine(name = "CONCOR 5 MG 30 F.C. TABS", qty = 1, unitPriceCents = 7200, discountCents = 500)
                )
            ),
            Bill.STATUS_OPEN
        )
        val loaded = Bills.load(saved)
        assertNotNull(loaded)
        assertEquals(2, loaded!!.lines.size)
        assertEquals(17500, loaded.subtotalCents)
        assertEquals(20500, loaded.totalCents)
        assertEquals(20500, loaded.remainingCents)
        assertEquals("205.00", Money.format(loaded.totalCents))
        assertTrue("a saved bill must be numbered", loaded.number.isNotEmpty())
        assertTrue("a saved bill must not keep a draft number", !loaded.number.startsWith(Bills.DRAFT_PREFIX))
    }

    @Test
    fun moneyParsesWhatAPersonTypes() {
        assertEquals(5400L, Money.parse("54"))
        assertEquals(5450L, Money.parse("54.50"))
        assertEquals(5450L, Money.parse("54.5"))
        assertEquals(0L, Money.parse(""))
    }
}
