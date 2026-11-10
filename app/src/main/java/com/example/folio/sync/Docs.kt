package com.example.folio.sync

import androidx.room.withTransaction
import com.example.folio.data.AlertMode
import com.example.folio.data.AlertSettings
import com.example.folio.data.AlertSound
import com.example.folio.data.ClassSession
import com.example.folio.data.Event
import com.example.folio.data.EventKind
import com.example.folio.data.FolioDatabase
import com.example.folio.data.Project
import com.example.folio.data.ProjectKind
import com.example.folio.data.Routine
import com.example.folio.data.Subject
import com.example.folio.data.Task

/**
 * Cada elemento es un documento en users/{uid}/items. El id del documento es "tipo_id":
 * project_12, task_5, routine_3, event_7, subject_4, class_9. Las marcas de una rutina viven todas juntas en
 * logs_3 (campo "days"), para no tener un documento por cada día marcado.
 */
typealias Doc = Map<String, Any?>

const val PROJECT = "project"
const val TASK = "task"
const val ROUTINE = "routine"
const val EVENT = "event"
const val LOGS = "logs"
const val SUBJECT = "subject"
const val CLASS = "class"

val TYPES = listOf(PROJECT, TASK, ROUTINE, EVENT, LOGS, SUBJECT, CLASS)

fun docType(key: String) = key.substringBefore('_')
fun docId(key: String) = key.substringAfter('_').toLong()

/** Todo lo que hay en Room, con la misma forma que en Firestore. */
suspend fun FolioDatabase.snapshot(): Map<String, Doc> = withTransaction {
    buildMap {
        projects().all().forEach { put("${PROJECT}_${it.id}", it.toDoc()) }
        tasks().all().forEach { put("${TASK}_${it.id}", it.toDoc()) }
        val logs = routines().allLogs().groupBy({ it.routineId }, { it.day })
        routines().all().forEach {
            put("${ROUTINE}_${it.id}", it.toDoc())
            put("${LOGS}_${it.id}", logsDoc(it.id, logs[it.id].orEmpty()))
        }
        events().all().forEach { put("${EVENT}_${it.id}", it.toDoc()) }
        schedule().allSubjects().forEach { put("${SUBJECT}_${it.id}", it.toDoc()) }
        schedule().allSessions().forEach { put("${CLASS}_${it.id}", it.toDoc()) }
    }
}

/** Deja los números como Long y los días ordenados, para comparar con lo de Room. */
fun normalize(data: Map<String, Any?>): Doc = data.mapValues { (k, v) ->
    when {
        v is Number && v !is Long -> v.toLong()
        v is Map<*, *> -> @Suppress("UNCHECKED_CAST") normalize(v as Map<String, Any?>)
        k == "days" && v is List<*> -> v.mapNotNull { (it as? Number)?.toLong() }.distinct().sorted()
        else -> v
    }
}

fun logsDoc(routineId: Long, days: Collection<Long>): Doc =
    mapOf("type" to LOGS, "routineId" to routineId, "days" to days.distinct().sorted())

@Suppress("UNCHECKED_CAST")
fun Doc.days(): Set<Long> = (this["days"] as? List<Long>).orEmpty().toSet()

// ------------------------------------------------------------- Room → documento

private fun AlertSettings.toDoc(): Doc = mapOf(
    "mode" to mode.name,
    "offsets" to offsets,
    "sound" to sound.name,
    "toneUri" to toneUri,
    "vibrate" to vibrate,
    "message" to message,
    "insist" to insist,
    "insistMinutes" to insistMinutes.toLong(),
)

fun Project.toDoc(): Doc = mapOf(
    "type" to PROJECT,
    "id" to id,
    "name" to name,
    "parentId" to parentId,
    "color" to color,
    "kind" to kind.name,
    "description" to description,
    "sortOrder" to sortOrder.toLong(),
    "photo" to photo,
)

fun Task.toDoc(): Doc = mapOf(
    "type" to TASK,
    "id" to id,
    "title" to title,
    "projectId" to projectId,
    "dueDay" to dueDay,
    "dueMinute" to dueMinute?.toLong(),
    "notes" to notes,
    "done" to done,
    "doneDay" to doneDay,
    "remind" to remind,
    "alert" to alert.toDoc(),
)

fun Routine.toDoc(): Doc = mapOf(
    "type" to ROUTINE,
    "id" to id,
    "name" to name,
    "color" to color,
    "days" to days.toLong(),
    "minute" to minute?.toLong(),
    "remind" to remind,
    "alert" to alert.toDoc(),
)

fun Event.toDoc(): Doc = mapOf(
    "type" to EVENT,
    "id" to id,
    "title" to title,
    "kind" to kind.name,
    "day" to day,
    "yearly" to yearly,
    "yearKnown" to yearKnown,
    "minute" to minute?.toLong(),
    "remind" to remind,
    "projectId" to projectId,
    "notes" to notes,
    "alert" to alert.toDoc(),
)

fun Subject.toDoc(): Doc = mapOf(
    "type" to SUBJECT,
    "id" to id,
    "name" to name,
    "color" to color,
    "projectId" to projectId,
    "teacher" to teacher,
    "weeklyMinutes" to weeklyMinutes?.toLong(),
    "notes" to notes,
)

fun ClassSession.toDoc(): Doc = mapOf(
    "type" to CLASS,
    "id" to id,
    "subjectId" to subjectId,
    "dayOfWeek" to dayOfWeek.toLong(),
    "startMinute" to startMinute.toLong(),
    "endMinute" to endMinute.toLong(),
    "room" to room,
)

// ------------------------------------------------------------- documento → Room

private fun Doc.long(key: String, default: Long = 0): Long = (this[key] as? Number)?.toLong() ?: default
private fun Doc.longOrNull(key: String): Long? = (this[key] as? Number)?.toLong()
private fun Doc.int(key: String, default: Int = 0): Int = (this[key] as? Number)?.toInt() ?: default
private fun Doc.intOrNull(key: String): Int? = (this[key] as? Number)?.toInt()
private fun Doc.str(key: String, default: String = ""): String = this[key] as? String ?: default
private fun Doc.bool(key: String, default: Boolean): Boolean = this[key] as? Boolean ?: default
private inline fun <reified E : Enum<E>> Doc.enum(key: String, default: E): E =
    enumValues<E>().firstOrNull { it.name == this[key] } ?: default

@Suppress("UNCHECKED_CAST")
private fun Doc.alert(): AlertSettings {
    val a = this["alert"] as? Doc ?: return AlertSettings()
    val defaults = AlertSettings()
    return AlertSettings(
        mode = a.enum("mode", AlertMode.NOTIFICATION),
        offsets = a.str("offsets", defaults.offsets),
        sound = a.enum("sound", AlertSound.NORMAL),
        toneUri = a["toneUri"] as? String,
        vibrate = a.bool("vibrate", defaults.vibrate),
        message = a.str("message"),
        insist = a.bool("insist", defaults.insist),
        insistMinutes = a.int("insistMinutes", defaults.insistMinutes),
    )
}

fun Doc.toProject() = Project(
    id = long("id"),
    name = str("name"),
    parentId = longOrNull("parentId"),
    color = long("color"),
    kind = enum("kind", ProjectKind.PROJECT),
    description = str("description"),
    sortOrder = int("sortOrder"),
    photo = this["photo"] as? String,
)

fun Doc.toTask() = Task(
    id = long("id"),
    title = str("title"),
    projectId = longOrNull("projectId"),
    dueDay = longOrNull("dueDay"),
    dueMinute = intOrNull("dueMinute"),
    notes = str("notes"),
    done = bool("done", false),
    doneDay = longOrNull("doneDay"),
    remind = bool("remind", true),
    alert = alert(),
)

fun Doc.toRoutine() = Routine(
    id = long("id"),
    name = str("name"),
    color = long("color"),
    days = int("days"),
    minute = intOrNull("minute"),
    remind = bool("remind", true),
    alert = alert(),
)

fun Doc.toEvent() = Event(
    id = long("id"),
    title = str("title"),
    kind = enum("kind", EventKind.EVENT),
    day = long("day"),
    yearly = bool("yearly", false),
    yearKnown = bool("yearKnown", true),
    minute = intOrNull("minute"),
    remind = bool("remind", true),
    projectId = longOrNull("projectId"),
    notes = str("notes"),
    alert = alert(),
)

fun Doc.toSubject() = Subject(
    id = long("id"),
    name = str("name"),
    color = long("color"),
    projectId = longOrNull("projectId"),
    teacher = str("teacher"),
    weeklyMinutes = intOrNull("weeklyMinutes"),
    notes = str("notes"),
)

fun Doc.toClassSession() = ClassSession(
    id = long("id"),
    subjectId = long("subjectId"),
    dayOfWeek = int("dayOfWeek", 1),
    startMinute = int("startMinute"),
    endMinute = int("endMinute"),
    room = str("room"),
)
