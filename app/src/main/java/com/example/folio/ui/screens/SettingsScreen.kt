package com.example.folio.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.credentials.exceptions.GetCredentialCancellationException
import kotlinx.coroutines.launch
import com.example.folio.FolioApplication
import com.example.folio.data.AlertSettings
import com.example.folio.notify.AlertPayload
import com.example.folio.notify.Notifications
import com.example.folio.notify.ReminderKind
import com.example.folio.ui.components.FolioCard
import com.example.folio.ui.components.FolioLogo
import com.example.folio.ui.components.ScreenHeader
import com.example.folio.ui.components.SectionTitle
import com.example.folio.ui.theme.AppDesign
import com.example.folio.ui.theme.Folio
import com.example.folio.ui.theme.colorSchemeFor
import com.example.folio.ui.theme.paletteFor
import com.example.folio.ui.theme.typographyFor

@Composable
fun SettingsScreen(design: AppDesign, onDesign: (AppDesign) -> Unit) {
    val palette = Folio.colors
    val context = LocalContext.current
    val app = context.applicationContext as FolioApplication
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val canNotify = remember(refresh) { Notifications.canPost(context) }
    val canExact = remember(refresh) { app.scheduler.canScheduleExact() }
    val canFullScreen = remember(refresh) { Notifications.canUseFullScreen(context) }
    val batteryFree = remember(refresh) {
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenHeader("Ajustes") }
        item { SectionTitle("Cuenta") }
        item { AccountCard() }

        item { SectionTitle("Diseño de la app", Modifier.padding(top = 12.dp)) }
        items(AppDesign.entries) { d -> DesignOption(d, selected = d == design) { onDesign(d) } }

        item { SectionTitle("Notificaciones", Modifier.padding(top = 12.dp)) }
        item {
            FolioCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (canNotify) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                        null,
                        tint = if (canNotify) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (canNotify) "Activadas" else "Desactivadas", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (canNotify) "Te avisamos de tareas, rutinas, cumpleaños y parciales."
                            else "Sin permiso no podemos recordarte nada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!canNotify) {
                        OutlinedButton(onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                                )
                            }
                        }) { Text("Activar") }
                    } else {
                        OutlinedButton(onClick = {
                            Notifications.deliver(
                                context,
                                AlertPayload(
                                    ReminderKind.TASK, 0, "Así se verán tus recordatorios",
                                    "Folio te avisará a la hora que elijas.", "", primaryArgb,
                                    AlertSettings(), canComplete = false,
                                ),
                            )
                        }) { Text("Probar notificación") }
                    }
                }
                if (!canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Para que los avisos lleguen al minuto exacto, permite las alarmas exactas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                    OutlinedButton(onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")),
                        )
                    }) { Text("Permitir alarmas exactas") }
                }
            }
        }
        item {
            FolioCard(Modifier.fillMaxWidth()) {
                PermissionRow(
                    title = "Alarmas en pantalla completa",
                    ok = canFullScreen,
                    okText = "Las alarmas se muestran aunque el teléfono esté bloqueado.",
                    missingText = "Sin esto, la alarma suena pero llega como notificación.",
                    action = "Permitir",
                ) {
                    if (Build.VERSION.SDK_INT >= 34) {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}")),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                PermissionRow(
                    title = "Sin restricciones de batería",
                    ok = batteryFree,
                    okText = "El sistema no retrasará tus avisos.",
                    missingText = "Algunos teléfonos (como Samsung) pueden retrasar los avisos para ahorrar batería.",
                    action = "Revisar",
                ) {
                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
        }
        item {
            Text(
                "Las tareas sin hora y los cumpleaños avisan a las 09:00.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

/** Inicio de sesión con Google para ver los mismos datos en varios celulares. */
@Composable
private fun AccountCard() {
    val palette = Folio.colors
    val context = LocalContext.current
    val sync = (context.applicationContext as FolioApplication).sync
    val email by sync.email.collectAsState()
    val syncError by sync.error.collectAsState()
    var signInError by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val problem = signInError ?: syncError

    FolioCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (email != null && problem == null) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                null,
                tint = if (email != null && problem == null) MaterialTheme.colorScheme.primary else palette.muted,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(email ?: "Solo en este celular", style = MaterialTheme.typography.titleSmall)
                Text(
                    problem ?: when {
                        !sync.available -> "Esta versión se compiló sin Firebase: tus datos se quedan aquí."
                        email != null -> "Sincronizado: tus otros celulares ven lo mismo."
                        else -> "Inicia sesión para tener tus datos en todos tus celulares."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (problem != null) MaterialTheme.colorScheme.error else palette.muted,
                )
            }
        }
        // Sin Firebase no hay cuenta que ofrecer.
        if (!sync.available) return@FolioCard
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (email == null) {
                OutlinedButton(enabled = !busy, onClick = {
                    busy = true
                    signInError = null
                    scope.launch {
                        try {
                            sync.signIn(context)
                        } catch (_: GetCredentialCancellationException) {
                        } catch (e: Exception) {
                            signInError = e.message ?: "No se pudo iniciar sesión."
                        } finally {
                            busy = false
                        }
                    }
                }) { Text("Iniciar sesión con Google") }
            } else {
                if (syncError != null) OutlinedButton(onClick = sync::retry) { Text("Reintentar") }
                OutlinedButton(onClick = { scope.launch { sync.signOut(context) } }) { Text("Cerrar sesión") }
            }
        }
    }
}

@Composable
private fun PermissionRow(title: String, ok: Boolean, okText: String, missingText: String, action: String, onAction: () -> Unit) {
    val palette = Folio.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(if (ok) okText else missingText, style = MaterialTheme.typography.bodySmall, color = palette.muted)
        }
        if (!ok) {
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = onAction) { Text(action) }
        }
    }
}

/** Vista previa de cada diseño, pintada con sus propios colores. */
@Composable
private fun DesignOption(design: AppDesign, selected: Boolean, onClick: () -> Unit) {
    val p = remember(design) { paletteFor(design) }
    val scheme = remember(design) { colorSchemeFor(design) }
    val type = remember(design) { typographyFor(design) }
    val shape = RoundedCornerShape(p.radius)
    val borderColor = if (selected) scheme.primary else p.border
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        androidx.compose.material3.Surface(
            color = scheme.background,
            shape = shape,
            border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                FolioLogo(design, 48.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(design.title, style = type.titleMedium, color = p.ink)
                    Text(design.tagline, style = type.bodySmall, color = p.muted)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        p.heat.forEach { Box(Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(it)) }
                    }
                }
                if (selected) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = scheme.primary)
                } else {
                    RadioButton(selected = false, onClick = null)
                }
            }
        }
    }
}
