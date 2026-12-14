package com.bydawak.app.ui.preview

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.bydawak.app.R

/**
 * One activity, ten till layouts. Each id below is a different structure for the
 * same job: a basket, a total, and the two actions. Only the layout changes.
 */
class TenTillActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val which = intent.getIntExtra(EXTRA_LAYOUT, 1)
        setContentView(layoutFor(which))

        findViewById<TextView>(R.id.total)?.text = "302.00 ج.م"
        findViewById<TextView>(R.id.subtotal)?.text = "302.00"
        findViewById<TextView>(R.id.discount)?.text = "0.00"

        val lines = findViewById<LinearLayout>(R.id.lines) ?: return
        val inflater = LayoutInflater.from(this)
        val rowLayout = when (which) {
            4 -> R.layout.row_compact_tight
            5, 6, 8 -> R.layout.row_compact
            7 -> R.layout.row_stepper
            else -> R.layout.row_till_line
        }

        fun addLine(name: String, sub: String, amount: String) {
            val row = inflater.inflate(rowLayout, lines, false)
            row.findViewById<TextView>(R.id.name).text = name
            row.findViewById<TextView>(R.id.sub).text = sub
            row.findViewById<TextView>(R.id.amount).text = amount
            row.findViewById<TextView>(R.id.qty)?.text = sub.substringAfter("× ").substringBefore(" ")
            lines.addView(row)
        }

        fun addGroup(label: String) {
            val row = inflater.inflate(R.layout.row_group, lines, false) as TextView
            row.text = label
            lines.addView(row)
        }

        if (which == 6) {
            addGroup("أدوية البرد")
            addLine("PANADOL EXTRA 24 TABS", "علبة × 2 · 24.00", "48.00")
            addGroup("مضادات حيوية")
            addLine("AUGMENTIN 1 GM 14 TABS", "علبة × 1 · 189.00", "189.00")
            addGroup("الجهاز التنفسي")
            addLine("VENTOLIN INHALER 100 MCG", "علبة × 1 · 65.00", "65.00")
        } else {
            addLine("PANADOL EXTRA 24 TABS", "علبة × 2 · 24.00", "48.00")
            addLine("AUGMENTIN 1 GM 14 TABS", "علبة × 1 · 189.00", "189.00")
            addLine("VENTOLIN INHALER 100 MCG", "علبة × 1 · 65.00", "65.00")
        }
    }

    private fun layoutFor(which: Int): Int = when (which) {
        1 -> R.layout.till_01
        2 -> R.layout.till_02
        3 -> R.layout.till_03
        4 -> R.layout.till_04
        5 -> R.layout.till_05
        6 -> R.layout.till_06
        7 -> R.layout.till_07
        8 -> R.layout.till_08
        9 -> R.layout.till_09
        else -> R.layout.till_10
    }

    companion object {
        const val EXTRA_LAYOUT = "layout_number"
    }
}
