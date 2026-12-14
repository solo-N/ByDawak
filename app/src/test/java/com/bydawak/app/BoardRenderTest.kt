package com.bydawak.app

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.bydawak.app.ui.preview.CustomersActivity
import com.bydawak.app.ui.preview.InvoiceActivity
import com.bydawak.app.ui.preview.MedicinesActivity
import com.bydawak.app.ui.preview.ReportActivity
import com.bydawak.app.ui.preview.SettingsActivity
import com.bydawak.app.ui.preview.TillActivity
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** Renders every ByDawak screen at 360 x 740 dp for the single design board. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w360dp-h740dp-xhdpi")
class BoardRenderTest {

    private fun render(name: String, cls: Class<out Activity>) {
        val intent = Intent(ApplicationProvider.getApplicationContext(), cls)
        val activity = Robolectric.buildActivity(cls, intent).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        val root: View = activity.window.decorView
        val width = (360 * activity.resources.displayMetrics.density).toInt()
        val height = (740 * activity.resources.displayMetrics.density).toInt()
        root.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idle()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        val out = File("/downloads/board-$name.png")
        FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("RENDERED $name ${bitmap.width}x${bitmap.height} ${out.length()}")
    }

    @Test
    fun rendersEveryScreen() {
        render("1-till", TillActivity::class.java)
        render("2-medicines", MedicinesActivity::class.java)
        render("3-invoice", InvoiceActivity::class.java)
        render("4-customers", CustomersActivity::class.java)
        render("5-report", ReportActivity::class.java)
        render("6-settings", SettingsActivity::class.java)
    }
}
