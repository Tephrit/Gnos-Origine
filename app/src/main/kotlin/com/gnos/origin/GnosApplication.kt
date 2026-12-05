package com.gnos.origin

import android.app.Application
import android.util.Log
import java.io.File

/** Captures any uncaught crash so the next launch can display it instead of closing instantly. */
class GnosApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        crashFile = File(filesDir, "last_crash.txt")
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = java.io.StringWriter()
                throwable.printStackTrace(java.io.PrintWriter(sw))
                crashFile?.writeText(
                    "Thread: ${thread.name}\nTime: ${System.currentTimeMillis()}\n\n${sw.toString()}",
                )
            } catch (e: Exception) {
                Log.e("GnosCrash", "Cannot write crash file", e)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        var crashFile: File? = null
    }
}
