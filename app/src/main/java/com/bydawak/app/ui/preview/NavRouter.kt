package com.bydawak.app.ui.preview

import android.app.Activity
import android.content.Intent
import android.widget.LinearLayout
import android.widget.TextView
import com.bydawak.app.R

/** Makes the bottom bar actually move between the five pages. */
object NavRouter {

    private val routes = mapOf(
        "الفاتورة" to TillActivity::class.java,
        "الأدوية" to MedicinesActivity::class.java,
        "العملاء" to CustomersActivity::class.java,
        "التقارير" to ReportActivity::class.java,
        "الإعدادات" to SettingsActivity::class.java
    )

    fun wire(activity: Activity) {
        val nav = activity.findViewById<LinearLayout>(R.id.nav) ?: return
        for (i in 0 until nav.childCount) {
            val item = nav.getChildAt(i) as? LinearLayout ?: continue
            val label = (0 until item.childCount)
                .map { item.getChildAt(it) }
                .filterIsInstance<TextView>()
                .firstOrNull()?.text?.toString() ?: continue
            val target = routes[label] ?: continue
            if (target.isInstance(activity)) continue
            item.setOnClickListener {
                activity.startActivity(Intent(activity, target))
                activity.finish()
            }
        }
    }
}
