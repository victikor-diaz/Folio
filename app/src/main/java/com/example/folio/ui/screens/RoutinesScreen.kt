package com.example.folio.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.folio.data.Routine
import com.example.folio.ui.EditorRequest
import com.example.folio.ui.FolioData
import com.example.folio.ui.SwatchColors
import com.example.folio.ui.components.ActivityHeatmap
import com.example.folio.ui.components.CheckToggle
import com.example.folio.ui.components.EmptyState
import com.example.folio.ui.components.FolioCard
import com.example.folio.ui.components.ScreenHeader
import com.example.folio.ui.components.SectionTitle
import com.example.folio.ui.theme.Folio
import com.example.folio.util.daysLabel
import com.example.folio.util.minuteLabel
import com.example.folio.util.relativeDay
import java.time.LocalDate

@Composable
fun RoutinesScreen(
    data: FolioData,
    onToggleRoutine: (Routine, LocalDate) -> Unit,
    onOpen: (EditorRequest) -> Unit,
) {
    val palette = Folio.colors
    val today = remember { LocalDate.now() }
    val newRoutine = {
        onOpen(EditorRequest.RoutineEdit(Routine(name = "", color = SwatchColors[data.routines.size % SwatchColors.size], minute = 7 * 60)))
    }
    val doneToday = data.routines.count { it.isScheduled(today) && data.isDone(it, today) }
    val dueToday = data.routines.count { it.isScheduled(today) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                ScreenHeader(
                    "Rutinas",
                    if (dueToday > 0) "$doneToday de $dueToday hechas hoy" else "Tus hábitos, día a día",
                )
            }
            if (data.routines.isEmpty() && data.loaded) {
                item {
                    EmptyState(
                        Icons.Rounded.GridView,
                        "Aún no tienes rutinas",
                        "Crea hábitos como leer, practicar francés o ir al gym. Cada día que cumplas se pinta en tu grid.",
                    )
                }
                item {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Button(onClick = newRoutine) { Text("Crear mi primera rutina") }
                    }
                }
            }
            // Las de hoy primero; las de otros días aparte, atenuadas y con su próxima fecha.
            val (forToday, otherDays) = data.routines.partition { it.isScheduled(today) }
            if (forToday.isNotEmpty() && otherDays.isNotEmpty()) {
                item(key = "hoy") { SectionTitle("Hoy") }
            }
            items(forToday, key = { it.id }) { r ->
                RoutineCard(
                    routine = r,
                    data = data,
                    today = today,
                    onToggle = { onToggleRoutine(r, today) },
                    onClick = { onOpen(EditorRequest.RoutineEdit(r)) },
                )
            }
            if (otherDays.isNotEmpty()) {
                item(key = "otros") { SectionTitle("Otros días", trailing = "No tocan hoy") }
            }
            items(otherDays, key = { it.id }) { r ->
                RoutineCard(
                    routine = r,
                    data = data,
                    today = today,
                    onToggle = {},
                    onClick = { onOpen(EditorRequest.RoutineEdit(r)) },
                    modifier = Modifier.alpha(0.6f),
                )
            }
        }
        FloatingActionButton(
            onClick = newRoutine,
            containerColor = palette.strong,
            contentColor = palette.onStrong,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) { Icon(Icons.Rounded.Add, "Nueva rutina") }
    }
}

@Composable
private fun RoutineCard(
    routine: Routine,
    data: FolioData,
    today: LocalDate,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = Folio.colors
    val streak = data.routineStreak(routine, today)
    val counts = remember(data.logs, routine.id) { data.routineLogDays(routine) }
    val scheduledToday = routine.isScheduled(today)
    FolioCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(routine.name, style = MaterialTheme.typography.titleMedium, color = palette.ink)
                val next = if (scheduledToday) null else nextScheduled(routine, today)?.let { "Próxima: " + relativeDay(it, today) }
                Text(
                    listOfNotNull(daysLabel(routine.days), routine.minute?.let { minuteLabel(it) }, next).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
            if (streak > 0) {
                Icon(Icons.Rounded.LocalFireDepartment, null, tint = palette.onSoft, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(2.dp))
                Text("$streak", style = MaterialTheme.typography.labelLarge, color = palette.onSoft)
                Spacer(Modifier.width(4.dp))
            }
            if (scheduledToday) {
                CheckToggle(data.isDone(routine, today), Color(routine.color), "Marcar ${routine.name} hoy", onToggle)
            }
        }
        Spacer(Modifier.height(10.dp))
        ActivityHeatmap(counts, today, weeks = 20, cell = 11.dp, gap = 3.dp, binary = true, showLabels = false)
    }
}

/** El próximo día (después de hoy) en que toca la rutina; null si no tiene días. */
private fun nextScheduled(routine: Routine, today: LocalDate): LocalDate? =
    (1L..7L).map { today.plusDays(it) }.firstOrNull { routine.isScheduled(it) }
