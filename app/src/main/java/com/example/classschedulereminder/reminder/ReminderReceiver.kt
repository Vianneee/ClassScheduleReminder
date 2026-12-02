package com.example.classschedulereminder.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import com.example.classschedulereminder.data.AppDatabase
import com.example.classschedulereminder.widget.ClassWidget
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val classId = intent.getIntExtra(EXTRA_CLASS_ID, -1)
        if (classId == -1) return

        val appContext = context.applicationContext
        val pending = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val isTest = classId == NotificationHelper.TEST_ID
                val item = if (isTest) NotificationHelper.testItem()
                else AppDatabase.get(appContext).classDao().getById(classId)

                when (intent.action) {
                    ACTION_REMIND -> if (item != null && item.remindersOn) {
                        NotificationHelper.showClassReminder(appContext, item)
                        // Alarms don't repeat, so line up next week's reminder
                        ReminderScheduler.schedule(appContext, item, LocalDateTime.now().plusMinutes(1))
                    }
                    ACTION_REMIND_ONCE -> if (item != null && item.remindersOn) {
                        NotificationHelper.showClassReminder(appContext, item)
                    }
                    ACTION_SNOOZE -> {
                        AlarmService.stop(appContext)
                        NotificationHelper.dismiss(appContext, classId)
                        if (item != null) ReminderScheduler.scheduleSnooze(appContext, classId)
                    }
                    ACTION_DISMISS -> {
                        AlarmService.stop(appContext)
                        NotificationHelper.dismiss(appContext, classId)
                    }
                }
                ClassWidget().updateAll(appContext)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_REMIND = "com.example.classschedulereminder.REMIND"
        const val ACTION_REMIND_ONCE = "com.example.classschedulereminder.REMIND_ONCE"
        const val ACTION_SNOOZE = "com.example.classschedulereminder.SNOOZE"
        const val ACTION_DISMISS = "com.example.classschedulereminder.DISMISS"
        const val EXTRA_CLASS_ID = "class_id"
    }
}