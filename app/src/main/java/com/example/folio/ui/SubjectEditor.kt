package com.example.folio.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.folio.data.ClassSession
import com.example.folio.data.Subject
import com.example.folio.ui.theme.ClashColor
import com.example.folio.ui.theme.Folio
import com.example.folio.util.DayLetters
import com.example.folio.util.minuteLabel
import com.example.folio.util.weekdayLong

@Composable
internal fun SubjectEditor(
    initial: Subject,
    data: FolioData,
    onDismiss: () -> Unit,
    onSave: (Subject, List<ClassSession>) -> Unit,
    onDelete: (Subject) -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var projectId by remember { mutableStateOf(initial.projectId) }
    var color by remember { mutableStateOf(initial.color) }
    var notes by remember { mutableStateOf(initial.notes) }
    var hours by remember { mutableStateOf(initial.weeklyMinutes?.let(::hoursText).orEmpty()) }
    val blocks = remember { mutableStateListOf<TimeBlock>().apply { addAll(toBlocks(data.sessionsOf(initial.id))) } }
    val scheduled = blocks.sumOf { it.days.size * it.minutes }
    val hoursValid = hours.isBlank() || parseHours(hours) != null

    EditorSheet(
        title = if (initial.id == 0L) "Nueva materia" else "Editar materia",
        onDismiss = onDismiss,
        onDelete = if (initial.id != 0L) ({ onDelete(initial) }) else null,
        saveEnabled = name.isNotBlank() && hoursValid && blocks.all { it.isValid },
        onSave = {
            onSave(
                initial.copy(
                    name = name.trim(), projectId = projectId, color = color,
                    weeklyMinutes = parseHours(hours), notes = notes.trim(),
                ),
                blocks.flatMap { it.toSessions() },
            )
        },
    ) {
        TitleField(name, { name = it }, "Nombre de la materia")
        ProjectPicker(data, projectId, { projectId = it }, noneLabel = "Sin universidad", label = "Universidad")
        OutlinedTextField(
            hours, { hours = it },
            label = { Text("Intensidad horaria (horas por semana)") },
            placeholder = { Text(if (scheduled > 0) hoursText(scheduled) else "Ej. 4") },
            supportingText = {
                Text(
                    when {
                        !hoursValid -> "Escribe un número, p. ej. 4 o 4,5"
                        scheduled == 0 -> "Si la dejas vacía, se usa la que sume el horario."
                        else -> "En el horario suma ${durationLabel(scheduled)}."
                    },
                )
            },
            isError = !hoursValid,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        FieldLabel("Color")
        ColorSwatches(color) { color = it }

        FieldLabel("Horario")
        blocks.forEachIndexed { i, block ->
            // Cruces con otras materias y con los demás horarios de esta misma.
            val others = data.sessions.filter { it.subjectId != initial.id }
                .mapNotNull { o -> data.subjectById[o.subjectId]?.let { o to it.name } } +
                blocks.filterIndexed { j, _ -> j != i }.flatMap { it.toSessions() }.map { it to name.ifBlank { "esta materia" } }
            val clashes = others.filter { (o, _) ->
                o.dayOfWeek in block.days && o.startMinute < block.end && block.start < o.endMinute
            }.sortedBy { it.first.dayOfWeek }
            BlockCard(
                block = block,
                clashes = clashes.map { (o, n) ->
                    "$n (${DayLetters[o.dayOfWeek - 1]} ${minuteLabel(o.startMinute)}–${minuteLabel(o.endMinute)})"
                },
                onChange = { blocks[i] = it },
                onRemove = { blocks.removeAt(i) },
            )
        }
        TextButton(onClick = { blocks += blocks.lastOrNull()?.copy(days = emptySet(), ids = emptyMap()) ?: TimeBlock() }) {
            Icon(Icons.Rounded.Add, null)
            Spacer(Modifier.width(6.dp))
            Text(if (blocks.isEmpty()) "Agregar horario" else "Agregar otro horario")
        }
        if (blocks.isNotEmpty()) {
            Text(
                "Usa otro horario si algún día la clase es a otra hora o en otro salón.",
                style = MaterialTheme.typography.bodySmall,
                color = Folio.colors.muted,
            )
        }
        OutlinedTextField(notes, { notes = it }, label = { Text("Notas") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
    }
}

/**
 * Un horario que se repite: los mismos días a la misma hora y en el mismo salón
 * (p. ej. lunes, miércoles y viernes de 13:00 a 14:30). Se guarda como una clase por día.
 */
private data class TimeBlock(
    val days: Set<Int> = emptySet(),
    val start: Int = 7 * 60,
    val end: Int = 9 * 60,
    val room: String = "",
    /** Id de la clase ya guardada de cada día, para no recrearla al editar. */
    val ids: Map<Int, Long> = emptyMap(),
) {
    val minutes get() = (end - start).coerceAtLeast(0)
    val isValid get() = days.isNotEmpty() && end > start

    fun toSessions() = days.sorted().map { d ->
        ClassSession(id = ids[d] ?: 0, subjectId = 0, dayOfWeek = d, startMinute = start, endMinute = end, room = room)
    }
}

private fun toBlocks(sessions: List<ClassSession>): List<TimeBlock> =
    sessions.groupBy { Triple(it.startMinute, it.endMinute, it.room) }.map { (key, list) ->
        TimeBlock(
            days = list.map { it.dayOfWeek }.toSet(),
            start = key.first,
            end = key.second,
            room = key.third,
            ids = list.associate { it.dayOfWeek to it.id },
        )
    }

@Composable
private fun BlockCard(block: TimeBlock, clashes: List<String>, onChange: (TimeBlock) -> Unit, onRemove: () -> Unit) {
    val palette = Folio.colors
    val badTime = block.end <= block.start
    Surface(
        shape = RoundedCornerShape(palette.radius),
        color = palette.soft.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, if (block.isValid) palette.border else MaterialTheme.colorScheme.error),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (block.days.isEmpty()) "Elige los días" else daysSentence(block.days),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (block.days.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Close, "Quitar este horario", tint = palette.muted)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DayLetters.forEachIndexed { i, letter ->
                    val d = i + 1
                    DayChip(letter, d in block.days, Modifier.weight(1f)) {
                        onChange(block.copy(days = if (d in block.days) block.days - d else block.days + d))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    TimeField("Inicio", block.start, { m ->
                        m?.let {
                            // Mover el inicio arrastra el fin para conservar la duración.
                            val length = block.minutes.takeIf { d -> d > 0 } ?: 120
                            onChange(block.copy(start = it, end = (it + length).coerceAtMost(LAST_MINUTE)))
                        }
                    }, allowClear = false)
                }
                Box(Modifier.weight(1f)) {
                    TimeField("Fin", block.end, { m -> m?.let { onChange(block.copy(end = it)) } }, allowClear = false)
                }
            }
            if (badTime) {
                Text("La clase debe terminar después de empezar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            } else if (block.days.isNotEmpty()) {
                Text(
                    "${durationLabel(block.minutes)} por clase · ${durationLabel(block.minutes * block.days.size)} a la semana",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
            if (clashes.isNotEmpty()) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.WarningAmber, null, tint = ClashColor, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Se cruza con " + clashes.joinToString(", ") + ". Puedes guardarlo igual.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ClashColor,
                    )
                }
            }
            OutlinedTextField(
                block.room, { onChange(block.copy(room = it)) },
                label = { Text("Salón") },
                placeholder = { Text("Ej. Claustro 302, aula virtual") },
                leadingIcon = { Icon(Icons.Rounded.MeetingRoom, null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private const val LAST_MINUTE = 23 * 60 + 59

/** "Lunes, miércoles y viernes". */
private fun daysSentence(days: Set<Int>): String {
    val names = days.sorted().map { weekdayLong(it) }
    val text = if (names.size == 1) names[0] else names.dropLast(1).joinToString(", ") + " y " + names.last()
    return text.lowercase().replaceFirstChar { it.uppercase() }
}

private fun parseHours(text: String): Int? {
    val h = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
    return if (h in 0.0..168.0) Math.round(h * 60).toInt() else null
}

private fun hoursText(minutes: Int): String =
    if (minutes % 60 == 0) "${minutes / 60}" else "%.1f".format(minutes / 60.0).replace('.', ',')
