package com.example.folio.notify

import android.content.Intent
import com.example.folio.data.AlertMode
import com.example.folio.data.AlertSettings
import com.example.folio.data.AlertSound

/** Todo lo necesario para mostrar un aviso, ya resuelto desde la base de datos. */
data class AlertPayload(
    val kind: ReminderKind,
    /** 0 = vista previa desde el editor (no hay nada que marcar). */
    val id: Long,
    val title: String,
    val text: String,
    val details: String,
    val color: Int,
    val alert: AlertSettings,
    val canComplete: Boolean,
    /** Foto del proyecto (Base64), si tiene. */
    val photo: String? = null,
) {
    val isPreview get() = id == 0L

    fun writeTo(intent: Intent): Intent = intent
        .putExtra(K_KIND, kind.name)
        .putExtra(K_ID, id)
        .putExtra(K_TITLE, title)
        .putExtra(K_TEXT, text)
        .putExtra(K_DETAILS, details)
        .putExtra(K_COLOR, color)
        .putExtra(K_MODE, alert.mode.name)
        .putExtra(K_SOUND, alert.sound.name)
        .putExtra(K_TONE, alert.toneUri)
        .putExtra(K_VIBRATE, alert.vibrate)
        .putExtra(K_INSIST, alert.insist)
        .putExtra(K_INSIST_MIN, alert.insistMinutes)
        .putExtra(K_COMPLETE, canComplete)
        .putExtra(K_PHOTO, photo)

    companion object {
        private const val P = "com.example.folio.alert."
        private const val K_KIND = P + "kind"
        private const val K_ID = P + "id"
        private const val K_TITLE = P + "title"
        private const val K_TEXT = P + "text"
        private const val K_DETAILS = P + "details"
        private const val K_COLOR = P + "color"
        private const val K_MODE = P + "mode"
        private const val K_SOUND = P + "sound"
        private const val K_TONE = P + "tone"
        private const val K_VIBRATE = P + "vibrate"
        private const val K_INSIST = P + "insist"
        private const val K_INSIST_MIN = P + "insistMin"
        private const val K_COMPLETE = P + "complete"
        private const val K_PHOTO = P + "photo"

        fun from(intent: Intent?): AlertPayload? {
            if (intent == null) return null
            val kind = intent.getStringExtra(K_KIND)?.let { runCatching { ReminderKind.valueOf(it) }.getOrNull() } ?: return null
            return AlertPayload(
                kind = kind,
                id = intent.getLongExtra(K_ID, 0),
                title = intent.getStringExtra(K_TITLE).orEmpty(),
                text = intent.getStringExtra(K_TEXT).orEmpty(),
                details = intent.getStringExtra(K_DETAILS).orEmpty(),
                color = intent.getIntExtra(K_COLOR, 0xFF1F7A4D.toInt()),
                alert = AlertSettings(
                    mode = intent.getStringExtra(K_MODE)?.let { AlertMode.valueOf(it) } ?: AlertMode.NOTIFICATION,
                    sound = intent.getStringExtra(K_SOUND)?.let { AlertSound.valueOf(it) } ?: AlertSound.NORMAL,
                    toneUri = intent.getStringExtra(K_TONE),
                    vibrate = intent.getBooleanExtra(K_VIBRATE, true),
                    insist = intent.getBooleanExtra(K_INSIST, false),
                    insistMinutes = intent.getIntExtra(K_INSIST_MIN, 10),
                ),
                canComplete = intent.getBooleanExtra(K_COMPLETE, false),
                photo = intent.getStringExtra(K_PHOTO),
            )
        }
    }
}

/** "Ahora", "En 10 min", "En 1 h", "Mañana", "En 3 días". */
fun leadText(offsetMinutes: Int): String = when {
    offsetMinutes <= 0 -> "Ahora"
    offsetMinutes < 60 -> "En $offsetMinutes min"
    offsetMinutes < 1440 -> if (offsetMinutes % 60 == 0) "En ${offsetMinutes / 60} h" else "En ${offsetMinutes / 60} h ${offsetMinutes % 60} min"
    offsetMinutes < 2880 -> "Mañana"
    else -> "En ${offsetMinutes / 1440} días"
}
