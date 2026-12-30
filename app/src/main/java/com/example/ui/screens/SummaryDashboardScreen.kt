package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ProductionOptions
import com.example.data.ProductionRecord
import com.example.sheets.SheetsSyncUiState
import com.example.sheets.SyncPhase
import com.example.ui.ModelBuildStat
import com.example.ui.ProductionSummary
import com.example.ui.components.StaticPillBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalSheetColors
import com.example.ui.theme.PillStyle
import com.example.ui.theme.SheetEmerald
import com.example.ui.theme.SheetEmeraldDark
import com.example.ui.theme.SheetPills

@Composable
fun SummaryDashboardScreen(
    summary: ProductionSummary,
    records: List<ProductionRecord>,
    syncState: SheetsSyncUiState,
    onOpenSync: () -> Unit,
    onFilterByStatus: (String) -> Unit,
    onFilterByModel: (String) -> Unit,
    onEditRecord: (ProductionRecord) -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onToggleAutoImport: (Boolean) -> Unit,
    onImportNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetColors = LocalSheetColors.current
    val completionRatio = if (summary.totalQty > 0) {
        summary.completedQty.toFloat() / summary.totalQty.toFloat()
    } else 0f
    val completionPct = (completionRatio * 100f).toInt()
    val issueRecords = records.filter { it.buildIssues.isNotBlank() }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero completion card with drawn progress ring
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(SheetEmeraldDark, SheetEmerald)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PRODUCTION OVERVIEW",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                                letterSpacing = 0.8.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${summary.totalQty} Total Units",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${summary.totalRows} work orders • ${summary.completedQty} completed",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }

                        Box(
                            modifier = Modifier.size(74.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(
                                    color = Color.White.copy(alpha = 0.22f),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = stroke
                                )
                                drawArc(
                                    color = Color(0xFFFCE5CD),
                                    startAngle = -90f,
                                    sweepAngle = 360f * completionRatio.coerceIn(0f, 1f),
                                    useCenter = false,
                                    style = stroke
                                )
                            }
                            Text(
                                text = "$completionPct%",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Status KPI row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusKpiCard(
                        title = "Completed",
                        units = summary.completedQty,
                        orders = summary.completedRows,
                        icon = Icons.Rounded.CheckCircle,
                        style = SheetPills.Completed,
                        onClick = { onFilterByStatus(ProductionOptions.STATUS_COMPLETED) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_completed")
                    )
                    StatusKpiCard(
                        title = "In Progress",
                        units = summary.wipQty,
                        orders = summary.wipRows,
                        icon = Icons.Rounded.HourglassTop,
                        style = SheetPills.Wip,
                        onClick = { onFilterByStatus(ProductionOptions.STATUS_WIP) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_wip")
                    )
                }
            }

            // Build Units by Model Name
            item {
                ModelBuildCountCard(
                    modelStats = summary.modelStats,
                    totalUnits = summary.totalQty,
                    onSelectModel = onFilterByModel
                )
            }

            // Unit Location Breakdown
            item {
                BreakdownCard(
                    title = "Unit Location",
                    total = summary.totalQty,
                    entries = summary.locationBreakdown,
                    styleFor = SheetPills::forLocation
                )
            }

            // OLED & Sensor Specs
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BreakdownCard(
                        title = "OLED Spec",
                        total = summary.totalQty,
                        entries = summary.oledBreakdown,
                        styleFor = SheetPills::forOled,
                        modifier = Modifier.weight(1f)
                    )
                    BreakdownCard(
                        title = "Sensor Spec",
                        total = summary.totalQty,
                        entries = summary.sensorBreakdown,
                        styleFor = SheetPills::forSensor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Builder Breakdown
            if (summary.builderBreakdown.isNotEmpty()) {
                item {
                    BreakdownCard(
                        title = "Units by Builder",
                        total = summary.totalQty,
                        entries = summary.builderBreakdown,
                        styleFor = SheetPills::forBuilder
                    )
                }
            }

            // Build Issues section
            if (issueRecords.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, SheetPills.IssueTint.content.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = SheetPills.IssueTint.content,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Open Build Issues (${issueRecords.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SheetPills.IssueTint.content
                                )
                            }
                            issueRecords.forEach { rec ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onEditRecord(rec) },
                                    color = SheetPills.IssueTint.background.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "WO ${rec.workOrder.ifBlank { "#${rec.slNo}" }}",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SheetPills.IssueTint.content
                                        )
                                        Text(
                                            text = rec.buildIssues,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Google Sheets live sync & automatic import Card
            item {
                val syncTitle = when (syncState.phase) {
                    SyncPhase.SYNCED, SyncPhase.LINKED_IDLE -> "Google Sheets Connected"
                    SyncPhase.SYNCING, SyncPhase.PENDING_PUSH -> "Saving to Google Sheets…"
                    SyncPhase.AUTHORIZING -> "Connecting to Google Sheets…"
                    SyncPhase.AUTH_REQUIRED -> "Google Sheets Reconnect Needed"
                    SyncPhase.ERROR -> "Google Sheets Sync Issue"
                    SyncPhase.DISCONNECTED -> "Google Sheets Not Connected"
                }
                val syncSubtitle = when {
                    syncState.isLinked -> "Sheet: ${syncState.spreadsheetTitle.ifBlank { "Production Sheet" }} • Auto-save ${if (syncState.autoSyncEnabled) "ON" else "OFF"} • Auto-import ${if (syncState.autoImportEnabled) "ON" else "OFF"}"
                    else -> "Connect your Google account to automatically save and import rows from Google Sheets."
                }
                val syncIcon = when (syncState.phase) {
                    SyncPhase.SYNCED, SyncPhase.LINKED_IDLE -> Icons.Rounded.CloudDone
                    SyncPhase.SYNCING, SyncPhase.PENDING_PUSH, SyncPhase.AUTHORIZING -> Icons.Rounded.CloudSync
                    else -> Icons.Rounded.CloudOff
                }
                val syncTint = when (syncState.phase) {
                    SyncPhase.SYNCED, SyncPhase.LINKED_IDLE -> MaterialTheme.colorScheme.primary
                    SyncPhase.SYNCING, SyncPhase.PENDING_PUSH -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, sheetColors.gridLine)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = syncIcon,
                                contentDescription = null,
                                tint = syncTint,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = syncTitle,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = syncSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        HorizontalDivider(color = sheetColors.gridLine.copy(alpha = 0.6f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Automatic save to Google Sheets",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Saves edits automatically & when leaving the app",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = syncState.autoSyncEnabled,
                                onCheckedChange = onToggleAutoSync,
                                modifier = Modifier.testTag("summary_auto_save_switch")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Automatic import from Google Sheets",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Imports sheet updates on open & every 20s",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = syncState.autoImportEnabled,
                                onCheckedChange = onToggleAutoImport,
                                modifier = Modifier.testTag("summary_auto_import_switch")
                            )
                        }
                        Button(
                            onClick = onOpenSync,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("summary_sync_button")
                        ) {
                            Icon(
                                Icons.Rounded.CloudSync,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (syncState.isLinked) "Manage Google Sheets Sync" else "Connect Google Sheets")
                        }
                        OutlinedButton(
                            onClick = onImportNow,
                            enabled = !syncState.isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("summary_import_sheets_button")
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Import Latest from Google Sheets")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusKpiCard(
    title: String,
    units: Int,
    orders: Int,
    icon: ImageVector,
    style: PillStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = style.background,
        border = BorderStroke(1.dp, style.content.copy(alpha = 0.14f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = style.content,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = units.toString(),
                fontFamily = JetBrainsMonoFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = style.content
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = style.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$orders WO",
                style = MaterialTheme.typography.labelSmall,
                color = style.content.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun BreakdownCard(
    title: String,
    total: Int,
    entries: Map<String, Int>,
    styleFor: (String) -> PillStyle,
    modifier: Modifier = Modifier
) {
    val sheetColors = LocalSheetColors.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, sheetColors.gridLine)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (entries.isEmpty()) {
                Text(
                    text = "No data yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                entries.forEach { (label, count) ->
                    val ratio = if (total > 0) count.toFloat() / total.toFloat() else 0f
                    val style = styleFor(label)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StaticPillBadge(
                                text = label,
                                style = style,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "$count",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio.coerceIn(0f, 1f))
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(style.content.copy(alpha = 0.78f))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelBuildCountCard(
    modelStats: List<ModelBuildStat>,
    totalUnits: Int,
    onSelectModel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetColors = LocalSheetColors.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("summary_model_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, sheetColors.gridLine)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Category,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Build Units by Model",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (modelStats.isNotEmpty()) {
                    Text(
                        text = "${modelStats.size} ${if (modelStats.size == 1) "model" else "models"} • $totalUnits units",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (modelStats.isEmpty()) {
                Text(
                    text = "No model builds recorded yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    modelStats.forEachIndexed { index, stat ->
                        val style = SheetPills.forModel(stat.modelName)
                        val isClickable = !stat.modelName.equals("Unspecified", ignoreCase = true)
                        val completedRatio = if (stat.totalUnits > 0) {
                            stat.completedUnits.toFloat() / stat.totalUnits.toFloat()
                        } else 0f
                        val wipRatio = if (stat.totalUnits > 0) {
                            stat.wipUnits.toFloat() / stat.totalUnits.toFloat()
                        } else 0f
                        val safeTag = stat.modelName
                            .lowercase()
                            .replace(Regex("[^a-z0-9]+"), "_")
                            .trim('_')

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .then(
                                    if (isClickable) {
                                        Modifier.clickable { onSelectModel(stat.modelName) }
                                    } else {
                                        Modifier
                                    }
                                )
                                .testTag("model_row_${safeTag}_$index"),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, sheetColors.gridLine.copy(alpha = 0.65f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    StaticPillBadge(
                                        text = stat.modelName,
                                        style = style,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${stat.totalUnits} ${if (stat.totalUnits == 1) "unit" else "units"}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${stat.completedUnits} completed",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SheetPills.Completed.content
                                    )
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${stat.wipUnits} in progress",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SheetPills.Wip.content
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = "${stat.orderCount} WO",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        if (completedRatio > 0f) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(completedRatio)
                                                    .height(6.dp)
                                                    .background(SheetPills.Completed.content)
                                            )
                                        }
                                        if (wipRatio > 0f) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(wipRatio)
                                                    .height(6.dp)
                                                    .background(SheetPills.Wip.content.copy(alpha = 0.85f))
                                            )
                                        }
                                        val remaining = (1f - completedRatio - wipRatio).coerceAtLeast(0f)
                                        if (remaining > 0f) {
                                            Spacer(modifier = Modifier.weight(remaining))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

