package com.example.drawer

import android.content.Context

data class DrawerItemSpec(
    val id: String,
    val label: String,
    val defaultOn: Boolean,
    val defaultHome: DrawerHome
)

object DrawerItems {
    private const val PREFS = "keith_drawer"
    private const val KEY_ORDER = "item_order"

    fun specs(): List<DrawerItemSpec> {
        val actions = DrawerCatalog.specs.map { spec ->
            DrawerItemSpec(
                id = spec.id.name,
                label = spec.label,
                defaultOn = spec.defaultOn,
                defaultHome = DrawerPlacement.defaultHome(spec.id)
            )
        }
        val extras = DrawerToggles.specs.map { spec ->
            DrawerItemSpec(
                id = spec.id.name,
                label = spec.label,
                defaultOn = spec.defaultOn,
                defaultHome = DrawerHome.TOGGLE
            )
        }
        return actions + extras
    }

    fun spec(id: String): DrawerItemSpec = specs().first { it.id == id }

    fun order(context: Context): List<String> {
        val known = specs().map { it.id }
        val saved = prefs(context).getString(KEY_ORDER, null)
            ?.split(",")
            ?.filter { it in known }
            .orEmpty()
        if (saved.isNotEmpty()) {
            return saved + known.filterNot { it in saved }
        }
        val migrated = DrawerCatalog.order(context).map { it.name } +
            DrawerToggles.order(context).map { it.name }
        return migrated.distinct().filter { it in known } + known.filterNot { it in migrated }
    }

    fun isEnabled(context: Context, id: String): Boolean {
        actionId(id)?.let { return DrawerCatalog.isEnabled(context, it) }
        toggleId(id)?.let { return DrawerToggles.isEnabled(context, it) }
        return false
    }

    fun setEnabled(context: Context, id: String, enabled: Boolean) {
        actionId(id)?.let { DrawerCatalog.setEnabled(context, it, enabled) }
        toggleId(id)?.let { DrawerToggles.setEnabled(context, it, enabled) }
    }

    fun move(context: Context, id: String, delta: Int) {
        val next = order(context).toMutableList()
        val index = next.indexOf(id)
        val target = (index + delta).coerceIn(0, next.lastIndex)
        if (index < 0 || index == target) return
        next.removeAt(index)
        next.add(target, id)
        prefs(context).edit().putString(KEY_ORDER, next.joinToString(",")).apply()
    }

    fun visibleOn(context: Context, surface: DrawerHome): List<String> {
        return itemsOn(context, surface).filter { id -> isEnabled(context, id) }
    }

    fun itemsOn(context: Context, surface: DrawerHome): List<String> {
        return order(context).filter { id ->
            DrawerPlacement.showsOn(context, id, surface, spec(id).defaultHome)
        }
    }

    fun moveOn(context: Context, id: String, delta: Int, surface: DrawerHome) {
        val onDrawer = itemsOn(context, surface)
        val index = onDrawer.indexOf(id)
        val target = (index + delta).coerceIn(0, onDrawer.lastIndex)
        if (index < 0 || target == index) return
        val next = order(context).toMutableList()
        val from = next.indexOf(id)
        val to = next.indexOf(onDrawer[target])
        if (from < 0 || to < 0) return
        next[from] = onDrawer[target]
        next[to] = id
        prefs(context).edit().putString(KEY_ORDER, next.joinToString(",")).apply()
    }

    private fun actionId(id: String): DrawerActionId? =
        DrawerActionId.entries.firstOrNull { it.name == id }

    private fun toggleId(id: String): DrawerToggleId? =
        DrawerToggleId.entries.firstOrNull { it.name == id }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
