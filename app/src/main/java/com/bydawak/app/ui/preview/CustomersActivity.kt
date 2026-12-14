package com.bydawak.app.ui.preview

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import com.bydawak.app.R

class CustomersActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_customers)
        NavMark.select(this, "العملاء")
        NavRouter.wire(this)
        findViewById<TextView>(R.id.summary).text = "4 عملاء عليهم مستحقات  ·  إجمالي 1,460.00 ج.م"
        val lines = findViewById<LinearLayout>(R.id.lines)
        val inflater = LayoutInflater.from(this)
        DemoData.customers.forEach { person ->
            val row = inflater.inflate(R.layout.row_customer, lines, false)
            row.findViewById<TextView>(R.id.initial).text = person.initial
            row.findViewById<TextView>(R.id.name).text = person.name
            row.findViewById<TextView>(R.id.sub).text = person.sub
            val owed = row.findViewById<TextView>(R.id.owed)
            owed.text = person.owed
            if (person.owed.startsWith("0.00")) owed.setTextColor(getColor(R.color.ink_soft))
            lines.addView(row)
        }
    }
}
