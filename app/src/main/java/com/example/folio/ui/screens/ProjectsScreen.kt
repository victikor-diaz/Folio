package com.example.folio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.folio.data.EventKind
import com.example.folio.data.Project
import com.example.folio.data.ProjectKind
import com.example.folio.data.Task
import com.example.folio.ui.EditorRequest
import com.example.folio.ui.FolioData
import com.example.folio.ui.components.EmptyState
import com.example.folio.ui.components.EventRow
import com.example.folio.ui.components.FolioCard
import com.example.folio.ui.components.ProjectBadge
import com.example.folio.ui.components.ScreenHeader
import com.example.folio.ui.components.SectionTitle
import com.example.folio.ui.components.TaskRow
import com.example.folio.ui.newEvent
import com.example.folio.ui.newTask
import com.example.folio.ui.theme.Folio
import java.time.LocalDate

private enum class ProjectFilter(val label: String) { ALL("Todos"), PROJECTS("Proyectos"), UNIVERSITY("Universidad") }

@Composable
fun ProjectsScreen(
    data: FolioData,
    onOpenProject: (Long) -> Unit,
    onOpen: (EditorRequest) -> Unit,
) {
    val palette = Folio.colors
    var filter by rememberSaveable { mutableStateOf(ProjectFilter.ALL) }
    val expanded = remember { mutableStateMapOf<Long, Boolean>() }
    val roots = data.children(null)
    val visibleRoots = roots.filter {
        when (filter) {
            ProjectFilter.ALL -> true
            ProjectFilter.PROJECTS -> it.kind == ProjectKind.PROJECT
            ProjectFilter.UNIVERSITY -> it.kind == ProjectKind.UNIVERSITY
        }
    }
    val pending = data.tasks.count { !it.done }
    val uniIds = roots.filter { it.kind == ProjectKind.UNIVERSITY }.flatMap { data.descendantIds(it.id) + it.id }.toSet()
    val uniPending = data.tasks.count { !it.done && it.projectId in uniIds }
    val load = remember(data) { roots.map { it to data.pendingIn(it.id) }.filter { it.second > 0 }.sortedByDescending { it.second } }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { ScreenHeader("Proyectos", "Todo lo que tienes entre manos") }
            item {
                FolioCard(Modifier.fillMaxWidth()) {
                    Row {
                        Stat("${roots.count { it.kind == ProjectKind.PROJECT }}", "proyectos", Modifier.weight(1f))
                        Stat("$pending", "tareas pendientes", Modifier.weight(1f))
                        Stat("$uniPending", "de universidad", Modifier.weight(1f))
                    }
                    if (load.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Text("Dónde está tu carga", style = MaterialTheme.typography.labelLarge, color = palette.muted)
                        Spacer(Modifier.height(8.dp))
                        val max = load.first().second
                        load.take(8).forEach { (p, n) -> LoadBar(p, n, max) }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProjectFilter.entries.forEach { f ->
                        FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) })
                    }
                }
            }
            visibleRoots.forEach { root ->
                val rows = buildList {
                    add(root to 0)
                    fun walk(p: Project, depth: Int) {
                        if (expanded[p.id] != true) return
                        data.children(p.id).forEach { child -> add(child to depth); walk(child, depth + 1) }
                    }
                    walk(root, 1)
                }
                items(rows, key = { it.first.id }) { (p, depth) ->
                    val hasChildren = data.projects.any { it.parentId == p.id }
                    ProjectRow(
                        project = p,
                        depth = depth,
                        pending = data.pendingIn(p.id),
                        hasChildren = hasChildren,
                        expanded = expanded[p.id] == true,
                        onToggleExpand = { expanded[p.id] = expanded[p.id] != true },
                        onClick = { onOpenProject(p.id) },
                    )
                }
            }
            if (visibleRoots.isEmpty()) {
                item { EmptyState(Icons.Rounded.FolderOpen, "Sin proyectos aquí", "Toca + para crear uno.") }
            }
        }
        FloatingActionButton(
            onClick = {
                onOpen(
                    EditorRequest.ProjectEdit(
                        Project(
                            name = "",
                            color = com.example.folio.ui.SwatchColors[data.projects.size % com.example.folio.ui.SwatchColors.size],
                            kind = if (filter == ProjectFilter.UNIVERSITY) ProjectKind.UNIVERSITY else ProjectKind.PROJECT,
                        ),
                    ),
                )
            },
            containerColor = palette.strong,
            contentColor = palette.onStrong,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) { Icon(Icons.Rounded.Add, "Nuevo proyecto") }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    val palette = Folio.colors
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = palette.ink)
        Text(label, style = MaterialTheme.typography.bodySmall, color = palette.muted)
    }
}

@Composable
private fun LoadBar(project: Project, count: Int, max: Int) {
    val palette = Folio.colors
    // Nombre arriba y barra a todo el ancho debajo: los nombres largos se leen completos.
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                project.name,
                style = MaterialTheme.typography.bodySmall,
                color = palette.ink,
                modifier = Modifier.weight(1f),
            )
            Text("$count", style = MaterialTheme.typography.labelMedium, color = palette.muted, modifier = Modifier.padding(start = 12.dp))
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(palette.heat[0])) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(count.toFloat() / max)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(project.color)),
            )
        }
    }
}

@Composable
private fun ProjectRow(
    project: Project,
    depth: Int,
    pending: Int,
    hasChildren: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onClick: () -> Unit,
) {
    val palette = Folio.colors
    FolioCard(Modifier.fillMaxWidth().padding(start = (depth * 20).dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 40.dp)) {
            ProjectBadge(project.name, Color(project.color), if (depth == 0) 40.dp else 32.dp, project.photo)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(project.name, style = MaterialTheme.typography.titleSmall, color = palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = buildList {
                    if (project.kind == ProjectKind.UNIVERSITY) add("Universidad")
                    add(if (pending == 0) "Al día" else if (pending == 1) "1 pendiente" else "$pending pendientes")
                }.joinToString(" · ")
                Text(sub, style = MaterialTheme.typography.bodySmall, color = palette.muted)
            }
            if (hasChildren) {
                IconButton(onClick = onToggleExpand) {
                    Icon(
                        if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        if (expanded) "Ocultar subproyectos" else "Ver subproyectos",
                        tint = palette.muted,
                    )
                }
            }
        }
    }
}

@Composable
fun ProjectDetailScreen(
    data: FolioData,
    projectId: Long,
    onBack: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onToggleTask: (Task) -> Unit,
    onOpen: (EditorRequest) -> Unit,
    onDelete: (Project) -> Unit,
) {
    val palette = Folio.colors
    val project = data.projectById[projectId]
    if (project == null) {
        if (data.loaded) EmptyState(Icons.Rounded.FolderOpen, "Proyecto no encontrado", "Puede que lo hayas eliminado.")
        return
    }
    val today = remember { LocalDate.now() }
    var showDone by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val tasks = data.tasks.filter { it.projectId == project.id }
    val pendingTasks = tasks.filter { !it.done }.sortedWith(compareBy(nullsLast<Long>()) { it.dueDay })
    val doneTasks = tasks.filter { it.done }
    val subprojects = data.children(project.id)
    val events = data.events.filter { it.projectId == project.id }
        .mapNotNull { e -> e.nextOccurrence(today)?.let { e to it } }
        .sortedBy { it.second }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { onOpen(EditorRequest.ProjectEdit(project)) }) { Icon(Icons.Rounded.Edit, "Editar proyecto") }
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Rounded.Delete, "Eliminar proyecto", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProjectBadge(project.name, Color(project.color), 56.dp, project.photo)
                Spacer(Modifier.width(14.dp))
                Column {
                    val crumbs = data.breadcrumb(project)
                    if (crumbs.isNotEmpty()) {
                        Text(crumbs.joinToString(" › ") { it.name }, style = MaterialTheme.typography.bodySmall, color = palette.muted)
                    }
                    Text(project.name, style = MaterialTheme.typography.headlineSmall, color = palette.ink)
                    Text(
                        (if (project.kind == ProjectKind.UNIVERSITY) "Universidad · " else "") +
                            "${data.pendingIn(project.id)} pendientes en total",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
            }
        }
        if (project.description.isNotBlank()) {
            item {
                FolioCard(Modifier.fillMaxWidth()) {
                    Text("Ideas y notas", style = MaterialTheme.typography.labelLarge, color = palette.muted)
                    Spacer(Modifier.height(4.dp))
                    Text(project.description, style = MaterialTheme.typography.bodyMedium, color = palette.ink)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onOpen(newTask(null, project.id)) }) {
                    Icon(Icons.Rounded.TaskAlt, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Tarea")
                }
                OutlinedButton(onClick = {
                    onOpen(EditorRequest.ProjectEdit(Project(name = "", parentId = project.id, color = project.color, kind = project.kind)))
                }) {
                    Icon(Icons.Rounded.FolderOpen, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Subproyecto")
                }
                if (project.kind == ProjectKind.UNIVERSITY) {
                    OutlinedButton(onClick = { onOpen(newEvent(EventKind.EXAM, today, project.id)) }) {
                        Icon(Icons.Rounded.School, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Parcial")
                    }
                }
            }
        }
        if (subprojects.isNotEmpty()) {
            item { SectionTitle("Subproyectos", trailing = "${subprojects.size}") }
            items(subprojects, key = { "p${it.id}" }) { p ->
                ProjectRow(p, 0, data.pendingIn(p.id), false, false, {}, { onOpenProject(p.id) })
            }
        }
        if (events.isNotEmpty()) {
            item { SectionTitle("Próximas fechas") }
            items(events, key = { "e${it.first.id}" }) { (e, date) ->
                EventRow(e, date, null, { onOpen(EditorRequest.EventEdit(e)) })
            }
        }
        item { SectionTitle("Tareas", trailing = "${pendingTasks.size} pendientes") }
        items(pendingTasks, key = { "t${it.id}" }) { t ->
            TaskRow(t, null, { onToggleTask(t) }, { onOpen(EditorRequest.TaskEdit(t)) }, showDate = true)
        }
        if (pendingTasks.isEmpty()) {
            item { Text("Nada pendiente aquí.", style = MaterialTheme.typography.bodyMedium, color = palette.muted) }
        }
        if (doneTasks.isNotEmpty()) {
            item {
                TextButton(onClick = { showDone = !showDone }) {
                    Text(if (showDone) "Ocultar completadas" else "Ver completadas (${doneTasks.size})")
                }
            }
            if (showDone) {
                items(doneTasks, key = { "d${it.id}" }) { t ->
                    TaskRow(t, null, { onToggleTask(t) }, { onOpen(EditorRequest.TaskEdit(t)) })
                }
            }
        }
    }

    if (confirmDelete) {
        val subCount = data.descendantIds(project.id).size
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Eliminar ${project.name}?") },
            text = {
                Text(
                    (if (subCount > 0) "También se eliminarán sus $subCount subproyectos. " else "") +
                        "Sus tareas no se borran: quedan sin proyecto.",
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete(project) }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}
