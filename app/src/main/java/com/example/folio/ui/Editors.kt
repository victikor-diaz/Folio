@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.folio.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.example.folio.ui.components.ProjectBadge
import com.example.folio.util.encodePhoto
import kotlinx.coroutines.launch
import com.example.folio.data.AlertSettings
import com.example.folio.data.Event
import com.example.folio.data.EventKind
import com.example.folio.data.Project
import com.example.folio.data.ProjectKind
import com.example.folio.data.Routine
import com.example.folio.data.Subject
import com.example.folio.data.Task
import com.example.folio.notify.ReminderKind
import com.example.folio.ui.components.IconDot
import com.example.folio.ui.theme.Folio
import com.example.folio.util.DayLetters
import com.example.folio.util.dayOf
import com.example.folio.util.minuteLabel
import com.example.folio.util.shortDate
import com.example.folio.util.weekdayName
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Qué hoja de edición está abierta. Un id 0 significa "nuevo". */
sealed interface EditorRequest {
    data class Chooser(val day: LocalDate) : EditorRequest
    data class TaskEdit(val task: Task) : EditorRequest
    data class RoutineEdit(val routine: Routine) : EditorRequest
    data class EventEdit(val event: Event) : EditorRequest
    data class ProjectEdit(val project: Project) : EditorRequest
    data class SubjectEdit(val subject: Subject) : EditorRequest
}

fun newSubject(data: FolioData) = EditorRequest.SubjectEdit(
    Subject(
        name = "",
        color = SwatchColors[data.subjects.size % SwatchColors.size],
        projectId = data.projects.firstOrNull { it.kind == ProjectKind.UNIVERSITY }?.id,
    ),
)

fun newTask(day: LocalDate?, projectId: Long? = null) =
    EditorRequest.TaskEdit(Task(title = "", dueDay = day?.toEpochDay(), projectId = projectId))

fun newEvent(kind: EventKind, day: LocalDate, projectId: Long? = null) = EditorRequest.EventEdit(
    Event(
        title = "",
        kind = kind,
        day = day.toEpochDay(),
        yearly = kind == EventKind.BIRTHDAY,
        alert = AlertSettings(offsets = if (kind == EventKind.EXAM) "1440" else "0"),
        projectId = projectId,
    ),
)

@Composable
fun EditorHost(
    request: EditorRequest,
    data: FolioData,
    vm: FolioViewModel,
    onDismiss: () -> Unit,
    onSwitch: (EditorRequest) -> Unit,
) {
    when (request) {
        is EditorRequest.Chooser -> ChooserSheet(request.day, data, onDismiss, onSwitch)
        is EditorRequest.TaskEdit -> TaskEditor(
            request.task, data,
            onDismiss = onDismiss,
            onSave = { vm.saveTask(it); onDismiss() },
            onDelete = { vm.deleteTask(it); onDismiss() },
        )

        is EditorRequest.RoutineEdit -> RoutineEditor(
            request.routine,
            onDismiss = onDismiss,
            onSave = { vm.saveRoutine(it); onDismiss() },
            onDelete = { vm.deleteRoutine(it); onDismiss() },
        )

        is EditorRequest.EventEdit -> EventEditor(
            request.event, data,
            onDismiss = onDismiss,
            onSave = { vm.saveEvent(it); onDismiss() },
            onDelete = { vm.deleteEvent(it); onDismiss() },
        )

        is EditorRequest.ProjectEdit -> ProjectEditor(
            request.project, data,
            onDismiss = onDismiss,
            onSave = { vm.saveProject(it); onDismiss() },
        )

        is EditorRequest.SubjectEdit -> SubjectEditor(
            request.subject, data,
            onDismiss = onDismiss,
            onSave = { subject, sessions -> vm.saveSubject(subject, sessions); onDismiss() },
            onDelete = { vm.deleteSubject(it); onDismiss() },
        )
    }
}

// ---------------------------------------------------------------- hojas

@Composable
private fun ChooserSheet(
    day: LocalDate,
    data: FolioData,
    onDismiss: () -> Unit,
    onPick: (EditorRequest) -> Unit,
) {
    val palette = Folio.colors
    val options = listOf(
        Triple(Icons.Rounded.TaskAlt, "Tarea", "Algo por hacer, con o sin fecha") to newTask(day),
        Triple(Icons.Rounded.GridView, "Rutina", "Un hábito que se repite y llena tu grid") to EditorRequest.RoutineEdit(
            Routine(name = "", color = SwatchColors[data.routines.size % SwatchColors.size], minute = 7 * 60),
        ),
        Triple(Icons.Rounded.Cake, "Cumpleaños", "Se repite cada año") to newEvent(EventKind.BIRTHDAY, day),
        Triple(Icons.Rounded.Event, "Evento", "Cita, reunión o fecha importante") to newEvent(EventKind.EVENT, day),
        Triple(Icons.Rounded.School, "Parcial / examen", "Te avisa un día antes") to newEvent(
            EventKind.EXAM, day,
            data.projects.firstOrNull { it.kind == ProjectKind.UNIVERSITY }?.id,
        ),
        Triple(Icons.Rounded.AutoStories, "Materia", "Clase con horario, salón e intensidad") to newSubject(data),
        Triple(Icons.Rounded.FolderOpen, "Proyecto", "Agrupa tareas y subproyectos") to EditorRequest.ProjectEdit(
            Project(name = "", color = SwatchColors[data.projects.size % SwatchColors.size]),
        ),
    )
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text(
                "¿Qué quieres agregar?",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
            )
            Text(
                "Para el ${weekdayName(day).lowercase()} ${shortDate(day)}",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp),
            )
            options.forEach { (info, request) ->
                val (icon, title, subtitle) = info
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(palette.radius))
                        .clickable { onPick(request) }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconDot(icon, MaterialTheme.colorScheme.primary, 40.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskEditor(
    initial: Task,
    data: FolioData,
    onDismiss: () -> Unit,
    onSave: (Task) -> Unit,
    onDelete: (Task) -> Unit,
) {
    var title by remember { mutableStateOf(initial.title) }
    var projectId by remember { mutableStateOf(initial.projectId) }
    var date by remember { mutableStateOf(initial.dueDay?.let(::dayOf)) }
    var minute by remember { mutableStateOf(initial.dueMinute) }
    var remind by remember { mutableStateOf(initial.remind) }
    var alert by remember { mutableStateOf(initial.alert) }
    var notes by remember { mutableStateOf(initial.notes) }

    EditorSheet(
        title = if (initial.id == 0L) "Nueva tarea" else "Editar tarea",
        onDismiss = onDismiss,
        onDelete = if (initial.id != 0L) ({ onDelete(initial) }) else null,
        saveEnabled = title.isNotBlank(),
        onSave = {
            onSave(
                initial.copy(
                    title = title.trim(),
                    projectId = projectId,
                    dueDay = date?.toEpochDay(),
                    dueMinute = if (date != null) minute else null,
                    remind = remind,
                    alert = alert,
                    notes = notes.trim(),
                ),
            )
        },
    ) {
        TitleField(title, { title = it }, "¿Qué hay que hacer?")
        ProjectPicker(data, projectId, { projectId = it })
        DateField("Sin fecha", date, { date = it })
        if (date != null) {
            TimeField("Todo el día", minute, { minute = it })
            AlertSection(
                remind, { remind = it }, alert, { alert = it },
                offsetOptions = TaskOffsets,
                allowInsist = true,
                previewKind = ReminderKind.TASK,
                previewTitle = title,
                previewColor = (projectId?.let { data.projectById[it]?.color } ?: 0xFF1F7A4D).toInt(),
                previewPhoto = data.photoFor(projectId),
                subtitle = if (minute == null) "Sin hora: avisa a las 09:00" else null,
            )
        }
        OutlinedTextField(
            notes, { notes = it },
            label = { Text("Notas o enlace") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
        )
    }
}

@Composable
private fun RoutineEditor(
    initial: Routine,
    onDismiss: () -> Unit,
    onSave: (Routine) -> Unit,
    onDelete: (Routine) -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var days by remember { mutableStateOf(initial.days) }
    var color by remember { mutableStateOf(initial.color) }
    var minute by remember { mutableStateOf(initial.minute) }
    var remind by remember { mutableStateOf(initial.remind) }
    var alert by remember { mutableStateOf(initial.alert) }

    EditorSheet(
        title = if (initial.id == 0L) "Nueva rutina" else "Editar rutina",
        onDismiss = onDismiss,
        onDelete = if (initial.id != 0L) ({ onDelete(initial) }) else null,
        saveEnabled = name.isNotBlank() && days != 0,
        onSave = { onSave(initial.copy(name = name.trim(), days = days, color = color, minute = minute, remind = remind, alert = alert)) },
    ) {
        TitleField(name, { name = it }, "Ej. Meditar 10 min, leer, gimnasio")
        FieldLabel("Días")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DayLetters.forEachIndexed { i, letter ->
                val on = days and (1 shl i) != 0
                DayChip(letter, on, Modifier.weight(1f)) { days = days xor (1 shl i) }
            }
        }
        FieldLabel("Color")
        ColorSwatches(color) { color = it }
        TimeField("Sin hora", minute, { minute = it })
        if (minute != null) {
            AlertSection(
                remind, { remind = it }, alert, { alert = it },
                offsetOptions = RoutineOffsets,
                allowInsist = true,
                previewKind = ReminderKind.ROUTINE,
                previewTitle = name,
                previewColor = color.toInt(),
                subtitle = "Los días marcados",
            )
        }
    }
}

@Composable
private fun EventEditor(
    initial: Event,
    data: FolioData,
    onDismiss: () -> Unit,
    onSave: (Event) -> Unit,
    onDelete: (Event) -> Unit,
) {
    var kind by remember { mutableStateOf(initial.kind) }
    var title by remember { mutableStateOf(initial.title) }
    var date by remember { mutableStateOf(initial.date()) }
    var yearly by remember { mutableStateOf(initial.yearly) }
    var yearKnown by remember { mutableStateOf(initial.yearKnown) }
    var minute by remember { mutableStateOf(initial.minute) }
    var remind by remember { mutableStateOf(initial.remind) }
    var alert by remember { mutableStateOf(initial.alert) }
    var projectId by remember { mutableStateOf(initial.projectId) }
    var notes by remember { mutableStateOf(initial.notes) }

    EditorSheet(
        title = (if (initial.id == 0L) "Nuevo: " else "Editar: ") + kindLabel(kind).lowercase(),
        onDismiss = onDismiss,
        onDelete = if (initial.id != 0L) ({ onDelete(initial) }) else null,
        saveEnabled = title.isNotBlank(),
        onSave = {
            onSave(
                initial.copy(
                    kind = kind, title = title.trim(), day = date.toEpochDay(), yearly = yearly,
                    yearKnown = yearKnown, minute = minute, remind = remind,
                    remindDaysBefore = 0, projectId = projectId, notes = notes.trim(), alert = alert,
                ),
            )
        },
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EventKind.entries.forEach { k ->
                FilterChip(
                    selected = kind == k,
                    onClick = {
                        kind = k
                        if (k == EventKind.BIRTHDAY) yearly = true
                    },
                    label = { Text(kindLabel(k)) },
                )
            }
        }
        TitleField(
            title, { title = it },
            when (kind) {
                EventKind.BIRTHDAY -> "Nombre de la persona"
                EventKind.EXAM -> "Materia o tema"
                EventKind.EVENT -> "Título del evento"
            },
        )
        DateField(if (kind == EventKind.BIRTHDAY) "Fecha de nacimiento" else "Fecha", date, { it?.let { d -> date = d } }, allowClear = false)
        if (kind == EventKind.BIRTHDAY) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(yearKnown, { yearKnown = it })
                Text("Sé el año (para mostrar la edad)", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            SwitchRow("Repetir cada año", null, yearly) { yearly = it }
            TimeField("Todo el día", minute, { minute = it })
        }
        if (kind != EventKind.BIRTHDAY) ProjectPicker(data, projectId, { projectId = it })
        AlertSection(
            remind, { remind = it }, alert, { alert = it },
            offsetOptions = if (kind == EventKind.BIRTHDAY) BirthdayOffsets else EventOffsets,
            allowInsist = false,
            previewKind = ReminderKind.EVENT,
            previewTitle = if (kind == EventKind.BIRTHDAY) "Cumpleaños de $title" else title,
            previewColor = kindColor(kind).toArgb(),
            previewPhoto = if (kind != EventKind.BIRTHDAY) data.photoFor(projectId) else null,
            subtitle = if (minute == null || kind == EventKind.BIRTHDAY) "Sin hora: avisa a las 09:00" else null,
        )
        OutlinedTextField(notes, { notes = it }, label = { Text("Notas") }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ProjectEditor(
    initial: Project,
    data: FolioData,
    onDismiss: () -> Unit,
    onSave: (Project) -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var kind by remember { mutableStateOf(initial.kind) }
    var parentId by remember { mutableStateOf(initial.parentId) }
    var color by remember { mutableStateOf(initial.color) }
    var description by remember { mutableStateOf(initial.description) }
    var photo by remember { mutableStateOf(initial.photo) }
    val excluded = remember(initial.id) {
        if (initial.id == 0L) emptySet() else data.descendantIds(initial.id) + initial.id
    }

    EditorSheet(
        title = if (initial.id == 0L) "Nuevo proyecto" else "Editar proyecto",
        onDismiss = onDismiss,
        onDelete = null,
        saveEnabled = name.isNotBlank(),
        onSave = {
            onSave(
                initial.copy(
                    name = name.trim(), kind = kind, parentId = parentId, color = color,
                    description = description.trim(),
                    photo = photo,
                    sortOrder = if (initial.id == 0L) data.projects.size else initial.sortOrder,
                ),
            )
        },
    ) {
        TitleField(name, { name = it }, "Nombre")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(kind == ProjectKind.PROJECT, { kind = ProjectKind.PROJECT }, label = { Text("Proyecto") })
            FilterChip(kind == ProjectKind.UNIVERSITY, { kind = ProjectKind.UNIVERSITY }, label = { Text("Universidad") })
        }
        ProjectPicker(data, parentId, { parentId = it }, noneLabel = "Proyecto principal", label = "Dentro de", excluded = excluded)
        FieldLabel("Foto")
        PhotoPicker(name, color, photo) { photo = it }
        FieldLabel("Color")
        ColorSwatches(color) { color = it }
        OutlinedTextField(
            description, { description = it },
            label = { Text("Descripción / ideas") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
        )
    }
}

// ---------------------------------------------------------------- piezas

/** Foto del proyecto: se ve en la lista, en las tareas y en los avisos. */
@Composable
private fun PhotoPicker(name: String, color: Long, photo: String?, onChange: (String?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            loading = true
            scope.launch {
                val encoded = encodePhoto(context, uri)
                loading = false
                if (encoded != null) onChange(encoded)
                else Toast.makeText(context, "No se pudo abrir esa imagen", Toast.LENGTH_SHORT).show()
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        ProjectBadge(name.ifBlank { "?" }, Color(color), 56.dp, photo)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            PickerRow(
                Icons.Rounded.AddPhotoAlternate,
                when {
                    loading -> "Cargando…"
                    photo == null -> "Elegir foto"
                    else -> "Cambiar foto"
                },
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onClear = photo?.let { { onChange(null) } },
                clearLabel = "Quitar foto",
            )
        }
    }
}

@Composable
internal fun EditorSheet(
    title: String,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    saveEnabled: Boolean,
    onSave: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (onDelete != null) {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Rounded.Delete, "Eliminar", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
            content()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = onDismiss) { Text("Cancelar") }
                Button(onClick = onSave, enabled = saveEnabled) { Text("Guardar") }
            }
        }
    }
    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Eliminar?") },
            text = { Text("Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
internal fun TitleField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value, onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = Folio.colors.muted)
}

@Composable
internal fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Switch) { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Folio.colors.muted)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** Fila clicable con icono que abre un selector. */
@Composable
internal fun PickerRow(icon: ImageVector, text: String, onClick: () -> Unit, onClear: (() -> Unit)? = null, clearLabel: String = "Quitar") {
    val palette = Folio.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(palette.radius * 3 / 4),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.heightIn(min = 52.dp).padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = palette.muted)
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (onClear != null) {
                IconButton(onClick = onClear) { Icon(Icons.Rounded.Close, clearLabel, tint = palette.muted) }
            }
        }
    }
}

@Composable
private fun DateField(emptyLabel: String, date: LocalDate?, onChange: (LocalDate?) -> Unit, allowClear: Boolean = true) {
    var open by remember { mutableStateOf(false) }
    PickerRow(
        Icons.Rounded.CalendarMonth,
        date?.let { "${weekdayName(it)} ${shortDate(it)} ${it.year}" } ?: emptyLabel,
        onClick = { open = true },
        onClear = if (allowClear && date != null) ({ onChange(null) }) else null,
        clearLabel = "Quitar fecha",
    )
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (date ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text("Aceptar") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancelar") } },
        ) { DatePicker(state) }
    }
}

@Composable
internal fun TimeField(emptyLabel: String, minute: Int?, onChange: (Int?) -> Unit, allowClear: Boolean = true) {
    var open by remember { mutableStateOf(false) }
    PickerRow(
        Icons.Rounded.Schedule,
        minute?.let { minuteLabel(it) } ?: emptyLabel,
        onClick = { open = true },
        onClear = if (allowClear && minute != null) ({ onChange(null) }) else null,
        clearLabel = "Quitar hora",
    )
    if (open) {
        val state = rememberTimePickerState(
            initialHour = (minute ?: 9 * 60) / 60,
            initialMinute = (minute ?: 0) % 60,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = { onChange(state.hour * 60 + state.minute); open = false }) { Text("Aceptar") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancelar") } },
            text = { TimePicker(state) },
        )
    }
}

@Composable
internal fun ProjectPicker(
    data: FolioData,
    selected: Long?,
    onChange: (Long?) -> Unit,
    noneLabel: String = "Sin proyecto",
    label: String? = null,
    excluded: Set<Long> = emptySet(),
) {
    var open by remember { mutableStateOf(false) }
    val tree = remember(data.projects) { data.projectTree() }
    val current = selected?.let { data.projectById[it] }
    Box {
        PickerRow(
            Icons.Rounded.FolderOpen,
            (label?.let { "$it: " } ?: "") + (current?.name ?: noneLabel),
            onClick = { open = true },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(noneLabel) }, onClick = { onChange(null); open = false })
            tree.filter { it.project.id !in excluded }.forEach { node ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.width((node.depth * 16).dp))
                            Box(Modifier.size(10.dp).clip(CircleShape).background(Color(node.project.color)))
                            Spacer(Modifier.width(10.dp))
                            Text(node.project.name)
                        }
                    },
                    onClick = { onChange(node.project.id); open = false },
                )
            }
        }
    }
}

@Composable
internal fun DayChip(letter: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val palette = Folio.colors
    val bg = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else palette.ink
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(palette.radius / 2))
            .background(bg)
            .border(1.dp, if (selected) bg else MaterialTheme.colorScheme.outline, RoundedCornerShape(palette.radius / 2))
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Text(letter, color = fg, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun ColorSwatches(selected: Long, onPick: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwatchColors.forEach { c ->
            val isSel = c == selected
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(c))
                    .clickable(role = Role.RadioButton) { onPick(c) }
                    .semantics {
                        contentDescription = "Color"
                        this.selected = isSel
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (isSel) Icon(Icons.Rounded.Check, null, tint = Color.White)
            }
        }
    }
}
