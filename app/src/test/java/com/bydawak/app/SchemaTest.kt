package com.bydawak.app

import com.bydawak.app.data.Schema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.Connection
import java.sql.DriverManager

/**
 * Runs the real migration SQL against a real SQLite engine on the JVM, so a
 * broken statement or a missing constraint fails here instead of on the phone.
 */
class SchemaTest {

    private fun fresh(): Connection {
        Class.forName("org.sqlite.JDBC")
        val c = DriverManager.getConnection("jdbc:sqlite::memory:")
        c.createStatement().use { it.execute("PRAGMA foreign_keys=ON") }
        for (statement in Schema.statementsAfter(0)) {
            c.createStatement().use { it.execute(statement) }
        }
        return c
    }

    private fun tables(c: Connection): Set<String> {
        val out = HashSet<String>()
        c.createStatement().use { st ->
            st.executeQuery("SELECT name FROM sqlite_master WHERE type='table'").use { rs ->
                while (rs.next()) out.add(rs.getString(1))
            }
        }
        return out
    }

    @Test
    fun createsEveryTable() {
        fresh().use { c ->
            val t = tables(c)
            for (expected in listOf("medicine", "customer", "invoice", "invoice_line")) {
                assertTrue("missing table $expected", t.contains(expected))
            }
        }
    }

    @Test
    fun invoiceNumberIsUnique() {
        fresh().use { c ->
            c.createStatement().use { st ->
                st.execute("INSERT INTO invoice(number, created_at) VALUES ('INV-1', 1)")
                var failed = false
                try {
                    st.execute("INSERT INTO invoice(number, created_at) VALUES ('INV-1', 2)")
                } catch (e: Exception) {
                    failed = true
                }
                assertTrue("duplicate invoice number was accepted", failed)
            }
        }
    }

    @Test
    fun deletingAnInvoiceDeletesItsLines() {
        fresh().use { c ->
            c.createStatement().use { st ->
                st.execute("INSERT INTO invoice(id, number, created_at) VALUES (7, 'INV-7', 1)")
                st.execute("INSERT INTO invoice_line(invoice_id, name, qty) VALUES (7, 'Panadol', 2)")
                st.execute("DELETE FROM invoice WHERE id = 7")
                st.executeQuery("SELECT COUNT(*) FROM invoice_line").use { rs ->
                    rs.next()
                    assertEquals(0, rs.getInt(1))
                }
            }
        }
    }

    @Test
    fun moneyColumnsAreIntegers() {
        fresh().use { c ->
            val columnTypes = HashMap<String, String>()
            c.createStatement().use { st ->
                st.executeQuery("PRAGMA table_info(invoice)").use { rs ->
                    while (rs.next()) columnTypes[rs.getString("name")] = rs.getString("type")
                }
            }
            for (column in listOf("subtotal_cents", "discount_cents", "total_cents", "paid_cents")) {
                assertEquals("$column must be INTEGER, never floating point", "INTEGER", columnTypes[column])
            }
        }
    }

    @Test
    fun migrationsAreOrderedAndCoverEveryVersion() {
        assertEquals(0, Schema.statementsAfter(Schema.VERSION).size)
        for (v in 1..Schema.VERSION) {
            assertTrue("no migration registered for version $v", Schema.MIGRATIONS.containsKey(v))
        }
    }
}
