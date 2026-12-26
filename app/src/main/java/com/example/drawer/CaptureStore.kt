package com.example.drawer

import android.content.Context

enum class CaptureKind { SCREENSHOT, SNIP }

data class CaptureToggles(
    val save: Boolean,
    val copy: Boolean
)

object CaptureStore {
    private const val PREFS = "keith_drawer_capture"

    fun toggles(context: Context, kind: CaptureKind): CaptureToggles {
        val prefs = prefs(context)
        return CaptureToggles(
            save = prefs.getBoolean(saveKey(kind), true),
            copy = prefs.getBoolean(copyKey(kind), true)
        )
    }

    fun setSave(context: Context, kind: CaptureKind, enabled: Boolean) {
        val current = toggles(context, kind)
        val save = enabled
        val copy = if (!save && !current.copy) true else current.copy
        prefs(context).edit()
            .putBoolean(saveKey(kind), save)
            .putBoolean(copyKey(kind), copy)
            .apply()
    }

    fun setCopy(context: Context, kind: CaptureKind, enabled: Boolean) {
        val current = toggles(context, kind)
        val copy = enabled
        val save = if (!copy && !current.save) true else current.save
        prefs(context).edit()
            .putBoolean(saveKey(kind), save)
            .putBoolean(copyKey(kind), copy)
            .apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun saveKey(kind: CaptureKind) = "${kind.name.lowercase()}_save"
    private fun copyKey(kind: CaptureKind) = "${kind.name.lowercase()}_copy"
}
