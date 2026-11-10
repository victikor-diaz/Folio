package com.example.folio.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.example.folio.FolioApplication
import com.example.folio.data.ClassSession
import com.example.folio.data.Event
import com.example.folio.data.Project
import com.example.folio.data.Routine
import com.example.folio.data.RoutineLog
import com.example.folio.data.Subject
import com.example.folio.data.Task
import com.example.folio.data.newId
import com.example.folio.notify.ReminderKind
import com.example.folio.ui.theme.AppDesign
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Pedido de un widget: un elemento para editar, o kind = null para "nuevo" ese día. */
data class WidgetOpen(val kind: ReminderKind?, val id: Long, val day: Long)

class FolioViewModel(app: Application) : AndroidViewModel(app) {
    private val folio = app as FolioApplication
    private val db = folio.db
    private val scheduler = folio.scheduler

    private val schedule = combine(db.schedule().observeSubjects(), db.schedule().observeSessions(), ::Pair)

    val data: StateFlow<FolioData> = combine(
        db.projects().observe(),
        db.tasks().observe(),
        db.routines().observe(),
        db.routines().observeLogs(),
        combine(db.events().observe(), schedule, ::Pair),
    ) { projects, tasks, routines, logs, (events, sched) ->
        FolioData(projects, tasks, routines, logs, events, sched.first, sched.second, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FolioData())

    /** Qué abrir al llegar desde un widget (se consume al mostrarlo). */
    val widgetOpen = MutableStateFlow<WidgetOpen?>(null)

    val design: StateFlow<AppDesign> =
        folio.settings.design.stateIn(viewModelScope, SharingStarted.Eagerly, AppDesign.PAPEL)

    fun setDesign(design: AppDesign) {
        viewModelScope.launch { folio.settings.setDesign(design) }
    }

    fun toggleTask(task: Task) {
        saveTask(
            if (task.done) task.copy(done = false, doneDay = null)
            else task.copy(done = true, doneDay = LocalDate.now().toEpochDay()),
        )
    }

    fun saveTask(task: Task) {
        viewModelScope.launch {
            val saved = if (task.id == 0L) task.copy(id = newId(db.tasks().ids())) else task
            db.tasks().upsert(saved)
            scheduler.schedule(saved)
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            db.tasks().delete(task)
            scheduler.cancel(ReminderKind.TASK, task.id)
        }
    }

    fun toggleRoutine(routine: Routine, day: LocalDate) {
        viewModelScope.launch {
            val epoch = day.toEpochDay()
            val dao = db.routines()
            if (dao.isDone(routine.id, epoch)) dao.deleteLog(routine.id, epoch)
            else dao.insertLog(RoutineLog(routine.id, epoch))
        }
    }

    fun saveRoutine(routine: Routine) {
        viewModelScope.launch {
            val saved = if (routine.id == 0L) routine.copy(id = newId(db.routines().ids())) else routine
            db.routines().upsert(saved)
            scheduler.schedule(saved)
        }
    }

    fun deleteRoutine(routine: Routine) {
        viewModelScope.launch {
            db.routines().delete(routine)
            scheduler.cancel(ReminderKind.ROUTINE, routine.id)
        }
    }

    fun saveEvent(event: Event) {
        viewModelScope.launch {
            val saved = if (event.id == 0L) event.copy(id = newId(db.events().ids())) else event
            db.events().upsert(saved)
            scheduler.schedule(saved)
        }
    }

    fun deleteEvent(event: Event) {
        viewModelScope.launch {
            db.events().delete(event)
            scheduler.cancel(ReminderKind.EVENT, event.id)
        }
    }

    /** Guarda la materia con su horario completo: las clases que ya no están se borran. */
    fun saveSubject(subject: Subject, sessions: List<ClassSession>) {
        viewModelScope.launch {
            val dao = db.schedule()
            db.withTransaction {
                val saved = if (subject.id == 0L) subject.copy(id = newId(dao.subjectIds())) else subject
                dao.upsertSubject(saved)
                val taken = dao.sessionIds().toMutableSet()
                val kept = sessions.map { s ->
                    val id = if (s.id == 0L) newId(taken).also { taken += it } else s.id
                    s.copy(id = id, subjectId = saved.id).also { dao.upsertSession(it) }.id
                }
                dao.deleteSessionsExcept(saved.id, kept)
            }
        }
    }

    fun deleteSubject(subject: Subject) {
        viewModelScope.launch {
            db.withTransaction {
                db.schedule().deleteSessionsExcept(subject.id, emptyList())
                db.schedule().deleteSubject(subject.id)
            }
        }
    }

    fun saveProject(project: Project) {
        viewModelScope.launch {
            db.projects().upsert(if (project.id == 0L) project.copy(id = newId(db.projects().ids())) else project)
        }
    }

    /** Borra el proyecto y sus subproyectos; sus tareas quedan "sin proyecto". */
    fun deleteProject(project: Project) {
        val ids = data.value.descendantIds(project.id) + project.id
        viewModelScope.launch {
            db.projects().detachTasks(ids)
            db.projects().detachEvents(ids)
            db.schedule().detachProjects(ids)
            db.projects().deleteAll(ids)
        }
    }
}
