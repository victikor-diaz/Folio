package com.example.folio.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.folio.ui.ClassItem
import com.example.folio.ui.DaySummary
import com.example.folio.ui.EditorRequest
import com.example.folio.ui.FolioData
import com.example.folio.ui.WeekSummary
import com.example.folio.ui.components.EmptyState
import com.example.folio.ui.components.FolioCard
import com.example.folio.ui.components.SectionTitle
import com.example.folio.ui.durationLabel
import com.example.folio.ui.newSubject
import com.example.folio.ui.theme.ExamColor
import com.example.folio.ui.theme.Folio
import com.example.folio.util.DayLetters
import com.example.folio.util.minuteLabel
import com.example.folio.util.relativeDay
import com.example.folio.util.shortDate
import com.example.folio.util.weekdayName
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

private const val DAY = 0
private const val WEEK = 1

/** Horario de clases: resumen y clases de un día, o la semana completa en cuadrícula. */
@Composable
fun ScheduleView(
    data: FolioData,
    header: @Composable () -> Unit,
    onOpen: (EditorRequest) -> Unit,
) {
    val palette = Folio.colors
    val today = remember { LocalDate.now() }
    val thisMonday = remember { today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    var mode by rememberSaveable { mutableIntStateOf(DAY) }
    var mondayEpoch by rememberSaveable { mutableLongStateOf(thisMonday.toEpochDay()) }
    var dayIndex by rememberSaveable { mutableIntStateOf(today.dayOfWeek.value - 1) }
    val monday = LocalDate.ofEpochDay(mondayEpoch)
    val day = monday.plusDays(dayIndex.toLong())
    val week = remember(data, mondayEpoch) { data.weekSummary(monday) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { header() }
            item { DayWeekSwitch(mode) { mode = it } }
            item {
                WeekNavigator(
                    monday, thisMonday,
                    onShift = { mondayEpoch += 7L * it },
                    onToday = { mondayEpoch = thisMonday.toEpochDay(); dayIndex = today.dayOfWeek.value - 1 },
                )
            }
            if (data.subjects.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Rounded.AutoStories,
                        "Arma tu horario",
                        "Agrega tus materias con sus días, horas y salón. Aquí verás el resumen de cada día y de la semana.",
                    )
                }
                item {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Button(onClick = { onOpen(newSubject(data)) }) { Text("Agregar materia") }
                    }
                }
            } else if (mode == DAY) {
                item { DayPicker(monday, day, today, week) { dayIndex = it } }
                dayContent(week.days[dayIndex], week, today, onOpen)
            } else {
                weekContent(week, today, onOpen)
            }
        }
        FloatingActionButton(
            onClick = { onOpen(newSubject(data)) },
            containerColor = palette.strong,
            contentColor = palette.onStrong,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) { Icon(Icons.Rounded.Add, "Nueva materia") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SegmentedSwitch(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        options.forEachIndexed { i, label ->
            SegmentedButton(
                selected = selected == i,
                onClick = { onSelect(i) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
            ) { Text(label, maxLines = 1) }
        }
    }
}

@Composable
private fun DayWeekSwitch(mode: Int, onChange: (Int) -> Unit) {
    SegmentedSwitch(listOf("Día", "Semana"), mode, onChange)
}

@Composable
private fun WeekNavigator(monday: LocalDate, thisMonday: LocalDate, onShift: (Int) -> Unit, onToday: () -> Unit) {
    val palette = Folio.colors
    val label = when (monday) {
        thisMonday -> "Esta semana"
        thisMonday.plusWeeks(1) -> "Próxima semana"
        thisMonday.minusWeeks(1) -> "Semana pasada"
        else -> "Semana del ${shortDate(monday)}"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onShift(-1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Semana anterior") }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = palette.ink)
            Text("${shortDate(monday)} – ${shortDate(monday.plusDays(6))}", style = MaterialTheme.typography.bodySmall, color = palette.muted)
        }
        if (monday != thisMonday) TextButton(onClick = onToday) { Text("Hoy") }
        IconButton(onClick = { onShift(1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Semana siguiente") }
    }
}

@Composable
private fun DayPicker(monday: LocalDate, selected: LocalDate, today: LocalDate, week: WeekSummary, onSelect: (Int) -> Unit) {
    val palette = Folio.colors
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0 until 7) {
            val d = monday.plusDays(i.toLong())
            val isSel = d == selected
            val summary = week.days[i]
            val fg = if (isSel) palette.onStrong else palette.ink
            Surface(
                onClick = { onSelect(i) },
                shape = RoundedCornerShape(palette.radius),
                color = if (isSel) palette.strong else palette.card,
                border = if (d == today && !isSel) BorderStroke(1.5.dp, palette.strong) else null,
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .semantics {
                        contentDescription = "${weekdayName(d)}, ${summary.classes.size} clases"
                    },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(DayLetters[i], style = MaterialTheme.typography.labelMedium, color = fg)
                    Text("${d.dayOfMonth}", style = MaterialTheme.typography.titleMedium, color = fg)
                    // Una rayita por clase, en el color de la materia.
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 2.dp).height(4.dp)) {
                        summary.classes.take(4).forEach {
                            Box(
                                Modifier.size(width = 5.dp, height = 4.dp).clip(CircleShape)
                                    .background(if (isSel) palette.onStrong else Color(it.subject.color)),
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- día

private fun LazyListScope.dayContent(summary: DaySummary, week: WeekSummary, today: LocalDate, onOpen: (EditorRequest) -> Unit) {
    item { DaySummaryCard(summary, today) }
    if (summary.classes.isNotEmpty()) dayClasses(summary, today, onOpen)
    // Las materias sin clases no salen en ningún día; aquí se pueden abrir para completarlas.
    val unscheduled = week.subjects.filter { it.sessionCount == 0 }
    if (unscheduled.isNotEmpty()) {
        item { SectionTitle("Materias sin horario", Modifier.padding(top = 4.dp)) }
        items(unscheduled, key = { "u${it.subject.id}" }) { load ->
            SubjectLoadRow(load, onClick = { onOpen(EditorRequest.SubjectEdit(load.subject)) })
        }
    }
}

private fun LazyListScope.dayClasses(summary: DaySummary, today: LocalDate, onOpen: (EditorRequest) -> Unit) {
    item { SectionTitle("Clases", Modifier.padding(top = 4.dp)) }
    val now = if (summary.day == today) LocalTime.now().let { it.hour * 60 + it.minute } else null
    val next = now?.let { n -> summary.classes.firstOrNull { it.session.startMinute > n } }
    fun status(c: ClassItem) = when {
        now == null -> null
        now in c.session.startMinute until c.session.endMinute -> "Ahora"
        c == next -> "Sigue"
        now >= c.session.endMinute -> "Vista"
        else -> null
    }
    summary.clusters.forEachIndexed { i, group ->
        if (i > 0) {
            val gap = group.first().session.startMinute - summary.clusters[i - 1].maxOf { it.session.endMinute }
            if (gap >= 30) item(key = "gap$i") { GapLine(gap) }
        }
        if (group.size == 1) {
            val c = group.first()
            item(key = "c${c.session.id}") {
                ClassRow(c, status = status(c), onClick = { onOpen(EditorRequest.SubjectEdit(c.subject)) })
            }
        } else {
            item(key = "g${group.first().session.id}") {
                SideBySide(group) { c -> SideClassCard(c, status(c), Modifier.weight(1f).fillMaxHeight()) { onOpen(EditorRequest.SubjectEdit(c.subject)) } }
            }
        }
    }
}

/** Clases a la misma hora, una al lado de la otra. */
@Composable
private fun SideBySide(group: List<ClassItem>, card: @Composable RowScope.(ClassItem) -> Unit) {
    val from = group.maxOf { it.session.startMinute }
    val to = group.minOf { it.session.endMinute }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "Al mismo tiempo" + if (to > from) " · ${minuteLabel(from)}–${minuteLabel(to)}" else "",
            style = MaterialTheme.typography.labelMedium,
            color = Folio.colors.muted,
            modifier = Modifier.padding(start = 4.dp),
        )
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            group.forEach { card(it) }
        }
    }
}

/** Versión angosta de [ClassRow] para cuando comparte el ancho con otra clase. */
@Composable
private fun SideClassCard(item: ClassItem, status: String?, modifier: Modifier, onClick: () -> Unit) {
    val palette = Folio.colors
    val color = Color(item.subject.color)
    val s = item.session
    FolioCard(modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(24.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(color))
            Spacer(Modifier.weight(1f))
            if (status != null && status != "Vista") {
                Text(status, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            item.subject.name,
            style = MaterialTheme.typography.titleSmall,
            color = if (status == "Vista") palette.muted else palette.ink,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text("${minuteLabel(s.startMinute)}–${minuteLabel(s.endMinute)}", style = MaterialTheme.typography.bodySmall, color = palette.ink)
        if (s.room.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.MeetingRoom, null, tint = palette.muted, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(s.room, style = MaterialTheme.typography.bodySmall, color = palette.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Resumen corto: cuántas clases, cuántas horas, de qué hora a qué hora y qué más hay. */
@Composable
fun DaySummaryCard(summary: DaySummary, today: LocalDate) {
    val palette = Folio.colors
    FolioCard(Modifier.fillMaxWidth()) {
        Text(
            "Resumen · ${relativeDay(summary.day, today)}",
            style = MaterialTheme.typography.titleMedium,
            color = palette.ink,
        )
        Spacer(Modifier.height(12.dp))
        if (summary.classes.isEmpty()) {
            Text("Sin clases este día.", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
        } else {
            Row {
                Stat("${summary.classes.size}", if (summary.classes.size == 1) "clase" else "clases", Modifier.weight(1f))
                Stat(durationLabel(summary.classMinutes), "en clase", Modifier.weight(1f))
                Stat(
                    "${minuteLabel(summary.firstStart!!)}–${minuteLabel(summary.lastEnd!!)}",
                    "en la U",
                    Modifier.weight(1.4f),
                )
            }
            val first = summary.classes.first()
            Spacer(Modifier.height(12.dp))
            SummaryLine(
                "Empiezas con ${first.subject.name} a las ${minuteLabel(first.session.startMinute)}" +
                    (first.session.room.takeIf { it.isNotBlank() }?.let { " en $it" } ?: "") + ".",
            )
            summary.gaps.forEach { (from, to) ->
                SummaryLine("Libre de ${minuteLabel(from)} a ${minuteLabel(to)} (${durationLabel(to - from)}).")
            }
            summary.overlaps.forEach {
                SummaryLine(
                    "${it.a.subject.name} y ${it.b.subject.name} van al mismo tiempo de ${minuteLabel(it.from)} a ${minuteLabel(it.to)}.",
                )
            }
        }
        summary.exams.forEach { SummaryLine("Parcial: ${it.title}" + (it.minute?.let { m -> " a las ${minuteLabel(m)}" } ?: ""), ExamColor) }
        if (summary.pendingTasks > 0) {
            SummaryLine(if (summary.pendingTasks == 1) "1 tarea pendiente para este día." else "${summary.pendingTasks} tareas pendientes para este día.")
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    val palette = Folio.colors
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.bodySmall, color = palette.muted)
    }
}

@Composable
private fun SummaryLine(text: String, color: Color? = null) {
    val palette = Folio.colors
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 7.dp).size(6.dp).clip(CircleShape).background(color ?: palette.onSoft))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color ?: palette.ink)
    }
}

@Composable
private fun GapLine(minutes: Int) {
    val palette = Folio.colors
    Text(
        "Libre · ${durationLabel(minutes)}",
        style = MaterialTheme.typography.labelMedium,
        color = palette.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Una clase: hora, materia, salón y profesor. */
@Composable
fun ClassRow(item: ClassItem, status: String? = null, clashes: List<ClassItem> = emptyList(), onClick: () -> Unit) {
    val palette = Folio.colors
    val color = Color(item.subject.color)
    val s = item.session
    FolioCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(52.dp)) {
                Text(minuteLabel(s.startMinute), style = MaterialTheme.typography.titleSmall, color = palette.ink)
                Text(minuteLabel(s.endMinute), style = MaterialTheme.typography.bodySmall, color = palette.muted)
            }
            Box(Modifier.width(4.dp).height(44.dp).clip(RoundedCornerShape(2.dp)).background(color))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.subject.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (status == "Vista") palette.muted else palette.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MeetingRoom, null, tint = palette.muted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        s.room.ifBlank { "Sin salón" } + " · " + durationLabel(s.minutes),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (clashes.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CallSplit, null, tint = palette.muted, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "A la misma hora que " + clashes.joinToString(", ") { it.subject.name },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (status != null && status != "Vista") {
                Spacer(Modifier.width(8.dp))
                Text(
                    status,
                    style = MaterialTheme.typography.labelMedium,
                    color = color,
                    modifier = Modifier
                        .clip(RoundedCornerShape(palette.radius / 2))
                        .background(color.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- semana

private fun LazyListScope.weekContent(week: WeekSummary, today: LocalDate, onOpen: (EditorRequest) -> Unit) {
    item { WeekSummaryCard(week, today) }
    item { WeekGrid(week, today) { onOpen(EditorRequest.SubjectEdit(it.subject)) } }
    item { SectionTitle("Materias", Modifier.padding(top = 4.dp), trailing = "Intensidad por semana") }
    items(week.subjects, key = { "s${it.subject.id}" }) { load ->
        SubjectLoadRow(load, onClick = { onOpen(EditorRequest.SubjectEdit(load.subject)) })
    }
}

@Composable
private fun WeekSummaryCard(week: WeekSummary, today: LocalDate) {
    val palette = Folio.colors
    val daysWithClass = week.days.count { it.classes.isNotEmpty() }
    FolioCard(Modifier.fillMaxWidth()) {
        Text("Resumen de la semana", style = MaterialTheme.typography.titleMedium, color = palette.ink)
        Spacer(Modifier.height(12.dp))
        Row {
            Stat(durationLabel(week.classMinutes), "de clase", Modifier.weight(1.2f))
            Stat("${week.classCount}", if (week.classCount == 1) "clase" else "clases", Modifier.weight(1f))
            Stat("$daysWithClass", if (daysWithClass == 1) "día con clase" else "días con clase", Modifier.weight(1.2f))
        }
        Spacer(Modifier.height(6.dp))
        week.busiest?.let {
            SummaryLine("El día más cargado es el ${weekdayName(it.day).lowercase()}: ${durationLabel(it.classMinutes)} de clase.")
        }
        week.days.firstOrNull { it.classes.isEmpty() && it.day.dayOfWeek.value <= 5 }?.let {
            SummaryLine("El ${weekdayName(it.day).lowercase()} no tienes clases.")
        }
        week.exams.forEach { (d, e) ->
            SummaryLine("Parcial de ${e.title}: ${relativeDay(d, today).lowercase()} ${shortDate(d)}.", ExamColor)
        }
        val pending = week.days.sumOf { it.pendingTasks }
        if (pending > 0) SummaryLine(if (pending == 1) "1 tarea pendiente esta semana." else "$pending tareas pendientes esta semana.")
    }
}

/** Cuadrícula tipo horario de colegio: una columna por día, bloques según la hora. */
@Composable
private fun WeekGrid(week: WeekSummary, today: LocalDate, onClick: (ClassItem) -> Unit) {
    val palette = Folio.colors
    val all = week.days.flatMap { it.classes }
    // Sábado y domingo solo aparecen si tienen clases.
    val shown = week.days.filterIndexed { i, d -> i < 5 || d.classes.isNotEmpty() }
    val firstHour = (all.minOfOrNull { it.session.startMinute } ?: (7 * 60)) / 60
    val lastHour = ((all.maxOfOrNull { it.session.endMinute } ?: (18 * 60)) + 59) / 60
    val hours = (lastHour - firstHour).coerceAtLeast(1)
    val hourHeight = 52.dp
    val gutter = 34.dp
    val lineColor = palette.border

    FolioCard(Modifier.fillMaxWidth()) {
        Row {
            Spacer(Modifier.width(gutter))
            shown.forEach { d ->
                val isToday = d.day == today
                Text(
                    DayLetters[d.day.dayOfWeek.value - 1],
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    color = if (isToday) palette.onSoft else palette.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(bottom = 6.dp),
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(hourHeight * hours)
                .drawBehind {
                    val step = hourHeight.toPx()
                    for (h in 0..hours) {
                        val y = (h * step).coerceAtMost(size.height - 1f)
                        drawLine(lineColor, Offset(gutter.toPx(), y), Offset(size.width, y), strokeWidth = 1f)
                    }
                },
        ) {
            Box(Modifier.width(gutter).fillMaxHeight()) {
                for (h in 0 until hours) {
                    Text(
                        "%02d".format(firstHour + h),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        modifier = Modifier.offset(y = hourHeight * h + 2.dp),
                    )
                }
            }
            shown.forEach { d ->
                BoxWithConstraints(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (d.day == today) palette.soft.copy(alpha = 0.45f) else Color.Transparent),
                ) {
                    // Las clases que se cruzan se reparten el ancho de la columna.
                    d.clusters.forEach { group ->
                        val lanes = lanes(group)
                        val width = maxWidth / lanes.values.max().plus(1)
                        group.forEach { c ->
                            val lane = lanes.getValue(c)
                            GridBlock(
                                c, firstHour, hourHeight,
                                compact = group.size > 1,
                                modifier = Modifier.width(width).offset(x = width * lane),
                            ) { onClick(c) }
                        }
                    }
                }
            }
        }
    }
}

/** Carril de cada clase de un grupo que se cruza: la primera libre, de izquierda a derecha. */
private fun lanes(group: List<ClassItem>): Map<ClassItem, Int> {
    val laneEnds = mutableListOf<Int>()
    return group.sortedBy { it.session.startMinute }.associateWith { c ->
        val free = laneEnds.indexOfFirst { it <= c.session.startMinute }
        val lane = if (free >= 0) free else laneEnds.size.also { laneEnds += 0 }
        laneEnds[lane] = c.session.endMinute
        lane
    }
}

@Composable
private fun GridBlock(
    item: ClassItem,
    firstHour: Int,
    hourHeight: Dp,
    compact: Boolean = false,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onClick: () -> Unit,
) {
    val color = Color(item.subject.color)
    val s = item.session
    val top = hourHeight * ((s.startMinute - firstHour * 60) / 60f)
    val height = hourHeight * (s.minutes / 60f)
    Column(
        modifier
            .offset(y = top)
            .height(height)
            .padding(horizontal = if (compact) 1.dp else 1.5.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(if (compact) 4.dp else 6.dp))
            .background(color.copy(alpha = 0.22f))
            .clickable(onClick = onClick)
            .drawBehind { drawRect(color, size = size.copy(width = (if (compact) 2 else 3).dp.toPx())) }
            .padding(start = if (compact) 3.dp else 5.dp, end = 1.dp, top = 2.dp)
            .semantics {
                contentDescription = "${item.subject.name}, ${minuteLabel(s.startMinute)} a ${minuteLabel(s.endMinute)}" +
                    if (s.room.isNotBlank()) ", salón ${s.room}" else ""
            },
    ) {
        Text(
            if (compact) shortName(item.subject.name) else item.subject.name,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = Folio.colors.ink,
            maxLines = if (s.minutes >= 90) 3 else 2,
            overflow = TextOverflow.Clip,
        )
        if (!compact && s.room.isNotBlank() && s.minutes >= 60) {
            Text(s.room, style = MaterialTheme.typography.labelSmall, color = Folio.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private val MinorWords = setOf("y", "e", "de", "del", "la", "las", "el", "los", "en", "a", "para", "con")

/** Sigla para los bloques angostos: "Probabilidad y Estadística II" → "PE II". */
private fun shortName(name: String): String {
    val words = name.split(' ').filter { it.isNotBlank() }
    if (name.length <= 6 || words.size == 1) return name.take(6)
    val numbers = words.filter { w -> w.all { it.isDigit() } || w.uppercase().all { it in "IVX" } }
    val initials = (words - numbers.toSet()).filter { it.lowercase() !in MinorWords }
        .joinToString("") { it.take(1).uppercase() }
    return (initials + numbers.joinToString(" ", prefix = if (numbers.isEmpty()) "" else " ")).trim()
}

@Composable
private fun SubjectLoadRow(load: com.example.folio.ui.SubjectLoad, onClick: () -> Unit) {
    val palette = Folio.colors
    val color = Color(load.subject.color)
    val official = load.subject.weeklyMinutes
    FolioCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.School, null, tint = color, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(load.subject.name, style = MaterialTheme.typography.titleSmall, color = palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when (load.sessionCount) {
                        0 -> "Sin horario · toca para agregar sus clases"
                        1 -> "1 clase por semana"
                        else -> "${load.sessionCount} clases por semana"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
            if (load.intensityMinutes > 0) Text(durationLabel(load.intensityMinutes), style = MaterialTheme.typography.titleSmall, color = palette.ink)
        }
        // Si hay intensidad oficial y el horario no la cubre, se muestra cuánto falta.
        if (official != null && official > 0 && load.scheduledMinutes != official) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { (load.scheduledMinutes.toFloat() / official).coerceIn(0f, 1f) },
                color = color,
                trackColor = color.copy(alpha = 0.15f),
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "En el horario: ${durationLabel(load.scheduledMinutes)} de ${durationLabel(official)}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
        }
    }
}
