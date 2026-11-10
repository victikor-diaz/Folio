package com.example.folio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.folio.data.Routine
import com.example.folio.data.Task
import com.example.folio.ui.EditorRequest
import com.example.folio.ui.FolioData
import com.example.folio.ui.durationLabel
import com.example.folio.ui.components.ActivityHeatmap
import com.example.folio.ui.components.EmptyState
import com.example.folio.ui.components.EventRow
import com.example.folio.ui.components.FolioCard
import com.example.folio.ui.components.FolioLogo
import com.example.folio.ui.components.HeatLegend
import com.example.folio.ui.components.RoutineRow
import com.example.folio.ui.components.SectionTitle
import com.example.folio.ui.components.TaskRow
import com.example.folio.ui.theme.Folio
import com.example.folio.util.DayLetters
import com.example.folio.util.dayOf
import com.example.folio.util.longDate
import com.example.folio.util.minuteLabel
import com.example.folio.util.relativeDay
import com.example.folio.util.shortDate
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

@Composable
fun TodayScreen(
    data: FolioData,
    onToggleTask: (Task) -> Unit,
    onToggleRoutine: (Routine, LocalDate) -> Unit,
    onOpen: (EditorRequest) -> Unit,
) {
    val palette = Folio.colors
    val today = remember { LocalDate.now() }
    var selectedEpoch by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    val day = dayOf(selectedEpoch)
    val agenda = remember(data, selectedEpoch) { data.agenda(day, today) }
    val streak = remember(data) { data.activityStreak(today) }
    var heatInfo by remember { mutableStateOf<String?>(null) }
    val doneCount = agenda.tasks.count { it.done } + agenda.routines.count { data.isDone(it, day) }
    val total = agenda.tasks.size + agenda.routines.size
    val school = remember(data, selectedEpoch) { data.daySummary(day) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(longDate(today), style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                        Text(greeting(), style = MaterialTheme.typography.headlineMedium, color = palette.ink)
                    }
                    FolioLogo(palette.design, 40.dp)
                }
            }
            item {
                WeekStrip(today, day, data) { selectedEpoch = it.toEpochDay() }
            }
            item {
                FolioCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Tu actividad", style = MaterialTheme.typography.titleMedium, color = palette.ink, modifier = Modifier.weight(1f))
                        if (streak > 0) {
                            Icon(Icons.Rounded.LocalFireDepartment, null, tint = palette.onSoft, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (streak == 1) "1 día seguido" else "$streak días seguidos",
                                style = MaterialTheme.typography.labelLarge, color = palette.onSoft,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    ActivityHeatmap(data.activityCounts, today, weeks = 26) { d ->
                        val n = data.activityCounts[d.toEpochDay()] ?: 0
                        heatInfo = "${relativeDay(d, today)}: " + when (n) {
                            0 -> "sin actividad"
                            1 -> "1 cosa completada"
                            else -> "$n cosas completadas"
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            heatInfo ?: "Rutinas y tareas completadas",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                            modifier = Modifier.weight(1f),
                        )
                        HeatLegend()
                    }
                }
            }
            if (school.classes.isNotEmpty()) {
                item {
                    SectionTitle(
                        "Clases",
                        trailing = "${durationLabel(school.classMinutes)} · " +
                            "${minuteLabel(school.firstStart!!)}–${minuteLabel(school.lastEnd!!)}",
                    )
                }
                items(school.classes, key = { "c${it.session.id}" }) { c ->
                    ClassRow(c, clashes = school.overlapsOf(c), onClick = { onOpen(EditorRequest.SubjectEdit(c.subject)) })
                }
            }
            if (!agenda.isEmpty || school.classes.isEmpty()) item {
                SectionTitle(
                    if (day == today) "Hoy" else relativeDay(day, today),
                    trailing = if (total > 0) "$doneCount de $total hechas" else null,
                )
            }
            if (agenda.overdue.isNotEmpty()) {
                items(agenda.overdue, key = { "o${it.id}" }) { t ->
                    TaskRow(t, t.projectId?.let { data.projectById[it] }, { onToggleTask(t) }, { onOpen(EditorRequest.TaskEdit(t)) }, overdue = true, photo = data.photoFor(t.projectId))
                }
            }
            items(agenda.events, key = { "e${it.id}" }) { e ->
                EventRow(e, day, e.projectId?.let { data.projectById[it] }, { onOpen(EditorRequest.EventEdit(e)) }, photo = data.photoFor(e.projectId))
            }
            items(agenda.routines, key = { "r${it.id}" }) { r ->
                RoutineRow(
                    r, data.isDone(r, day), data.routineStreak(r, today),
                    onToggle = { if (!day.isAfter(today)) onToggleRoutine(r, day) },
                    onClick = { onOpen(EditorRequest.RoutineEdit(r)) },
                )
            }
            items(agenda.tasks, key = { "t${it.id}" }) { t ->
                TaskRow(t, t.projectId?.let { data.projectById[it] }, { onToggleTask(t) }, { onOpen(EditorRequest.TaskEdit(t)) }, photo = data.photoFor(t.projectId))
            }
            if (agenda.isEmpty && school.classes.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Rounded.WbSunny,
                        "Día libre",
                        "No hay nada para ${if (day == today) "hoy" else "este día"}. " +
                            "Toca + para agregar una tarea, rutina o cumpleaños.",
                    )
                }
            }
            val undated = data.undatedCount()
            if (undated > 0) {
                item {
                    Text(
                        "Tienes $undated tareas sin fecha en tus proyectos. Ponles fecha para verlas aquí y en el calendario.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
                    )
                }
            }
        }
        FloatingActionButton(
            onClick = { onOpen(EditorRequest.Chooser(day)) },
            containerColor = palette.strong,
            contentColor = palette.onStrong,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) { Icon(Icons.Rounded.Add, "Agregar") }
    }
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Buenos días"
    in 12..18 -> "Buenas tardes"
    else -> "Buenas noches"
}

@Composable
private fun WeekStrip(today: LocalDate, selected: LocalDate, data: FolioData, onSelect: (LocalDate) -> Unit) {
    val palette = Folio.colors
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0 until 7) {
            val d = monday.plusDays(i.toLong())
            val isSel = d == selected
            val isToday = d == today
            val hasItems = data.events.any { it.occursOn(d) } || data.tasks.any { it.dueDay == d.toEpochDay() && !it.done }
            val bg = if (isSel) palette.strong else palette.card
            val fg = if (isSel) palette.onStrong else palette.ink
            Surface(
                onClick = { onSelect(d) },
                shape = RoundedCornerShape(palette.radius),
                color = bg,
                border = if (isToday && !isSel) androidx.compose.foundation.BorderStroke(1.5.dp, palette.strong) else null,
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .semantics {
                        contentDescription = "${relativeDay(d, today)} ${shortDate(d)}" + if (hasItems) ", con pendientes" else ""
                        this.selected = isSel
                    },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(DayLetters[i], style = MaterialTheme.typography.labelMedium, color = fg)
                    Text("${d.dayOfMonth}", style = MaterialTheme.typography.titleMedium, color = fg)
                    Box(
                        Modifier
                            .padding(top = 2.dp)
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (hasItems) (if (isSel) palette.onStrong else MaterialTheme.colorScheme.primary) else Color.Transparent),
                    )
                }
            }
        }
    }
}
