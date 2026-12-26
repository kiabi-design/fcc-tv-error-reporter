package com.example.fcctv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.io.File

/**
 * Main TV activity. Simple vertical list navigable with D-pad / remote.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var serviceIntent: Intent

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        serviceIntent = Intent(this, ErrorCollectorService::class.java)
        startService(serviceIntent)

        val container = findViewById<LinearLayout>(R.id.container)

        val cards = listOf(
            ActionCard("collect", getString(R.string.btn_collect), "Собрать текущие ошибки и сбои", R.color.colorAccent),
            ActionCard("send", getString(R.string.btn_send), "Экспортировать и отправить лог", R.color.errorRed),
            ActionCard("logs", getString(R.string.logs_header), "Просмотреть собранные отчёты", R.color.colorPrimary),
            ActionCard("status", getString(R.string.status_idle), "Статус службы сбора", R.color.colorPrimaryDark),
        )

        for (card in cards) {
            val btn = TextView(this)
            btn.text = card.title
            btn.setPadding(32, 24, 32, 24)
            btn.textSize = 22f
            btn.setTextColor(ContextCompat.getColor(this, android.R.color.white))
            btn.setBackgroundColor(ContextCompat.getColor(this, card.color))
            btn.setTag(card.id)
            btn.isFocusable = true
            btn.isClickable = true
            btn.isFocusableInTouchMode = true

            btn.setOnClickListener {
                onCardClicked(card.id)
            }

            // D-pad navigation between cards
            btn.setOnKeyListener { _, keyCode, event ->
                if (event.action == KeyEvent.ACTION_DOWN) {
                    when (keyCode) {
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            val idx = cards.indexOf(card) + 1
                            if (idx < cards.size) {
                                container.getChildAt(idx).requestFocus()
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_DPAD_UP -> {
                            val idx = cards.indexOf(card) - 1
                            if (idx >= 0) {
                                container.getChildAt(idx).requestFocus()
                                true
                            } else false
                        }
                        else -> false
                    }
                } else false
            }

            container.addView(btn)
        }

        // Focus first card by default
        container.getChildAt(0).requestFocus()
    }

    private fun onCardClicked(id: String) {
        when (id) {
            "collect" -> onCollect()
            "send" -> onSend()
            "logs" -> onLogs()
            "status" -> onStatus()
        }
    }

    private fun onCollect() {
        try {
            startService(serviceIntent)
            val report = ErrorReport(
                timestamp = System.currentTimeMillis(),
                thread = "Main",
                level = "INFO",
                tag = "UserAction",
                message = "Запуск ручного сбора ошибок с ТВ"
            )
            ErrorCollectorBridge.instance?.record(report)
            showToast("Отчёт собирается…")
        } catch (e: Exception) {
            showToast("Ошибка сбора: ${e.message}")
        }
    }

    private fun onSend() {
        ErrorCollectorBridge.instance?.exportToFile()?.let { file ->
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, Uri.fromFile(file))
                putExtra(Intent.EXTRA_SUBJECT, "FCC TV Error Report")
                putExtra(Intent.EXTRA_TEXT, "Лог ошибок с ТВ приложения")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Отправить отчёт"))
        } ?: run {
            showToast("Нет ошибок для отправки")
        }
    }

    private fun onLogs() {
        val reports = ErrorCollectorBridge.instance?.getAllReports() ?: emptyList()
        if (reports.isEmpty()) {
            showToast(getString(R.string.no_logs))
            return
        }
        val sb = StringBuilder("Собранные ошибки:\n\n")
        for (r in reports.reversed().take(10)) {
            sb.append(r.toLine()).append("\n---\n")
        }
        showToast(sb.toString())
    }

    private fun onStatus() {
        showToast("Служба сбора ошибок активна")
    }

    private fun showToast(text: String) {
        runOnUiThread { Toast.makeText(this, text, Toast.LENGTH_LONG).show() }
    }

    override fun onDestroy() {
        super.onDestroy()
        try { stopService(serviceIntent) } catch (_: Exception) {}
    }
}

/** Simple data card shown in the TV list. */
data class ActionCard(
    val id: String,
    val title: String,
    val description: String,
    val color: Int
)

/** Singleton bridge so Activity can talk to the Service. */
object ErrorCollectorBridge {
    @Volatile var instance: ErrorCollectorService? = null
}
