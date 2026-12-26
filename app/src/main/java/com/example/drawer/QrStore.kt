package com.example.drawer

import android.content.Context

enum class QrUrlLaunch {
    CHROME,
    DEFAULT,
    ASK
}

object QrStore {
    private const val PREFS = "keith_drawer_qr"
    private const val KEY_URL_LAUNCH = "url_launch"
    private const val KEY_LAST_PACKAGE = "last_package"
    private const val KEY_STRIP_TRACKERS = "strip_trackers"
    private const val KEY_AUTO_COPY = "auto_copy"
    private const val KEY_BEEP = "beep"
    private const val KEY_BATCH = "batch"
    private const val KEY_ALL_CODES = "all_codes"

    fun urlLaunch(context: Context): QrUrlLaunch {
        val raw = prefs(context).getString(KEY_URL_LAUNCH, QrUrlLaunch.CHROME.name)
        return QrUrlLaunch.entries.firstOrNull { it.name == raw } ?: QrUrlLaunch.CHROME
    }

    fun setUrlLaunch(context: Context, mode: QrUrlLaunch) {
        prefs(context).edit().putString(KEY_URL_LAUNCH, mode.name).apply()
    }

    fun lastPackage(context: Context): String? =
        prefs(context).getString(KEY_LAST_PACKAGE, null)

    fun setLastPackage(context: Context, packageName: String) {
        prefs(context).edit().putString(KEY_LAST_PACKAGE, packageName).apply()
    }

    fun stripTrackers(context: Context): Boolean =
        prefs(context).getBoolean(KEY_STRIP_TRACKERS, true)

    fun setStripTrackers(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_STRIP_TRACKERS, enabled).apply()
    }

    fun autoCopy(context: Context): Boolean = prefs(context).getBoolean(KEY_AUTO_COPY, true)
    fun setAutoCopy(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_COPY, enabled).apply()
    }

    fun beep(context: Context): Boolean = prefs(context).getBoolean(KEY_BEEP, true)
    fun setBeep(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BEEP, enabled).apply()
    }

    fun batch(context: Context): Boolean = prefs(context).getBoolean(KEY_BATCH, false)
    fun setBatch(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BATCH, enabled).apply()
    }

    fun allCodes(context: Context): Boolean = prefs(context).getBoolean(KEY_ALL_CODES, true)
    fun setAllCodes(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ALL_CODES, enabled).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
