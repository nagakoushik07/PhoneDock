package com.example.phonedock

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

// target = the app path or website the laptop will open
data class Shortcut(val name: String, val target: String, val color: Int)

private val defaults = listOf("VS Code", "Chrome", "Spotify", "Android Studio")
    .map { Shortcut(it, "", 0) }

private fun load(context: Context): List<Shortcut> {
    val text = context.getSharedPreferences("dock", Context.MODE_PRIVATE)
        .getString("shortcuts", null) ?: return defaults
    return try {
        val array = JSONArray(text)
        List(array.length()) {
            val o = array.getJSONObject(it)
            Shortcut(o.getString("name"), o.optString("target"),
                o.optInt("color").coerceIn(0, palette.lastIndex))
        }
    } catch (e: org.json.JSONException) {
        defaults
    }
}

private fun save(context: Context, list: List<Shortcut>) {
    val array = JSONArray()
    list.forEach {
        array.put(JSONObject().put("name", it.name).put("target", it.target).put("color", it.color))
    }
    context.getSharedPreferences("dock", Context.MODE_PRIVATE)
        .edit().putString("shortcuts", array.toString()).apply()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShortcutsPage() {
    val context = LocalContext.current
    var items by remember { mutableStateOf(load(context)) }
    // null = closed, -1 = new shortcut, otherwise the position being edited
    var editing by remember { mutableStateOf<Int?>(null) }
    var status by remember { mutableStateOf("Hold a button to edit it") }

    fun update(list: List<Shortcut>) {
        items = list
        save(context, list)
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Laptop shortcuts", color = Color.White, fontSize = 22.sp,
                modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { editing = -1 }) { Text("+ Add") }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(items) { i, item ->
                val color = palette[item.color]
                Box(
                    Modifier.height(80.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(color)
                        .combinedClickable(
                            onClick = { status = "${item.name}: laptop not connected yet" },
                            onLongClick = { editing = i }
                        )
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(item.name, color = textOn(color), fontSize = 16.sp,
                        textAlign = TextAlign.Center, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Text(status, color = Color.Gray, fontSize = 12.sp)
    }

    editing?.let { index ->
        val old = items.getOrNull(index)
        var name by remember(index) { mutableStateOf(old?.name ?: "") }
        var target by remember(index) { mutableStateOf(old?.target ?: "") }
        var color by remember(index) { mutableIntStateOf(old?.color ?: 0) }

        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (old == null) "Add shortcut" else "Edit shortcut") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") },
                        singleLine = true)
                    OutlinedTextField(target, { target = it },
                        label = { Text("App path or website (optional)") }, singleLine = true)
                    ColorPicker(color) { color = it }
                    TextButton(onClick = {
                        update(items.map { it.copy(color = color) })
                        if (old == null) status = "Color applied to existing buttons"
                    }) { Text("Use this color on all existing buttons") }
                    if (old != null) {
                        TextButton(onClick = {
                            update(items.filterIndexed { i, _ -> i != index })
                            editing = null
                        }) { Text("Delete shortcut", color = Color(0xFFFF6B6B)) }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val item = Shortcut(name.trim(), target.trim(), color)
                        update(
                            if (old == null) items + item
                            else items.mapIndexed { i, s -> if (i == index) item else s }
                        )
                        editing = null
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }
}
