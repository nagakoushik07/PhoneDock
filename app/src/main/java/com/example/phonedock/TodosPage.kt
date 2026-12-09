package com.example.phonedock

import androidx.compose.foundation.background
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.format.DateTimeFormatter
import java.util.Locale

// done holds the dates when the habit was ticked
data class Habit(val id: Long, val name: String, val done: Set<String>)

data class Todo(val id: Long, val text: String, val done: Boolean)

@Composable
fun TodosPage() {
    val context = LocalContext.current
    val today = rememberToday()
    var habits by remember {
        mutableStateOf(loadList(context, "habits") { o ->
            val dates = o.getJSONArray("done")
            Habit(o.getLong("id"), o.getString("name"),
                List(dates.length()) { dates.getString(it) }.toSet())
        })
    }
    var todos by remember {
        mutableStateOf(loadList(context, "todos") {
            Todo(it.getLong("id"), it.getString("text"), it.getBoolean("done"))
        })
    }
    var addingHabit by remember { mutableStateOf(false) }
    var addingTodo by remember { mutableStateOf(false) }
    var editHabit by remember { mutableStateOf<Habit?>(null) }
    var editTodo by remember { mutableStateOf<Todo?>(null) }

    fun updateHabits(list: List<Habit>) {
        habits = list
        saveList(context, "habits", list) {
            JSONObject().put("id", it.id).put("name", it.name)
                .put("done", JSONArray(it.done.toList()))
        }
    }

    fun updateTodos(list: List<Todo>) {
        todos = list
        saveList(context, "todos", list) {
            JSONObject().put("id", it.id).put("text", it.text).put("done", it.done)
        }
    }

    // The last seven days, with today at the right
    val week = (6 downTo 0).map { today.minusDays(it.toLong()) }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1.4f)) {
            Header("Daily") { addingHabit = true }
            Row {
                Spacer(Modifier.weight(1f))
                week.forEach {
                    Column(Modifier.width(36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(it.format(DateTimeFormatter.ofPattern("EEEEE", Locale.US)),
                            color = Color.Gray, fontSize = 11.sp)
                        Text("${it.dayOfMonth}",
                            color = if (it == today) Color.White else Color.Gray, fontSize = 12.sp)
                    }
                }
            }
            if (habits.isEmpty()) Text("Tap + to add a daily habit", color = Color.Gray)
            LazyColumn {
                items(habits, key = { it.id }) { habit ->
                    Row(Modifier.height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(habit.name, color = Color.White, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).clickable { editHabit = habit }
                                .padding(vertical = 10.dp))
                        week.forEach { date ->
                            val key = date.toString()
                            val ticked = key in habit.done
                            Box(
                                Modifier.size(36.dp).padding(4.dp)
                                    .background(
                                        if (ticked) Color(0xFFC9C9C9) else LocalCard.current,
                                        RoundedCornerShape(6.dp))
                                    .clickable {
                                        val done = if (ticked) habit.done - key else habit.done + key
                                        updateHabits(habits.map {
                                            if (it.id == habit.id) it.copy(done = done) else it
                                        })
                                    }
                                    .semantics {
                                        contentDescription = "${habit.name} $key " +
                                            if (ticked) "done" else "not done"
                                    },
                                contentAlignment = Alignment.Center
                            ) { if (ticked) Text("✓", color = Color.Black) }
                        }
                    }
                }
            }
        }

        Column(Modifier.weight(1f)) {
            Header("Todos") { addingTodo = true }
            if (todos.isEmpty()) Text("Tap + to add a todo", color = Color.Gray)
            LazyColumn {
                items(todos, key = { it.id }) { todo ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(todo.done, { value ->
                            updateTodos(todos.map {
                                if (it.id == todo.id) it.copy(done = value) else it
                            })
                        })
                        Text(
                            todo.text,
                            color = if (todo.done) Color.Gray else Color.White,
                            textDecoration = if (todo.done) TextDecoration.LineThrough else null,
                            modifier = Modifier.weight(1f).clickable { editTodo = todo }
                                .padding(vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }

    if (addingHabit) {
        TextEntryDialog("New daily habit", "", { addingHabit = false }, null) {
            updateHabits(habits + Habit(System.currentTimeMillis(), it, emptySet()))
            addingHabit = false
        }
    }
    if (addingTodo) {
        TextEntryDialog("New todo", "", { addingTodo = false }, null) {
            updateTodos(todos + Todo(System.currentTimeMillis(), it, false))
            addingTodo = false
        }
    }
    editHabit?.let { habit ->
        TextEntryDialog(
            "Edit habit", habit.name, { editHabit = null },
            onDelete = {
                updateHabits(habits.filter { it.id != habit.id })
                editHabit = null
            }
        ) { name ->
            updateHabits(habits.map { if (it.id == habit.id) it.copy(name = name) else it })
            editHabit = null
        }
    }
    editTodo?.let { todo ->
        TextEntryDialog(
            "Edit todo", todo.text, { editTodo = null },
            onDelete = {
                updateTodos(todos.filter { it.id != todo.id })
                editTodo = null
            }
        ) { text ->
            updateTodos(todos.map { if (it.id == todo.id) it.copy(text = text) else it })
            editTodo = null
        }
    }
}

@Composable
private fun Header(title: String, onAdd: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Color.White, fontSize = 20.sp, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = onAdd) { Text("+ Add") }
    }
}
