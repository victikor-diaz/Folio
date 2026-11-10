package com.example.folio.notify

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Hace sonar una alarma: tono en bucle con volumen creciente, vibración y
 * notificación en primer plano que abre [AlarmActivity]. Se apaga sola a los 3 min.
 */
class AlarmService : Service() {
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private val handler = Handler(Looper.getMainLooper())
    private var volume = START_VOLUME

    private val ramp = object : Runnable {
        override fun run() {
            volume = (volume + 0.08f).coerceAtMost(1f)
            player?.setVolume(volume, volume)
            if (volume < 1f) handler.postDelayed(this, 2_000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopEverything()
            return START_NOT_STICKY
        }
        val p = AlertPayload.from(intent)
        if (p == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        stopSound()
        val notification = Notifications.alarmNotification(this, p)
        val id = notificationId(p.kind, p.id)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(id, notification)
        }
        _active.value = p
        startSound(p.alert.toneUri)
        if (p.alert.vibrate) startVibration()
        handler.postDelayed({ stopEverything() }, TIMEOUT_MS)
        return START_NOT_STICKY
    }

    private fun startSound(tone: String?) {
        val candidates = listOfNotNull(
            tone?.let(Uri::parse),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        )
        for (uri in candidates) {
            try {
                player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    setDataSource(this@AlarmService, uri)
                    isLooping = true
                    prepare()
                    volume = START_VOLUME
                    setVolume(volume, volume)
                    start()
                }
                handler.postDelayed(ramp, 2_000)
                return
            } catch (_: Exception) {
                player?.release()
                player = null
            }
        }
    }

    private fun startVibration() {
        val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator = v
        val pattern = longArrayOf(0, 700, 500)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(pattern, 0)
        }
    }

    private fun stopSound() {
        handler.removeCallbacksAndMessages(null)
        player?.run { runCatching { stop() }; release() }
        player = null
        vibrator?.cancel()
        vibrator = null
    }

    private fun stopEverything() {
        stopSound()
        _active.value = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopSound()
        _active.value = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.example.folio.action.STOP_ALARM"
        private const val START_VOLUME = 0.2f
        private const val TIMEOUT_MS = 3 * 60_000L

        private val _active = MutableStateFlow<AlertPayload?>(null)

        /** La alarma que está sonando ahora, para que la pantalla se cierre al detenerla. */
        val active: StateFlow<AlertPayload?> = _active

        fun startIntent(context: Context, p: AlertPayload): Intent =
            p.writeTo(Intent(context, AlarmService::class.java))

        fun stop(context: Context) {
            try {
                context.startService(Intent(context, AlarmService::class.java).setAction(ACTION_STOP))
            } catch (_: IllegalStateException) {
                context.stopService(Intent(context, AlarmService::class.java))
            }
        }
    }
}
