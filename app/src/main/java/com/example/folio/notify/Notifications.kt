package com.example.folio.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.folio.MainActivity
import com.example.folio.R
import com.example.folio.data.AlertMode
import com.example.folio.data.AlertSound
import com.example.folio.util.decodePhoto

object Notifications {
    private const val CH_SOFT = "folio_suave"
    private const val CH_NORMAL = "folio_normal"
    private const val CH_URGENT = "folio_urgente"
    private const val CH_SILENT = "folio_silencio"
    const val CH_ALARM = "folio_alarma"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel("recordatorios") // canal de la v1
        val alarmAudio = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(CH_NORMAL, "Avisos normales", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Suenan y aparecen arriba de la pantalla" },
                NotificationChannel(CH_SOFT, "Avisos suaves", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Suenan sin interrumpir lo que estás haciendo" },
                NotificationChannel(CH_URGENT, "Avisos urgentes", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Tono de alarma y vibración fuerte"
                    setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), alarmAudio)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 500, 250, 500, 250, 800)
                },
                NotificationChannel(CH_SILENT, "Avisos silenciosos", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Solo aparecen en la barra de notificaciones" },
                NotificationChannel(CH_ALARM, "Alarmas", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Alarmas en pantalla completa; el tono lo elige cada tarea"
                    setSound(null, null)
                    enableVibration(false)
                },
            ),
        )
    }

    fun canPost(context: Context): Boolean {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun canUseFullScreen(context: Context): Boolean =
        Build.VERSION.SDK_INT < 34 ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    /** Muestra el aviso como notificación o arranca la alarma, según lo configurado. */
    fun deliver(context: Context, p: AlertPayload) {
        if (p.alert.mode == AlertMode.ALARM) {
            ContextCompat.startForegroundService(context, AlarmService.startIntent(context, p))
            // Con el teléfono en uso Android solo muestra un banner; al probar, abrir la pantalla.
            if (p.isPreview) {
                context.startActivity(p.writeTo(Intent(context, AlarmActivity::class.java)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        } else {
            showNotification(context, p)
        }
    }

    @SuppressLint("MissingPermission")
    private fun showNotification(context: Context, p: AlertPayload) {
        if (!canPost(context)) return
        val channel = when (p.alert.sound) {
            AlertSound.SOFT -> CH_SOFT
            AlertSound.NORMAL -> CH_NORMAL
            AlertSound.URGENT -> CH_URGENT
            AlertSound.SILENT -> CH_SILENT
        }
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(p.title)
            .setContentText(p.text)
            .setColor(p.color)
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .setPriority(if (p.alert.sound == AlertSound.SILENT) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
        decodePhoto(p.photo)?.let { builder.setLargeIcon(it) }
        if (p.details.isNotBlank()) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText("${p.text}\n${p.details}"))
        }
        addActions(context, builder, p)
        val n = builder.build()
        if (p.alert.sound == AlertSound.URGENT) n.flags = n.flags or Notification.FLAG_INSISTENT
        NotificationManagerCompat.from(context).notify(notificationId(p.kind, p.id), n)
    }

    /** Notificación del servicio de alarma: abre la pantalla completa. */
    fun alarmNotification(context: Context, p: AlertPayload): Notification {
        val fullScreen = PendingIntent.getActivity(
            context,
            notificationId(p.kind, p.id),
            p.writeTo(Intent(context, AlarmActivity::class.java))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CH_ALARM)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(p.title)
            .setContentText(p.text)
            .setColor(p.color)
            .setColorized(true)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(fullScreen, true)
            .setContentIntent(fullScreen)
        decodePhoto(p.photo)?.let { builder.setLargeIcon(it) }
        addActions(context, builder, p, stopLabel = "Detener")
        return builder.build()
    }

    private fun addActions(context: Context, b: NotificationCompat.Builder, p: AlertPayload, stopLabel: String? = null) {
        if (p.canComplete) b.addAction(0, "Hecho", action(context, p, ReminderReceiver.ACTION_DONE, 0))
        b.addAction(0, "Posponer 10 min", action(context, p, ReminderReceiver.ACTION_SNOOZE, 10))
        if (stopLabel != null) b.addAction(0, stopLabel, action(context, p, ReminderReceiver.ACTION_DISMISS, 0))
        else b.addAction(0, "1 h", action(context, p, ReminderReceiver.ACTION_SNOOZE, 60))
    }

    fun action(context: Context, p: AlertPayload, action: String, minutes: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(action)
            .setData(Uri.parse("folio://${action.substringAfterLast('.').lowercase()}/${p.kind.name.lowercase()}/${p.id}/$minutes"))
            .putExtra(ReminderReceiver.EXTRA_KIND, p.kind.name)
            .putExtra(ReminderReceiver.EXTRA_ID, p.id)
            .putExtra(ReminderReceiver.EXTRA_MINUTES, minutes)
            .putExtra(ReminderReceiver.EXTRA_MODE, p.alert.mode.name)
        return PendingIntent.getBroadcast(
            context, notificationId(p.kind, p.id), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openApp(context: Context) = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )

    fun dismiss(context: Context, kind: ReminderKind, id: Long) {
        NotificationManagerCompat.from(context).cancel(notificationId(kind, id))
    }
}
