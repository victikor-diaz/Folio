package com.example.folio.util

import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

val Es: Locale = Locale("es", "ES")

/** Lunes primero, como en el calendario colombiano. */
val DayLetters = listOf("L", "M", "X", "J", "V", "S", "D")

const val DEFAULT_REMINDER_MINUTE = 9 * 60

fun dayOf(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

fun minuteLabel(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)

private fun String.cap() = replaceFirstChar { it.titlecase(Es) }

fun longDate(d: LocalDate): String =
    d.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", Es)).cap()

fun shortDate(d: LocalDate): String =
    d.format(DateTimeFormatter.ofPattern("d MMM", Es)).replace(".", "")

fun monthTitle(ym: YearMonth): String =
    ym.format(DateTimeFormatter.ofPattern("MMMM yyyy", Es)).cap()

fun monthShort(m: Month): String = m.getDisplayName(TextStyle.SHORT, Es).replace(".", "").cap()

fun weekdayName(d: LocalDate): String = d.dayOfWeek.getDisplayName(TextStyle.FULL, Es).cap()

fun relativeDay(d: LocalDate, today: LocalDate): String =
    when (d.toEpochDay() - today.toEpochDay()) {
        0L -> "Hoy"
        1L -> "Mañana"
        -1L -> "Ayer"
        else -> "${weekdayName(d)} ${shortDate(d)}"
    }

fun daysLabel(days: Int): String = when (days) {
    0b1111111 -> "Todos los días"
    0b0011111 -> "Lunes a viernes"
    0b1100000 -> "Fines de semana"
    else -> DayLetters.filterIndexed { i, _ -> days and (1 shl i) != 0 }.joinToString(" ")
}

/** Nombre del día de la semana: 1 = lunes … 7 = domingo. */
fun weekdayLong(dayOfWeek: Int): String =
    java.time.DayOfWeek.of(dayOfWeek).getDisplayName(TextStyle.FULL, Es).cap()
