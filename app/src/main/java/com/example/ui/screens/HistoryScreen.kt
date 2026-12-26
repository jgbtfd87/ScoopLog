package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.HistoryEntry
import com.example.data.model.LitterBox
import com.example.ui.HistoryFilter
import com.example.ui.components.boxIconVector
import com.example.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorySheet(
    entries: List<HistoryEntry>,
    boxes: List<LitterBox>,
    filter: HistoryFilter,
    selectedBoxId: Long?,
    searchQuery: String,
    onFilterChange: (HistoryFilter) -> Unit,
    onBoxFilterChange: (Long?) -> Unit,
    onSearchChange: (String) -> Unit,
    onEntryClick: (HistoryEntry) -> Unit,
    onAddPastLog: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        HistoryList(
            entries = entries,
            boxes = boxes,
            filter = filter,
            selectedBoxId = selectedBoxId,
            searchQuery = searchQuery,
            onFilterChange = onFilterChange,
            onBoxFilterChange = onBoxFilterChange,
            onSearchChange = onSearchChange,
            onEntryClick = onEntryClick,
            onAddPastLog = onAddPastLog,
            onClose = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
        )
    }
}

@Composable
fun HistoryScreen(
    entries: List<HistoryEntry>,
    boxes: List<LitterBox>,
    filter: HistoryFilter,
    selectedBoxId: Long?,
    searchQuery: String,
    onFilterChange: (HistoryFilter) -> Unit,
    onBoxFilterChange: (Long?) -> Unit,
    onSearchChange: (String) -> Unit,
    onEntryClick: (HistoryEntry) -> Unit,
    onAddPastLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    HistoryList(
        entries = entries,
        boxes = boxes,
        filter = filter,
        selectedBoxId = selectedBoxId,
        searchQuery = searchQuery,
        onFilterChange = onFilterChange,
        onBoxFilterChange = onBoxFilterChange,
        onSearchChange = onSearchChange,
        onEntryClick = onEntryClick,
        onAddPastLog = onAddPastLog,
        modifier = modifier.fillMaxSize()
    )
}

@Composable
private fun HistoryList(
    entries: List<HistoryEntry>,
    boxes: List<LitterBox>,
    filter: HistoryFilter,
    selectedBoxId: Long?,
    searchQuery: String,
    onFilterChange: (HistoryFilter) -> Unit,
    onBoxFilterChange: (Long?) -> Unit,
    onSearchChange: (String) -> Unit,
    onEntryClick: (HistoryEntry) -> Unit,
    onAddPastLog: () -> Unit,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null
) {
    Box(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 4.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            litterHistoryItems(
                entries = entries,
                boxes = boxes,
                filter = filter,
                selectedBoxId = selectedBoxId,
                searchQuery = searchQuery,
                onFilterChange = onFilterChange,
                onBoxFilterChange = onBoxFilterChange,
                onSearchChange = onSearchChange,
                onEntryClick = onEntryClick,
                onClose = onClose
            )
        }

        FloatingActionButton(
            onClick = onAddPastLog,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_past_log_fab")
        ) {
            Icon(
                Icons.Rounded.Add,
                contentDescription = stringResource(R.string.action_add_past_log)
            )
        }
    }
}

fun LazyListScope.litterHistoryItems(
    entries: List<HistoryEntry>,
    boxes: List<LitterBox>,
    filter: HistoryFilter,
    selectedBoxId: Long?,
    searchQuery: String,
    onFilterChange: (HistoryFilter) -> Unit,
    onBoxFilterChange: (Long?) -> Unit,
    onSearchChange: (String) -> Unit,
    onEntryClick: (HistoryEntry) -> Unit,
    onClose: (() -> Unit)? = null
) {
    val grouped = entries.groupBy { it.localDateIso }

    item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.history_entry_count, entries.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onClose != null) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("history_sheet_close")
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_close)
                    )
                }
            }
        }
    }

    item {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text(stringResource(R.string.history_search_hint)) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("history_search_input")
        )
    }

    item {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryFilter.entries.forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = {
                            onFilterChange(option)
                            if (option == HistoryFilter.SCOOPS) onBoxFilterChange(null)
                        },
                        label = { Text(option.label) },
                        modifier = Modifier.testTag("history_filter_${option.name.lowercase()}")
                    )
                }
            }

            if (filter != HistoryFilter.SCOOPS && boxes.isNotEmpty()) {
                HistoryBoxFilters(
                    boxes = boxes,
                    selectedBoxId = selectedBoxId,
                    onBoxFilterChange = onBoxFilterChange
                )
            }
        }
    }

    if (entries.isEmpty()) {
        item {
            val isFiltered = searchQuery.isNotBlank() || filter != HistoryFilter.ALL || selectedBoxId != null
            EmptyHistoryState(isFiltered = isFiltered)
        }
    } else {
        grouped.forEach { (dateIso, dayEntries) ->
            item(key = "header_$dateIso") {
                Text(
                    text = DateUtils.formatDisplayDate(dateIso),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                )
            }
            items(
                items = dayEntries,
                key = { it.uniqueKey }
            ) { entry ->
                HistoryEntryCard(
                    entry = entry,
                    boxes = boxes,
                    onClick = { onEntryClick(entry) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryBoxFilters(
    boxes: List<LitterBox>,
    selectedBoxId: Long?,
    onBoxFilterChange: (Long?) -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        boxes.forEach { box ->
            FilterChip(
                selected = selectedBoxId == box.id,
                onClick = {
                    onBoxFilterChange(if (selectedBoxId == box.id) null else box.id)
                },
                label = { Text(box.name) },
                leadingIcon = {
                    Icon(
                        boxIconVector(box.iconKey),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun HistoryEntryCard(
    entry: HistoryEntry,
    boxes: List<LitterBox>,
    onClick: () -> Unit
) {
    val isClean = entry is HistoryEntry.DeepClean
    val badgeBg = if (isClean) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val badgeFg = if (isClean) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("history_item_${entry.uniqueKey}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (entry) {
                        is HistoryEntry.Scoop -> Icons.Outlined.Pets
                        is HistoryEntry.DeepClean -> Icons.Outlined.CleaningServices
                    },
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (entry) {
                            is HistoryEntry.Scoop -> "Scooped all ${entry.boxCountSnapshot} boxes"
                            is HistoryEntry.DeepClean -> entry.title
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = DateUtils.formatTimeMillis(entry.timestampEpochMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (entry is HistoryEntry.DeepClean) {
                    Spacer(modifier = Modifier.height(6.dp))
                    DeepCleanPawRow(
                        boxes = boxes,
                        cleanedBoxIds = entry.cleanedBoxIds
                    )
                }

                if (entry.note.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun DeepCleanPawRow(
    boxes: List<LitterBox>,
    cleanedBoxIds: Set<Long>
) {
    val displayBoxes = boxes.ifEmpty {
        cleanedBoxIds.mapIndexed { index, id ->
            LitterBox(id = id, name = "Box ${index + 1}")
        }
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag("deep_clean_paw_row")
    ) {
        displayBoxes.forEach { box ->
            val lit = box.id in cleanedBoxIds
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (lit) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHighest
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Pets,
                    contentDescription = if (lit) "${box.name} cleaned" else "${box.name} not cleaned",
                    tint = if (lit) MaterialTheme.colorScheme.onTertiaryContainer
                    else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyHistoryState(isFiltered: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!isFiltered) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_history_1797726348239),
                contentDescription = "Sleeping cat beside a potted fern",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.78f)
                    .height(175.dp)
                    .clip(RoundedCornerShape(28.dp))
            )
            Spacer(modifier = Modifier.height(18.dp))
        }
        Text(
            text = stringResource(
                if (isFiltered) R.string.history_no_match_title else R.string.history_empty_title
            ),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(
                if (isFiltered) R.string.history_no_match_body else R.string.history_empty_body
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
