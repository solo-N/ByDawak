package com.bydawak.app.ui.preview

import android.app.Activity
import android.os.Bundle
import com.bydawak.app.R

/** Static preview of the daily sales report screen. No database access. */
class ReportActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_report)
        NavMark.select(this, "التقارير")
        NavRouter.wire(this)
    }
}
