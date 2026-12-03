package com.example.ic_jumper

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class RecordEntry(val name: String, val score: Int, val time: Long)

class RecordsStore(private val prefs: SharedPreferences) {

    private val key = "records"
    private val maxCount = 10

    fun top(): List<RecordEntry> {
        val text = prefs.getString(key, null) ?: return emptyList()
        return try {
            val arr = JSONArray(text)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                RecordEntry(o.getString("name"), o.getInt("score"), o.getLong("time"))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun add(name: String, score: Int, time: Long = System.currentTimeMillis()) {
        val list = (top() + RecordEntry(name, score, time))
            .sortedWith(compareByDescending<RecordEntry> { it.score }.thenBy { it.time })
            .take(maxCount)

        val arr = JSONArray()
        for (r in list) {
            arr.put(JSONObject().put("name", r.name).put("score", r.score).put("time", r.time))
        }
        prefs.edit().putString(key, arr.toString()).apply()
    }
}
