package com.example.folio.widget

import android.content.Context
import java.time.LocalDate
import java.time.YearMonth

/** Lo que cada widget de calendario tiene a la vista: el mes y, si hay, el día elegido. */
object WidgetState {
    private const val PREFS = "folio_widgets"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Meses de diferencia con el mes actual (0 = este mes). */
    fun monthOffset(context: Context, widgetId: Int): Int = prefs(context).getInt("month_$widgetId", 0)

    fun month(context: Context, widgetId: Int, today: LocalDate): YearMonth =
        YearMonth.from(today).plusMonths(monthOffset(context, widgetId).toLong())

    fun selectedDay(context: Context, widgetId: Int): LocalDate? =
        prefs(context).getLong("day_$widgetId", Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }?.let(LocalDate::ofEpochDay)

    fun moveMonth(context: Context, widgetId: Int, delta: Int) {
        prefs(context).edit()
            .putInt("month_$widgetId", monthOffset(context, widgetId) + delta)
            .remove("day_$widgetId")
            .apply()
    }

    /** Tocar el día ya elegido lo deselecciona y vuelve a "Próximos". */
    fun toggleDay(context: Context, widgetId: Int, day: LocalDate) {
        val edit = prefs(context).edit()
        if (selectedDay(context, widgetId) == day) edit.remove("day_$widgetId") else edit.putLong("day_$widgetId", day.toEpochDay())
        edit.apply()
    }

    fun reset(context: Context, widgetId: Int) {
        prefs(context).edit().remove("month_$widgetId").remove("day_$widgetId").apply()
    }
}
