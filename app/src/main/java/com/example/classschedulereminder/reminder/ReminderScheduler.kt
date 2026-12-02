package com.example.classschedulereminder.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.classschedulereminder.data.ClassEntity
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object ReminderScheduler {
    const val SNOOZE_ALARM_OFFSET = 100_000
    const val SNOOZE_BUTTON_OFFSET = 200_000
    const val SNOOZE_MINUTES = 5

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    // When should the next reminder for this class fire?
    private fun nextTriggerMillis(item: ClassEntity, leadMinutes: Int, from: LocalDateTime): Long {
        val classTime = LocalTime.parse(item.startTime)
        val daysAhead = ((item.dayOfWeek - from.dayOfWeek.value + 7) % 7).toLong()
        var trigger = from.toLocalDate().plusDays(daysAhead).atTime(classTime)
            .minusMinutes(leadMinutes.toLong())
        if (!trigger.isAfter(from)) trigger = trigger.plusDays(7)
        return trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    fun schedule(context: Context, item: ClassEntity, from: LocalDateTime = LocalDateTime.now()) {
        if (!item.remindersOn) {
            cancel(context, item.id)
            return
        }
        val triggerAt = nextTriggerMillis(item, ReminderPrefs.leadMinutes(context), from)
        setAlarm(context, item.id, ReminderReceiver.ACTION_REMIND, item.id, triggerAt)
    }

    fun scheduleAll(context: Context, classes: List<ClassEntity>) {
        classes.forEach { schedule(context, it) }
    }

    fun scheduleSnooze(context: Context, classId: Int) {
        val triggerAt = System.currentTimeMillis() +
                ReminderPrefs.snoozeMinutes(context) * 60_000L
        setAlarm(
            context, classId + SNOOZE_ALARM_OFFSET,
            ReminderReceiver.ACTION_REMIND_ONCE, classId, triggerAt
        )
    }

    fun cancel(context: Context, classId: Int) {
        val am = context.getSystemService(AlarmManager::class.java)
        am.cancel(pendingIntent(context, classId, ReminderReceiver.ACTION_REMIND, classId))
    }

    private fun setAlarm(context: Context, requestCode: Int, action: String, classId: Int, triggerAt: Long) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pendingIntent(context, requestCode, action, classId)
        if (canScheduleExact(context)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } else {
            // Fallback when exact alarms aren't allowed: may arrive a bit late
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    private fun pendingIntent(context: Context, requestCode: Int, action: String, classId: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            this.action = action
            putExtra(ReminderReceiver.EXTRA_CLASS_ID, classId)
        }
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}