package com.example.classschedulereminder.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.classschedulereminder.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.glance.appwidget.updateAll
import com.example.classschedulereminder.widget.ClassWidget

// Alarms are wiped when the phone restarts, so set them up again
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val all = AppDatabase.get(appContext).classDao().getAll()
                ReminderScheduler.scheduleAll(appContext, all)
                ClassWidget().updateAll(appContext)
            } finally {
                pending.finish()
            }
        }
    }
}