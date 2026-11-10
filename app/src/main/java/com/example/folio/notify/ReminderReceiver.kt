package com.example.folio.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.folio.FolioApplication
import com.example.folio.data.AlertMode
import com.example.folio.data.EventKind
import com.example.folio.data.Project
import com.example.folio.data.RoutineLog
import com.example.folio.util.minuteLabel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Dispara los avisos, maneja Hecho / Posponer / Detener y reprograma todo
 * tras reiniciar el teléfono o cambiar la hora.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as FolioApplication
        val pending = goAsync()
        app.appScope.launch {
            try {
                val kind = intent.getStringExtra(EXTRA_KIND)?.let { ReminderKind.valueOf(it) }
                val id = intent.getLongExtra(EXTRA_ID, 0)
                val mode = intent.getStringExtra(EXTRA_MODE)?.let { AlertMode.valueOf(it) } ?: AlertMode.NOTIFICATION
                when (intent.action) {
                    ACTION_FIRE -> if (kind != null) {
                        fire(app, kind, id, intent.getIntExtra(EXTRA_OFFSET, 0), intent.getIntExtra(EXTRA_SLOT, 0))
                    }

                    ACTION_DONE -> if (kind != null) {
                        stopAlert(app, kind, id)
                        markDone(app, kind, id)
                    }

                    ACTION_SNOOZE -> if (kind != null) {
                        stopAlert(app, kind, id)
                        if (id != 0L) app.scheduler.snooze(kind, id, mode, intent.getIntExtra(EXTRA_MINUTES, 10))
                    }

                    ACTION_DISMISS -> if (kind != null) stopAlert(app, kind, id)
                    else -> app.scheduler.rescheduleAll(app.db)
                }
            } finally {
                pending.finish()
            }
        }
    }

    private fun stopAlert(app: FolioApplication, kind: ReminderKind, id: Long) {
        if (AlarmService.active.value != null) AlarmService.stop(app)
        Notifications.dismiss(app, kind, id)
    }

    private suspend fun fire(app: FolioApplication, kind: ReminderKind, id: Long, offset: Int, slot: Int) {
        val payload = buildPayload(app, kind, id, offset) ?: return
        Notifications.deliver(app, payload)
        if (payload.alert.insist && payload.canComplete) {
            app.scheduler.insist(kind, id, payload.alert.mode, payload.alert.insistMinutes)
        }
        // Las rutinas y eventos repetidos quedan programados para la próxima vez.
        if (slot < SLOT_SNOOZE) {
            val after = LocalDateTime.now().plusMinutes(1)
            when (kind) {
                ReminderKind.ROUTINE -> app.db.routines().get(id)?.let { app.scheduler.schedule(it, after) }
                ReminderKind.EVENT -> app.db.events().get(id)?.let { app.scheduler.schedule(it, after) }
                ReminderKind.TASK -> Unit
            }
        }
    }

    private suspend fun buildPayload(app: FolioApplication, kind: ReminderKind, id: Long, offset: Int): AlertPayload? {
        val db = app.db
        val today = LocalDate.now()
        val lead = leadText(offset)
        return when (kind) {
            ReminderKind.TASK -> {
                val task = db.tasks().get(id) ?: return null
                if (task.done) return null
                val project = task.projectId?.let { db.projects().get(it) }
                val auto = listOfNotNull(lead, project?.name, task.dueMinute?.let { minuteLabel(it) }).joinToString(" · ")
                AlertPayload(
                    kind, id, task.title,
                    text = task.alert.message.ifBlank { auto },
                    details = if (task.alert.message.isBlank()) task.notes else "$auto\n${task.notes}".trim(),
                    color = (project?.color ?: 0xFF1F7A4D).toInt(),
                    alert = task.alert,
                    canComplete = true,
                    photo = photoFor(app, project),
                )
            }

            ReminderKind.ROUTINE -> {
                val routine = db.routines().get(id) ?: return null
                // Si ya la hiciste hoy, no molesta.
                if (offset == 0 && db.routines().isDone(id, today.toEpochDay())) return null
                val auto = if (offset == 0) "Es hora de tu rutina. No rompas la racha." else "$lead empieza tu rutina"
                AlertPayload(
                    kind, id, routine.name,
                    text = routine.alert.message.ifBlank { auto },
                    details = "",
                    color = routine.color.toInt(),
                    alert = routine.alert,
                    canComplete = true,
                )
            }

            ReminderKind.EVENT -> {
                val event = db.events().get(id) ?: return null
                val title = when (event.kind) {
                    EventKind.BIRTHDAY -> "Cumpleaños de ${event.title}"
                    EventKind.EXAM -> "Parcial: ${event.title}"
                    EventKind.EVENT -> event.title
                }
                val project = event.projectId?.let { db.projects().get(it) }
                val auto = listOfNotNull(
                    if (offset == 0 && event.kind == EventKind.BIRTHDAY) "Hoy" else lead,
                    project?.name,
                    event.minute?.let { minuteLabel(it) },
                ).joinToString(" · ")
                AlertPayload(
                    kind, id, title,
                    text = event.alert.message.ifBlank { auto },
                    details = event.notes,
                    color = when (event.kind) {
                        EventKind.BIRTHDAY -> 0xFFDB2777
                        EventKind.EXAM -> 0xFFDC2626
                        EventKind.EVENT -> 0xFF2563EB
                    }.toInt(),
                    alert = event.alert,
                    canComplete = false,
                    photo = photoFor(app, project),
                )
            }
        }
    }

    /** La foto del proyecto o, si no tiene, la del proyecto que lo contiene más cercano. */
    private suspend fun photoFor(app: FolioApplication, project: Project?): String? {
        var p = project
        repeat(MAX_DEPTH) {
            p?.photo?.let { return it }
            p = p?.parentId?.let { app.db.projects().get(it) }
        }
        return null
    }

    private suspend fun markDone(app: FolioApplication, kind: ReminderKind, id: Long) {
        if (id == 0L) return
        val today = LocalDate.now().toEpochDay()
        app.scheduler.cancelFollowUps(kind, id)
        when (kind) {
            ReminderKind.TASK -> app.db.tasks().get(id)?.let {
                app.db.tasks().upsert(it.copy(done = true, doneDay = today))
                app.scheduler.cancel(kind, id)
            }

            ReminderKind.ROUTINE -> app.db.routines().insertLog(RoutineLog(id, today))
            ReminderKind.EVENT -> Unit
        }
    }

    companion object {
        const val ACTION_FIRE = "com.example.folio.action.FIRE"
        const val ACTION_DONE = "com.example.folio.action.DONE"
        const val ACTION_SNOOZE = "com.example.folio.action.SNOOZE"
        const val ACTION_DISMISS = "com.example.folio.action.DISMISS"
        const val EXTRA_KIND = "kind"
        const val EXTRA_ID = "id"
        const val EXTRA_OFFSET = "offset"
        const val EXTRA_SLOT = "slot"
        const val EXTRA_MINUTES = "minutes"
        const val EXTRA_MODE = "mode"
        private const val MAX_DEPTH = 20
    }
}
