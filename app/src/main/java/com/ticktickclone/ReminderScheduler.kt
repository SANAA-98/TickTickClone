package com.ticktickclone

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object ReminderScheduler {
    private const val PREFS_NAME = "ticktick_reminder_alarms"
    private const val KEY_REQUEST_CODES = "scheduled_request_codes"
    private const val POMO_NOTIFICATION_ID = 900_001

    fun syncAll(context: Context, state: TaskStore.AppState) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // Cancel all previously tracked alarms before scheduling current ones.
        val previousCodes = prefs.getStringSet(KEY_REQUEST_CODES, emptySet()).orEmpty()
        for (codeStr in previousCodes) {
            val code = codeStr.toIntOrNull() ?: continue
            val existingIntent = PendingIntent.getBroadcast(
                context,
                code,
                Intent(context, ReminderReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (existingIntent != null) {
                alarmManager.cancel(existingIntent)
                existingIntent.cancel()
            }
        }

        if (!state.settings.notificationsEnabled) {
            prefs.edit().remove(KEY_REQUEST_CODES).apply()
            return
        }

        val nowMillis = System.currentTimeMillis()
        val newCodes = mutableSetOf<String>()

        for (task in state.tasks) {
            if (task.isDone) continue

            val taskTriggerMillis = parseTriggerMillis(task.dueDate, task.dueTime)
            if (taskTriggerMillis != null && taskTriggerMillis > nowMillis) {
                val requestCode = ("task:" + task.id).hashCode()
                scheduleAlarm(
                    context = context,
                    alarmManager = alarmManager,
                    requestCode = requestCode,
                    triggerAtMillis = taskTriggerMillis,
                    title = task.title,
                    subtitle = task.dueTime.orEmpty()
                )
                newCodes.add(requestCode.toString())
            }

            for (sub in task.subtasks) {
                if (sub.isDone) continue
                val subTriggerMillis = parseTriggerMillis(sub.dueDate, sub.dueTime)
                if (subTriggerMillis != null && subTriggerMillis > nowMillis) {
                    val requestCode = ("subtask:" + task.id + ":" + sub.id).hashCode()
                    scheduleAlarm(
                        context = context,
                        alarmManager = alarmManager,
                        requestCode = requestCode,
                        triggerAtMillis = subTriggerMillis,
                        title = sub.title,
                        subtitle = task.title
                    )
                    newCodes.add(requestCode.toString())
                }
            }
        }

        prefs.edit().putStringSet(KEY_REQUEST_CODES, newCodes).apply()
    }

    fun notifyPomo(
        context: Context,
        title: String,
        body: String,
        mode: PomoAlertMode,
        notificationsEnabled: Boolean
    ) {
        if (mode == PomoAlertMode.VIBRATION) {
            vibrateShort(context)
        } else {
            // Pomo alert mode is independent of global task notificationsEnabled;
            // showNotification checks POST_NOTIFICATIONS permission on API 33+.
            ReminderReceiver.showNotification(
                context = context,
                title = title,
                subtitle = body,
                notificationId = POMO_NOTIFICATION_ID
            )
        }
    }

    fun vibrateShort(context: Context) {
        val effect = VibrationEffect.createOneShot(250L, VibrationEffect.DEFAULT_AMPLITUDE)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator?.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                vibrator?.vibrate(effect)
            }
        } catch (_: SecurityException) {
            // Ignore if vibration permission is unavailable
        }
    }

    private fun scheduleAlarm(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        triggerAtMillis: Long,
        title: String,
        subtitle: String
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_TITLE, title)
            putExtra(ReminderReceiver.EXTRA_SUBTITLE, subtitle)
            putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, requestCode)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }

    private fun parseTriggerMillis(dueDate: String?, dueTime: String?): Long? {
        if (dueDate.isNullOrBlank() || dueTime.isNullOrBlank()) return null
        return try {
            val date = LocalDate.parse(dueDate.trim())
            val time = LocalTime.parse(dueTime.trim())
            val dateTime = LocalDateTime.of(date, time)
            dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }
}
