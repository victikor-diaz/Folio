package com.example.folio.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.SpannableString
import android.text.style.StrikethroughSpan
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.folio.R
import kotlinx.coroutines.runBlocking
import java.time.LocalDateTime

/** Llena las listas desplazables de los widgets: Hoy, Próximos o el día elegido en el calendario. */
@Suppress("DEPRECATION")
class WidgetListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Factory(
        applicationContext,
        intent.getStringExtra(EXTRA_LIST) == LIST_CALENDAR,
        intent.getIntExtra(EXTRA_WIDGET, 0),
    )

    private class Factory(
        private val context: Context,
        private val calendar: Boolean,
        private val widgetId: Int,
    ) : RemoteViewsFactory {
        private var rows: List<WidgetRow> = emptyList()

        override fun onCreate() = Unit
        override fun onDestroy() = Unit

        // Corre en un hilo del sistema, no en el principal: aquí sí se puede esperar a Room.
        override fun onDataSetChanged() {
            val now = LocalDateTime.now()
            val today = now.toLocalDate()
            val data = runBlocking { loadFolioData(context) }
            rows = when {
                !calendar -> todayRows(data, now)
                else -> WidgetState.selectedDay(context, widgetId)?.let { dayRows(data, it, today) } ?: upcomingRows(data, today)
            }
        }

        override fun getCount() = rows.size
        override fun getViewTypeCount() = 2
        override fun hasStableIds() = true
        override fun getLoadingView(): RemoteViews? = null

        override fun getItemId(position: Int): Long = when (val row = rows.getOrNull(position)) {
            is WidgetRow.Header -> row.title.hashCode().toLong()
            is WidgetRow.Item -> (row.kind.ordinal * 10_000_000L + row.id) * 100_000 + row.day % 100_000
            null -> position.toLong()
        }

        override fun getViewAt(position: Int): RemoteViews = when (val row = rows.getOrNull(position)) {
            is WidgetRow.Header -> RemoteViews(context.packageName, R.layout.widget_header_row).apply {
                setTextViewText(R.id.widget_header_text, row.title)
                setTextColor(R.id.widget_header_text, row.color)
            }
            is WidgetRow.Item -> itemView(row)
            null -> RemoteViews(context.packageName, R.layout.widget_header_row)
        }

        private fun itemView(row: WidgetRow.Item) = RemoteViews(context.packageName, R.layout.widget_item).apply {
            val title = if (row.done) SpannableString(row.title).apply { setSpan(StrikethroughSpan(), 0, length, 0) } else row.title
            setTextViewText(R.id.widget_item_title, title)
            setTextColor(R.id.widget_item_title, context.getColor(if (row.done) R.color.widget_muted else R.color.widget_ink))
            if (row.detail != null) {
                setTextViewText(R.id.widget_item_detail, row.detail)
                setTextColor(R.id.widget_item_detail, row.detailColor ?: context.getColor(R.color.widget_muted))
                setViewVisibility(R.id.widget_item_detail, View.VISIBLE)
            } else {
                setViewVisibility(R.id.widget_item_detail, View.GONE)
            }
            // Casilla: contorno o cuadro lleno del color del proyecto; los eventos llevan un punto.
            val box = when {
                !row.checkable -> R.drawable.widget_dot
                row.done -> R.drawable.widget_check_filled
                else -> R.drawable.widget_check_outline
            }
            setImageViewResource(R.id.widget_item_box, box)
            setInt(R.id.widget_item_box, "setColorFilter", if (row.done) context.getColor(R.color.widget_done) else row.color)
            setViewVisibility(R.id.widget_item_tick, if (row.done) View.VISIBLE else View.GONE)

            val open = WidgetActionActivity.fillIn(WidgetActionActivity.ACTION_OPEN, row.kind, row.id, row.day)
            setOnClickFillInIntent(R.id.widget_item_text, open)
            setOnClickFillInIntent(
                R.id.widget_item_check,
                if (row.checkable) WidgetActionActivity.fillIn(WidgetActionActivity.ACTION_TOGGLE, row.kind, row.id, row.day) else open,
            )
        }
    }

    companion object {
        private const val EXTRA_LIST = "list"
        private const val EXTRA_WIDGET = "widget"
        const val LIST_TODAY = "today"
        const val LIST_CALENDAR = "calendar"

        /** Adaptador de la lista; la Uri distinta evita que Android reutilice el de otro widget. */
        fun adapterIntent(context: Context, widgetId: Int, list: String): Intent =
            Intent(context, WidgetListService::class.java)
                .putExtra(EXTRA_LIST, list)
                .putExtra(EXTRA_WIDGET, widgetId)
                .setData(Uri.parse("folio://widget/$list/$widgetId"))
    }
}
