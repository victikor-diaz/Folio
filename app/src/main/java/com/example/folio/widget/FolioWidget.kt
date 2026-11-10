package com.example.folio.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.folio.FolioApplication
import com.example.folio.R
import com.example.folio.ui.FolioData
import com.example.folio.util.longDate
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Widget "Hoy": el logo completo, el progreso del día y la lista desplazable con casillas. */
class FolioWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refreshAsync(context)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TICK) refreshAsync(context) else super.onReceive(context, intent)
    }

    private fun refreshAsync(context: Context) {
        val app = context.applicationContext as FolioApplication
        val pending = goAsync()
        app.appScope.launch {
            try {
                refreshWidgets(context)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        /** Repintado programado (cada 15 min con cosas por hora, o a medianoche). */
        const val ACTION_TICK = "com.example.folio.widget.TICK"

        @Suppress("DEPRECATION")
        fun build(context: Context, widgetId: Int, data: FolioData, today: LocalDate): RemoteViews {
            val progress = todayProgress(data, today)
            val streak = data.activityStreak(today)
            return RemoteViews(context.packageName, R.layout.widget_today).apply {
                // "Miércoles, 28 de octubre" → "Miércoles, 28"
                setTextViewText(R.id.widget_date, longDate(today).substringBefore(" de "))
                setTextViewText(
                    R.id.widget_summary,
                    when {
                        progress.total == 0 -> "Día libre"
                        progress.pending == 0 -> "Todo listo ✓"
                        else -> "${progress.done} de ${progress.total} hechas"
                    } + if (streak > 0) "  ·  🔥 $streak" else "",
                )
                if (progress.total > 0) {
                    setProgressBar(R.id.widget_progress, progress.total, progress.done, false)
                    setViewVisibility(R.id.widget_progress, View.VISIBLE)
                } else {
                    setViewVisibility(R.id.widget_progress, View.GONE)
                }
                setTextViewText(R.id.widget_empty, emptyText(data, today))

                setRemoteAdapter(R.id.widget_list, WidgetListService.adapterIntent(context, widgetId, WidgetListService.LIST_TODAY))
                setEmptyView(R.id.widget_list, R.id.widget_empty)
                setPendingIntentTemplate(R.id.widget_list, WidgetActionActivity.rowTemplate(context))
                setOnClickPendingIntent(R.id.widget_header, WidgetActionActivity.openApp(context))
                setOnClickPendingIntent(R.id.widget_add, WidgetActionActivity.newItem(context, today.toEpochDay(), 100 + widgetId))
            }
        }

        /** Sin nada hoy: adelanta lo de mañana. */
        private fun emptyText(data: FolioData, today: LocalDate): String {
            val tomorrow = data.agenda(today.plusDays(1), today)
            val count = tomorrow.tasks.count { !it.done } + tomorrow.events.size + tomorrow.routines.size
            return when (count) {
                0 -> "Nada para hoy ✓\nMañana también está libre"
                1 -> "Nada para hoy ✓\nMañana: 1 cosa"
                else -> "Nada para hoy ✓\nMañana: $count cosas"
            }
        }
    }
}
