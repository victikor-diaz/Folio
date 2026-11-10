package com.example.folio.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.folio.FolioApplication
import com.example.folio.R
import com.example.folio.data.EventKind
import com.example.folio.data.RoutineLog
import com.example.folio.notify.ReminderKind
import com.example.folio.ui.FolioData
import com.example.folio.ui.kindColor
import com.example.folio.util.dayOf
import com.example.folio.util.minuteLabel
import com.example.folio.util.relativeDay
import com.example.folio.util.shortDate
import com.example.folio.util.weekdayName
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Una fila de las listas de los widgets: un encabezado de sección o un elemento. */
sealed interface WidgetRow {
    data class Header(val title: String, val color: Int = GREEN) : WidgetRow

    data class Item(
        val kind: ReminderKind,
        val id: Long,
        /** Día al que pertenece (para marcar la rutina de ese día). */
        val day: Long,
        val title: String,
        val detail: String?,
        val color: Int,
        val done: Boolean,
        /** Color del detalle cuando importa: atrasado, ya pasó la hora o es lo siguiente. */
        val detailColor: Int? = null,
    ) : WidgetRow {
        /** Los eventos no se marcan: solo tareas y rutinas llevan casilla. */
        val checkable get() = kind != ReminderKind.EVENT
    }
}

const val GREEN = 0xFF1F7A4D.toInt()
private const val RED = 0xFFDC2626.toInt()
private const val ORANGE = 0xFFD97706.toInt()

/** Cuántos días hacia adelante muestra "Próximos" en el widget de calendario. */
const val UPCOMING_DAYS = 30L

suspend fun loadFolioData(context: Context): FolioData {
    val db = (context.applicationContext as FolioApplication).db
    return FolioData(
        projects = db.projects().all(),
        tasks = db.tasks().all(),
        routines = db.routines().all(),
        logs = db.routines().allLogs(),
        events = db.events().all(),
        loaded = true,
    )
}

private fun FolioData.projectColor(projectId: Long?) = projectId?.let { projectById[it] }?.color?.toInt() ?: GREEN
private fun FolioData.projectName(projectId: Long?) = projectId?.let { projectById[it] }?.name

private fun eventTitle(kind: EventKind, title: String) = when (kind) {
    EventKind.BIRTHDAY -> "Cumpleaños de $title"
    EventKind.EXAM -> "Parcial: $title"
    EventKind.EVENT -> title
}

private fun details(vararg parts: String?) = parts.filterNotNull().filter { it.isNotBlank() }.joinToString(" · ").ifEmpty { null }

/** "en 25 min", "en 2 h", "en 1 h 30 min". */
private fun inMinutes(m: Int) = when {
    m < 60 -> "en $m min"
    m % 60 == 0 -> "en ${m / 60} h"
    else -> "en ${m / 60} h ${m % 60} min"
}

/** "hace 20 min", "hace 2 h". */
private fun agoMinutes(m: Int) = if (m < 60) "hace $m min" else "hace ${m / 60} h"

private fun inDays(d: Long) = when (d) {
    0L, 1L -> null
    in 2..13 -> "en $d días"
    else -> "en ${d / 7} semanas"
}

/** Cuántos pendientes y hechos hay hoy (atrasadas incluidas en los pendientes). */
data class DayProgress(val done: Int, val total: Int) {
    val pending get() = total - done
}

fun todayProgress(data: FolioData, today: LocalDate): DayProgress {
    val agenda = data.agenda(today, today)
    val routinesDone = agenda.routines.count { data.isDone(it, today) }
    val tasksDone = agenda.tasks.count { it.done }
    val total = agenda.overdue.size + agenda.routines.size + agenda.tasks.size
    return DayProgress(routinesDone + tasksDone, total)
}

/**
 * La lista del widget Hoy, por secciones: Atrasadas, Hoy (por hora, con "Siguiente · en 40 min"
 * y "hace 2 h" para lo que ya pasó) y Hechas al final, tachadas, para poder desmarcarlas.
 */
fun todayRows(data: FolioData, now: LocalDateTime): List<WidgetRow> {
    val today = now.toLocalDate()
    val epoch = today.toEpochDay()
    val nowMinute = now.hour * 60 + now.minute
    val agenda = data.agenda(today, today)

    class Entry(val item: WidgetRow.Item, val minute: Int?)

    val pending = mutableListOf<Entry>()
    val done = mutableListOf<WidgetRow.Item>()
    agenda.events.forEach { e ->
        pending += Entry(
            WidgetRow.Item(ReminderKind.EVENT, e.id, epoch, eventTitle(e.kind, e.title), null, kindColor(e.kind).toArgb(), false),
            e.minute,
        )
    }
    agenda.routines.forEach { r ->
        val streak = data.routineStreak(r, today)
        val item = WidgetRow.Item(
            ReminderKind.ROUTINE, r.id, epoch, r.name,
            details(if (r.minute == null) "Rutina" else null, if (streak > 0) "Racha $streak" else null),
            r.color.toInt(), data.isDone(r, today),
        )
        if (item.done) done += item else pending += Entry(item, r.minute)
    }
    agenda.tasks.forEach { t ->
        val item = WidgetRow.Item(ReminderKind.TASK, t.id, epoch, t.title, data.projectName(t.projectId), data.projectColor(t.projectId), t.done)
        if (t.done) done += item else pending += Entry(item, t.dueMinute)
    }

    // Por hora; lo que no tiene hora va al final. El primero que aún no pasa es "Siguiente".
    pending.sortBy { it.minute ?: Int.MAX_VALUE }
    val next = pending.firstOrNull { it.minute != null && it.minute >= nowMinute - 5 }
    val todayItems = pending.map { entry ->
        val m = entry.minute ?: return@map entry.item
        val (time, color) = when {
            entry === next && m - nowMinute <= 5 -> "Ahora · ${minuteLabel(m)}" to GREEN
            entry === next -> "Siguiente · ${inMinutes(m - nowMinute)}" to GREEN
            m < nowMinute && entry.item.checkable -> "${minuteLabel(m)} · ${agoMinutes(nowMinute - m)}" to ORANGE
            else -> minuteLabel(m) to null
        }
        entry.item.copy(detail = details(time, entry.item.detail), detailColor = color)
    }

    return buildList {
        if (agenda.overdue.isNotEmpty()) {
            add(WidgetRow.Header("Atrasadas · ${agenda.overdue.size}", RED))
            agenda.overdue.forEach { t ->
                add(
                    WidgetRow.Item(
                        ReminderKind.TASK, t.id, epoch, t.title,
                        details(t.dueDay?.let { "Venció " + shortDate(dayOf(it)) }, data.projectName(t.projectId)),
                        RED, false, detailColor = RED,
                    ),
                )
            }
        }
        if (todayItems.isNotEmpty()) {
            if (agenda.overdue.isNotEmpty() || done.isNotEmpty()) add(WidgetRow.Header("Hoy · ${todayItems.size}"))
            addAll(todayItems)
        }
        if (done.isNotEmpty()) {
            add(WidgetRow.Header("Hechas · ${done.size}", 0xFF8A8D93.toInt()))
            addAll(done)
        }
    }
}

/** Lo próximo para el widget de calendario: atrasadas y los próximos 30 días por fecha. */
fun upcomingRows(data: FolioData, today: LocalDate): List<WidgetRow> = buildList {
    val todayEpoch = today.toEpochDay()
    val overdue = data.tasks.filter { !it.done && it.dueDay != null && it.dueDay < todayEpoch }.sortedBy { it.dueDay }
    if (overdue.isNotEmpty()) {
        add(WidgetRow.Header("Atrasadas · ${overdue.size}", RED))
        overdue.forEach { t ->
            add(
                WidgetRow.Item(
                    ReminderKind.TASK, t.id, todayEpoch, t.title,
                    details(t.dueDay?.let { "Venció " + shortDate(dayOf(it)) }, data.projectName(t.projectId)),
                    RED, false, detailColor = RED,
                ),
            )
        }
    }
    for (offset in 0..UPCOMING_DAYS) {
        val day = today.plusDays(offset)
        val items = dayItems(data, day, includeRoutines = false, includeDone = false)
        if (items.isNotEmpty()) {
            add(WidgetRow.Header(details(relativeDay(day, today), inDays(offset))!!))
            addAll(items)
        }
    }
}

/** La agenda de un día elegido en el calendario: eventos, rutinas y tareas (hechas incluidas). */
fun dayRows(data: FolioData, day: LocalDate, today: LocalDate): List<WidgetRow> {
    val items = dayItems(data, day, includeRoutines = true, includeDone = true)
    if (items.isEmpty()) return emptyList()
    val offset = day.toEpochDay() - today.toEpochDay()
    val title = if (offset in -1..1) relativeDay(day, today) else "${weekdayName(day)} ${shortDate(day)}"
    return listOf(WidgetRow.Header(details(title, inDays(offset))!!)) + items
}

private fun dayItems(data: FolioData, day: LocalDate, includeRoutines: Boolean, includeDone: Boolean): List<WidgetRow.Item> {
    val epoch = day.toEpochDay()
    val events = data.events.filter { it.occursOn(day) }.sortedBy { it.minute ?: -1 }.map { e ->
        val age = if (e.kind == EventKind.BIRTHDAY && e.yearly && e.yearKnown) {
            (day.year - e.date().year).takeIf { it > 0 }?.let { "Cumple $it" }
        } else null
        WidgetRow.Item(
            ReminderKind.EVENT, e.id, epoch, eventTitle(e.kind, e.title),
            details(e.minute?.let(::minuteLabel), age, if (e.kind == EventKind.EXAM) "Examen" else null, data.projectName(e.projectId)),
            kindColor(e.kind).toArgb(), false,
            detailColor = if (e.kind == EventKind.EXAM) RED else null,
        )
    }
    val routines = if (!includeRoutines) emptyList() else data.routines.filter { it.isScheduled(day) }
        .sortedBy { it.minute ?: Int.MAX_VALUE }
        .map { r ->
            WidgetRow.Item(ReminderKind.ROUTINE, r.id, epoch, r.name, details(r.minute?.let(::minuteLabel), "Rutina"), r.color.toInt(), data.isDone(r, day))
        }
    val tasks = data.tasks.filter { it.dueDay == epoch && (includeDone || !it.done) }
        .sortedWith(compareBy({ it.done }, { it.dueMinute ?: Int.MAX_VALUE }))
        .map { t ->
            WidgetRow.Item(
                ReminderKind.TASK, t.id, epoch, t.title,
                details(t.dueMinute?.let(::minuteLabel), data.projectName(t.projectId)),
                data.projectColor(t.projectId), t.done,
            )
        }
    return (events + routines + tasks).sortedBy { it.done }
}

/** Hasta tres colores para los puntos de un día del mes. */
fun dayMarkers(data: FolioData, day: LocalDate): List<Int> =
    data.markers(day, Color(GREEN)).take(3).map { it.toArgb() }

/** Marca o desmarca una tarea, o la rutina de ese día, desde la casilla del widget. */
suspend fun toggleFromWidget(context: Context, kind: ReminderKind, id: Long, day: Long) {
    val app = context.applicationContext as FolioApplication
    when (kind) {
        ReminderKind.TASK -> app.db.tasks().get(id)?.let { t ->
            val saved = if (t.done) t.copy(done = false, doneDay = null)
            else t.copy(done = true, doneDay = LocalDate.now().toEpochDay())
            app.db.tasks().upsert(saved)
            app.scheduler.cancelFollowUps(kind, id)
            app.scheduler.schedule(saved)
        }

        ReminderKind.ROUTINE -> {
            val dao = app.db.routines()
            if (dao.isDone(id, day)) dao.deleteLog(id, day) else dao.insertLog(RoutineLog(id, day))
        }

        ReminderKind.EVENT -> Unit
    }
}

/** Repinta los dos widgets, recarga sus listas y programa el próximo repintado. */
suspend fun refreshWidgets(context: Context) {
    val manager = AppWidgetManager.getInstance(context)
    val todayIds = manager.getAppWidgetIds(ComponentName(context, FolioWidget::class.java))
    val calendarIds = manager.getAppWidgetIds(ComponentName(context, CalendarWidget::class.java))
    if (todayIds.isEmpty() && calendarIds.isEmpty()) return
    val data = loadFolioData(context)
    val now = LocalDateTime.now()
    todayIds.forEach { id ->
        manager.updateAppWidget(id, FolioWidget.build(context, id, data, now.toLocalDate()))
        @Suppress("DEPRECATION")
        manager.notifyAppWidgetViewDataChanged(id, R.id.widget_list)
    }
    calendarIds.forEach { id ->
        manager.updateAppWidget(id, CalendarWidget.build(context, id, data, now.toLocalDate()))
        @Suppress("DEPRECATION")
        manager.notifyAppWidgetViewDataChanged(id, R.id.widget_list)
    }
    scheduleNextRefresh(context, data, now)
}

/**
 * Los textos "en 40 min" / "hace 2 h" envejecen: si hoy quedan cosas con hora se repinta
 * cada 15 min; si no, justo después de medianoche. La alarma no despierta el teléfono.
 */
private fun scheduleNextRefresh(context: Context, data: FolioData, now: LocalDateTime) {
    val today = now.toLocalDate()
    val agenda = data.agenda(today, today)
    val timedPending = agenda.tasks.any { !it.done && it.dueMinute != null } ||
        agenda.routines.any { it.minute != null && !data.isDone(it, today) } ||
        agenda.events.any { it.minute != null }
    val midnight = today.plusDays(1).atTime(LocalTime.of(0, 1))
    val next = if (timedPending) minOf(now.plusMinutes(15), midnight) else midnight
    val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val tick = PendingIntent.getBroadcast(
        context,
        REQUEST_TICK,
        Intent(context, FolioWidget::class.java).setAction(FolioWidget.ACTION_TICK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    context.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, at, tick)
}

private const val REQUEST_TICK = 7_000_001
