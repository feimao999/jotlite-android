package io.github.feimao999.jotlite.alarm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import io.github.feimao999.jotlite.model.NoteSummary

object TodoAlarmScheduler {
    const val CHANNEL_ID = "jotlite_todo_reminders"
    const val EXTRA_NOTE_ID = "extra_note_id"
    const val EXTRA_NOTE_TITLE = "extra_note_title"

    fun ensureNotificationChannel(context: Context) {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "待办事项到期提醒",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "JotLite 待办事项设定的提醒时间通知"
            }
            mgr.createNotificationChannel(channel)
        }
    }

    fun syncAlarms(context: Context, todos: List<NoteSummary>, enabled: Boolean) {
        ensureNotificationChannel(context)
        val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()

        for (todo in todos) {
            val reqCode = todo.id.hashCode()
            val intent = Intent(context, TodoAlarmReceiver::class.java).apply {
                putExtra(EXTRA_NOTE_ID, todo.id)
                putExtra(EXTRA_NOTE_TITLE, todo.title.ifBlank { "无标题待办" })
            }
            val pi = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val due = todo.todoDue
            val isCompleted = todo.todoCompleted != null && todo.todoCompleted > 0L
            if (!enabled || isCompleted || due == null || due <= now) {
                alarmMgr.cancel(pi)
            } else {
                scheduleSingle(alarmMgr, due, pi)
            }
        }
    }

    private fun scheduleSingle(alarmMgr: AlarmManager, triggerAtMs: Long, pi: PendingIntent) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmMgr.canScheduleExactAlarms()) {
                alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else {
                alarmMgr.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        }.onFailure {
            runCatching {
                alarmMgr.set(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        }
    }
}
