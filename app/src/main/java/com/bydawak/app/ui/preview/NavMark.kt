package com.bydawak.app.ui.preview

import android.app.Activity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.bydawak.app.R

/** Lights the bottom-bar item that matches the page being shown. */
object NavMark {
    fun select(activity: Activity, label: String) {
        val nav = activity.findViewById<LinearLayout>(R.id.nav) ?: return
        for (i in 0 until nav.childCount) {
            val item = nav.getChildAt(i) as? LinearLayout ?: continue
            val views = (0 until item.childCount).map { item.getChildAt(it) }
            val text = views.filterIsInstance<TextView>().firstOrNull()?.text?.toString() ?: continue
            val active = text == label
            val color = activity.getColor(if (active) R.color.brand_dark else R.color.ink_soft)
            views.filterIsInstance<ImageView>().forEach { it.setColorFilter(color) }
            views.filterIsInstance<TextView>().forEach { it.setTextColor(color) }
        }
    }
}
