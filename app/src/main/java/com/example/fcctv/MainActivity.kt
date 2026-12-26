package com.example.fcctv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.FocusHighlight
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ImageCardView
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.ListRowPresenter
import androidx.leanback.widget.OnItemViewClickedListener
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.VerticalGridPresenter
import java.io.File

/**
 * Main TV activity. Presents error reporting actions in a Leanback (10-foot)
 * grid navigable with a D-pad / remote.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var adapter: ArrayObjectAdapter
    private lateinit var serviceIntent: Intent

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        serviceIntent = Intent(this, ErrorCollectorService::class.java)
        startService(serviceIntent)

        setupGrid()
    }

    private fun setupGrid() {
        val grid = findViewById<androidx.leanback.widget.VerticalGridView>(R.id.grid)

        val gridPresenter = VerticalGridPresenter()
        gridPresenter.setNumColumns(2)
        gridPresenter.setHorizontalGridSpacing(24)
        gridPresenter.setVerticalGridSpacing(24)
        grid.presenter = gridPresenter

        adapter = ArrayObjectAdapter(ListRowPresenter().apply {
            setSelector(FocusHighlight.INSTANCE)
        })

        val sectionAdapter = ArrayObjectAdapter(CardPresenter())

        // Action cards
        sectionAdapter.add(ActionCard(
            id = "collect",
            title = getString(R.string.btn_collect),
            description = "Собрать текущие ошибки и сбои",
            color = R.color.colorAccent
        ))
        sectionAdapter.add(ActionCard(
            id = "send",
            title = getString(R.string.btn_send),
            description = "Экспортировать и отправить лог",
            color = R.color.errorRed
        ))
        sectionAdapter.add(ActionCard(
            id = "logs",
            title = getString(R.string.logs_header),
            description = "Просмотреть собранные отчёты",
            color = R.color.colorPrimary
        ))
        sectionAdapter.add(ActionCard(
            id = "status",
            title = getString(R.string.status_idle),
            description = "Статус службы сбора",
            color = R.color.colorPrimaryDark
        ))

        adapter.add(ListRow(HeaderItem("FCC TV"), sectionAdapter))
        grid.adapter = adapter

        grid.setOnItemViewClickedListener(OnItemViewClickedListener { _, _, item, _ ->
            val card = item as? ActionCard ?: return@OnItemViewClickedListener
            when (card.id) {
                "collect" -> onCollect()
                "send" -> onSend()
                "logs" -> onLogs()
                "status" -> onStatus()
            }
        })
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

/** Simple data card shown in the Leanback grid. */
data class ActionCard(
    val id: String,
    val title: String,
    val description: String,
    val color: Int
)

/** Presenter rendering an ActionCard as a focusable image card. */
class CardPresenter : Presenter() {
    override fun onCreateViewHolder(parent: ViewGroup): Presenter.ViewHolder {
        val card = ImageCardView(parent.context).apply {
            isFocusable = true
            isFocusableInTouchMode = true
        }
        return Presenter.ViewHolder(card)
    }

    override fun onBindViewHolder(viewHolder: Presenter.ViewHolder, item: Any) {
        val card = viewHolder.view as ImageCardView
        val data = item as ActionCard
        card.titleText = data.title
        card.contentText = data.description
        card.mainImageView?.setBackgroundColor(data.color)
    }

    override fun onUnbindViewHolder(viewHolder: Presenter.ViewHolder) {}
}

/** Singleton bridge so Activity can talk to the Service. */
object ErrorCollectorBridge {
    @Volatile var instance: ErrorCollectorService? = null
}
