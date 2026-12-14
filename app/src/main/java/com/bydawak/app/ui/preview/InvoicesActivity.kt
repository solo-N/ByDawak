package com.bydawak.app.ui.preview

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.bydawak.app.R
import com.bydawak.app.data.Bill
import com.bydawak.app.data.ByDawakDb
import com.bydawak.app.data.InvoiceRow
import com.bydawak.app.data.Invoices
import com.bydawak.app.data.Money
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The saved bills. Filters and the search narrow the same query the list draws,
 * so the count in the header always matches the rows underneath it, and the
 * money in the header is the sum of what those rows still owe.
 */
class InvoicesActivity : Activity() {

    private lateinit var list: LinearLayout
    private lateinit var empty: TextView
    private lateinit var summary: TextView
    private lateinit var owedTotal: TextView
    private lateinit var search: EditText
    private lateinit var chipAll: TextView
    private lateinit var chipOpen: TextView
    private lateinit var chipOverdue: TextView
    private lateinit var chipDelivery: TextView

    private var filter = "all"
    private var query = ""
    private val dateFormat = SimpleDateFormat("d MMM", Locale("ar", "EG"))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_invoices)
        NavMark.select(this, "الفاتورة")
        NavRouter.wire(this)

        list = findViewById(R.id.list)
        empty = findViewById(R.id.empty)
        summary = findViewById(R.id.summary)
        owedTotal = findViewById(R.id.owed_total)
        search = findViewById(R.id.search)
        chipAll = findViewById(R.id.chip_all)
        findViewById<View>(R.id.new_bill).setOnClickListener {
            startActivity(android.content.Intent(this, TillActivity::class.java))
            finish()
        }
        chipOpen = findViewById(R.id.chip_open)
        chipOverdue = findViewById(R.id.chip_overdue)
        chipDelivery = findViewById(R.id.chip_delivery)

        chipAll.setOnClickListener { setFilter("all") }
        chipOpen.setOnClickListener { setFilter("open") }
        chipOverdue.setOnClickListener { setFilter("overdue") }
        chipDelivery.setOnClickListener { setFilter("delivery") }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                query = s?.toString() ?: ""
                load()
            }
        })
        load()
    }

    override fun onResume() {
        super.onResume()
        if (::list.isInitialized) load()
    }

    private fun setFilter(which: String) {
        filter = which
        paintChips()
        load()
    }

    private fun paintChips() {
        listOf(chipAll to "all", chipOpen to "open", chipOverdue to "overdue", chipDelivery to "delivery")
            .forEach { (chip, key) ->
                val on = key == filter
                chip.setBackgroundResource(if (on) R.drawable.bg_chip_solid else R.drawable.bg_chip_line)
                chip.setTextColor(if (on) 0xFFFFFFFF.toInt() else getColor(R.color.ink))
            }
    }

    private fun rows(): List<InvoiceRow> = when (filter) {
        "open" -> Invoices.list(status = Bill.STATUS_OPEN, search = query)
        "overdue" -> Invoices.list(overdueOnly = true, search = query)
        "delivery" -> Invoices.list(deliveryState = Invoices.DELIVERY_PENDING, search = query)
        else -> Invoices.list(search = query)
    }

    private fun load() {
        ByDawakDb.runInBackground {
            val result = try {
                ByDawakDb.open(applicationContext)
                rows()
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                if (isFinishing || result == null) return@runOnUiThread
                show(result)
            }
        }
    }

    private fun show(rows: List<InvoiceRow>) {
        list.removeAllViews()
        empty.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
        val inflater = LayoutInflater.from(this)
        var owed = 0L
        rows.forEach { row ->
            owed += row.remainingCents
            val view = inflater.inflate(R.layout.row_invoice, list, false)
            val who = row.customerName.ifBlank { if (row.customerPhone.isNotBlank()) row.customerPhone else "بدون اسم" }
            view.findViewById<TextView>(R.id.who).text = "$who · ${row.number}"
            val when_ = dateFormat.format(Date(row.createdAt))
            val state = when {
                row.remainingCents == 0L -> "مدفوعة"
                row.overdue -> "متأخرة"
                row.paidCents > 0 -> "مدفوعة جزئيًا"
                else -> "غير مدفوعة"
            }
            val extra = if (row.deliveryState == Invoices.DELIVERY_PENDING) " · في التوصيل" else ""
            view.findViewById<TextView>(R.id.meta).text = "$when_ · $state$extra · ${row.lineCount} أصناف"
            val amount = view.findViewById<TextView>(R.id.amount)
            amount.text = if (row.remainingCents > 0) "${Money.format(row.remainingCents)} ج.م"
            else "${Money.format(row.totalCents)} ج.م"
            // Colour here is meaning only: red when it is late, quiet grey when it is settled.
            amount.setTextColor(getColor(when {
                row.remainingCents == 0L -> R.color.ink_muted
                row.overdue -> R.color.red
                else -> R.color.ink
            }))
            view.setOnClickListener { openBill(row) }
            list.addView(view)
        }
        summary.text = if (rows.size == 1) "فاتورة واحدة" else "${rows.size} فواتير"
        owedTotal.text = "${Money.format(owed)} ج.م"
    }

    private fun openBill(row: InvoiceRow) {
        ByDawakDb.runInBackground {
            val bill = try { com.bydawak.app.data.Bills.load(row.id) } catch (e: Exception) { null }
            val payments = try { Invoices.paymentsFor(row.id) } catch (e: Exception) { emptyList() }
            runOnUiThread {
                if (isFinishing || bill == null) return@runOnUiThread
                val view = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(48, 24, 48, 0)
                }
                bill.lines.forEach { line ->
                    val tv = TextView(this)
                    tv.text = "${line.name} · ${line.qty} × ${Money.format(line.unitPriceCents)} = ${Money.format(line.totalCents)}"
                    tv.textSize = 13f
                    tv.setTextColor(getColor(R.color.ink))
                    tv.setPadding(0, 6, 0, 6)
                    view.addView(tv)
                }
                val total = TextView(this)
                total.text = "المطلوب ${Money.format(bill.totalCents)} · مدفوع ${Money.format(bill.paidCents)} · متبقي ${Money.format(bill.remainingCents)}"
                total.textSize = 14f
                total.setTextColor(getColor(R.color.brand_dark))
                total.setPadding(0, 12, 0, 0)
                view.addView(total)
                if (payments.isNotEmpty()) {
                    val paid = TextView(this)
                    paid.text = "دفعات: " + payments.joinToString(" · ") { Money.format(it.amountCents) }
                    paid.textSize = 12f
                    paid.setTextColor(getColor(R.color.ink_soft))
                    paid.setPadding(0, 8, 0, 0)
                    view.addView(paid)
                }
                val builder = AlertDialog.Builder(this)
                    .setTitle("فاتورة ${row.number} · ${row.customerName.ifBlank { "بدون اسم" }}")
                    .setView(view)
                    .setNegativeButton("إغلاق", null)
                if (row.remainingCents > 0) {
                    builder.setPositiveButton("تسجيل دفعة") { _, _ -> askPayment(row) }
                }
                builder.show()
            }
        }
    }

    private fun askPayment(row: InvoiceRow) {
        val field = EditText(this).apply {
            hint = "المبلغ"
            setText(Money.format(row.remainingCents))
            textSize = 16f
            setPadding(48, 32, 48, 32)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            textDirection = View.TEXT_DIRECTION_LTR
        }
        AlertDialog.Builder(this)
            .setTitle("دفعة على فاتورة ${row.number} · متبقي ${Money.format(row.remainingCents)}")
            .setView(field)
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("كاش") { _, _ -> record(row, field, Bill.METHOD_CASH) }
            .setNeutralButton("آجل") { _, _ -> record(row, field, Bill.METHOD_CREDIT) }
            .show()
    }

    private fun record(row: InvoiceRow, field: EditText, method: String) {
        val cents = Money.parse(field.text.toString())
        if (cents == null || cents <= 0) {
            Toast.makeText(this, "اكتب مبلغًا صحيحًا", Toast.LENGTH_SHORT).show()
            return
        }
        ByDawakDb.runInBackground {
            val ok = try { Invoices.recordPayment(row.id, cents, method) } catch (e: Exception) { false }
            val after = try { Invoices.owedOn(row.id) } catch (e: Exception) { 0L }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                Toast.makeText(
                    this,
                    if (ok) "تم تسجيل الدفعة · متبقي ${Money.format(after)} ج.م" else "لم تُسجل الدفعة",
                    Toast.LENGTH_LONG
                ).show()
                load()
            }
        }
    }
}
