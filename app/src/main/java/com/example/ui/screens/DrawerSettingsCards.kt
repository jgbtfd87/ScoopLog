package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.drawer.CaptureKind
import com.example.drawer.CaptureStore
import com.example.drawer.DrawerCatalog
import com.example.drawer.DrawerEdge
import com.example.drawer.DrawerEntrances
import com.example.drawer.DrawerHome
import com.example.drawer.DrawerItems
import com.example.drawer.DrawerOpenMethod
import com.example.drawer.DrawerPlacement
import com.example.drawer.DrawerTarget
import com.example.drawer.DrawerZone
import com.example.drawer.OverlayHost
import com.example.ui.components.cardHairlineBorder

@Composable
fun DrawerSettingsCards(onOpenDrawerItems: (DrawerHome) -> Unit) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var selectedEdge by remember { mutableStateOf(DrawerEdge.LEFT) }
    var selectedZone by remember { mutableStateOf(DrawerZone.MIDDLE) }
    fun bump() {
        tick += 1
        OverlayHost.reloadHandle()
    }
    tick
    val entrance = DrawerEntrances.get(context, selectedEdge, selectedZone)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SettingsCard(title = "Drawers") {
            Text(
                text = "Drawer 1 and Drawer 2. Either one can hold any mix of tiles. Turn peek on to switch between them, or turn peek off to keep them separate.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ToggleLine(
                label = "Peek handle",
                checked = DrawerEntrances.peekEnabled(context)
            ) {
                DrawerEntrances.setPeekEnabled(context, it)
                bump()
            }
        }

        SettingsCard(title = "Entrances") {
            Text(
                text = "Safe setup opens Drawer 1 from the left edge and Drawer 2 from the right middle. Any zone can be turned off or moved, including the edges One Hand Control avoided.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = {
                DrawerEntrances.restoreSafeSetup(context)
                bump()
            }) { Text("Restore safe setup") }
            ChipRow {
                DrawerEdge.entries.forEach { edge ->
                    FilterChip(
                        selected = selectedEdge == edge,
                        onClick = { selectedEdge = edge },
                        label = { Text(edge.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
            ChipRow {
                DrawerZone.entries.forEach { zone ->
                    FilterChip(
                        selected = selectedZone == zone,
                        onClick = { selectedZone = zone },
                        label = { Text(zoneLabel(selectedEdge, zone)) }
                    )
                }
            }
            ChipRow {
                DrawerTarget.entries.forEach { target ->
                    FilterChip(
                        selected = entrance.target == target,
                        onClick = {
                            DrawerEntrances.set(context, entrance.copy(target = target))
                            bump()
                        },
                        label = { Text(targetLabel(target)) }
                    )
                }
            }
            ChipRow {
                DrawerOpenMethod.entries.forEach { method ->
                    FilterChip(
                        selected = entrance.method == method,
                        onClick = {
                            DrawerEntrances.set(context, entrance.copy(method = method))
                            bump()
                        },
                        label = { Text(method.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
            ToggleLine(
                label = "Wide handle",
                checked = DrawerCatalog.handleWide(context)
            ) {
                DrawerCatalog.setHandleWide(context, it)
                bump()
            }
        }

        CaptureCard(title = "Screenshot", kind = CaptureKind.SCREENSHOT, onChanged = { tick += 1 })
        CaptureCard(title = "Snip", kind = CaptureKind.SNIP, onChanged = { tick += 1 })

        SettingsCard(title = "Items") {
            Text(
                text = "Open a drawer to change its items. The item switches stay on that drawer page.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            DrawerEntranceRow(
                title = "Drawer 1",
                subtitle = "Items on Drawer 1",
                onClick = { onOpenDrawerItems(DrawerHome.TOOL) }
            )
            DrawerEntranceRow(
                title = "Drawer 2",
                subtitle = "Items on Drawer 2",
                onClick = { onOpenDrawerItems(DrawerHome.TOGGLE) }
            )
        }
    }
}

@Composable
fun DrawerItemsSettingsPage(
    home: DrawerHome,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    fun bump() {
        tick += 1
        OverlayHost.reloadHandle()
    }
    tick
    val title = if (home == DrawerHome.TOGGLE) "Drawer 2" else "Drawer 1"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = "Back"
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Turn items on or off, change their order, or move an item to the other drawer.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            SettingsCard(title = "Items") {
                DrawerItems.itemsOn(context, home).forEach { id ->
                    val spec = DrawerItems.spec(id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(spec.label, color = MaterialTheme.colorScheme.onSurface)
                            TextButton(onClick = {
                                val next = nextHome(DrawerPlacement.home(context, id, spec.defaultHome))
                                DrawerPlacement.setHome(context, id, next)
                                bump()
                            }) {
                                Text(homeLabel(DrawerPlacement.home(context, id, spec.defaultHome)))
                            }
                        }
                        TextButton(onClick = {
                            DrawerItems.moveOn(context, id, -1, home)
                            bump()
                        }) { Text("Up") }
                        TextButton(onClick = {
                            DrawerItems.moveOn(context, id, 1, home)
                            bump()
                        }) { Text("Down") }
                        Switch(
                            checked = DrawerItems.isEnabled(context, id),
                            onCheckedChange = {
                                DrawerItems.setEnabled(context, id, it)
                                bump()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerEntranceRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 10.dp)
    ) {
        content()
    }
}

private fun zoneLabel(edge: DrawerEdge, zone: DrawerZone): String {
    return when (edge) {
        DrawerEdge.LEFT, DrawerEdge.RIGHT -> when (zone) {
            DrawerZone.START -> "Upper"
            DrawerZone.MIDDLE -> "Middle"
            DrawerZone.END -> "Lower"
        }
        DrawerEdge.TOP, DrawerEdge.BOTTOM -> when (zone) {
            DrawerZone.START -> "Left"
            DrawerZone.MIDDLE -> "Middle"
            DrawerZone.END -> "Right"
        }
    }
}

private fun targetLabel(target: DrawerTarget): String {
    return when (target) {
        DrawerTarget.OFF -> "Off"
        DrawerTarget.TOOL -> "Drawer 1"
        DrawerTarget.TOGGLE -> "Drawer 2"
        DrawerTarget.PIE -> "Pie"
    }
}

private fun homeLabel(home: DrawerHome): String {
    return when (home) {
        DrawerHome.TOOL -> "Drawer 1"
        DrawerHome.TOGGLE -> "Drawer 2"
        DrawerHome.BOTH -> "Both"
    }
}

private fun nextHome(home: DrawerHome): DrawerHome {
    return when (home) {
        DrawerHome.TOOL -> DrawerHome.TOGGLE
        DrawerHome.TOGGLE -> DrawerHome.BOTH
        DrawerHome.BOTH -> DrawerHome.TOOL
    }
}

@Composable
private fun CaptureCard(title: String, kind: CaptureKind, onChanged: () -> Unit) {
    val context = LocalContext.current
    val toggles = CaptureStore.toggles(context, kind)
    SettingsCard(title = title) {
        Text(
            text = "At least one of Save or Copy stays on.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ToggleLine("Save", toggles.save) {
            CaptureStore.setSave(context, kind, it)
            onChanged()
        }
        ToggleLine("Copy to clipboard", toggles.copy) {
            CaptureStore.setCopy(context, kind, it)
            onChanged()
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(28.dp),
        border = cardHairlineBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}

@Composable
private fun ToggleLine(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurface)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
