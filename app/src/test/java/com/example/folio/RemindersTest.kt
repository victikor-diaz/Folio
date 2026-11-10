package com.example.folio

import com.example.folio.data.AlertSettings
import com.example.folio.data.Event
import com.example.folio.data.EventKind
import com.example.folio.data.Routine
import com.example.folio.data.Task
import com.example.folio.notify.eventTriggers
import com.example.folio.notify.leadText
import com.example.folio.notify.routineTriggers
import com.example.folio.notify.taskTriggers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

private fun taskTrigger(t: Task, now: LocalDateTime) = taskTriggers(t, now).firstOrNull()?.second
private fun routineTrigger(r: Routine, now: LocalDateTime) = routineTriggers(r, now).firstOrNull()?.second
private fun eventTrigger(e: Event, now: LocalDateTime) = eventTriggers(e, now).firstOrNull()?.second

class RemindersTest {
    // Lunes 26 de octubre de 2026, 10:00
    private val now = LocalDateTime.of(2026, 10, 26, 10, 0)

    @Test
    fun taskWithoutTimeRemindsAtNine() {
        val t = Task(title = "Parcial", dueDay = LocalDate.of(2026, 10, 28).toEpochDay())
        assertEquals(LocalDateTime.of(2026, 10, 28, 9, 0), taskTrigger(t, now))
    }

    @Test
    fun pastOrDoneTaskHasNoReminder() {
        val past = Task(title = "x", dueDay = LocalDate.of(2026, 10, 26).toEpochDay(), dueMinute = 8 * 60)
        assertNull(taskTrigger(past, now))
        val done = Task(title = "x", dueDay = LocalDate.of(2026, 11, 1).toEpochDay(), done = true)
        assertNull(taskTrigger(done, now))
        assertNull(taskTrigger(Task(title = "sin fecha"), now))
    }

    @Test
    fun routineSkipsUnscheduledDays() {
        // Solo sábados y domingos, 07:00 → sábado 31 de octubre
        val weekend = Routine(name = "Gym", color = 0, days = 0b1100000, minute = 7 * 60)
        assertEquals(LocalDateTime.of(2026, 10, 31, 7, 0), routineTrigger(weekend, now))
        // Diaria 07:00 ya pasó hoy → mañana
        val daily = Routine(name = "Leer", color = 0, minute = 7 * 60)
        assertEquals(LocalDateTime.of(2026, 10, 27, 7, 0), routineTrigger(daily, now))
    }

    @Test
    fun birthdayRepeatsYearlyWithDaysBefore() {
        val bday = Event(
            title = "Ana", kind = EventKind.BIRTHDAY, yearly = true, alert = AlertSettings(offsets = "1440"),
            day = LocalDate.of(1999, 10, 26).toEpochDay(),
        )
        assertTrue(bday.occursOn(LocalDate.of(2026, 10, 26)))
        assertFalse(bday.occursOn(LocalDate.of(1998, 10, 26)))
        // El de este año ya pasó (aviso el 25) → el próximo es 2027, avisa el 25 a las 09:00
        assertEquals(LocalDateTime.of(2027, 10, 25, 9, 0), eventTrigger(bday, now))
    }

    @Test
    fun leapDayBirthdayFallsOnFeb28() {
        val leap = Event(title = "Leo", kind = EventKind.BIRTHDAY, yearly = true, day = LocalDate.of(2000, 2, 29).toEpochDay())
        assertTrue(leap.occursOn(LocalDate.of(2027, 2, 28)))
        assertEquals(LocalDate.of(2027, 2, 28), leap.nextOccurrence(LocalDate.of(2026, 10, 26)))
    }

    @Test
    fun severalOffsetsGiveSeveralAlerts() {
        val t = Task(
            title = "Entrega", dueDay = LocalDate.of(2026, 10, 27).toEpochDay(), dueMinute = 15 * 60,
            alert = AlertSettings(offsets = "0,60,1440"),
        )
        // 1 día antes (26 oct 15:00), 1 h antes y a la hora
        assertEquals(
            listOf(
                0 to LocalDateTime.of(2026, 10, 27, 15, 0),
                60 to LocalDateTime.of(2026, 10, 27, 14, 0),
                1440 to LocalDateTime.of(2026, 10, 26, 15, 0),
            ),
            taskTriggers(t, now),
        )
    }

    @Test
    fun offsetAlreadyPassedForRoutineMovesToNextDay() {
        // Rutina diaria 10:05 con aviso 10 min antes: hoy sería 09:55 (ya pasó) → mañana 09:55
        val r = Routine(name = "Francés", color = 0, minute = 10 * 60 + 5, alert = AlertSettings(offsets = "10"))
        assertEquals(LocalDateTime.of(2026, 10, 27, 9, 55), routineTrigger(r, now))
    }

    @Test
    fun leadTexts() {
        assertEquals("Ahora", leadText(0))
        assertEquals("En 10 min", leadText(10))
        assertEquals("En 1 h", leadText(60))
        assertEquals("Mañana", leadText(1440))
        assertEquals("En 7 días", leadText(10080))
    }
}
