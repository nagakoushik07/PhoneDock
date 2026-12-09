package com.example.phonedock

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class Event(val id: Long, val date: String, val text: String)

@Composable
fun CalendarPage() {
    val context = LocalContext.current
    val today = rememberToday()
    var month by remember { mutableStateOf(YearMonth.from(LocalDate.now())) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    var events by remember {
        mutableStateOf(loadList(context, "events") {
            Event(it.getLong("id"), it.getString("date"), it.getString("text"))
        })
    }
    var knownToday by remember { mutableStateOf(today) }
    // After midnight, move the selection along if it was on today
    LaunchedEffect(today) {
        if (selected == knownToday) {
            selected = today
            month = YearMonth.from(today)
        }
        knownToday = today
    }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Event?>(null) }

    fun update(list: List<Event>) {
        events = list
        saveList(context, "events", list) {
            JSONObject().put("id", it.id).put("date", it.date).put("text", it.text)
        }
    }

    fun showMonth(next: YearMonth) {
        month = next
        selected = if (next == YearMonth.from(today)) today else next.atDay(1)
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1.4f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { showMonth(month.minusMonths(1)) }) {
                    Text("‹", fontSize = 24.sp)
                }
                Text(
                    month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)),
                    color = Color.White, fontSize = 20.sp, modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { showMonth(YearMonth.from(today)); selected = today }) {
                    Text("Today")
                }
                TextButton(onClick = { showMonth(month.plusMonths(1)) }) {
                    Text("›", fontSize = 24.sp)
                }
            }
            Row {
                listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(it, color = Color.Gray, fontSize = 12.sp)
                    }
                }
            }
            // Sunday is the first column
            val offset = month.atDay(1).dayOfWeek.value % 7
            for (week in 0 until 6) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    for (column in 0 until 7) {
                        val day = week * 7 + column - offset + 1
                        val date = if (day in 1..month.lengthOfMonth()) month.atDay(day) else null
                        Box(
                            Modifier.weight(1f).fillMaxHeight().padding(2.dp)
                                .background(
                                    if (date != null && date == selected) LocalCardStrong.current
                                    else Color.Transparent,
                                    RoundedCornerShape(8.dp))
                                .border(
                                    1.dp,
                                    if (date != null && date == today) Color.White
                                    else Color.Transparent,
                                    RoundedCornerShape(8.dp))
                                .clickable(enabled = date != null) {
                                    if (date != null) selected = date
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (date != null) {
                                val mark = if (events.any { it.date == date.toString() }) " •" else ""
                                Text("$day$mark", color = Color.White, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                selected.format(DateTimeFormatter.ofPattern("EEE, dd-MM-yy", Locale.US)),
                color = Color.White, fontSize = 18.sp
            )
            Button(onClick = { adding = true }) { Text("+ Add event") }
            val ofDay = events.filter { it.date == selected.toString() }
            if (ofDay.isEmpty()) Text("No events", color = Color.Gray)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ofDay, key = { it.id }) { event ->
                    Text(
                        event.text, color = Color.White,
                        modifier = Modifier.fillMaxWidth()
                            .background(LocalCard.current, RoundedCornerShape(12.dp))
                            .clickable { editing = event }
                            .padding(12.dp)
                    )
                }
            }
        }
    }

    if (adding) {
        TextEntryDialog("New event (add a time if needed)", "", { adding = false }, null) { text ->
            update(events + Event(System.currentTimeMillis(), selected.toString(), text))
            adding = false
        }
    }
    editing?.let { event ->
        TextEntryDialog(
            "Edit event", event.text, { editing = null },
            onDelete = {
                update(events.filter { it.id != event.id })
                editing = null
            }
        ) { text ->
            update(events.map { if (it.id == event.id) it.copy(text = text) else it })
            editing = null
        }
    }
}
