package com.example.phonedock

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun TimerPage() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dock", Context.MODE_PRIVATE) }
    // end: when a running timer finishes. left: time remaining while stopped.
    var end by remember { mutableLongStateOf(prefs.getLong("timerEnd", 0)) }
    var left by remember { mutableLongStateOf(prefs.getLong("timerLeft", 25 * 60_000L)) }
    var length by remember { mutableLongStateOf(prefs.getLong("timerLength", 25 * 60_000L)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var alarms by remember { mutableStateOf(Alarms.load(context)) }
    var editing by remember { mutableStateOf<Alarm?>(null) }
    var adding by remember { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(notificationsOn(context)) }
    var problem by remember { mutableStateOf("") }
    var exact by remember { mutableStateOf(true) }

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { allowed = notificationsOn(context) }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        while (true) {
            now = System.currentTimeMillis()
            allowed = notificationsOn(context)
            exact = context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
            alarms = Alarms.load(context)
            if (end != 0L && now >= end) {
                end = 0
                left = length
                prefs.edit().putLong("timerLeft", length).apply()
            }
            delay(250)
        }
    }

    fun schedule(id: Int, at: Long): Boolean {
        val ok = Alarms.schedule(context, id, at)
        problem = if (ok) "" else "Android blocked the alarm. Allow Alarms & reminders for this app."
        return ok
    }

    fun setLength(value: Long) {
        length = value.coerceIn(60_000L, 180 * 60_000L)
        left = length
        prefs.edit().putLong("timerLength", length).putLong("timerLeft", left).apply()
    }

    fun update(list: List<Alarm>) {
        alarms = list.sortedBy { it.hour * 60 + it.minute }
        Alarms.save(context, alarms)
    }

    fun switchOn(alarm: Alarm) {
        val at = Alarms.nextTime(alarm.hour, alarm.minute)
        val ok = schedule(alarm.id, at)
        val changed = alarm.copy(enabled = ok, nextAt = at)
        update(Alarms.load(context).filter { it.id != alarm.id } + changed)
    }

    Column(Modifier.fillMaxSize()) {
        if (!allowed) {
            Text(
                "Notifications are off, so alarms can't ring. Tap here to turn them on.",
                color = Color(0xFFFF8A80), fontSize = 13.sp,
                modifier = Modifier.clickable {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                }.padding(4.dp)
            )
        }
        if (!exact) {
            Text(
                "Alarms & reminders is off, so alarms won't ring. Tap here to allow it.",
                color = Color(0xFFFF8A80), fontSize = 13.sp,
                modifier = Modifier.clickable {
                    context.startActivity(Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + context.packageName)))
                }.padding(4.dp)
            )
        }
        if (problem.isNotEmpty()) Text(problem, color = Color(0xFFFF8A80), fontSize = 13.sp)

        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // Countdown timer
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Timer", color = Color.Gray)
                val shown = if (end != 0L) (end - now).coerceAtLeast(0) else left
                val total = (shown + 999) / 1000
                Text("%02d:%02d".format(total / 60, total % 60),
                    color = Color.White, fontSize = 64.sp)
                val running = end != 0L
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5 to "5 min", 15 to "15 min", 25 to "Focus 25").forEach { (min, name) ->
                        OutlinedButton(enabled = !running, onClick = { setLength(min * 60_000L) }) {
                            Text(name)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(enabled = !running,
                        onClick = { setLength(length - 60_000) }) { Text("− 1 min") }
                    OutlinedButton(enabled = !running,
                        onClick = { setLength(length + 60_000) }) { Text("+ 1 min") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = {
                        if (running) {
                            left = (end - System.currentTimeMillis()).coerceAtLeast(1000)
                            end = 0
                            Alarms.cancel(context, Alarms.TIMER_ID)
                            prefs.edit().remove("timerEnd").putLong("timerLeft", left).apply()
                        } else {
                            val at = System.currentTimeMillis() + left
                            Alarms.stopRinging(context, Alarms.TIMER_ID)
                            if (schedule(Alarms.TIMER_ID, at)) {
                                now = System.currentTimeMillis()
                                end = at
                                prefs.edit().putLong("timerEnd", at).apply()
                            }
                        }
                    }) { Text(if (running) "Pause" else "Start") }
                    OutlinedButton(onClick = {
                        end = 0
                        Alarms.cancel(context, Alarms.TIMER_ID)
                        prefs.edit().remove("timerEnd").apply()
                        setLength(length)
                    }) { Text("Reset") }
                }
            }

            // Alarms
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Alarms", color = Color.White, fontSize = 20.sp,
                        modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { adding = true }) { Text("+ Add") }
                }
                if (alarms.isEmpty()) Text("No alarms", color = Color.Gray)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(alarms, key = { it.id }) { alarm ->
                        Row(
                            Modifier.fillMaxWidth()
                                .background(LocalCard.current, RoundedCornerShape(14.dp))
                                .clickable { editing = alarm }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("%02d:%02d".format(alarm.hour, alarm.minute),
                                    color = if (alarm.enabled) Color.White else Color.Gray,
                                    fontSize = 28.sp)
                                Text(if (alarm.daily) "Every day" else "Once",
                                    color = Color.Gray, fontSize = 12.sp)
                            }
                            Switch(alarm.enabled, { on ->
                                if (on) switchOn(alarm)
                                else {
                                    Alarms.cancel(context, alarm.id)
                                    update(Alarms.load(context).map {
                                        if (it.id == alarm.id) it.copy(enabled = false) else it
                                    })
                                }
                            })
                        }
                    }
                }
            }
        }
    }

    if (adding || editing != null) {
        val old = editing
        AlarmDialog(
            old,
            onDismiss = { adding = false; editing = null },
            onDelete = {
                if (old != null) {
                    Alarms.cancel(context, old.id)
                    update(Alarms.load(context).filter { it.id != old.id })
                }
                editing = null
            }
        ) { hour, minute, daily ->
            val id = old?.id ?: (prefs.getInt("lastAlarmId", 0) + 1).also {
                prefs.edit().putInt("lastAlarmId", it).apply()
            }
            switchOn(Alarm(id, hour, minute, daily, true, 0))
            adding = false
            editing = null
        }
    }
}

private fun notificationsOn(context: Context) =
    context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

// Time is entered in 24-hour form
@Composable
private fun AlarmDialog(
    old: Alarm?, onDismiss: () -> Unit, onDelete: () -> Unit,
    onSave: (Int, Int, Boolean) -> Unit
) {
    var hour by remember { mutableIntStateOf(old?.hour ?: 7) }
    var minute by remember { mutableIntStateOf(old?.minute ?: 0) }
    var daily by remember { mutableStateOf(old?.daily ?: false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (old == null) "New alarm (24-hour)" else "Edit alarm (24-hour)") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Stepper("Hour", hour, 24, listOf(1)) { hour = it }
                Stepper("Minute", minute, 60, listOf(1, 10)) { minute = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(daily, { daily = it })
                    Text("Repeat every day")
                }
                if (old != null) {
                    TextButton(onClick = onDelete) { Text("Delete", color = Color(0xFFFF6B6B)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(hour, minute, daily) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun Stepper(name: String, value: Int, size: Int, steps: List<Int>, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, modifier = Modifier.width(56.dp))
        steps.reversed().forEach { step ->
            TextButton(onClick = { onChange((value - step + size) % size) }) { Text("−$step") }
        }
        Text("%02d".format(value), fontSize = 28.sp)
        steps.forEach { step ->
            TextButton(onClick = { onChange((value + step) % size) }) { Text("+$step") }
        }
    }
}
