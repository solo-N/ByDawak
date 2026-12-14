package com.bydawak.app.ui

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import android.view.ViewTreeObserver
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bydawak.app.ByDawakApp
import com.bydawak.app.R
import com.bydawak.app.data.BackupManager
import com.bydawak.app.data.ByDawakDb
import com.bydawak.app.data.CatalogueImporter
import com.bydawak.app.data.DataMissingException
import java.util.Locale

/**
 * Not a design. This is the floor test: it opens the real database, imports the
 * real catalogue, shows a real list and measures itself on the phone it runs on.
 */
class FloorActivity : Activity() {

    private lateinit var reportView: TextView
    private lateinit var list: RecyclerView
    private lateinit var progress: ProgressBar
    private val adapter = MedicineAdapter()
    private val frames = FrameMonitor()

    private var firstFrameMs = -1L
    private var openMs = -1L
    private var decision = "opening..."
    private var queryMs = -1L
    private var importLine = "not needed"
    private var rows = 0
    private var medicines = 0L
    private var units = 0L
    private var unchecked = 0L
    private var review = 0L
    private var sourced = 0L
    private var barcodes = 0L
    private var sourceDate: String? = null
    private var dbSize = 0L
    private var backupLine = "none yet"
    private var error: String? = null
    private var scrollLine = "not run"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_floor)
        reportView = findViewById(R.id.report)
        list = findViewById(R.id.list)
        progress = findViewById(R.id.importProgress)

        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter
        list.setHasFixedSize(true)
        list.setItemViewCacheSize(24)

        list.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (firstFrameMs < 0) {
                    firstFrameMs = SystemClock.uptimeMillis() - ByDawakApp.processStartUptime
                }
                list.viewTreeObserver.removeOnPreDrawListener(this)
                render()
                return true
            }
        })

        findViewById<Button>(R.id.scrollTest).setOnClickListener { runScrollTest() }
        findViewById<Button>(R.id.backupNow).setOnClickListener { runBackup("manual") }

        render()
        loadData()
    }

    private fun loadData() {
        ByDawakDb.runInBackground {
            try {
                val report = ByDawakDb.open(this)
                openMs = report.openMs
                decision = report.decision
                backupLine = report.backupName ?: "none yet"

                val imported = CatalogueImporter.import(this, ByDawakDb.db) { done, total ->
                    val percent = if (total == 0) 100 else done * 100 / total
                    runOnUiThread {
                        progress.visibility = View.VISIBLE
                        progress.progress = percent
                        importLine = "importing catalogue: $percent%"
                        render()
                    }
                }
                importLine = if (imported.skipped) {
                    "catalogue already in place"
                } else {
                    "imported ${imported.medicines} medicines, ${imported.units} unit rows in ${imported.ms} ms"
                }

                ByDawakDb.refreshWitness(this)
                val stats = ByDawakDb.catalogueStats()
                medicines = stats.medicines
                units = stats.units
                unchecked = stats.uncheckedPrices
                review = stats.reviewPrices
                sourced = stats.sourcedPrices
                barcodes = stats.withBarcode
                sourceDate = stats.sourceDate
                dbSize = stats.dbSizeBytes

                val (items, ms) = ByDawakDb.loadMedicines(LIST_ROWS)
                queryMs = ms
                rows = items.size
                runOnUiThread {
                    progress.visibility = View.GONE
                    adapter.submit(items)
                    render()
                }
            } catch (e: DataMissingException) {
                error = e.message
                runOnUiThread { render() }
            } catch (e: Exception) {
                error = e.javaClass.simpleName + ": " + (e.message ?: "")
                runOnUiThread { render() }
            }
        }
    }

    private fun runBackup(reason: String) {
        ByDawakDb.runInBackground {
            val started = SystemClock.elapsedRealtime()
            val file = try {
                BackupManager.backup(this, ByDawakDb.db, reason)
            } catch (e: Exception) {
                null
            }
            val ms = SystemClock.elapsedRealtime() - started
            runOnUiThread {
                backupLine = if (file == null) "FAILED after $ms ms" else "${file.name} ($ms ms, verified)"
                render()
            }
        }
    }

    private fun runScrollTest() {
        if (adapter.itemCount == 0) return
        list.scrollToPosition(0)
        frames.start()
        scrollLine = "running..."
        render()

        var step = 0
        fun tick() {
            if (step >= SCROLL_STEPS) {
                frames.stop()
                scrollLine = frames.summary()
                render()
                return
            }
            list.scrollBy(0, 32)
            step++
            list.postOnAnimation { tick() }
        }
        list.postOnAnimation { tick() }
    }

    private fun render() {
        val text = StringBuilder()
        text.append("ByDawak floor test\n")
        text.append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
            .append("  Android ").append(Build.VERSION.RELEASE)
            .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n")
        text.append("cores: ").append(Runtime.getRuntime().availableProcessors()).append('\n')
        text.append('\n')
        text.append("cold start to first frame: ").append(ms(firstFrameMs)).append('\n')
        text.append("database open: ").append(ms(openMs)).append("  ").append(decision).append('\n')
        text.append(importLine).append('\n')
        text.append("catalogue: ").append(medicines).append(" medicines, ").append(units).append(" unit rows\n")
        text.append("prices from eg-drugs (fetched ").append(sourceDate ?: "?").append("): ").append(sourced).append('\n')
        text.append("prices still unchecked: ").append(unchecked).append("   flagged for review: ").append(review).append('\n')
        text.append("medicines with a barcode: ").append(barcodes).append('\n')
        text.append("database size: ").append(mb(dbSize)).append('\n')
        text.append("rows shown: ").append(rows).append("  query + map: ").append(ms(queryMs)).append('\n')
        text.append("scroll: ").append(scrollLine).append('\n')
        text.append("heap: ").append(heapLine()).append('\n')
        text.append("backup: ").append(backupLine).append('\n')
        error?.let { text.append('\n').append("STOPPED: ").append(it).append('\n') }
        reportView.text = text.toString()
    }

    private fun heapLine(): String {
        val rt = Runtime.getRuntime()
        val used = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
        val max = rt.maxMemory() / (1024 * 1024)
        return "$used / $max MB"
    }

    private fun ms(value: Long): String = if (value < 0) "..." else "$value ms"

    private fun mb(bytes: Long): String = String.format(Locale.US, "%.1f MB", bytes / 1048576.0)

    override fun onPause() {
        super.onPause()
        if (ByDawakDb.report != null && BackupManager.lastBackupAgeMs(this) > PAUSE_BACKUP_MIN_MS) {
            runBackup("pause")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        frames.stop()
    }

    private class FrameMonitor : Choreographer.FrameCallback {
        private var running = false
        private var lastNanos = 0L
        private var frames = 0
        private var totalMs = 0f
        private var worstMs = 0f
        private var over16 = 0
        private var over33 = 0

        fun start() {
            frames = 0; totalMs = 0f; worstMs = 0f; over16 = 0; over33 = 0; lastNanos = 0L
            if (!running) {
                running = true
                Choreographer.getInstance().postFrameCallback(this)
            }
        }

        fun stop() { running = false }

        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            if (lastNanos != 0L) {
                val ms = (frameTimeNanos - lastNanos) / 1_000_000f
                if (ms < 500f) {
                    frames++
                    totalMs += ms
                    if (ms > worstMs) worstMs = ms
                    if (ms > 16.7f) over16++
                    if (ms > 33f) over33++
                }
            }
            lastNanos = frameTimeNanos
            Choreographer.getInstance().postFrameCallback(this)
        }

        fun summary(): String {
            if (frames == 0) return "no frames captured"
            val avg = totalMs / frames
            return String.format(
                Locale.US,
                "%d frames, avg %.1f ms, worst %.1f ms, %d over 16.7 ms, %d over 33 ms",
                frames, avg, worstMs, over16, over33
            )
        }
    }

    companion object {
        private const val LIST_ROWS = 1000
        private const val SCROLL_STEPS = 240
        private const val PAUSE_BACKUP_MIN_MS = 10 * 60 * 1000L
    }
}
