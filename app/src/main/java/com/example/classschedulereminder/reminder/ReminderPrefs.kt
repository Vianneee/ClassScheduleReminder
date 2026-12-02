package com.example.classschedulereminder.reminder

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

object ReminderPrefs {
    private const val FILE = "reminder_prefs"
    private const val KEY_LEAD = "lead_minutes"
    private const val KEY_SOUND_NAME = "sound_name"
    private const val KEY_VIBRATE = "vibrate"
    private const val KEY_DURATION_MS = "sound_duration_ms"
    private const val KEY_CLIP_START = "clip_start_sec"
    private const val KEY_CLIP_LEN = "clip_len_sec"
    private const val KEY_SNOOZE = "snooze_minutes"
    private const val MAX_SOUND_BYTES = 10L * 1024 * 1024

    private fun prefs(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun leadMinutes(context: Context): Int = prefs(context).getInt(KEY_LEAD, 10)

    fun setLeadMinutes(context: Context, minutes: Int) {
        prefs(context).edit().putInt(KEY_LEAD, minutes).apply()
    }

    // ---- Vibration ----
    fun vibrate(context: Context): Boolean = prefs(context).getBoolean(KEY_VIBRATE, true)

    fun setVibrate(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_VIBRATE, on).apply()
    }

    // ---- Snooze length ----
    fun snoozeMinutes(context: Context): Int = prefs(context).getInt(KEY_SNOOZE, 5)

    fun setSnoozeMinutes(context: Context, minutes: Int) {
        prefs(context).edit().putInt(KEY_SNOOZE, minutes).apply()
    }

    // ---- Custom sound (copied into the app's own storage) ----
    private fun soundFile(context: Context) = File(context.filesDir, "reminder_sound")

    fun customSoundFile(context: Context): File? =
        soundFile(context).takeIf { it.exists() && it.length() > 0 }

    /** Name shown in Settings, or null when the default alarm sound is used. */
    fun soundName(context: Context): String? =
        if (customSoundFile(context) == null) null
        else prefs(context).getString(KEY_SOUND_NAME, "Custom sound")

    // ---- Which part of the custom sound rings ----
    fun soundDurationSec(context: Context): Int =
        prefs(context).getInt(KEY_DURATION_MS, 0) / 1000

    fun clipStartSec(context: Context): Int = prefs(context).getInt(KEY_CLIP_START, 0)

    fun clipLenSec(context: Context): Int = prefs(context).getInt(KEY_CLIP_LEN, 30)

    fun setClip(context: Context, startSec: Int, lenSec: Int) {
        prefs(context).edit()
            .putInt(KEY_CLIP_START, startSec)
            .putInt(KEY_CLIP_LEN, lenSec)
            .apply()
    }

    fun clearCustomSound(context: Context) {
        soundFile(context).delete()
        prefs(context).edit()
            .remove(KEY_SOUND_NAME)
            .remove(KEY_DURATION_MS)
            .remove(KEY_CLIP_START)
            .remove(KEY_CLIP_LEN)
            .apply()
    }

    /** Copies the picked audio file into the app. Returns false if too big or not playable audio. */
    fun importSound(context: Context, uri: Uri): Boolean {
        val tmp = File(context.filesDir, "reminder_sound.tmp")
        return try {
            val cr = context.contentResolver
            var name = "Custom sound"
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) name = it.getString(0) ?: name
            }

            var total = 0L
            cr.openInputStream(uri)!!.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_SOUND_BYTES) throw IllegalStateException("File too big")
                        out.write(buf, 0, n)
                    }
                }
            }

            // Make sure it really is playable audio, and learn how long it is
            var durationMs = 0
            val mp = MediaPlayer()
            try {
                mp.setDataSource(tmp.absolutePath)
                mp.prepare()
                durationMs = mp.duration
            } finally {
                mp.release()
            }

            soundFile(context).delete()
            tmp.renameTo(soundFile(context))
            val durSec = durationMs / 1000
            prefs(context).edit()
                .putString(KEY_SOUND_NAME, name)
                .putInt(KEY_DURATION_MS, durationMs)
                .putInt(KEY_CLIP_START, 0)
                .putInt(KEY_CLIP_LEN, if (durSec in 1..29) durSec else 30)
                .apply()
            true
        } catch (e: Exception) {
            tmp.delete()
            false
        }
    }
}