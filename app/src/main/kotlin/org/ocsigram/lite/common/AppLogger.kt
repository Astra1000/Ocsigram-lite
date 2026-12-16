package org.ocsigram.lite.common

import android.content.Context
import java.io.File
import java.time.LocalDateTime

object AppLogger {
    private const val CRASH_LOG_NAME = "ocsigram-crash.log"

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

    fun crashLog(context: Context): File = File(context.filesDir, CRASH_LOG_NAME)
}
