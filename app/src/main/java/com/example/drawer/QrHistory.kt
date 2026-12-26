package com.example.drawer

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class QrHistoryItem(
    val value: String,
    val at: Long
)

object QrHistory {
    private const val PREFS = "keith_drawer_qr"
    private const val KEY = "history"
    private const val LIMIT = 50

    fun items(context: Context): List<QrHistoryItem> {
        val raw = prefs(context).getString(KEY, "[]") ?: "[]"
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val value = obj.optString("value")
                if (value.isNotBlank()) add(QrHistoryItem(value, obj.optLong("at")))
            }
        }
    }

    fun add(context: Context, value: String) {
        val text = QrPayload.normalize(value)
        if (text.isEmpty()) return
        val next = listOf(QrHistoryItem(text, System.currentTimeMillis())) +
            items(context).filterNot { it.value == text }
        val array = JSONArray()
        next.take(LIMIT).forEach { item ->
            array.put(JSONObject().put("value", item.value).put("at", item.at))
        }
        prefs(context).edit().putString(KEY, array.toString()).apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY).apply()
    }

    fun exportText(context: Context): String =
        items(context).joinToString("\n") { it.value }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
