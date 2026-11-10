package com.example.folio.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.folio.ui.screens.CalendarScreen
import com.example.folio.ui.screens.ProjectDetailScreen
import com.example.folio.ui.screens.ProjectsScreen
import com.example.folio.ui.screens.RoutinesScreen
import com.example.folio.ui.screens.SettingsScreen
import com.example.folio.ui.screens.TodayScreen
import com.example.folio.ui.theme.Folio
import com.example.folio.notify.ReminderKind
import com.example.folio.util.dayOf

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    TODAY("hoy", "Hoy", Icons.Rounded.WbSunny),
    CALENDAR("calendario", "Calendario", Icons.Rounded.CalendarMonth),
    PROJECTS("proyectos", "Proyectos", Icons.Rounded.FolderOpen),
    ROUTINES("rutinas", "Rutinas", Icons.Rounded.GridView),
    SETTINGS("ajustes", "Ajustes", Icons.Rounded.Tune),
}

@Composable
fun FolioAppUi(vm: FolioViewModel) {
    val palette = Folio.colors
    val data by vm.data.collectAsStateWithLifecycle()
    val design by vm.design.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    var editor by remember { mutableStateOf<EditorRequest?>(null) }
    val open: (EditorRequest) -> Unit = { editor = it }

    // Desde un widget: abrir el editor del elemento tocado, o el selector de "nuevo".
    val widgetOpen by vm.widgetOpen.collectAsStateWithLifecycle()
    LaunchedEffect(widgetOpen, data.loaded) {
        val request = widgetOpen ?: return@LaunchedEffect
        if (!data.loaded) return@LaunchedEffect
        editor = when (request.kind) {
            null -> EditorRequest.Chooser(dayOf(request.day))
            ReminderKind.TASK -> data.tasks.firstOrNull { it.id == request.id }?.let { EditorRequest.TaskEdit(it) }
            ReminderKind.ROUTINE -> data.routines.firstOrNull { it.id == request.id }?.let { EditorRequest.RoutineEdit(it) }
            ReminderKind.EVENT -> data.events.firstOrNull { it.id == request.id }?.let { EditorRequest.EventEdit(it) }
        } ?: editor
        vm.widgetOpen.value = null
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = palette.card, tonalElevation = 0.dp) {
                Tab.entries.forEach { tab ->
                    val selected = route == tab.route ||
                        (tab == Tab.PROJECTS && route?.startsWith("proyecto/") == true)
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            nav.navigate(tab.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, null) },
                        label = { Text(tab.label, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = palette.onSoft,
                            selectedTextColor = palette.ink,
                            indicatorColor = palette.soft,
                            unselectedIconColor = palette.muted,
                            unselectedTextColor = palette.muted,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Tab.TODAY.route, modifier = Modifier.padding(padding)) {
            composable(Tab.TODAY.route) {
                TodayScreen(data, vm::toggleTask, vm::toggleRoutine, open)
            }
            composable(Tab.CALENDAR.route) {
                CalendarScreen(data, vm::toggleTask, vm::toggleRoutine, open)
            }
            composable(Tab.PROJECTS.route) {
                ProjectsScreen(data, onOpenProject = { nav.navigate("proyecto/$it") }, onOpen = open)
            }
            composable("proyecto/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                ProjectDetailScreen(
                    data = data,
                    projectId = entry.arguments?.getLong("id") ?: -1,
                    onBack = { nav.popBackStack() },
                    onOpenProject = { nav.navigate("proyecto/$it") },
                    onToggleTask = vm::toggleTask,
                    onOpen = open,
                    onDelete = { vm.deleteProject(it); nav.popBackStack() },
                )
            }
            composable(Tab.ROUTINES.route) {
                RoutinesScreen(data, vm::toggleRoutine, open)
            }
            composable(Tab.SETTINGS.route) {
                SettingsScreen(design, vm::setDesign)
            }
        }
    }

    editor?.let { request ->
        EditorHost(request, data, vm, onDismiss = { editor = null }, onSwitch = { editor = it })
    }
}
