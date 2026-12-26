package com.example.fcctv

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ConcurrentLinkedQueue
import java.nio.charset.StandardCharsets

/**
 * Background service that collects uncaught exceptions and runtime errors
 * from the TV application and persists them to external storage.
 */
class ErrorCollectorService : Service() {

    private val logs = ConcurrentLinkedQueue<ErrorReport>()
    private val logDir: File by lazy {
        val ext = externalCacheDir ?: cacheDir
        File(ext, "error_reports").apply { mkdirs() }
    }

    override fun onCreate() {
        super.onCreate()
        ErrorCollectorBridge.instance = this
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            record(ErrorReport(
                timestamp = System.currentTimeMillis(),
                thread = thread.name,
                level = "FATAL",
                tag = throwable.javaClass.simpleName ?: "Crash",
                message = throwable.message ?: "Unknown crash",
                stackTrace = throwable.stackTraceToString()
            ))
            // Let the system handle the crash after recording.
            System.exit(1)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Start as foreground so Android doesn't kill collection on TV.
        ServiceCompat.startForeground(
            this,
            FOREGROUND_SERVICE_ID,
            androidx.core.app.NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("FCC TV Error Collector")
                .setContentText("Сбор ошибок в фоновом режиме")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build(),
            FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    fun record(report: ErrorReport) {
        logs.add(report)
        flushToDisk(report)
        Log.w("FccTvErrorReporter", "${report.tag}: ${report.message}")
    }

    fun getAllReports(): List<ErrorReport> = logs.toList()

    fun clearReports() {
        logs.clear()
        logDir.listFiles()?.forEach { it.delete() }
    }

    fun exportToFile(): File? {
        val reports = getAllReports()
        if (reports.isEmpty()) return null
        val file = File(logDir, "fcc_tv_error_report_${System.currentTimeMillis()}.txt")
        FileOutputStream(file).use { fos ->
            OutputStreamWriter(fos, StandardCharsets.UTF_8).use { out ->
                out.write("FCC TV Error Report - ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}\n")
                out.write("=" * 60 + "\n\n")
                for (r in reports) {
                    out.write(r.toLine())
                    out.write("\n" + "-" * 40 + "\n")
                }
            }
        }
        return file
    }

    private fun flushToDisk(report: ErrorReport) {
        try {
            val file = File(logDir, "pending_errors.log")
            FileOutputStream(file, true).use { fos ->
                OutputStreamWriter(fos, StandardCharsets.UTF_8).use { out ->
                    out.write(report.toLine())
                    out.write("\n" + "=" * 40 + "\n")
                }
            }
        } catch (e: Exception) {
            Log.e("FccTvErrorReporter", "Failed to flush error to disk", e)
        }
    }

    private fun Throwable.stackTraceToString(): String {
        val sw = java.io.StringWriter()
        val pw = java.io.PrintWriter(sw)
        this.printStackTrace(pw)
        return sw.toString()
    }

    companion object {
        private const val FOREGROUND_SERVICE_ID = 1001
        private const val CHANNEL_ID = "fcc_tv_errors"
        private const val FOREGROUND_SERVICE_TYPE_DATA_SYNC = 4
    }
}
