package com.example.folio.notify

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import com.example.folio.util.rememberPhoto
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.folio.FolioApplication
import com.example.folio.ui.components.FolioLogo
import com.example.folio.ui.theme.Folio
import com.example.folio.ui.theme.FolioTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Pantalla completa de alarma, visible incluso con el teléfono bloqueado. */
class AlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()

        val payload = AlertPayload.from(intent) ?: AlarmService.active.value
        if (payload == null) {
            finish()
            return
        }
        val design = runBlocking { (application as FolioApplication).settings.design.first() }

        // Si la alarma se detiene desde la notificación (o expira), cerrar esta pantalla.
        lifecycleScope.launch {
            AlarmService.active.drop(1).filter { it == null }.first()
            finish()
        }

        setContent {
            FolioTheme(design) {
                AlarmScreen(
                    payload,
                    onDone = { send(payload, ReminderReceiver.ACTION_DONE, 0) },
                    onSnooze = { send(payload, ReminderReceiver.ACTION_SNOOZE, it) },
                    onStop = { send(payload, ReminderReceiver.ACTION_DISMISS, 0) },
                )
            }
        }
    }

    private fun send(p: AlertPayload, action: String, minutes: Int) {
        Notifications.action(this, p, action, minutes).send()
        finish()
    }
}

@Composable
private fun AlarmScreen(p: AlertPayload, onDone: () -> Unit, onSnooze: (Int) -> Unit, onStop: () -> Unit) {
    val palette = Folio.colors
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(1_000)
        }
    }
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(32.dp))
            val photo = rememberPhoto(p.photo)
            if (photo != null) {
                Image(
                    photo, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(140.dp).clip(CircleShape).border(4.dp, Color(p.color), CircleShape),
                )
            } else {
                FolioLogo(palette.design, 56.dp)
            }
            Spacer(Modifier.height(24.dp))
            Text(
                now.format(DateTimeFormatter.ofPattern("HH:mm")),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 88.sp),
                color = palette.ink,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                p.title,
                style = MaterialTheme.typography.headlineMedium,
                color = Color(p.color).takeIf { !palette.isDark } ?: palette.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(p.text, style = MaterialTheme.typography.titleMedium, color = palette.ink, textAlign = TextAlign.Center)
            if (p.details.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(p.details, style = MaterialTheme.typography.bodyMedium, color = palette.muted, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.weight(1f))
            if (p.canComplete) {
                Button(
                    onClick = onDone,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.strong, contentColor = palette.onStrong),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                ) {
                    Icon(Icons.Rounded.Check, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Hecho", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(12.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(10 to "10 min", 60 to "1 hora").forEach { (min, label) ->
                    OutlinedButton(onClick = { onSnooze(min) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                        Icon(Icons.Rounded.Snooze, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(label)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onStop, modifier = Modifier.heightIn(min = 48.dp)) { Text("Detener") }
        }
    }
}
