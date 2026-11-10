package com.example.folio.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.folio.MainActivity
import com.example.folio.data.AlertMode
import com.example.folio.data.AlertSettings
import com.example.folio.data.Event
import com.example.folio.data.FolioDatabase
import com.example.folio.data.Routine
import com.example.folio.data.Task
import com.example.folio.util.DEFAULT_REMINDER_MINUTE
import com.example.folio.util.dayOf
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

enum class ReminderKind { TASK, ROUTINE, EVENT }

/** Cada aviso programado ocupa un "slot": 0..5 anticipaciones, 7 = vista previa, 8 = pospuesto, 9 = insistir. */
private const val SLOT_PREVIEW = 7
const val SLOT_SNOOZE = 8
const val SLOT_INSIST = 9

fun requestCode(kind: ReminderKind, id: Long, slot: Int): Int =
    kind.ordinal * 10_000_000 + (id % 1_000_000).toInt() * 10 + slot

/**
 * Un solo id de notificación por elemento: los avisos repetidos se reemplazan.
 * La vista previa (id 0) usa su propio slot: una tarea daría 0, y Android no acepta 0
 * como id de la notificación de un servicio en primer plano.
 */
fun notificationId(kind: ReminderKind, id: Long): Int = requestCode(kind, id, if (id == 0L) SLOT_PREVIEW else 0)

private fun at(minute: Int): LocalTime = LocalTime.of(minute / 60, minute % 60)

// ------------------------------------------------- "hora base" de cada elemento

fun nextTaskBase(t: Task, after: LocalDateTime): LocalDateTime? {
    val due = t.dueDay ?: return null
    return dayOf(due).atTime(at(t.dueMinute ?: DEFAULT_REMINDER_MINUTE)).takeIf { it.isAfter(after) }
}

fun nextRoutineBase(r: Routine, after: LocalDateTime): LocalDateTime? {
    val minute = r.minute ?: return null
    if (r.days == 0) return null
    for (offset in 0L..8L) {
        val day = after.toLocalDate().plusDays(offset)
        val time = day.atTime(at(minute))
        if (r.isScheduled(day) && time.isAfter(after)) return time
    }
    return null
}

fun nextEventBase(e: Event, after: LocalDateTime): LocalDateTime? {
    var from = after.toLocalDate()
    repeat(3) {
        val occurrence = e.nextOccurrence(from) ?: return null
        val time = occurrence.atTime(at(e.minute ?: DEFAULT_REMINDER_MINUTE))
        if (time.isAfter(after)) return time
        if (!e.yearly) return null
        from = occurrence.plusDays(1)
    }
    return null
}

/** Para cada anticipación, la próxima hora de aviso (offset en minutos → momento). */
fun triggers(alert: AlertSettings, now: LocalDateTime, nextBase: (LocalDateTime) -> LocalDateTime?): List<Pair<Int, LocalDateTime>> =
    alert.offsetList().mapNotNull { off -> nextBase(now.plusMinutes(off.toLong()))?.let { off to it.minusMinutes(off.toLong()) } }

fun taskTriggers(t: Task, now: LocalDateTime) =
    if (!t.remind || t.done) emptyList() else triggers(t.alert, now) { nextTaskBase(t, it) }

fun routineTriggers(r: Routine, now: LocalDateTime) =
    if (!r.remind) emptyList() else triggers(r.alert, now) { nextRoutineBase(r, it) }

fun eventTriggers(e: Event, now: LocalDateTime) =
    if (!e.remind) emptyList() else triggers(e.alert, now) { nextEventBase(e, it) }

class ReminderScheduler(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun schedule(t: Task, now: LocalDateTime = LocalDateTime.now()) =
        setAll(ReminderKind.TASK, t.id, t.alert.mode, taskTriggers(t, now))

    fun schedule(r: Routine, now: LocalDateTime = LocalDateTime.now()) =
        setAll(ReminderKind.ROUTINE, r.id, r.alert.mode, routineTriggers(r, now))

    fun schedule(e: Event, now: LocalDateTime = LocalDateTime.now()) =
        setAll(ReminderKind.EVENT, e.id, e.alert.mode, eventTriggers(e, now))

    fun snooze(kind: ReminderKind, id: Long, mode: AlertMode, minutes: Int) =
        set(kind, id, SLOT_SNOOZE, 0, mode, LocalDateTime.now().plusMinutes(minutes.toLong()))

    fun insist(kind: ReminderKind, id: Long, mode: AlertMode, minutes: Int) =
        set(kind, id, SLOT_INSIST, 0, mode, LocalDateTime.now().plusMinutes(minutes.toLong()))

    fun cancelFollowUps(kind: ReminderKind, id: Long) {
        alarms.cancel(pendingIntent(kind, id, SLOT_SNOOZE, 0))
        alarms.cancel(pendingIntent(kind, id, SLOT_INSIST, 0))
    }

    fun cancel(kind: ReminderKind, id: Long) {
        for (slot in 0 until AlertSettings.MAX_OFFSETS) alarms.cancel(pendingIntent(kind, id, slot, 0))
        cancelFollowUps(kind, id)
    }

    suspend fun rescheduleAll(db: FolioDatabase) {
        db.tasks().all().forEach { schedule(it) }
        db.routines().all().forEach { schedule(it) }
        db.events().all().forEach { schedule(it) }
    }

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    private fun setAll(kind: ReminderKind, id: Long, mode: AlertMode, list: List<Pair<Int, LocalDateTime>>) {
        for (slot in 0 until AlertSettings.MAX_OFFSETS) alarms.cancel(pendingIntent(kind, id, slot, 0))
        list.forEachIndexed { slot, (offset, time) -> set(kind, id, slot, offset, mode, time) }
    }

    private fun set(kind: ReminderKind, id: Long, slot: Int, offset: Int, mode: AlertMode, time: LocalDateTime) {
        val pi = pendingIntent(kind, id, slot, offset)
        val millis = time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        try {
            when {
                !canScheduleExact() -> alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
                // Las alarmas usan setAlarmClock: máxima prioridad y el icono de alarma en la barra.
                mode == AlertMode.ALARM -> {
                    val show = PendingIntent.getActivity(
                        context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
                    )
                    alarms.setAlarmClock(AlarmManager.AlarmClockInfo(millis, show), pi)
                }
                else -> alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
            }
        } catch (_: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        }
    }

    private fun pendingIntent(kind: ReminderKind, id: Long, slot: Int, offset: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ReminderReceiver.ACTION_FIRE)
            .setData(Uri.parse("folio://reminder/${kind.name.lowercase()}/$id/$slot"))
            .putExtra(ReminderReceiver.EXTRA_KIND, kind.name)
            .putExtra(ReminderReceiver.EXTRA_ID, id)
            .putExtra(ReminderReceiver.EXTRA_OFFSET, offset)
            .putExtra(ReminderReceiver.EXTRA_SLOT, slot)
        return PendingIntent.getBroadcast(
            context,
            requestCode(kind, id, slot),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
