package com.example.phonedock

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

// Saves lists on the phone, so they remain after the app is closed or updated
fun <T> loadList(context: Context, key: String, read: (JSONObject) -> T): List<T> {
    val text = context.getSharedPreferences("dock", Context.MODE_PRIVATE)
        .getString(key, null) ?: return emptyList()
    return try {
        val array = JSONArray(text)
        List(array.length()) { read(array.getJSONObject(it)) }
    } catch (e: JSONException) {
        emptyList()
    }
}

fun <T> saveList(context: Context, key: String, list: List<T>, write: (T) -> JSONObject) {
    val array = JSONArray()
    list.forEach { array.put(write(it)) }
    context.getSharedPreferences("dock", Context.MODE_PRIVATE)
        .edit().putString(key, array.toString()).apply()
}
