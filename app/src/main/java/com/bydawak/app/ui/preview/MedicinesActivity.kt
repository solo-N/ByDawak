package com.bydawak.app.ui.preview

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.bydawak.app.R

class MedicinesActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_medicines)
        NavMark.select(this, "الأدوية")
        NavRouter.wire(this)
        val lines = findViewById<LinearLayout>(R.id.lines)
        val inflater = LayoutInflater.from(this)
        // Four rows: the measured room above the tab bar. A fifth is sliced by the tab bar.
        DemoData.medicines.take(4).forEach { item ->
            val row = inflater.inflate(R.layout.row_medicine, lines, false)
            row.findViewById<TextView>(R.id.name).text = item.name
            row.findViewById<TextView>(R.id.sub).text = item.sub
            row.findViewById<TextView>(R.id.amount).text = item.amount
            val tag = row.findViewById<TextView>(R.id.tag)
            if (item.tag == null) tag.visibility = View.GONE else { tag.visibility = View.VISIBLE; tag.text = item.tag }
            lines.addView(row)
        }
    }
}
