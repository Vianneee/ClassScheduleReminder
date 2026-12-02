package com.example.classschedulereminder.reminder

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
import androidx.core.app.ServiceCompat
import java.io.File

/**
 * Rings like an alarm (alarm volume + repeating vibration) until the user taps
 * Snooze/Dismiss, or after 60 seconds. A custom sound plays only the part the user chose.
 */
class AlarmService : Service() {

    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private val handler = Handler(Looper.getMainLooper())

    private var classId = -1
    private var title = ""
    private var text = ""

    private var customLoaded = false
    private var clipStartMs = 0L
    private var clipLenMs = 30_000L

    private val timeout = Runnable {
        // Nobody reacted: leave a normal notification (with Snooze) and stop ringing
        NotificationHelper.showMissed(this, classId, title, text)
        stopSelf()
    }

    // Repeats the chosen part of the song
    private val clipLoop = object : Runnable {
        override fun run() {
            try {
                player?.seekTo(clipStartMs, MediaPlayer.SEEK_CLOSEST)
            } catch (_: Exception) {
            }
            handler.postDelayed(this, clipLenMs)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        classId = intent?.getIntExtra(ReminderReceiver.EXTRA_CLASS_ID, -1) ?: -1
        title = intent?.getStringExtra(EXTRA_TITLE).orEmpty()
        text = intent?.getStringExtra(EXTRA_TEXT).orEmpty()

        val notification = NotificationHelper.buildNotification(
            this, classId, title, text, NotificationHelper.CHANNEL_ID, ongoing = true
        )
        ServiceCompat.startForeground(
            this,
            NotificationHelper.ALARM_NOTIF_ID,
            notification,
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        )

        stopPlayback()
        startPlayback()
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, RING_MILLIS)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeout)
        stopPlayback()
        super.onDestroy()
    }

    private fun startPlayback() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val mp = buildPlayer(attrs)
        player = mp
        if (mp != null) {
            if (customLoaded) {
                clipStartMs = ReminderPrefs.clipStartSec(this) * 1000L
                clipLenMs = (ReminderPrefs.clipLenSec(this) * 1000L).coerceAtLeast(5_000L)
                try {
                    mp.seekTo(clipStartMs, MediaPlayer.SEEK_CLOSEST)
                } catch (_: Exception) {
                }
                mp.start()
                handler.postDelayed(clipLoop, clipLenMs)
            } else {
                mp.start()
            }
        }

        if (ReminderPrefs.vibrate(this)) {
            val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator = v
            val effect = VibrationEffect.createWaveform(longArrayOf(0, 700, 400, 700, 900), 0)
            @Suppress("DEPRECATION")
            v.vibrate(effect, attrs)
        }
    }

    private fun stopPlayback() {
        handler.removeCallbacks(clipLoop)
        try { player?.stop() } catch (_: Exception) { }
        try { player?.release() } catch (_: Exception) { }
        player = null
        vibrator?.cancel()
        vibrator = null
    }

    /** Custom sound first, then the phone's own alarm / notification / ringtone sounds. */
    private fun buildPlayer(attrs: AudioAttributes): MediaPlayer? {
        customLoaded = false
        val sources = mutableListOf<Any>()
        ReminderPrefs.customSoundFile(this)?.let { sources += it }
        listOf(
            RingtoneManager.TYPE_ALARM,
            RingtoneManager.TYPE_NOTIFICATION,
            RingtoneManager.TYPE_RINGTONE
        ).forEach { type -> RingtoneManager.getDefaultUri(type)?.let { sources += it } }

        for (source in sources) {
            val mp = MediaPlayer()
            try {
                mp.setAudioAttributes(attrs)
                when (source) {
                    is File -> mp.setDataSource(source.absolutePath)
                    is Uri -> mp.setDataSource(this, source)
                }
                mp.isLooping = true
                mp.prepare()
                customLoaded = source is File
                return mp
            } catch (_: Exception) {
                try { mp.release() } catch (_: Exception) { }
            }
        }
        return null
    }

    companion object {
        const val EXTRA_TITLE = "title"
        const val EXTRA_TEXT = "text"
        private const val RING_MILLIS = 60_000L

        fun stop(context: Context) {
            context.stopService(Intent(context, AlarmService::class.java))
        }
    }
}