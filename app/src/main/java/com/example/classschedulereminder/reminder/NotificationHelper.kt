package com.example.classschedulereminder.reminder

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.classschedulereminder.MainActivity
import com.example.classschedulereminder.data.ClassEntity
import com.example.classschedulereminder.ui.formatTime12

object NotificationHelper {
    /** Silent channel: the sound and vibration are played by AlarmService. */
    const val CHANNEL_ID = "class_alarm"
    /** Used only if the alarm service cannot start (it makes its own sound). */
    const val FALLBACK_CHANNEL_ID = "class_reminders_basic"

    const val ALARM_NOTIF_ID = 7001
    const val TEST_ID = 999_999
    const val DISMISS_BUTTON_OFFSET = 300_000

    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel("class_reminders") // old channel from earlier versions

        val quiet = NotificationChannel(
            CHANNEL_ID, "Class alarm", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Rings and vibrates shortly before your classes start"
            setSound(null, null)
            enableVibration(false)
        }
        val basic = NotificationChannel(
            FALLBACK_CHANNEL_ID, "Class reminders (basic)", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Used only if the alarm cannot start"
            enableVibration(true)
        }
        nm.createNotificationChannels(listOf(quiet, basic))
    }

    fun dismiss(context: Context, classId: Int) {
        val nm = NotificationManagerCompat.from(context)
        nm.cancel(classId)
        nm.cancel(ALARM_NOTIF_ID)
    }

    fun testItem() = ClassEntity(
        id = TEST_ID, subject = "Test reminder", code = "TEST", instructor = "",
        room = "N/A", dayOfWeek = 1, startTime = "08:00", endTime = "09:00", colorTag = 0
    )

    // For the "Test alarm" button
    fun showTest(context: Context) = showClassReminder(context, testItem())

    private fun hasPermission(context: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun showClassReminder(context: Context, item: ClassEntity) {
        createChannel(context)
        if (!hasPermission(context)) return

        val text = "Starts at ${formatTime12(item.startTime)}  |  Room ${item.room}"
        try {
            val i = Intent(context, AlarmService::class.java)
                .putExtra(ReminderReceiver.EXTRA_CLASS_ID, item.id)
                .putExtra(AlarmService.EXTRA_TITLE, item.subject)
                .putExtra(AlarmService.EXTRA_TEXT, text)
            ContextCompat.startForegroundService(context, i)
        } catch (e: Exception) {
            // Android refused to start the alarm service: fall back to a normal notification
            NotificationManagerCompat.from(context).notify(
                item.id,
                buildNotification(context, item.id, item.subject, text, FALLBACK_CHANNEL_ID, false)
            )
        }
    }

    /** Quiet notification left behind when nobody reacted to the ringing alarm. */
    @SuppressLint("MissingPermission")
    fun showMissed(context: Context, classId: Int, title: String, text: String) {
        if (!hasPermission(context)) return
        NotificationManagerCompat.from(context).notify(
            classId,
            buildNotification(context, classId, title, text, CHANNEL_ID, false)
        )
    }

    fun buildNotification(
        context: Context,
        classId: Int,
        title: String,
        text: String,
        channelId: String,
        ongoing: Boolean
    ): Notification {
        val openApp = PendingIntent.getActivity(
            context,
            classId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val snooze = PendingIntent.getBroadcast(
            context,
            classId + ReminderScheduler.SNOOZE_BUTTON_OFFSET,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_SNOOZE
                putExtra(ReminderReceiver.EXTRA_CLASS_ID, classId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val dismiss = PendingIntent.getBroadcast(
            context,
            classId + DISMISS_BUTTON_OFFSET,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_DISMISS
                putExtra(ReminderReceiver.EXTRA_CLASS_ID, classId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
            .setContentIntent(openApp)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "Snooze ${ReminderPrefs.snoozeMinutes(context)} min", snooze)
            .addAction(0, "Dismiss", dismiss)
            .build()
    }
}