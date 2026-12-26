package com.example.fcctv

/**
 * Single error record collected from the TV application.
 */
data class ErrorReport(
    val timestamp: Long,
    val thread: String,
    val level: String,
    val tag: String,
    val message: String,
    val stackTrace: String? = null
) {
    fun toLine(): String {
        val time = java.text.SimpleDateFormat("HH:mm:ss",
            java.util.Locale.getDefault()).format(java.util.Date(timestamp))
        return String.format("[%s] %s/%s: %s%s",
            time, tag, level, message,
            stackTrace?.let { "\n$it" } ?: "")
    }
}
