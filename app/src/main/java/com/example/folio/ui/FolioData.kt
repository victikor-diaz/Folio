package com.example.folio.ui

import androidx.compose.ui.graphics.Color
import com.example.folio.data.ClassSession
import com.example.folio.data.Event
import com.example.folio.data.EventKind
import com.example.folio.data.Project
import com.example.folio.data.Routine
import com.example.folio.data.RoutineLog
import com.example.folio.data.Subject
import com.example.folio.data.Task
import com.example.folio.ui.theme.BirthdayColor
import com.example.folio.ui.theme.EventColor
import com.example.folio.ui.theme.ExamColor
import java.time.LocalDate

/** Instantánea de todo lo guardado; las pantallas derivan su estado de aquí. */
data class FolioData(
    val projects: List<Project> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val routines: List<Routine> = emptyList(),
    val logs: List<RoutineLog> = emptyList(),
    val events: List<Event> = emptyList(),
    val subjects: List<Subject> = emptyList(),
    val sessions: List<ClassSession> = emptyList(),
    val loaded: Boolean = false,
) {
    val projectById: Map<Long, Project> by lazy { projects.associateBy { it.id } }
    val subjectById: Map<Long, Subject> by lazy { subjects.associateBy { it.id } }
    private val logSet: Set<Pair<Long, Long>> by lazy { logs.mapTo(HashSet()) { it.routineId to it.day } }

    /** Rutinas cumplidas + tareas terminadas por día: alimenta el grid tipo GitHub. */
    val activityCounts: Map<Long, Int> by lazy {
        val counts = HashMap<Long, Int>()
        logs.forEach { counts[it.day] = (counts[it.day] ?: 0) + 1 }
        tasks.forEach { t -> t.doneDay?.let { counts[it] = (counts[it] ?: 0) + 1 } }
        counts
    }

    fun isDone(r: Routine, day: LocalDate) = (r.id to day.toEpochDay()) in logSet

    fun routineLogDays(r: Routine): Map<Long, Int> =
        logs.filter { it.routineId == r.id }.associate { it.day to 1 }

    fun children(id: Long?): List<Project> = projects.filter { it.parentId == id }

    /** Foto del proyecto o, si no tiene, la del proyecto que lo contiene más cercano. */
    fun photoFor(projectId: Long?): String? {
        var p = projectId?.let { projectById[it] }
        repeat(projects.size) {
            p?.photo?.let { return it }
            p = p?.parentId?.let { projectById[it] }
        }
        return null
    }

    fun descendantIds(id: Long): Set<Long> {
        val out = mutableSetOf<Long>()
        fun walk(parent: Long) {
            projects.filter { it.parentId == parent }.forEach { if (out.add(it.id)) walk(it.id) }
        }
        walk(id)
        return out
    }

    fun pendingIn(id: Long): Int {
        val ids = descendantIds(id) + id
        return tasks.count { !it.done && it.projectId in ids }
    }

    fun breadcrumb(p: Project): List<Project> {
        val chain = mutableListOf<Project>()
        var parent = p.parentId?.let { projectById[it] }
        while (parent != null && chain.size < 20) {
            chain.add(0, parent)
            parent = parent.parentId?.let { projectById[it] }
        }
        return chain
    }

    fun projectTree(): List<ProjectNode> {
        val out = mutableListOf<ProjectNode>()
        fun walk(parent: Long?, depth: Int) {
            children(parent).forEach { p ->
                out += ProjectNode(p, depth, projects.any { it.parentId == p.id })
                walk(p.id, depth + 1)
            }
        }
        walk(null, 0)
        return out
    }

    fun routineStreak(r: Routine, today: LocalDate): Int {
        var d = if (isDone(r, today)) today else today.minusDays(1)
        var streak = 0
        repeat(800) {
            if (r.isScheduled(d)) {
                if (isDone(r, d)) streak++ else return streak
            }
            d = d.minusDays(1)
        }
        return streak
    }

    fun activityStreak(today: LocalDate): Int {
        var d = if ((activityCounts[today.toEpochDay()] ?: 0) > 0) today else today.minusDays(1)
        var streak = 0
        while ((activityCounts[d.toEpochDay()] ?: 0) > 0) {
            streak++
            d = d.minusDays(1)
        }
        return streak
    }

    fun agenda(day: LocalDate, today: LocalDate): Agenda {
        val epoch = day.toEpochDay()
        return Agenda(
            day = day,
            events = events.filter { it.occursOn(day) }.sortedBy { it.minute ?: -1 },
            tasks = tasks.filter { it.dueDay == epoch }
                .sortedWith(compareBy({ it.done }, { it.dueMinute ?: Int.MAX_VALUE })),
            routines = routines.filter { it.isScheduled(day) }.sortedBy { it.minute ?: Int.MAX_VALUE },
            overdue = if (day == today) {
                tasks.filter { t -> !t.done && t.dueDay != null && t.dueDay < epoch }
                    .sortedBy { it.dueDay }
            } else emptyList(),
        )
    }

    /** Marcas de color para una celda del calendario mensual. */
    fun markers(day: LocalDate, fallback: Color): List<Color> = dayMarks(day, fallback).map { it.dotColor }

    /** Lo que hay en un día del calendario mensual, con su proyecto si tiene. */
    fun dayMarks(day: LocalDate, fallback: Color): List<DayMark> {
        val epoch = day.toEpochDay()
        val eventMarks = events.filter { it.occursOn(day) }.map { e ->
            val color = kindColor(e.kind)
            DayMark(color, color, e.projectId?.let(projectById::get), if (e.kind == EventKind.EXAM) 3 else 2)
        }
        val taskMarks = tasks.filter { it.dueDay == epoch && !it.done }.map { t ->
            val project = t.projectId?.let(projectById::get)
            DayMark(fallback, project?.let { Color(it.color) } ?: fallback, project, 1)
        }
        return eventMarks + taskMarks
    }

    /** Clases de un día de la semana (1 = lunes), en orden, con su materia. */
    fun classesOn(dayOfWeek: Int): List<ClassItem> =
        sessions.filter { it.dayOfWeek == dayOfWeek }
            .mapNotNull { s -> subjectById[s.subjectId]?.let { ClassItem(s, it) } }
            .sortedBy { it.session.startMinute }

    fun sessionsOf(subjectId: Long): List<ClassSession> =
        sessions.filter { it.subjectId == subjectId }.sortedWith(compareBy({ it.dayOfWeek }, { it.startMinute }))

    /** Minutos de clase por semana que suma el horario de la materia. */
    fun scheduledMinutes(subjectId: Long): Int = sessions.filter { it.subjectId == subjectId }.sumOf { it.minutes }

    fun examsOn(day: LocalDate): List<Event> =
        events.filter { it.kind == EventKind.EXAM && it.occursOn(day) }

    fun daySummary(day: LocalDate): DaySummary {
        val classes = classesOn(day.dayOfWeek.value)
        val epoch = day.toEpochDay()
        return DaySummary(
            day = day,
            classes = classes,
            exams = examsOn(day),
            pendingTasks = tasks.count { !it.done && it.dueDay == epoch },
        )
    }

    fun weekSummary(monday: LocalDate): WeekSummary {
        val days = (0 until 7).map { daySummary(monday.plusDays(it.toLong())) }
        val bySubject = subjects.map { s ->
            SubjectLoad(s, scheduledMinutes(s.id), sessions.count { it.subjectId == s.id })
        }.sortedByDescending { it.scheduledMinutes }
        return WeekSummary(monday, days, bySubject)
    }

    fun undatedCount(): Int = tasks.count { !it.done && it.dueDay == null }
}

/**
 * [typeColor]: color del tipo (parcial, evento, tarea), para el borde del icono del proyecto.
 * [dotColor]: color del punto en el widget. [weight]: qué tipo manda si un proyecto tiene varios ese día.
 */
data class DayMark(val typeColor: Color, val dotColor: Color, val project: Project?, val weight: Int)

data class ProjectNode(val project: Project, val depth: Int, val hasChildren: Boolean)

data class Agenda(
    val day: LocalDate,
    val events: List<Event>,
    val tasks: List<Task>,
    val routines: List<Routine>,
    val overdue: List<Task>,
) {
    val isEmpty get() = events.isEmpty() && tasks.isEmpty() && routines.isEmpty() && overdue.isEmpty()
}

data class ClassItem(val session: ClassSession, val subject: Subject)

data class DaySummary(
    val day: LocalDate,
    val classes: List<ClassItem>,
    val exams: List<Event>,
    val pendingTasks: Int,
) {
    /** Tramos ocupados del día, con las clases que se cruzan unidas en uno solo. */
    private val busy: List<Pair<Int, Int>> by lazy {
        val out = mutableListOf<Pair<Int, Int>>()
        classes.map { it.session.startMinute to it.session.endMinute }.sortedBy { it.first }.forEach { (s, e) ->
            val last = out.lastOrNull()
            if (last != null && s <= last.second) out[out.lastIndex] = last.first to maxOf(last.second, e)
            else out += s to e
        }
        out
    }

    /** Tiempo real en clase: si dos clases se cruzan, ese rato cuenta una sola vez. */
    val classMinutes get() = busy.sumOf { it.second - it.first }
    val firstStart get() = classes.minOfOrNull { it.session.startMinute }
    val lastEnd get() = classes.maxOfOrNull { it.session.endMinute }

    /** Huecos de al menos 30 min entre una clase y la siguiente: (inicio, fin). */
    val gaps: List<Pair<Int, Int>>
        get() = busy.zipWithNext().mapNotNull { (a, b) ->
            (a.second to b.first).takeIf { it.second - it.first >= 30 }
        }

    /** Pares de clases que se cruzan, con el tramo en que coinciden. */
    val overlaps: List<Overlap> by lazy {
        classes.flatMapIndexed { i, a ->
            classes.drop(i + 1).mapNotNull { b -> Overlap.of(a, b) }
        }
    }

    /** Clases agrupadas: cada grupo son las que se cruzan entre sí (casi siempre una sola). */
    val clusters: List<List<ClassItem>> by lazy {
        val out = mutableListOf<MutableList<ClassItem>>()
        var end = -1
        classes.sortedBy { it.session.startMinute }.forEach { c ->
            if (out.isEmpty() || c.session.startMinute >= end) out += mutableListOf(c) else out.last() += c
            end = if (out.last().size == 1) c.session.endMinute else maxOf(end, c.session.endMinute)
        }
        out
    }

    fun overlapsOf(item: ClassItem): List<ClassItem> =
        overlaps.mapNotNull { if (it.a == item) it.b else if (it.b == item) it.a else null }
}

data class Overlap(val a: ClassItem, val b: ClassItem, val from: Int, val to: Int) {
    companion object {
        fun of(a: ClassItem, b: ClassItem): Overlap? {
            val from = maxOf(a.session.startMinute, b.session.startMinute)
            val to = minOf(a.session.endMinute, b.session.endMinute)
            return if (to > from) Overlap(a, b, from, to) else null
        }
    }
}

data class SubjectLoad(val subject: Subject, val scheduledMinutes: Int, val sessionCount: Int) {
    /** Intensidad horaria: la oficial si se escribió, si no la del horario. */
    val intensityMinutes get() = subject.weeklyMinutes ?: scheduledMinutes
}

data class WeekSummary(val monday: LocalDate, val days: List<DaySummary>, val subjects: List<SubjectLoad>) {
    val classMinutes get() = days.sumOf { it.classMinutes }
    val classCount get() = days.sumOf { it.classes.size }
    val exams get() = days.flatMap { d -> d.exams.map { d.day to it } }
    val busiest get() = days.filter { it.classMinutes > 0 }.maxByOrNull { it.classMinutes }
}

/** "3 h", "1 h 30 min", "45 min". */
fun durationLabel(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "$m min"
        m == 0 -> "$h h"
        else -> "$h h $m min"
    }
}

fun kindColor(kind: EventKind): Color = when (kind) {
    EventKind.BIRTHDAY -> BirthdayColor
    EventKind.EVENT -> EventColor
    EventKind.EXAM -> ExamColor
}

fun kindLabel(kind: EventKind): String = when (kind) {
    EventKind.BIRTHDAY -> "Cumpleaños"
    EventKind.EVENT -> "Evento"
    EventKind.EXAM -> "Parcial / examen"
}

val SwatchColors = listOf(
    0xFF1F7A4D, 0xFF2E7D32, 0xFF00695C, 0xFF0277BD, 0xFF1565C0,
    0xFF6A1B9A, 0xFFAD1457, 0xFFC62828, 0xFFB45309, 0xFF8D6E63, 0xFF455A64,
)
