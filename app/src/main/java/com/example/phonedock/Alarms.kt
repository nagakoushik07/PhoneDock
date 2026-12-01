package com.example.phonedock

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import org.json.JSONObject
import java.time.ZoneId
import java.time.ZonedDateTime

// nextAt is the next ring time in milliseconds
data class Alarm(
    val id: Int, val hour: Int, val minute: Int,
    val daily: Boolean, val enabled: Boolean, val nextAt: Long
)

object Alarms {
    const val TIMER_ID = 0
    private const val RING = "com.example.phonedock.RING"
    private const val STOP = "com.example.phonedock.STOP"
    private const val CHANNEL = "alarms"
    private const val NOTE_BASE = 1000

    fun load(context: Context): List<Alarm> = loadList(context, "alarms") {
        Alarm(it.getInt("id"), it.getInt("hour"), it.getInt("minute"),
            it.getBoolean("daily"), it.getBoolean("enabled"), it.getLong("nextAt"))
    }

    fun save(context: Context, list: List<Alarm>) = saveList(context, "alarms", list) {
        JSONObject().put("id", it.id).put("hour", it.hour).put("minute", it.minute)
            .put("daily", it.daily).put("enabled", it.enabled).put("nextAt", it.nextAt)
    }

    fun nextTime(hour: Int, minute: Int): Long {
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        var next = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        if (!next.isAfter(now)) {
            next = now.plusDays(1).withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        }
        return next.toInstant().toEpochMilli()
    }

    private fun ringIntent(context: Context, id: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, id,
            Intent(context, AlarmReceiver::class.java).setAction(RING).putExtra("id", id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    // False if Android refused to set an exact alarm
    fun schedule(context: Context, id: Int, at: Long): Boolean {
        val manager = context.getSystemService(AlarmManager::class.java)
        return try {
            manager.setAlarmClock(
                AlarmManager.AlarmClockInfo(at, openApp(context)), ringIntent(context, id))
            true
        } catch (e: SecurityException) {
            false
        }
    }

    fun cancel(context: Context, id: Int) {
        context.getSystemService(AlarmManager::class.java).cancel(ringIntent(context, id))
        stopRinging(context, id)
    }

    // Run at app start, after a restart, and when the clock or time zone changes
    fun restore(context: Context, clockChanged: Boolean = false) {
        val now = System.currentTimeMillis()
        val list = load(context).map { alarm ->
            val justDue = alarm.nextAt <= now && alarm.nextAt > now - 60_000
            when {
                !alarm.enabled -> alarm
                // A restart clears pending alarms, so set it again. It fires at once.
                justDue -> { schedule(context, alarm.id, alarm.nextAt); alarm }
                !alarm.daily && alarm.nextAt <= now -> alarm.copy(enabled = false)
                else -> {
                    val at = if (alarm.daily || clockChanged)
                        nextTime(alarm.hour, alarm.minute) else alarm.nextAt
                    schedule(context, alarm.id, at)
                    alarm.copy(nextAt = at)
                }
            }
        }
        save(context, list)

        val prefs = context.getSharedPreferences("dock", Context.MODE_PRIVATE)
        val end = prefs.getLong("timerEnd", 0)
        if (end != 0L) {
            if (end > now - 60_000) schedule(context, TIMER_ID, end)
            else prefs.edit().remove("timerEnd").apply()
        }
    }

    private fun channel(context: Context): NotificationManager {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL, "Alarms and timer", NotificationManager.IMPORTANCE_HIGH)
        channel.setSound(
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        channel.enableVibration(true)
        manager.createNotificationChannel(channel)
        return manager
    }

    private fun ring(context: Context, id: Int, title: String) {
        val stop = PendingIntent.getBroadcast(
            context, id,
            Intent(context, AlarmReceiver::class.java).setAction(STOP).putExtra("id", id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val manager = channel(context)
        val note = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText("Tap Stop to silence")
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentIntent(openApp(context))
            .setFullScreenIntent(openApp(context), true)
            .setDeleteIntent(stop)
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
            .setOngoing(true)
            // Silences itself after five minutes
            .setTimeoutAfter(5 * 60_000L)
            .build()
        // Repeats the sound until the notification is removed
        note.flags = note.flags or Notification.FLAG_INSISTENT
        manager.notify(NOTE_BASE + id, note)
    }

    fun ringingIds(context: Context): List<Int> =
        context.getSystemService(NotificationManager::class.java).activeNotifications
            .filter { it.id >= NOTE_BASE }.map { it.id - NOTE_BASE }

    fun stopRinging(context: Context, id: Int) {
        context.getSystemService(NotificationManager::class.java).cancel(NOTE_BASE + id)
    }

    fun handle(context: Context, intent: Intent) {
        val id = intent.getIntExtra("id", -1)
        when (intent.action) {
            STOP -> stopRinging(context, id)
            RING -> {
                if (id == TIMER_ID) {
                    context.getSharedPreferences("dock", Context.MODE_PRIVATE)
                        .edit().remove("timerEnd").apply()
                    ring(context, id, "Timer finished")
                } else {
                    val list = load(context)
                    val alarm = list.find { it.id == id && it.enabled } ?: return
                    ring(context, id, "Alarm %02d:%02d".format(alarm.hour, alarm.minute))
                    val next = if (alarm.daily) {
                        val at = nextTime(alarm.hour, alarm.minute)
                        schedule(context, id, at)
                        alarm.copy(nextAt = at)
                    } else alarm.copy(enabled = false)
                    save(context, list.map { if (it.id == id) next else it })
                }
            }
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Alarms.handle(context, intent)
    }
}

class RestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED ->
                Alarms.restore(context)
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED ->
                Alarms.restore(context, clockChanged = true)
        }
    }
}
