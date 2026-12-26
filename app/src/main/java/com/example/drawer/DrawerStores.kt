package com.example.drawer

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class DrawerClip(
    val id: String,
    val text: String,
    val savedAt: Long,
    val pinned: Boolean
)

data class DrawerNote(
    val id: String,
    val text: String,
    val savedAt: Long,
    val pinned: Boolean
)

object ClipboardStore {
    private const val PREFS = "keith_drawer_clipboard"
    private const val KEY_ITEMS = "items"
    const val LIMIT = 100

    fun list(context: Context): List<DrawerClip> {
        return read(context).sortedWith(
            compareByDescending<DrawerClip> { it.pinned }.thenByDescending { it.savedAt }
        )
    }

    fun add(context: Context, text: String): DrawerClip? {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return null
        val items = read(context).toMutableList()
        val existing = items.firstOrNull { it.text == cleaned }
        if (existing != null) {
            items.remove(existing)
            val updated = existing.copy(savedAt = System.currentTimeMillis())
            items.add(0, updated)
            write(context, items)
            return updated
        }
        val clip = DrawerClip(
            id = UUID.randomUUID().toString(),
            text = cleaned,
            savedAt = System.currentTimeMillis(),
            pinned = false
        )
        items.add(0, clip)
        write(context, trim(items))
        return clip
    }

    fun togglePin(context: Context, id: String) {
        write(
            context,
            read(context).map { clip ->
                if (clip.id == id) clip.copy(pinned = !clip.pinned) else clip
            }
        )
    }

    fun delete(context: Context, id: String) {
        write(context, read(context).filterNot { it.id == id })
    }

    fun clearUnpinned(context: Context) {
        write(context, read(context).filter { it.pinned })
    }

    private fun trim(items: List<DrawerClip>): List<DrawerClip> {
        val pinned = items.filter { it.pinned }
        val rest = items.filterNot { it.pinned }.sortedByDescending { it.savedAt }
        val room = (LIMIT - pinned.size).coerceAtLeast(0)
        return pinned + rest.take(room)
    }

    private fun read(context: Context): List<DrawerClip> {
        val raw = prefs(context).getString(KEY_ITEMS, "[]") ?: "[]"
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    DrawerClip(
                        id = obj.getString("id"),
                        text = obj.getString("text"),
                        savedAt = obj.getLong("savedAt"),
                        pinned = obj.optBoolean("pinned")
                    )
                )
            }
        }
    }

    private fun write(context: Context, items: List<DrawerClip>) {
        val array = JSONArray()
        items.forEach { clip ->
            array.put(
                JSONObject()
                    .put("id", clip.id)
                    .put("text", clip.text)
                    .put("savedAt", clip.savedAt)
                    .put("pinned", clip.pinned)
            )
        }
        prefs(context).edit().putString(KEY_ITEMS, array.toString()).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

object NotesStore {
    private const val PREFS = "keith_drawer_notes"
    private const val KEY_ITEMS = "items"

    fun list(context: Context): List<DrawerNote> {
        return read(context).sortedWith(
            compareByDescending<DrawerNote> { it.pinned }.thenByDescending { it.savedAt }
        )
    }

    fun upsert(context: Context, id: String?, text: String): DrawerNote? {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return null
        val items = read(context).toMutableList()
        val now = System.currentTimeMillis()
        val note = if (id == null) {
            DrawerNote(UUID.randomUUID().toString(), cleaned, now, false)
        } else {
            val existing = items.firstOrNull { it.id == id }
            DrawerNote(id, cleaned, now, existing?.pinned == true)
        }
        items.removeAll { it.id == note.id }
        items.add(0, note)
        write(context, items)
        return note
    }

    fun togglePin(context: Context, id: String) {
        write(
            context,
            read(context).map { note ->
                if (note.id == id) note.copy(pinned = !note.pinned) else note
            }
        )
    }

    fun delete(context: Context, id: String) {
        write(context, read(context).filterNot { it.id == id })
    }

    private fun read(context: Context): List<DrawerNote> {
        val raw = prefs(context).getString(KEY_ITEMS, "[]") ?: "[]"
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    DrawerNote(
                        id = obj.getString("id"),
                        text = obj.getString("text"),
                        savedAt = obj.getLong("savedAt"),
                        pinned = obj.optBoolean("pinned")
                    )
                )
            }
        }
    }

    private fun write(context: Context, items: List<DrawerNote>) {
        val array = JSONArray()
        items.forEach { note ->
            array.put(
                JSONObject()
                    .put("id", note.id)
                    .put("text", note.text)
                    .put("savedAt", note.savedAt)
                    .put("pinned", note.pinned)
            )
        }
        prefs(context).edit().putString(KEY_ITEMS, array.toString()).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

object RecentsStore {
    private const val PREFS = "keith_drawer_recents"
    private const val KEY_ITEMS = "items"
    private const val LIMIT = 8

    fun remember(context: Context, packageName: String) {
        if (packageName.isBlank() || packageName == context.packageName) return
        val items = list(context).toMutableList()
        items.remove(packageName)
        items.add(0, packageName)
        prefs(context).edit().putString(KEY_ITEMS, items.take(LIMIT).joinToString("\n")).apply()
    }

    fun list(context: Context): List<String> {
        return prefs(context).getString(KEY_ITEMS, "")
            .orEmpty()
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
