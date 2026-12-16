package org.ocsigram.lite.common

import android.content.Context
import android.util.Log
import java.io.File
import java.time.LocalDateTime
import java.util.ArrayDeque

object AppLogger {
    private const val CRASH_LOG_NAME = "ocsigram-crash.log"
    private const val MAX_LINES = 300
    private val lines = ArrayDeque<String>(MAX_LINES)

    fun installCrashHandler(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val logFile = File(context.filesDir, CRASH_LOG_NAME)
            runCatching {
                logFile.appendText(
                    "${LocalDateTime.now()}\nthread=${thread.name}\n" +
                        "exception=${throwable.javaClass.name}\n" +
                        "message=${throwable.message.orEmpty()}\n\n",
                )
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun d(tag: String, message: String) {
        val line = "${LocalDateTime.now()} D/$tag: $message"
        addLine(line)
        if (org.ocsigram.lite.BuildConfig.DEBUG) {
            Log.d(tag, message)
        }
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        val line = "${LocalDateTime.now()} E/$tag: $message" +
            if (throwable == null) "" else " ${throwable.javaClass.simpleName}: ${throwable.message.orEmpty()}"
        addLine(line)
        if (org.ocsigram.lite.BuildConfig.DEBUG) {
            Log.e(tag, message, throwable)
        }
    }

    fun dump(): String = synchronized(lines) {
        lines.joinToString(separator = "\n")
    }

    fun crashLog(context: Context): File = File(context.filesDir, CRASH_LOG_NAME)

    private fun addLine(line: String) {
        synchronized(lines) {
            if (lines.size >= MAX_LINES) {
                lines.removeFirst()
            }
            lines.addLast(line)
        }
    }
}
