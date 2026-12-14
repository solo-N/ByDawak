package com.bydawak.app.ui.preview

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import com.bydawak.app.R

class InvoiceActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_invoice)
        NavMark.select(this, "الفاتورة")
        // His ask: an edit button on the preview page that opens the invoice in the new-invoice
        // page for editing.
        findViewById<android.view.View>(R.id.edit_button).setOnClickListener {
            startActivity(android.content.Intent(this, TillActivity::class.java))
        }
        NavRouter.wire(this)
        findViewById<TextView>(R.id.number).text = "1042"
        findViewById<TextView>(R.id.customer).text = "أ. محمود السيد"
        findViewById<TextView>(R.id.address).text = "شارع البحر، طنطا، الغربية"
        findViewById<TextView>(R.id.phone).text = "+20 100 123 4567"
        findViewById<TextView>(R.id.subtotal).text = "180.00"
        findViewById<TextView>(R.id.discount).text = "0.00"
        findViewById<TextView>(R.id.delivery_fee).text = "25.00"
        findViewById<TextView>(R.id.tax).text = "5.00"
        findViewById<TextView>(R.id.total).text = "210.00 ج.م"
        findViewById<TextView>(R.id.words).text = "فقط مائتان وعشرة جنيهًا مصريًا"

        val lines = findViewById<LinearLayout>(R.id.lines)
        val inflater = LayoutInflater.from(this)
        DemoData.invoiceLines.forEach { line ->
            val row = inflater.inflate(R.layout.row_sheet_line, lines, false)
            row.findViewById<TextView>(R.id.name).text = line.name
            row.findViewById<TextView>(R.id.sub).text = line.sub
            row.findViewById<TextView>(R.id.amount).text = line.amount
            lines.addView(row)
        }
    }
}
