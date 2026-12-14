package com.bydawak.app.data

/**
 * Every schema change is a new entry here. Migrations are plain SQL so the same
 * statements run on Android and in the JVM tests (see SchemaTest).
 * Money is always stored as integer piastres/cents, never floating point.
 */
object Schema {

    const val VERSION = 5

    val V1: List<String> = listOf(
        """
        CREATE TABLE medicine (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            name TEXT NOT NULL,
            name_ar TEXT,
            barcode TEXT,
            unit TEXT NOT NULL DEFAULT 'box',
            price_cents INTEGER NOT NULL DEFAULT 0,
            active INTEGER NOT NULL DEFAULT 1,
            demo INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL
        )
        """,
        "CREATE INDEX idx_medicine_name ON medicine(name COLLATE NOCASE)",
        "CREATE INDEX idx_medicine_barcode ON medicine(barcode)",

        """
        CREATE TABLE customer (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            name TEXT NOT NULL,
            phone TEXT,
            note TEXT,
            created_at INTEGER NOT NULL
        )
        """,
        "CREATE INDEX idx_customer_name ON customer(name COLLATE NOCASE)",

        """
        CREATE TABLE invoice (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            number TEXT NOT NULL UNIQUE,
            customer_id INTEGER REFERENCES customer(id) ON DELETE SET NULL,
            created_at INTEGER NOT NULL,
            subtotal_cents INTEGER NOT NULL DEFAULT 0,
            discount_cents INTEGER NOT NULL DEFAULT 0,
            total_cents INTEGER NOT NULL DEFAULT 0,
            paid_cents INTEGER NOT NULL DEFAULT 0,
            status TEXT NOT NULL DEFAULT 'open'
        )
        """,
        "CREATE INDEX idx_invoice_created ON invoice(created_at)",
        "CREATE INDEX idx_invoice_customer ON invoice(customer_id)",

        """
        CREATE TABLE invoice_line (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            invoice_id INTEGER NOT NULL REFERENCES invoice(id) ON DELETE CASCADE,
            medicine_id INTEGER REFERENCES medicine(id) ON DELETE SET NULL,
            name TEXT NOT NULL,
            qty INTEGER NOT NULL DEFAULT 1,
            unit_price_cents INTEGER NOT NULL DEFAULT 0,
            line_total_cents INTEGER NOT NULL DEFAULT 0,
            position INTEGER NOT NULL DEFAULT 0
        )
        """,
        "CREATE INDEX idx_line_invoice ON invoice_line(invoice_id)"
    )

    /**
     * v2 adds the real medicine catalogue: source identity, the extra descriptive
     * columns, per-unit rows, and the price provenance the till needs so a seeded
     * price is never mistaken for a checked one.
     */
    val V2: List<String> = listOf(
        "ALTER TABLE medicine ADD COLUMN catalogue_id TEXT",
        "ALTER TABLE medicine ADD COLUMN scientific_name TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE medicine ADD COLUMN manufacturer TEXT NOT NULL DEFAULT ''",
        // 'shop' = typed or edited in the shop; 'seed' = came from the bundled catalogue, never checked here.
        "ALTER TABLE medicine ADD COLUMN price_source TEXT NOT NULL DEFAULT 'shop'",
        "ALTER TABLE medicine ADD COLUMN price_checked_at INTEGER",
        """
        CREATE TABLE medicine_unit (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            medicine_id INTEGER NOT NULL REFERENCES medicine(id) ON DELETE CASCADE,
            level INTEGER NOT NULL DEFAULT 0,
            name TEXT NOT NULL,
            name_ar TEXT NOT NULL DEFAULT '',
            factor INTEGER NOT NULL DEFAULT 1,
            price_cents INTEGER NOT NULL DEFAULT 0,
            is_default INTEGER NOT NULL DEFAULT 0
        )
        """,
        "CREATE INDEX idx_unit_medicine ON medicine_unit(medicine_id)",
        "CREATE UNIQUE INDEX idx_medicine_catalogue ON medicine(catalogue_id)",
        "CREATE TABLE app_meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)"
    )

    /**
     * v3 records where a price came from and when it was seen, so a price is
     * never presented as current without its source and its date.
     */
    val V3: List<String> = listOf(
        "ALTER TABLE medicine ADD COLUMN price_old_cents INTEGER",
        "ALTER TABLE medicine ADD COLUMN price_seen_at INTEGER",
        "ALTER TABLE medicine ADD COLUMN price_source_date TEXT",
        "ALTER TABLE medicine ADD COLUMN price_flag TEXT NOT NULL DEFAULT ''"
    )

    /**
     * v4 makes a bill a real bill: who it is for, what was delivered and taxed,
     * what was paid and how, and a line that knows which unit was sold and what
     * was knocked off it. Drafts live in the same table as saved bills, so an
     * open tab is the same row the till later saves.
     */
    val V4: List<String> = listOf(
        "ALTER TABLE invoice ADD COLUMN customer_name TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE invoice ADD COLUMN customer_phone TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE invoice ADD COLUMN customer_address TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE invoice ADD COLUMN delivery_cents INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE invoice ADD COLUMN tax_cents INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE invoice ADD COLUMN payment_method TEXT NOT NULL DEFAULT 'cash'",
        "ALTER TABLE invoice ADD COLUMN note TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE invoice ADD COLUMN updated_at INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE invoice_line ADD COLUMN unit_label TEXT NOT NULL DEFAULT 'علبة'",
        "ALTER TABLE invoice_line ADD COLUMN unit_factor INTEGER NOT NULL DEFAULT 1",
        "ALTER TABLE invoice_line ADD COLUMN discount_cents INTEGER NOT NULL DEFAULT 0",
        "CREATE INDEX idx_invoice_status ON invoice(status)",
        "CREATE INDEX idx_invoice_updated ON invoice(updated_at)"
    )

    /**
     * v5 adds what the invoices list needs: a payment history separate from the
     * running paid total, a due date so an invoice can go overdue, and where the
     * delivery stands. Additive only.
     */
    val V5: List<String> = listOf(
        """
        CREATE TABLE payment (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            invoice_id INTEGER NOT NULL REFERENCES invoice(id) ON DELETE CASCADE,
            amount_cents INTEGER NOT NULL DEFAULT 0,
            method TEXT NOT NULL DEFAULT 'cash',
            note TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL
        )
        """,
        "CREATE INDEX idx_payment_invoice ON payment(invoice_id)",
        "ALTER TABLE invoice ADD COLUMN due_at INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE invoice ADD COLUMN delivery_state TEXT NOT NULL DEFAULT 'none'",
        "CREATE INDEX idx_invoice_due ON invoice(due_at)"
    )

    val MIGRATIONS: Map<Int, List<String>> = mapOf(1 to V1, 2 to V2, 3 to V3, 4 to V4, 5 to V5)

    /** Statements that bring a database from [from] (0 = empty) up to VERSION, in order. */
    fun statementsAfter(from: Int): List<String> {
        require(from in 0..VERSION) { "unknown schema version $from" }
        return (from + 1..VERSION).flatMap { MIGRATIONS.getValue(it) }
    }
}
