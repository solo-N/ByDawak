package com.bydawak.app.ui.preview

import android.app.Activity
import android.os.Bundle
import com.bydawak.app.R

/** Static preview of the settings screen. No database access. */
class SettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        NavMark.select(this, "الإعدادات")
        NavRouter.wire(this)
    }
}
