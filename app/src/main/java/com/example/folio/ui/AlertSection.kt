@file:OptIn(ExperimentalLayoutApi::class)

package com.example.folio.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.folio.data.AlertMode
import com.example.folio.data.AlertSettings
import com.example.folio.data.AlertSound
import com.example.folio.notify.AlertPayload
import com.example.folio.notify.Notifications
import com.example.folio.notify.ReminderKind
import com.example.folio.ui.theme.Folio

val TaskOffsets = listOf(0 to "A la hora", 10 to "10 min antes", 30 to "30 min antes", 60 to "1 h antes", 1440 to "1 día antes")
val RoutineOffsets = listOf(0 to "A la hora", 5 to "5 min antes", 10 to "10 min antes", 30 to "30 min antes")
val EventOffsets = listOf(0 to "A la hora", 60 to "1 h antes", 1440 to "1 día antes", 4320 to "3 días antes", 10080 to "1 semana antes")
val BirthdayOffsets = listOf(0 to "Ese día", 1440 to "1 día antes", 4320 to "3 días antes", 10080 to "1 semana antes")

/** Sección "Aviso" compartida por los editores de tareas, rutinas y eventos. */
@Composable
fun AlertSection(
    remind: Boolean,
    onRemind: (Boolean) -> Unit,
    alert: AlertSettings,
    onAlert: (AlertSettings) -> Unit,
    offsetOptions: List<Pair<Int, String>>,
    allowInsist: Boolean,
    previewKind: ReminderKind,
    previewTitle: String,
    previewColor: Int,
    subtitle: String? = null,
    previewPhoto: String? = null,
) {
    val context = LocalContext.current
    val palette = Folio.colors
    HorizontalDivider(color = palette.border)
    SwitchRow("Recordarme", subtitle, remind, onRemind)
    if (!remind) return

    FieldLabel("Tipo de aviso")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = alert.mode == AlertMode.NOTIFICATION,
            onClick = { onAlert(alert.copy(mode = AlertMode.NOTIFICATION)) },
            label = { Text("Notificación") },
            leadingIcon = { Icon(Icons.Rounded.Notifications, null, Modifier.size(18.dp)) },
        )
        FilterChip(
            selected = alert.mode == AlertMode.ALARM,
            onClick = { onAlert(alert.copy(mode = AlertMode.ALARM)) },
            label = { Text("Alarma") },
            leadingIcon = { Icon(Icons.Rounded.Alarm, null, Modifier.size(18.dp)) },
        )
    }

    FieldLabel("Cuándo")
    val chosen = alert.offsetList().toSet()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        offsetOptions.forEach { (minutes, label) ->
            val on = minutes in chosen
            FilterChip(
                selected = on,
                onClick = {
                    val next = if (on) chosen - minutes else chosen + minutes
                    if (next.isNotEmpty()) onAlert(alert.withOffsets(next))
                },
                label = { Text(label) },
            )
        }
    }

    if (alert.mode == AlertMode.NOTIFICATION) {
        FieldLabel("Sonido")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                AlertSound.SOFT to "Suave",
                AlertSound.NORMAL to "Normal",
                AlertSound.URGENT to "Urgente",
                AlertSound.SILENT to "Silencio",
            ).forEach { (sound, label) ->
                FilterChip(selected = alert.sound == sound, onClick = { onAlert(alert.copy(sound = sound)) }, label = { Text(label) })
            }
        }
    } else {
        ToneChooser(alert, onAlert)
        SwitchRow("Vibrar", null, alert.vibrate) { onAlert(alert.copy(vibrate = it)) }
        if (!Notifications.canUseFullScreen(context)) {
            Text(
                "Para que la alarma ocupe toda la pantalla, actívalo en Ajustes › Notificaciones.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
        }
    }

    OutlinedTextField(
        alert.message,
        { onAlert(alert.copy(message = it)) },
        label = { Text("Mensaje del aviso (opcional)") },
        placeholder = { Text("Ej. Llevar el USB con las portadas") },
        modifier = Modifier.fillMaxWidth(),
    )

    if (allowInsist) {
        SwitchRow(
            "Insistir",
            "Repetir cada ${alert.insistMinutes} min hasta que lo marques como hecho",
            alert.insist,
        ) { onAlert(alert.copy(insist = it)) }
    }

    OutlinedButton(onClick = {
        if (!Notifications.canPost(context)) {
            Toast.makeText(context, "Activa las notificaciones en Ajustes", Toast.LENGTH_SHORT).show()
        } else {
            Notifications.deliver(
                context,
                AlertPayload(
                    kind = previewKind,
                    id = 0,
                    title = previewTitle.ifBlank { "Tu aviso" },
                    text = alert.message.ifBlank { "Así te llegará este aviso" },
                    details = "",
                    color = previewColor,
                    alert = alert,
                    canComplete = false,
                    photo = previewPhoto,
                ),
            )
        }
    }) {
        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Probar aviso")
    }
}

@Composable
private fun ToneChooser(alert: AlertSettings, onAlert: (AlertSettings) -> Unit) {
    val context = LocalContext.current
    val toneName = remember(alert.toneUri) { toneTitle(context, alert.toneUri) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            onAlert(alert.copy(toneUri = uri?.toString()))
        }
    }
    val audioFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            onAlert(alert.copy(toneUri = uri.toString()))
        }
    }
    FieldLabel("Tono de la alarma")
    PickerRow(
        Icons.Rounded.MusicNote,
        toneName,
        onClick = {
            picker.launch(
                Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Tono de la alarma")
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    .putExtra(
                        RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                        alert.toneUri?.let(Uri::parse) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    ),
            )
        },
        onClear = if (alert.toneUri != null) ({ onAlert(alert.copy(toneUri = null)) }) else null,
        clearLabel = "Usar tono por defecto",
    )
    Column {
        TextButton(onClick = { audioFile.launch(arrayOf("audio/*")) }) {
            Icon(Icons.Rounded.AudioFile, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Usar un audio mío")
        }
    }
}

private fun toneTitle(context: Context, uri: String?): String {
    if (uri == null) return "Alarma del teléfono"
    val parsed = Uri.parse(uri)
    if (parsed.authority?.contains("documents") == true || parsed.authority?.contains("media") == true) {
        runCatching {
            context.contentResolver.query(parsed, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) return c.getString(0).substringBeforeLast('.')
            }
        }
    }
    return runCatching { RingtoneManager.getRingtone(context, parsed)?.getTitle(context) }.getOrNull() ?: "Tono elegido"
}
