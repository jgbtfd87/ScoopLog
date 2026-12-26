package com.example.drawer

import android.content.Context

enum class DrawerHome { TOOL, TOGGLE, BOTH }

object DrawerPlacement {
    private const val PREFS = "keith_drawer"

    fun home(context: Context, id: String, defaultHome: DrawerHome): DrawerHome {
        val raw = prefs(context).getString(key(id), defaultHome.name)
        return DrawerHome.entries.firstOrNull { it.name == raw } ?: defaultHome
    }

    fun setHome(context: Context, id: String, home: DrawerHome) {
        prefs(context).edit().putString(key(id), home.name).apply()
    }

    fun showsOn(context: Context, id: String, surface: DrawerHome, defaultHome: DrawerHome): Boolean {
        val home = home(context, id, defaultHome)
        return home == DrawerHome.BOTH || home == surface
    }

    fun defaultHome(id: DrawerActionId): DrawerHome {
        return if (id == DrawerActionId.ROTATE) DrawerHome.BOTH else DrawerHome.TOOL
    }

    private fun key(id: String) = "place_$id"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
