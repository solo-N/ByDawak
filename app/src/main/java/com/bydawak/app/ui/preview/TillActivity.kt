package com.bydawak.app.ui.preview

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import com.bydawak.app.R

class TillActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_till)
        NavMark.select(this, "الفاتورة")
        NavRouter.wire(this)
        val lines = findViewById<LinearLayout>(R.id.lines)
        val inflater = LayoutInflater.from(this)
        DemoData.tillLines.take(2).forEach { line ->
            val row = inflater.inflate(R.layout.row_till_line, lines, false)
            row.findViewById<TextView>(R.id.name).text = line.name
            row.findViewById<TextView>(R.id.sub).text = line.sub
            row.findViewById<TextView>(R.id.amount).text = line.amount
            lines.addView(row)
        }
        findViewById<TextView>(R.id.subtotal).text = "318.00 ج.م"
        findViewById<TextView>(R.id.discount).text = "0.00 ج.م"
        findViewById<TextView>(R.id.total).text = "318.00 ج.م"
    }
}
