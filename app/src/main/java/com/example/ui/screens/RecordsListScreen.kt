package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ProductionOptions
import com.example.data.ProductionRecord
import com.example.ui.components.DropdownPillChip
import com.example.ui.components.StaticPillBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalSheetColors
import com.example.ui.theme.SheetPills

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordsListScreen(
    records: List<ProductionRecord>,
    totalRecordsCount: Int,
    onEditRecord: (ProductionRecord) -> Unit,
    onDuplicateRecord: (ProductionRecord) -> Unit,
    onDeleteRecord: (ProductionRecord) -> Unit,
    onQuickUpdate: (ProductionRecord, (ProductionRecord) -> ProductionRecord) -> Unit,
    onAddRow: () -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDelete by remember { mutableStateOf<ProductionRecord?>(null) }

    if (records.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (totalRecordsCount > 0) Icons.Rounded.FilterAltOff else Icons.Rounded.Inventory2,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(48.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (totalRecordsCount > 0) "No matching work orders" else "No work orders recorded",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (totalRecordsCount > 0) {
                    "Clear your search or status filter to view all orders."
                } else {
                    "Add your first production line work order to get started."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            if (totalRecordsCount > 0) {
                OutlinedButton(onClick = onClearFilters) {
                    Text("Clear filters")
                }
            } else {
                Button(onClick = onAddRow) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Row")
                }
            }
        }
        return
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(records, key = { it.id }) { record ->
                ProductionRecordCard(
                    record = record,
                    onEdit = { onEditRecord(record) },
                    onDuplicate = { onDuplicateRecord(record) },
                    onDeleteRequest = { pendingDelete = record },
                    onQuickUpdate = { transform -> onQuickUpdate(record, transform) }
                )
            }
        }
    }

    pendingDelete?.let { record ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete row #${record.slNo}?") },
            text = {
                Text(
                    "Work order ${record.workOrder.ifBlank { record.modelName }} (${record.qty} units) will be permanently removed from this sheet."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteRecord(record)
                        pendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductionRecordCard(
    record: ProductionRecord,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDeleteRequest: () -> Unit,
    onQuickUpdate: ((ProductionRecord) -> ProductionRecord) -> Unit
) {
    val sheetColors = LocalSheetColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("record_card_${record.slNo}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, sheetColors.gridLine),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Warm peach strip header matching reference Google Sheet
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(sheetColors.headerBackground.copy(alpha = 0.72f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, sheetColors.gridLineStrong.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "#${record.slNo}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (record.workOrder.isNotBlank()) "WO ${record.workOrder}" else "No Work Order",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = sheetColors.headerText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (record.date.isNotBlank()) {
                        Text(
                            text = record.date,
                            style = MaterialTheme.typography.labelSmall,
                            color = sheetColors.headerText.copy(alpha = 0.75f)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                ) {
                    Text(
                        text = "QTY ${record.qty}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Primary pills row (Model, OLED, Sensor)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (record.modelName.isNotBlank()) {
                        StaticPillBadge(
                            text = record.modelName,
                            style = SheetPills.forModel(record.modelName)
                        )
                    }
                    if (record.oledSpec.isNotBlank()) {
                        StaticPillBadge(
                            text = record.oledSpec,
                            style = SheetPills.forOled(record.oledSpec)
                        )
                    }
                    if (record.sensorSpec.isNotBlank()) {
                        StaticPillBadge(
                            text = record.sensorSpec,
                            style = SheetPills.forSensor(record.sensorSpec)
                        )
                    }
                    if (record.builtBy.isNotBlank()) {
                        StaticPillBadge(
                            text = record.builtBy,
                            style = SheetPills.forBuilder(record.builtBy)
                        )
                    }
                }

                // Inline interactive Status & Location dropdowns
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DropdownPillChip(
                        selectedValue = record.status,
                        options = ProductionOptions.statuses,
                        styleFor = SheetPills::forStatus,
                        onSelected = { s -> onQuickUpdate { it.copy(status = s) } },
                        testTag = "card_status_${record.slNo}"
                    )
                    DropdownPillChip(
                        selectedValue = record.location,
                        options = ProductionOptions.locations,
                        styleFor = SheetPills::forLocation,
                        onSelected = { l -> onQuickUpdate { it.copy(location = l) } },
                        testTag = "card_location_${record.slNo}"
                    )
                }

                // Serial numbers block
                if (record.unitSlNo.isNotBlank() || record.tuveList().isNotEmpty() || record.boardList().isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(0.5.dp, sheetColors.gridLine)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (record.unitSlNo.isNotBlank()) {
                                MetaLine(label = "UNIT SL", value = record.unitSlNo)
                            }
                            val tuve = record.tuveList()
                            if (tuve.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "TUVE (${tuve.size}): ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        tuve.forEach { t ->
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(MaterialTheme.colorScheme.surface)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = t,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            val boards = record.boardList()
                            if (boards.isNotEmpty()) {
                                MetaLine(label = "BOARD NO", value = boards.joinToString(", "))
                            }
                        }
                    }
                }

                // Unit Configuration tags
                val configs = record.activeConfigLabels()
                if (configs.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        configs.forEach { cfg ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = cfg,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Build issues alert
                if (record.buildIssues.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = SheetPills.IssueTint.background.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Build issue",
                                tint = SheetPills.IssueTint.content,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = record.buildIssues,
                                style = MaterialTheme.typography.bodySmall,
                                color = SheetPills.IssueTint.content,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Other spec & remarks
                if (record.otherSpec.isNotBlank() || record.remarks.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (record.otherSpec.isNotBlank()) {
                            Text(
                                text = "Other: ${record.otherSpec}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (record.remarks.isNotBlank()) {
                            Text(
                                text = "Remarks: ${record.remarks}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                HorizontalDivider(color = sheetColors.gridLine.copy(alpha = 0.6f))

                // Card Actions (48dp touch targets preserved)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDuplicate,
                        modifier = Modifier.testTag("duplicate_card_${record.slNo}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Duplicate row",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onDeleteRequest,
                        modifier = Modifier.testTag("delete_card_${record.slNo}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete row",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_card_${record.slNo}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Edit Row")
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
