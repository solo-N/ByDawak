package com.bydawak.app

import android.app.Application
import android.content.pm.ApplicationInfo
import android.os.Process
import android.os.StrictMode

class ByDawakApp : Application() {

    override fun onCreate() {
        super.onCreate()
        processStartUptime = Process.getStartUptimeMillis()
        val debuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (debuggable) {
            // Catch anything that touches disk or network on the main thread while we tune the floor.
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyLog()
                    .build()
            )
        }
    }

    companion object {
        /** Uptime at which the OS started this process. The cold-start clock starts here. */
        @Volatile
        var processStartUptime: Long = 0L
            private set
    }
}
