package com.example.folio.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.View
import android.widget.RemoteViews
import com.example.folio.FolioApplication
import com.example.folio.R
import com.example.folio.ui.FolioData
import com.example.folio.util.monthTitle
import com.example.folio.util.relativeDay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

/**
 * Widget "Calendario": el mes (con ‹ › para moverse) y una lista desplazable.
 * Sin día elegido la lista muestra lo próximo; al tocar un día, la agenda de ese día.
 */
class CalendarWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refreshAsync(context)

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetState.reset(context, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        when (intent.action) {
            ACTION_PREV -> WidgetState.moveMonth(context, widgetId, -1)
            ACTION_NEXT -> WidgetState.moveMonth(context, widgetId, 1)
            ACTION_TODAY -> WidgetState.reset(context, widgetId)
            ACTION_DAY -> WidgetState.toggleDay(context, widgetId, LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_DAY, 0)))
            else -> return super.onReceive(context, intent)
        }
        refreshAsync(context)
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
        private const val ACTION_PREV = "com.example.folio.widget.PREV"
        private const val ACTION_NEXT = "com.example.folio.widget.NEXT"
        private const val ACTION_TODAY = "com.example.folio.widget.TODAY"
        private const val ACTION_DAY = "com.example.folio.widget.DAY"
        private const val EXTRA_DAY = "day"
        private const val CELLS = 42
        private val Weeks = intArrayOf(R.id.widget_week0, R.id.widget_week1, R.id.widget_week2, R.id.widget_week3, R.id.widget_week4, R.id.widget_week5)

        @Suppress("DEPRECATION")
        fun build(context: Context, widgetId: Int, data: FolioData, today: LocalDate): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_calendar)
            val month = WidgetState.month(context, widgetId, today)
            val selected = WidgetState.selectedDay(context, widgetId)
            views.setTextViewText(R.id.widget_month, monthTitle(month))

            // Lunes primero: la primera celda es el lunes de la semana del día 1.
            val first = month.atDay(1)
            val start = first.minusDays((first.dayOfWeek.value - 1).toLong())
            val ink = context.getColor(R.color.widget_ink)
            val muted = context.getColor(R.color.widget_faint)
            for (cell in 0 until CELLS) {
                val day = start.plusDays(cell.toLong())
                val id = context.resources.getIdentifier("widget_d$cell", "id", context.packageName)
                val inMonth = YearMonth.from(day) == month
                views.setTextViewText(id, dayLabel(day, dayMarkers(data, day), if (inMonth) ink else muted, day == today || day == selected))
                views.setInt(
                    id, "setBackgroundResource",
                    when (day) {
                        selected -> R.drawable.widget_selected_cell
                        today -> R.drawable.widget_today_cell
                        else -> 0
                    },
                )
                views.setOnClickPendingIntent(id, broadcast(context, widgetId, ACTION_DAY, cell, day.toEpochDay()))
            }
            // La sexta semana solo hace falta en algunos meses.
            Weeks.forEachIndexed { week, id ->
                val visible = week == 0 || YearMonth.from(start.plusDays(week * 7L)) == month
                views.setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)
            }

            // Título de la lista y botón "Hoy" solo si uno se movió del mes actual o eligió un día.
            views.setTextViewText(R.id.widget_list_title, selected?.let { "Agenda · " + relativeDay(it, today) } ?: "Próximos")
            val away = selected != null || month != YearMonth.from(today)
            views.setViewVisibility(R.id.widget_today_button, if (away) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.widget_empty, if (selected != null) "Nada este día" else "Nada en los próximos 30 días")

            views.setOnClickPendingIntent(R.id.widget_prev, broadcast(context, widgetId, ACTION_PREV, 50))
            views.setOnClickPendingIntent(R.id.widget_next, broadcast(context, widgetId, ACTION_NEXT, 51))
            views.setOnClickPendingIntent(R.id.widget_today_button, broadcast(context, widgetId, ACTION_TODAY, 52))
            views.setOnClickPendingIntent(R.id.widget_logo, WidgetActionActivity.openApp(context))
            val addDay = (selected ?: today).toEpochDay()
            views.setOnClickPendingIntent(R.id.widget_add, WidgetActionActivity.newItem(context, addDay, 200 + widgetId))

            views.setRemoteAdapter(R.id.widget_list, WidgetListService.adapterIntent(context, widgetId, WidgetListService.LIST_CALENDAR))
            views.setEmptyView(R.id.widget_list, R.id.widget_empty)
            views.setPendingIntentTemplate(R.id.widget_list, WidgetActionActivity.rowTemplate(context))
            return views
        }

        /** Un toque dentro de este widget; el requestCode distingue widget y botón. */
        private fun broadcast(context: Context, widgetId: Int, action: String, slot: Int, day: Long = 0): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                widgetId * 100 + slot,
                Intent(context, CalendarWidget::class.java)
                    .setAction(action)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    .putExtra(EXTRA_DAY, day),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        /** Número del día y, debajo, hasta tres puntos con los colores de lo que hay. */
        private fun dayLabel(day: LocalDate, markers: List<Int>, color: Int, bold: Boolean): CharSequence =
            SpannableStringBuilder().apply {
                append(day.dayOfMonth.toString(), ForegroundColorSpan(color), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (bold) setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                append("\n")
                val dots = length
                if (markers.isEmpty()) {
                    append(" ")
                } else {
                    markers.forEach { append("●", ForegroundColorSpan(it), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
                }
                setSpan(RelativeSizeSpan(0.55f), dots, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
    }
}
