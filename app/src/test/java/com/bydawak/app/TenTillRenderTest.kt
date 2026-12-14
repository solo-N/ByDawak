package com.bydawak.app

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.bydawak.app.ui.preview.TenTillActivity
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** Renders all ten till layouts at 360 x 740 dp so they can be compared like for like. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w360dp-h740dp-xhdpi")
class TenTillRenderTest {

    @Test
    fun rendersTenTillLayouts() {
        for (n in 1..10) {
            val intent = Intent(ApplicationProvider.getApplicationContext(), TenTillActivity::class.java)
                .putExtra(TenTillActivity.EXTRA_LAYOUT, n)
            val activity = Robolectric.buildActivity(TenTillActivity::class.java, intent).setup().get()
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
            val out = File(String.format(java.util.Locale.US, "/downloads/till-%02d.png", n))
            FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            println("RENDERED till-$n ${bitmap.width}x${bitmap.height} ${out.length()}")
        }
    }
}
