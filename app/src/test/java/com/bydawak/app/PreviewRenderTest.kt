package com.bydawak.app

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import com.bydawak.app.ui.preview.CustomersActivity
import com.bydawak.app.ui.preview.InvoiceActivity
import com.bydawak.app.ui.preview.MedicinesActivity
import com.bydawak.app.ui.preview.ReportActivity
import com.bydawak.app.ui.preview.SettingsActivity
import com.bydawak.app.data.Bill
import com.bydawak.app.data.BillLine
import com.bydawak.app.data.Bills
import com.bydawak.app.data.ByDawakDb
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

/**
 * Renders the real screens, from the real layouts, at 360dp wide on an xhdpi
 * screen, so the preview is what the app actually draws.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w360dp-h740dp-xhdpi")
class PreviewRenderTest {

    @Test
    fun rendersEveryScreenAt360dp() {
        seedOneBill()
        render(TillActivity::class.java, "board-1-till")
        render(MedicinesActivity::class.java, "board-2-medicines")
        render(InvoiceActivity::class.java, "board-3-invoice")
        render(CustomersActivity::class.java, "board-4-customers")
        render(ReportActivity::class.java, "board-5-report")
        render(SettingsActivity::class.java, "board-6-settings")
    }

    /**
     * A real draft bill, written through the same repository the till uses, so the
     * board shows what the app draws from the database and not a drawing of it.
     */
    private fun seedOneBill() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        ByDawakDb.open(app)
        if (Bills.openDrafts().isNotEmpty()) return
        val id = Bills.createDraft()
        val draft = Bills.load(id) ?: return
        Bills.save(
            draft.copy(
                customerName = "أ. محمود السيد",
                customerPhone = "+20 100 123 4567",
                customerAddress = "شارع البحر، طنطا، الغربية",
                deliveryCents = 2500,
                taxCents = 500,
                lines = listOf(
                    BillLine(name = "PANADOL EXTRA 24 F.C. TABS", unitLabel = "علبة", qty = 2, unitPriceCents = 5400),
                    BillLine(name = "CONCOR 5 MG 30 F.C. TABS", unitLabel = "علبة", qty = 1, unitPriceCents = 7200, discountCents = 500)
                )
            ),
            Bill.STATUS_DRAFT
        )
    }

    private fun render(screen: Class<out Activity>, name: String) {
        val activity = Robolectric.buildActivity(screen).setup().get()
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
        // Where the rendered PNGs land. Defaults to /downloads for local preview work; a CI
        // runner passes -Dbydawak.renderDir=... or leaves it unset and simply never runs this test.
        val dir = File(System.getProperty("bydawak.renderDir") ?: "/downloads")
        dir.mkdirs()
        val out = File(dir, "$name.png")
        FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("RENDERED $name ${bitmap.width}x${bitmap.height} bytes=${out.length()}")
    }
}
