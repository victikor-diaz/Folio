package com.example.folio.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.folio.data.Event
import com.example.folio.data.EventKind
import com.example.folio.data.Project
import com.example.folio.data.Routine
import com.example.folio.data.Task
import com.example.folio.ui.kindColor
import com.example.folio.util.dayOf
import com.example.folio.util.minuteLabel
import com.example.folio.util.shortDate
import java.time.LocalDate

@Composable
fun TaskRow(
    task: Task,
    project: Project?,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    overdue: Boolean = false,
    showDate: Boolean = false,
    photo: String? = null,
) {
    val accent = project?.let { Color(it.color) } ?: MaterialTheme.colorScheme.primary
    val subtitle = listOfNotNull(
        project?.name,
        task.dueDay?.takeIf { showDate || overdue }?.let { (if (overdue) "venció " else "") + shortDate(dayOf(it)) },
        task.dueMinute?.let { minuteLabel(it) },
    ).joinToString(" · ")
    AgendaRow(
        title = task.title,
        subtitle = subtitle,
        modifier = modifier,
        done = task.done,
        tag = if (overdue) "Atrasada" else null,
        tagColor = if (overdue) MaterialTheme.colorScheme.error else null,
        leading = { CheckToggle(task.done, accent, "Marcar ${task.title}", onToggle) },
        onClick = onClick,
        photo = photo,
    )
}

@Composable
fun RoutineRow(
    routine: Routine,
    done: Boolean,
    streak: Int,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AgendaRow(
        title = routine.name,
        subtitle = listOfNotNull(routine.minute?.let { minuteLabel(it) }, "Rutina").joinToString(" · "),
        modifier = modifier,
        done = done,
        tag = if (streak > 0) "Racha $streak" else null,
        leading = { CheckToggle(done, Color(routine.color), "Marcar ${routine.name}", onToggle) },
        onClick = onClick,
    )
}

@Composable
fun EventRow(
    event: Event,
    date: LocalDate,
    project: Project?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    photo: String? = null,
) {
    val color = kindColor(event.kind)
    val title = when (event.kind) {
        EventKind.BIRTHDAY -> "Cumpleaños de ${event.title}"
        EventKind.EXAM -> "Parcial: ${event.title}"
        EventKind.EVENT -> event.title
    }
    val age = if (event.kind == EventKind.BIRTHDAY && event.yearly && event.yearKnown) {
        (date.year - event.date().year).takeIf { it > 0 }?.let { "Cumple $it" }
    } else null
    AgendaRow(
        title = title,
        subtitle = listOfNotNull(age, project?.name, event.minute?.let { minuteLabel(it) }).joinToString(" · "),
        modifier = modifier,
        leading = {
            val icon = when (event.kind) {
                EventKind.BIRTHDAY -> Icons.Rounded.Cake
                EventKind.EXAM -> Icons.Rounded.School
                EventKind.EVENT -> Icons.Rounded.Event
            }
            IconDot(icon, color, 40.dp)
        },
        onClick = onClick,
        tag = if (event.kind == EventKind.EXAM) "Examen" else null,
        tagColor = color,
        photo = photo,
    )
}
