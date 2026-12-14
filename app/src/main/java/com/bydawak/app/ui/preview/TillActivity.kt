package com.bydawak.app.ui.preview

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import com.bydawak.app.R
import com.bydawak.app.data.Bill
import com.bydawak.app.data.BillLine
import com.bydawak.app.data.Bills
import com.bydawak.app.data.ByDawakDb
import com.bydawak.app.data.Medicine
import com.bydawak.app.data.Money
import com.bydawak.app.data.UnitOption

/**
 * The till. One bill is on screen at a time and every other open bill sits in a
 * tab above it. A tab is a draft row in the database, so a bill survives the app
 * being closed or the phone dying mid-sale.
 */
class TillActivity : Activity() {

    private var bill: Bill = Bill()
    private var drafts: List<Bill> = emptyList()
    private var ready = false
    private var method = Bill.METHOD_CASH

    private lateinit var tabs: LinearLayout
    private lateinit var lines: LinearLayout
    private lateinit var empty: TextView
    private lateinit var count: TextView
    private lateinit var billTitle: TextView
    private lateinit var custName: EditText
    private lateinit var custPhone: EditText
    private lateinit var custAddr: EditText
    private lateinit var subtotal: TextView
    private lateinit var discount: EditText
    private lateinit var delivery: EditText
    private lateinit var tax: EditText
    private lateinit var total: TextView
    private lateinit var paid: EditText
    private lateinit var remaining: TextView
    private lateinit var methodCash: TextView
    private lateinit var methodCredit: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_till)
        NavMark.select(this, "الفاتورة")
        NavRouter.wire(this)

        tabs = findViewById(R.id.tabs)
        lines = findViewById(R.id.lines)
        empty = findViewById(R.id.empty)
        count = findViewById(R.id.count)
        billTitle = findViewById(R.id.bill_title)
        custName = findViewById(R.id.cust_name)
        custPhone = findViewById(R.id.cust_phone)
        custAddr = findViewById(R.id.cust_addr)
        subtotal = findViewById(R.id.subtotal)
        discount = findViewById(R.id.discount)
        delivery = findViewById(R.id.delivery)
        tax = findViewById(R.id.tax)
        total = findViewById(R.id.total)
        paid = findViewById(R.id.paid)
        remaining = findViewById(R.id.remaining)
        methodCash = findViewById(R.id.method_cash)
        methodCredit = findViewById(R.id.method_credit)

        watch(discount)
        watch(delivery)
        watch(tax)
        watch(paid)

        methodCash.setOnClickListener { setMethod(Bill.METHOD_CASH) }
        methodCredit.setOnClickListener { setMethod(Bill.METHOD_CREDIT) }
        findViewById<View>(R.id.add_line).setOnClickListener { pickMedicine() }
        // The saved bills live one tap away from the bill being written.
        billTitle.setOnClickListener {
            startActivity(android.content.Intent(this, InvoicesActivity::class.java))
        }
        findViewById<View>(R.id.save).setOnClickListener { saveBill() }
        findViewById<View>(R.id.hold).setOnClickListener { holdBill() }

        load()
    }

    private fun watch(field: EditText) {
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (ready) showTotals(readBill())
            }
        })
    }

    private fun load() {
        ByDawakDb.runInBackground {
            val result = try {
                ByDawakDb.open(applicationContext)
                val open = Bills.openDrafts()
                val current = if (open.isNotEmpty()) Bills.load(open.first().id) ?: open.first()
                else Bills.load(Bills.createDraft()) ?: Bill()
                Pair(Bills.openDrafts(), current)
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                if (result == null) {
                    Toast.makeText(this, "تعذر فتح قاعدة البيانات", Toast.LENGTH_LONG).show()
                    return@runOnUiThread
                }
                drafts = result.first
                bill = result.second
                ready = true
                renderAll()
            }
        }
    }

    private fun renderAll() {
        custName.setText(bill.customerName)
        custPhone.setText(bill.customerPhone)
        custAddr.setText(bill.customerAddress)
        discount.setText(if (bill.discountCents == 0L) "" else Money.format(bill.discountCents))
        delivery.setText(if (bill.deliveryCents == 0L) "" else Money.format(bill.deliveryCents))
        tax.setText(if (bill.taxCents == 0L) "" else Money.format(bill.taxCents))
        paid.setText(if (bill.paidCents == 0L) "" else Money.format(bill.paidCents))
        setMethod(bill.paymentMethod)
        renderTabs()
        renderLines()
        showTotals(bill)
    }

    /** The header reads what the database says about this bill, never a fixed string. */
    private fun renderHeader() {
        val numbered = bill.number.isNotEmpty() && !bill.number.startsWith(Bills.DRAFT_PREFIX)
        billTitle.text = if (numbered) "رقم \u200E${bill.number}\u200E"
        else "صيدلية دواء · فرع طنطا"
        count.text = "${bill.lines.size} أصناف"
    }

    private fun renderTabs() {
        tabs.removeAllViews()
        val density = resources.displayMetrics.density
        val pad = (14 * density).toInt()
        val gap = (6 * density).toInt()
        drafts.forEach { draft ->
            val chip = TextView(this)
            val label = draftLabel(draft)
            chip.text = label
            chip.textSize = 13f
            chip.gravity = Gravity.CENTER
            chip.setPadding(pad, 0, pad, 0)
            val on = draft.id == bill.id
            chip.setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip_off)
            chip.setTextColor(if (on) 0xFFFFFFFF.toInt() else getColor(R.color.ink))
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (34 * density).toInt())
            lp.marginEnd = gap
            chip.layoutParams = lp
            chip.setOnClickListener { switchTo(draft.id) }
            chip.setOnLongClickListener {
                if (drafts.size > 1 || draft.lineCount > 0) {
                    confirmDiscard(draft)
                }
                true
            }
            tabs.addView(chip)
        }
        val plus = TextView(this)
        plus.text = "+ فاتورة"
        plus.textSize = 13f
        plus.gravity = Gravity.CENTER
        plus.setPadding(pad, 0, pad, 0)
        plus.setBackgroundResource(R.drawable.bg_chip_off)
        plus.setTextColor(getColor(R.color.ink))
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (34 * density).toInt())
        plus.layoutParams = lp
        plus.setOnClickListener { newTab() }
        tabs.addView(plus)
    }

    private fun draftLabel(draft: Bill): String =
        if (draft.number.isNotEmpty() && !draft.number.startsWith(Bills.DRAFT_PREFIX)) "فاتورة \u200E${draft.number}\u200E"
        else "مسودة جديدة"

    private fun renderLines() {
        lines.removeAllViews()
        empty.visibility = if (bill.lines.isEmpty()) View.VISIBLE else View.GONE
        val inflater = LayoutInflater.from(this)
        bill.lines.forEachIndexed { index, line ->
            val row = inflater.inflate(R.layout.row_till_line, lines, false)
            row.findViewById<TextView>(R.id.name).text = line.name
            val qtyText = "${line.qty} × ${Money.format(line.unitPriceCents)}"
            val sub = if (line.discountCents > 0) {
                "$qtyText · ${line.unitLabel} · خصم ${Money.format(line.discountCents)}"
            } else "$qtyText · ${line.unitLabel}"
            row.findViewById<TextView>(R.id.sub).text = sub
            row.findViewById<TextView>(R.id.amount).text = "${Money.format(line.totalCents)} ج.م"
            row.setOnClickListener { editLine(index) }
            row.setOnLongClickListener {
                removeLine(index)
                true
            }
            lines.addView(row)
        }
        renderHeader()
    }

    private fun showTotals(b: Bill) {
        subtotal.text = "${Money.format(b.subtotalCents)} ج.م"
        total.text = "${Money.format(b.totalCents)} ج.م"
        remaining.text = "${Money.format(b.remainingCents)} ج.م"
        remaining.setTextColor(getColor(if (b.remainingCents > 0) R.color.red else R.color.green))
        count.text = "${b.lines.size} أصناف"
    }

    private fun setMethod(m: String) {
        method = m
        methodCash.setBackgroundResource(if (m == Bill.METHOD_CASH) R.drawable.bg_chip_on else R.drawable.bg_chip_off)
        methodCash.setTextColor(if (m == Bill.METHOD_CASH) 0xFFFFFFFF.toInt() else getColor(R.color.ink))
        methodCredit.setBackgroundResource(if (m == Bill.METHOD_CREDIT) R.drawable.bg_chip_on else R.drawable.bg_chip_off)
        methodCredit.setTextColor(if (m == Bill.METHOD_CREDIT) 0xFFFFFFFF.toInt() else getColor(R.color.ink))
    }

    /** Reads what is on the screen back into a bill, so the total always matches the fields. */
    private fun readBill(): Bill = bill.copy(
        customerName = custName.text.toString().trim(),
        customerPhone = custPhone.text.toString().trim(),
        customerAddress = custAddr.text.toString().trim(),
        discountCents = Money.parse(discount.text.toString()) ?: bill.discountCents,
        deliveryCents = Money.parse(delivery.text.toString()) ?: bill.deliveryCents,
        taxCents = Money.parse(tax.text.toString()) ?: bill.taxCents,
        paidCents = Money.parse(paid.text.toString()) ?: bill.paidCents,
        paymentMethod = method
    )

    private fun switchTo(id: Long) {
        if (id == bill.id) return
        ByDawakDb.runInBackground {
            val current = readBill()
            if (bill.id != 0L) Bills.save(current, Bill.STATUS_DRAFT)
            val loaded = Bills.load(id)
            val open = Bills.openDrafts()
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                if (loaded != null) bill = loaded
                drafts = open
                renderAll()
            }
        }
    }

    private fun newTab() {
        ByDawakDb.runInBackground {
            val current = readBill()
            if (bill.id != 0L) Bills.save(current, Bill.STATUS_DRAFT)
            val id = Bills.createDraft()
            val loaded = Bills.load(id)
            val open = Bills.openDrafts()
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                if (loaded != null) bill = loaded
                drafts = open
                renderAll()
            }
        }
    }

    private fun confirmDiscard(draft: Bill) {
        AlertDialog.Builder(this)
            .setMessage("إغلاق هذه المسودة؟")
            .setNegativeButton("رجوع", null)
            .setPositiveButton("إغلاق") { _, _ ->
                ByDawakDb.runInBackground {
                    val wasCurrent = draft.id == bill.id
                    Bills.discardDraft(draft.id)
                    var next = bill
                    if (wasCurrent) {
                        val open = Bills.openDrafts()
                        next = if (open.isNotEmpty()) Bills.load(open.first().id) ?: Bill()
                        else Bills.load(Bills.createDraft()) ?: Bill()
                    }
                    val open = Bills.openDrafts()
                    runOnUiThread {
                        if (isFinishing) return@runOnUiThread
                        bill = next
                        drafts = open
                        renderAll()
                    }
                }
            }
            .show()
    }

    private fun removeLine(index: Int) {
        if (index !in bill.lines.indices) return
        bill = bill.copy(lines = bill.lines.filterIndexed { i, _ -> i != index })
        renderLines()
        showTotals(bill)
    }

    private fun editLine(index: Int) {
        if (index !in bill.lines.indices) return
        showLineDialog(bill.lines[index], medicineId = bill.lines[index].medicineId) { edited ->
            val list = bill.lines.toMutableList()
            list[index] = edited
            bill = bill.copy(lines = list)
            renderLines()
            showTotals(bill)
        }
    }

    private fun pickMedicine() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_pick_medicine, null)
        val search = view.findViewById<EditText>(R.id.search)
        val results = view.findViewById<LinearLayout>(R.id.results)
        val dialog = AlertDialog.Builder(this).setView(view).setNegativeButton("إلغاء", null).create()

        fun fill(query: String) {
            val found = Bills.searchMedicines(query, 8)
            results.removeAllViews()
            if (found.isEmpty()) {
                val none = TextView(this)
                none.text = "لا نتائج"
                none.setPadding(8, 16, 8, 16)
                results.addView(none)
            }
            found.forEach { med ->
                val row = LayoutInflater.from(this).inflate(R.layout.row_till_line, results, false)
                row.findViewById<TextView>(R.id.name).text = med.name
                row.findViewById<TextView>(R.id.sub).text = priceHint(med)
                row.findViewById<TextView>(R.id.amount).text = "${Money.format(med.priceCents)} ج.م"
                row.setOnClickListener {
                    dialog.dismiss()
                    val units = Bills.unitsFor(med.id, med.priceCents)
                    showLineDialog(
                        BillLine(
                            medicineId = med.id,
                            name = med.name,
                            unitLabel = units.first().label,
                            unitFactor = units.first().factor,
                            unitPriceCents = med.priceCents
                        ),
                        med.id
                    ) { line ->
                        bill = bill.copy(lines = bill.lines + line)
                        renderLines()
                        showTotals(bill)
                    }
                }
                results.addView(row)
            }
        }

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { fill(s?.toString() ?: "") }
        })
        fill("")
        dialog.show()
    }

    /** A seeded price says so, because a catalogue price is not a checked one. */
    private fun priceHint(med: Medicine): String = when {
        med.priceFlag == "review" -> "سعر يحتاج مراجعة"
        med.priceSource == "seed" -> "سعر الكتالوج · لم يُراجع هنا"
        else -> "سعر الصيدلية"
    }

    private fun showLineDialog(start: BillLine, medicineId: Long?, onDone: (BillLine) -> Unit) {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_line, null)
        val name = view.findViewById<TextView>(R.id.line_name)
        val unitSpinner = view.findViewById<Spinner>(R.id.unit)
        val qty = view.findViewById<EditText>(R.id.qty)
        val price = view.findViewById<EditText>(R.id.price)
        val lineDiscount = view.findViewById<EditText>(R.id.line_discount)
        val lineTotal = view.findViewById<TextView>(R.id.line_total)

        name.text = start.name
        qty.setText(start.qty.toString())
        price.setText(Money.format(start.unitPriceCents))
        lineDiscount.setText(if (start.discountCents == 0L) "" else Money.format(start.discountCents))

        val units: List<UnitOption> = if (medicineId != null) {
            Bills.unitsFor(medicineId, start.unitPriceCents)
        } else listOf(UnitOption(start.unitLabel, start.unitFactor, start.unitPriceCents))

        val labels = units.map { u -> if (u.factor > 1) "${u.label} (${u.factor})" else u.label }
        unitSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        val startIndex = units.indexOfFirst { it.label == start.unitLabel }.coerceAtLeast(0)
        unitSpinner.setSelection(startIndex)
        unitSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                val unit = units.getOrNull(position) ?: return
                if (position != startIndex || start.unitPriceCents == 0L) {
                    price.setText(Money.format(unit.priceCents))
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        fun preview() {
            val q = qty.text.toString().toIntOrNull() ?: 1
            val p = Money.parse(price.text.toString()) ?: 0L
            val d = Money.parse(lineDiscount.text.toString()) ?: 0L
            lineTotal.text = "الإجمالي ${Money.format((p * q - d).coerceAtLeast(0))} ج.م"
        }
        qty.addTextChangedListener(simpleWatcher { preview() })
        price.addTextChangedListener(simpleWatcher { preview() })
        lineDiscount.addTextChangedListener(simpleWatcher { preview() })
        preview()

        AlertDialog.Builder(this)
            .setTitle("تعديل الصنف")
            .setView(view)
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("تم") { _, _ ->
                val unit = units.getOrNull(unitSpinner.selectedItemPosition)
                onDone(
                    start.copy(
                        unitLabel = unit?.label ?: start.unitLabel,
                        unitFactor = unit?.factor ?: start.unitFactor,
                        qty = (qty.text.toString().toIntOrNull() ?: 1).coerceAtLeast(1),
                        unitPriceCents = Money.parse(price.text.toString()) ?: start.unitPriceCents,
                        discountCents = Money.parse(lineDiscount.text.toString()) ?: 0L
                    )
                )
            }
            .show()
    }

    private fun simpleWatcher(action: () -> Unit) = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun afterTextChanged(s: Editable?) { action() }
    }

    private fun saveBill() {
        val current = readBill()
        if (current.lines.isEmpty()) {
            Toast.makeText(this, "أضف صنفاً أولاً", Toast.LENGTH_SHORT).show()
            return
        }
        if (current.remainingCents > 0 && method == Bill.METHOD_CASH) {
            Toast.makeText(this, "المدفوع أقل من المطلوب · اختر آجل لتسجيل الباقي", Toast.LENGTH_LONG).show()
            return
        }
        ByDawakDb.runInBackground {
            val status = if (current.remainingCents == 0L) Bill.STATUS_PAID else Bill.STATUS_OPEN
            val savedId = Bills.save(current, status)
            val saved = Bills.load(savedId)
            val freshId = Bills.createDraft()
            val fresh = Bills.load(freshId)
            val open = Bills.openDrafts()
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                Toast.makeText(
                    this,
                    "تم حفظ الفاتورة ${saved?.number ?: ""} · ${Money.format(saved?.totalCents ?: 0)} ج.م",
                    Toast.LENGTH_LONG
                ).show()
                if (fresh != null) bill = fresh
                drafts = open
                renderAll()
            }
        }
    }

    private fun holdBill() {
        val current = readBill()
        ByDawakDb.runInBackground {
            if (current.lines.isNotEmpty() || current.customerName.isNotBlank()) {
                Bills.save(current, Bill.STATUS_DRAFT)
            }
            val nextId = Bills.createDraft()
            val next = Bills.load(nextId)
            val open = Bills.openDrafts()
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                if (next != null) bill = next
                drafts = open
                renderAll()
                Toast.makeText(this, "الفاتورة محفوظة في تبويب", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
