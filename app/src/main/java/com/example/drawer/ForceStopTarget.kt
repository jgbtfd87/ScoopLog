package com.example.drawer

object ForceStopTarget {
    private val HOME_PACKAGES = setOf(
        "com.sec.android.app.launcher",
        "com.android.launcher",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher"
    )

    private val BLOCKED_PACKAGES = setOf(
        "com.android.systemui",
        "com.android.settings",
        "com.samsung.android.app.cocktailbarservice",
        "com.google.android.inputmethod.latin",
        "com.samsung.android.honeyboard",
        "com.samsung.android.app.telephonyui"
    )

    fun isHome(packageName: String?): Boolean {
        return !packageName.isNullOrBlank() && packageName in HOME_PACKAGES
    }

    fun isStoppable(packageName: String?, selfPackage: String): Boolean {
        if (packageName.isNullOrBlank() || packageName == selfPackage) return false
        if (isHome(packageName) || packageName in BLOCKED_PACKAGES) return false
        return true
    }
}
