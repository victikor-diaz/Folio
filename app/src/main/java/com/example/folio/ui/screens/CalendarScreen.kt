package com.example.folio.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.folio.data.Routine
import com.example.folio.data.Task
import com.example.folio.ui.DayMark
import com.example.folio.ui.EditorRequest
import com.example.folio.ui.FolioData
import com.example.folio.ui.components.EmptyState
import com.example.folio.ui.components.EventRow
import com.example.folio.ui.components.ProjectBadge
import com.example.folio.ui.components.RoutineRow
import com.example.folio.ui.components.SectionTitle
import com.example.folio.ui.components.TaskRow
import com.example.folio.ui.theme.BirthdayColor
import com.example.folio.ui.theme.EventColor
import com.example.folio.ui.theme.ExamColor
import com.example.folio.ui.theme.TaskColor
import com.example.folio.ui.theme.Folio
import com.example.folio.util.DayLetters
import com.example.folio.util.dayOf
import com.example.folio.util.longDate
import com.example.folio.util.monthTitle
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun CalendarScreen(
    data: FolioData,
    onToggleTask: (Task) -> Unit,
    onToggleRoutine: (Routine, LocalDate) -> Unit,
    onOpen: (EditorRequest) -> Unit,
) {
    val palette = Folio.colors
    val today = remember { LocalDate.now() }
    var month by rememberSaveable { mutableStateOf(YearMonth.from(today)) }
    var selectedEpoch by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    val selected = dayOf(selectedEpoch)
    val agenda = remember(data, selectedEpoch) { data.agenda(selected, today) }
    val taskFallback = TaskColor
    var view by rememberSaveable { mutableIntStateOf(0) }
    val viewSwitch: @Composable () -> Unit = {
        SegmentedSwitch(listOf("Mes", "Horario"), view, { view = it }, Modifier.padding(top = 8.dp))
    }
    if (view == 1) {
        ScheduleView(data, header = viewSwitch, onOpen = onOpen)
        return
    }
    val school = remember(data, selectedEpoch) { data.daySummary(selected) }
    val classes = school.classes

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { viewSwitch() }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(monthTitle(month), style = MaterialTheme.typography.headlineMedium, color = palette.ink, modifier = Modifier.weight(1f))
                    if (month != YearMonth.from(today) || selected != today) {
                        TextButton(onClick = { month = YearMonth.from(today); selectedEpoch = today.toEpochDay() }) { Text("Hoy") }
                    }
                    IconButton(onClick = { month = month.minusMonths(1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Mes anterior")
                    }
                    IconButton(onClick = { month = month.plusMonths(1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Mes siguiente")
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Legend(BirthdayColor, "Cumpleaños")
                    Legend(EventColor, "Eventos")
                    Legend(ExamColor, "Parciales")
                    Legend(taskFallback, "Tareas")
                }
            }
            item {
                MonthGrid(month, selected, today, data, taskFallback) { d ->
                    selectedEpoch = d.toEpochDay()
                    if (YearMonth.from(d) != month) month = YearMonth.from(d)
                }
            }
            item { SectionTitle(longDate(selected), Modifier.padding(top = 8.dp)) }
            items(agenda.events, key = { "e${it.id}" }) { e ->
                EventRow(e, selected, e.projectId?.let { data.projectById[it] }, { onOpen(EditorRequest.EventEdit(e)) }, photo = data.photoFor(e.projectId))
            }
            items(classes, key = { "c${it.session.id}" }) { c ->
                ClassRow(c, clashes = school.overlapsOf(c), onClick = { onOpen(EditorRequest.SubjectEdit(c.subject)) })
            }
            items(agenda.tasks, key = { "t${it.id}" }) { t ->
                TaskRow(t, t.projectId?.let { data.projectById[it] }, { onToggleTask(t) }, { onOpen(EditorRequest.TaskEdit(t)) }, photo = data.photoFor(t.projectId))
            }
            items(agenda.routines, key = { "r${it.id}" }) { r ->
                RoutineRow(
                    r, data.isDone(r, selected), data.routineStreak(r, today),
                    onToggle = { if (!selected.isAfter(today)) onToggleRoutine(r, selected) },
                    onClick = { onOpen(EditorRequest.RoutineEdit(r)) },
                )
            }
            if (agenda.events.isEmpty() && agenda.tasks.isEmpty() && agenda.routines.isEmpty() && classes.isEmpty()) {
                item { EmptyState(Icons.Rounded.EventAvailable, "Nada agendado", "Toca + para agregar algo en este día.") }
            }
        }
        FloatingActionButton(
            onClick = { onOpen(EditorRequest.Chooser(selected)) },
            containerColor = palette.strong,
            contentColor = palette.onStrong,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) { Icon(Icons.Rounded.Add, "Agregar en este día") }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 10.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Folio.colors.muted)
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    data: FolioData,
    taskFallback: Color,
    onSelect: (LocalDate) -> Unit,
) {
    val palette = Folio.colors
    val first = month.atDay(1)
    val start = first.minusDays((first.dayOfWeek.value - 1).toLong())
    val rows = if (start.plusDays(35).month == month.month) 6 else 5
    val markers = remember(data, month) {
        (0 until rows * 7).associate { i ->
            val d = start.plusDays(i.toLong())
            d to data.dayMarks(d, taskFallback)
        }
    }
    Surface(
        shape = RoundedCornerShape(palette.radius),
        color = palette.card,
        border = if (palette.isDark) BorderStroke(1.dp, palette.border) else null,
    ) {
        Column(Modifier.padding(8.dp)) {
            Row {
                DayLetters.forEach {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.muted,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                    )
                }
            }
            for (r in 0 until rows) {
                Row {
                    for (c in 0 until 7) {
                        val d = start.plusDays((r * 7 + c).toLong())
                        DayCell(
                            date = d,
                            inMonth = d.month == month.month,
                            isToday = d == today,
                            isSelected = d == selected,
                            marks = markers[d].orEmpty(),
                            photoFor = data::photoFor,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelect(d) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    marks: List<DayMark>,
    photoFor: (Long?) -> String?,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val palette = Folio.colors
    val bg = when {
        isSelected -> palette.strong
        isToday -> palette.soft
        else -> Color.Transparent
    }
    val fg = when {
        isSelected -> palette.onStrong
        !inMonth -> palette.muted.copy(alpha = 0.6f)
        else -> palette.ink
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(palette.radius * 3 / 4),
        color = bg,
        modifier = modifier
            .height(56.dp)
            .padding(2.dp)
            .semantics {
                contentDescription = "${date.dayOfMonth}" + if (marks.isNotEmpty()) ", ${marks.size} pendientes" else ""
                this.selected = isSelected
            },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(
                "${date.dayOfMonth}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                color = fg,
            )
            Spacer(Modifier.height(4.dp))
            // Primero el icono de cada proyecto del día, luego un punto por lo que no tiene proyecto.
            // Un icono por proyecto; el borde lleva el color de cada tipo que tiene ese día.
            val projects = marks.filter { it.project != null }.groupBy { it.project!!.id }.values
                .map { ms -> ms.first().project!! to ms.sortedByDescending { it.weight }.map { it.typeColor }.distinct() }
                .sortedByDescending { (_, colors) -> colors.size }
            val dots = marks.filter { it.project == null }.map { it.typeColor }
            val badges = projects.take(2)
            val dotRoom = (3 - badges.size).coerceAtLeast(0)
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(16.dp),
            ) {
                badges.forEach { (p, colors) ->
                    Box(
                        Modifier.size(16.dp).clip(RoundedCornerShape(5.dp)).background(ringBrush(colors)).padding(1.5.dp),
                    ) { ProjectBadge(p.name, Color(p.color), 13.dp, photoFor(p.id)) }
                }
                dots.take(dotRoom).forEach { color ->
                    Box(
                        Modifier.size(6.dp).clip(CircleShape)
                            .background(if (isSelected) palette.onStrong else color),
                    )
                }
                if (projects.size > badges.size || dots.size > dotRoom) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(fg.copy(alpha = 0.5f)))
                }
            }
        }
    }
}

/** Un color: borde liso. Varios: el borde se reparte en partes iguales, una por color. */
private fun ringBrush(colors: List<Color>): Brush {
    if (colors.size == 1) return SolidColor(colors[0])
    val n = colors.size
    val stops = colors.flatMapIndexed { i, c -> listOf(i.toFloat() / n to c, (i + 1).toFloat() / n to c) }
    return Brush.sweepGradient(*stops.toTypedArray())
}
