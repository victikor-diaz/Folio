package com.example.folio.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.folio.util.dayOf
import java.time.LocalDate

enum class ProjectKind { PROJECT, UNIVERSITY }

enum class EventKind { BIRTHDAY, EVENT, EXAM }

const val ALL_DAYS = 0b1111111

enum class AlertMode { NOTIFICATION, ALARM }

/** Estilo de sonido de una notificación normal (cada uno es un canal de Android). */
enum class AlertSound { SOFT, NORMAL, URGENT, SILENT }

/** Cómo y cuándo avisa una tarea, rutina o evento. */
data class AlertSettings(
    val mode: AlertMode = AlertMode.NOTIFICATION,
    /** Minutos de anticipación separados por coma: "0,60" = a la hora y 1 h antes. */
    val offsets: String = "0",
    val sound: AlertSound = AlertSound.NORMAL,
    /** Tono de la alarma (content:// o android.resource://); null = alarma del sistema. */
    val toneUri: String? = null,
    val vibrate: Boolean = true,
    /** Texto propio para el aviso; vacío = texto automático. */
    val message: String = "",
    /** Repetir el aviso hasta marcarlo como hecho. */
    val insist: Boolean = false,
    val insistMinutes: Int = 10,
) {
    fun offsetList(): List<Int> =
        offsets.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it >= 0 }
            .distinct().sorted().take(MAX_OFFSETS).ifEmpty { listOf(0) }

    fun withOffsets(list: Collection<Int>) = copy(offsets = list.sorted().joinToString(","))

    companion object {
        const val MAX_OFFSETS = 6
    }
}

@Entity(tableName = "projects")
data class Project(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val parentId: Long? = null,
    val color: Long,
    val kind: ProjectKind = ProjectKind.PROJECT,
    val description: String = "",
    val sortOrder: Int = 0,
    /** Foto del proyecto: JPEG en Base64 (ver util/Photos.kt); null = solo color e iniciales. */
    val photo: String? = null,
)

@Entity(tableName = "tasks", indices = [Index("projectId"), Index("dueDay")])
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val projectId: Long? = null,
    /** Fecha límite como epochDay; null = sin fecha. */
    val dueDay: Long? = null,
    /** Minuto del día (0..1439); null = todo el día. */
    val dueMinute: Int? = null,
    val notes: String = "",
    val done: Boolean = false,
    val doneDay: Long? = null,
    val remind: Boolean = true,
    @Embedded(prefix = "alert_") val alert: AlertSettings = AlertSettings(),
)

@Entity(tableName = "routines")
data class Routine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Long,
    /** Bit 0 = lunes … bit 6 = domingo. */
    val days: Int = ALL_DAYS,
    val minute: Int? = null,
    val remind: Boolean = true,
    @Embedded(prefix = "alert_") val alert: AlertSettings = AlertSettings(),
) {
    fun isScheduled(day: LocalDate) = days and (1 shl (day.dayOfWeek.value - 1)) != 0
}

@Entity(
    tableName = "routine_logs",
    primaryKeys = ["routineId", "day"],
    foreignKeys = [
        ForeignKey(
            entity = Routine::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class RoutineLog(val routineId: Long, val day: Long)

@Entity(tableName = "events")
data class Event(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Para cumpleaños: el nombre de la persona. */
    val title: String,
    val kind: EventKind = EventKind.EVENT,
    val day: Long,
    val yearly: Boolean = false,
    /** Cumpleaños: si el año de [day] es real (para mostrar la edad). */
    val yearKnown: Boolean = true,
    val minute: Int? = null,
    val remind: Boolean = true,
    /** Obsoleto desde la v2: la anticipación vive en [alert]. */
    val remindDaysBefore: Int = 0,
    val projectId: Long? = null,
    val notes: String = "",
    @Embedded(prefix = "alert_") val alert: AlertSettings = AlertSettings(),
) {
    fun date(): LocalDate = dayOf(day)

    fun occursOn(d: LocalDate): Boolean {
        val origin = date()
        return if (!yearly) d == origin else d.year >= origin.year && origin.withYear(d.year) == d
    }

    fun nextOccurrence(from: LocalDate): LocalDate? {
        val origin = date()
        if (!yearly) return origin.takeIf { !it.isBefore(from) }
        var candidate = origin.withYear(from.year)
        if (candidate.isBefore(from)) candidate = origin.withYear(from.year + 1)
        return if (candidate.isBefore(origin)) origin else candidate
    }
}

/** Materia de la universidad; sus clases de la semana viven en [ClassSession]. */
@Entity(tableName = "subjects")
data class Subject(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Long,
    /** Universidad (o proyecto) a la que pertenece. */
    val projectId: Long? = null,
    val teacher: String = "",
    /** Intensidad horaria oficial en minutos por semana; null = la que sume el horario. */
    val weeklyMinutes: Int? = null,
    val notes: String = "",
)

/**
 * Un bloque fijo del horario semanal. Sin llave foránea a propósito: al sincronizar pueden
 * llegar clases antes que su materia; las clases huérfanas simplemente no se muestran.
 */
@Entity(tableName = "class_sessions", indices = [Index("subjectId")])
data class ClassSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    /** 1 = lunes … 7 = domingo. */
    val dayOfWeek: Int,
    val startMinute: Int,
    val endMinute: Int,
    /** Salón o aula, p. ej. "Claustro 302". */
    val room: String = "",
) {
    val minutes get() = (endMinute - startMinute).coerceAtLeast(0)
}
