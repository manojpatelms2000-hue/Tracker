package com.example.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme
import com.example.data.ProductionOptions
import com.example.data.ProductionRecord
import com.example.sheets.ResolvedSheetDesign
import com.example.sheets.SheetDesignConfig
import com.example.sheets.SyncPhase
import com.example.ui.components.DropdownPillChip
import com.example.ui.components.FormulaBar
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalSheetColors
import com.example.ui.theme.PillStyle
import com.example.ui.theme.SheetPills

private object GridDims {
    val GutterW = 28.dp
    val SlNoW = 54.dp
    val DateW = 92.dp
    val WorkOrderW = 86.dp
    val ModelW = 128.dp
    val QtyW = 48.dp
    val BoardNoW = 114.dp
    val TuveW = 116.dp
    val UnitSlW = 116.dp
    val WorkAuthW = 118.dp
    val TenderNoW = 104.dp
    val CfgLabelW = 108.dp
    val CfgCheckW = 36.dp
    val OledW = 128.dp
    val SensorW = 132.dp
    val OtherSpecW = 136.dp
    val BuildIssuesW = 152.dp
    val StatusW = 148.dp
    val BuiltByW = 112.dp
    val LocationW = 122.dp
    val RemarksW = 160.dp

    val LetterHeaderH = 22.dp
    val TitleHeaderH = 44.dp
    val EmptyRowH = 34.dp
}

@Composable
fun SheetGridScreen(
    records: List<ProductionRecord>,
    totalRecordsCount: Int,
    selectedRecordId: Long?,
    knownModels: List<String>,
    knownBuilders: List<String>,
    syncPhase: SyncPhase,
    sheetDesign: SheetDesignConfig = SheetDesignConfig(),
    onOpenSync: () -> Unit,
    onSelectRecord: (ProductionRecord) -> Unit,
    onEditRecord: (ProductionRecord) -> Unit,
    onQuickUpdate: (ProductionRecord, (ProductionRecord) -> ProductionRecord) -> Unit,
    onAddRow: () -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetColors = LocalSheetColors.current
    val resolvedDesign = sheetDesign.resolved()
    val horizontalScrollState = rememberScrollState()
    val selectedRecord = records.firstOrNull { it.id == selectedRecordId } ?: records.firstOrNull()

    Column(modifier = modifier.fillMaxSize()) {
        // Authentic Google Sheets formula bar
        FormulaBar(
            record = selectedRecord,
            onEditClick = onEditRecord
        )

        if (records.isEmpty()) {
            EmptySheetState(
                isFiltered = totalRecordsCount > 0,
                onAddRow = onAddRow,
                onClearFilters = onClearFilters,
                modifier = Modifier.weight(1f)
            )
        } else {
            // Frozen Header Row (Letter Row + Styled Column Header Row)
            SheetHeaderRow(
                horizontalScrollState = horizontalScrollState,
                design = resolvedDesign
            )

            // Vertically scrollable grid with frozen SL NO column & synchronized horizontal scroll
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(sheetColors.cellBackground)
            ) {
                itemsIndexed(
                    items = records,
                    key = { _, item -> item.id }
                ) { index, record ->
                    val isSelected = record.id == selectedRecord?.id
                    SheetDataRow(
                        rowIndex = index,
                        record = record,
                        isSelected = isSelected,
                        design = resolvedDesign,
                        knownModels = knownModels,
                        knownBuilders = knownBuilders,
                        horizontalScrollState = horizontalScrollState,
                        onSelect = { onSelectRecord(record) },
                        onEdit = { onEditRecord(record) },
                        onQuickUpdate = { transform -> onQuickUpdate(record, transform) }
                    )
                }

                // Trailing empty Google Sheet grid rows for authentic spreadsheet feel
                val trailingRows = (6 - records.size).coerceAtLeast(3)
                items(trailingRows) { extraIdx ->
                    val displayRowNum = records.size + extraIdx + 1
                    EmptyTrailingSheetRow(
                        rowNumber = displayRowNum,
                        design = resolvedDesign,
                        horizontalScrollState = horizontalScrollState,
                        onAddRow = onAddRow
                    )
                }
            }
        }

        // Authentic Google Sheets bottom sheet-tab strip
        SheetTabStrip(
            rowCount = records.size,
            totalUnits = records.sumOf { it.qty },
            syncPhase = syncPhase,
            onOpenSync = onOpenSync
        )
    }
}

@Composable
private fun SheetHeaderRow(
    horizontalScrollState: ScrollState,
    design: ResolvedSheetDesign
) {
    val sheetColors = LocalSheetColors.current
    val isDark = isSystemInDarkTheme()
    val headerBg = if (isDark) design.headerPalette.darkBg else design.headerPalette.lightBg
    val headerFg = if (isDark) design.headerPalette.darkFg else design.headerPalette.lightFg

    val scrollableWidths = buildList {
        add(GridDims.DateW)
        add(GridDims.WorkOrderW)
        add(GridDims.ModelW)
        add(GridDims.QtyW)
        add(GridDims.BoardNoW)
        add(GridDims.TuveW)
        add(GridDims.UnitSlW)
        if (design.includeWorkAuth) add(GridDims.WorkAuthW)
        if (design.includeTender) add(GridDims.TenderNoW)
        add(GridDims.CfgLabelW)
        add(GridDims.CfgCheckW)
        add(GridDims.OledW)
        add(GridDims.SensorW)
        add(GridDims.OtherSpecW)
        add(GridDims.BuildIssuesW)
        add(GridDims.StatusW)
        add(GridDims.BuiltByW)
        add(GridDims.LocationW)
        add(GridDims.RemarksW)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Dynamic column letters: A..T (20 cols), A..S (19 cols), or A..R (18 cols)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(GridDims.LetterHeaderH)
                .background(sheetColors.columnLetterBg)
        ) {
            HeaderLetterCell(text = "", width = GridDims.GutterW)
            HeaderLetterCell(text = "A", width = GridDims.SlNoW, strongEnd = true)

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(horizontalScrollState)
            ) {
                scrollableWidths.forEachIndexed { idx, w ->
                    val letter = ('B'.code + idx).toChar().toString()
                    HeaderLetterCell(letter, w)
                }
            }
        }

        // Styled Google Sheet column title header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(GridDims.TitleHeaderH)
                .background(headerBg)
        ) {
            Box(
                modifier = Modifier
                    .width(GridDims.GutterW)
                    .fillMaxHeight()
                    .background(sheetColors.columnLetterBg)
                    .border(0.5.dp, sheetColors.gridLineStrong),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "1",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = sheetColors.columnLetterText
                )
            }
            HeaderTitleCell("SL NO", GridDims.SlNoW, textColor = headerFg, strongEnd = true)

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(horizontalScrollState)
            ) {
                HeaderTitleCell("Date", GridDims.DateW, textColor = headerFg)
                HeaderTitleCell("Work Order", GridDims.WorkOrderW, textColor = headerFg)
                HeaderTitleCell("Model Name", GridDims.ModelW, textColor = headerFg)
                HeaderTitleCell("Qty", GridDims.QtyW, textColor = headerFg)
                HeaderTitleCell("BOARD NO", GridDims.BoardNoW, textColor = headerFg)
                HeaderTitleCell("TUVE SL NO", GridDims.TuveW, textColor = headerFg)
                HeaderTitleCell("Unit SL no", GridDims.UnitSlW, textColor = headerFg)
                if (design.includeWorkAuth) {
                    HeaderTitleCell("Work Auth\nNo", GridDims.WorkAuthW, textColor = headerFg)
                }
                if (design.includeTender) {
                    HeaderTitleCell("Tender No.", GridDims.TenderNoW, textColor = headerFg)
                }
                HeaderTitleCell("Unit\nConfiguration", GridDims.CfgLabelW + GridDims.CfgCheckW, textColor = headerFg)
                HeaderTitleCell("OLED\nSpecification", GridDims.OledW, textColor = headerFg)
                HeaderTitleCell("Sensor\nSpecification", GridDims.SensorW, textColor = headerFg)
                HeaderTitleCell("Other\nspecification", GridDims.OtherSpecW, textColor = headerFg)
                HeaderTitleCell("Build Issues", GridDims.BuildIssuesW, textColor = headerFg)
                HeaderTitleCell("Status", GridDims.StatusW, textColor = headerFg)
                HeaderTitleCell("Unit Build\nby", GridDims.BuiltByW, textColor = headerFg)
                HeaderTitleCell("Unit\nLocation", GridDims.LocationW, textColor = headerFg)
                HeaderTitleCell("Remarks", GridDims.RemarksW, textColor = headerFg)
            }
        }
    }
}

@Composable
private fun HeaderLetterCell(
    text: String,
    width: Dp,
    strongEnd: Boolean = false
) {
    val sheetColors = LocalSheetColors.current
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .border(0.5.dp, sheetColors.gridLine)
            .then(
                if (strongEnd) {
                    Modifier.border(width = 1.dp, color = sheetColors.gridLineStrong)
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = sheetColors.columnLetterText
        )
    }
}

@Composable
private fun HeaderTitleCell(
    text: String,
    width: Dp,
    textColor: Color = LocalSheetColors.current.headerText,
    strongEnd: Boolean = false
) {
    val sheetColors = LocalSheetColors.current
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .border(0.5.dp, sheetColors.gridLineStrong)
            .then(
                if (strongEnd) Modifier.border(1.dp, sheetColors.gridLineStrong) else Modifier
            )
            .padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            lineHeight = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SheetDataRow(
    rowIndex: Int,
    record: ProductionRecord,
    isSelected: Boolean,
    design: ResolvedSheetDesign,
    knownModels: List<String>,
    knownBuilders: List<String>,
    horizontalScrollState: ScrollState,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onQuickUpdate: ((ProductionRecord) -> ProductionRecord) -> Unit
) {
    val sheetColors = LocalSheetColors.current
    val rowBg = if (rowIndex % 2 == 0) sheetColors.cellBackground else sheetColors.cellAltBackground
    val selectionTint = if (isSelected) sheetColors.selectionBorder.copy(alpha = 0.04f) else Color.Transparent
    val subRowH = design.rowDensity.appSubRowHeightDp.dp
    val dataRowH = subRowH * design.configRowCount
    val plainPillStyle = PillStyle(sheetColors.cellAltBackground, sheetColors.cellText)
    fun pillStyle(styled: (String) -> PillStyle): (String) -> PillStyle =
        if (design.useColoredPills) styled else { _ -> plainPillStyle }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(dataRowH)
            .background(rowBg)
            .background(selectionTint)
            .testTag("sheet_row_${record.slNo}")
    ) {
        // Frozen Gutter (row span 2..6 style)
        Box(
            modifier = Modifier
                .width(GridDims.GutterW)
                .fillMaxHeight()
                .background(
                    if (isSelected) sheetColors.selectionBorder.copy(alpha = 0.16f)
                    else sheetColors.columnLetterBg
                )
                .border(0.5.dp, sheetColors.gridLine)
                .clickable { onSelect() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = (rowIndex + 2).toString(),
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) sheetColors.selectionBorder else sheetColors.columnLetterText
            )
        }

        // Frozen Column A: SL NO
        GridTextCell(
            text = record.slNo.toString(),
            width = GridDims.SlNoW,
            isMono = true,
            isBold = true,
            isSelected = isSelected,
            strongEnd = true,
            onClick = { onSelect(); onEdit() }
        )

        // Horizontally scrollable columns B..R
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(horizontalScrollState)
        ) {
            // B: Date
            GridTextCell(
                text = record.date.ifBlank { "—" },
                width = GridDims.DateW,
                isMono = true,
                onClick = { onSelect(); onEdit() }
            )
            // C: Work Order
            GridTextCell(
                text = record.workOrder.ifBlank { "—" },
                width = GridDims.WorkOrderW,
                isMono = true,
                isBold = true,
                onClick = { onSelect(); onEdit() }
            )
            // Model Name (Dropdown Pill)
            GridCellContainer(width = GridDims.ModelW, onClick = onSelect) {
                DropdownPillChip(
                    selectedValue = record.modelName,
                    options = knownModels,
                    styleFor = pillStyle(SheetPills::forModel),
                    onSelected = { newVal ->
                        onQuickUpdate { it.copy(modelName = newVal) }
                    },
                    testTag = "pill_model_${record.slNo}",
                    placeholder = "Model"
                )
            }
            // Qty
            GridTextCell(
                text = record.qty.toString(),
                width = GridDims.QtyW,
                isMono = true,
                isBold = true,
                onClick = { onSelect(); onEdit() }
            )
            // BOARD NO (5 or 6 sub-lines matching active design)
            SubLineListCell(
                lines = record.boardList(),
                width = GridDims.BoardNoW,
                visibleSlots = design.configRowCount,
                subRowHeight = subRowH,
                onClick = { onSelect(); onEdit() }
            )
            // TUVE SL NO (multiline mono list)
            Box(
                modifier = Modifier
                    .width(GridDims.TuveW)
                    .fillMaxHeight()
                    .border(0.5.dp, sheetColors.gridLine)
                    .clickable { onSelect(); onEdit() }
                    .padding(horizontal = 5.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                val tuveLines = record.tuveList()
                Text(
                    text = if (tuveLines.isEmpty()) "—" else tuveLines.joinToString("\n"),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = if (tuveLines.isEmpty()) sheetColors.cellMutedText else sheetColors.cellText,
                    textAlign = TextAlign.Center,
                    maxLines = 10,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // Unit SL no
            GridTextCell(
                text = record.unitSlNo.ifBlank { "—" },
                width = GridDims.UnitSlW,
                isMono = true,
                fontSize = 10.5f,
                onClick = { onSelect(); onEdit() }
            )
            // Optional Work Authorization No
            if (design.includeWorkAuth) {
                GridTextCell(
                    text = record.workAuthNo.ifBlank { "—" },
                    width = GridDims.WorkAuthW,
                    isMono = true,
                    fontSize = 10.5f,
                    onClick = { onSelect(); onEdit() }
                )
            }
            // Optional Tender No.
            if (design.includeTender) {
                GridTextCell(
                    text = record.tenderNo.ifBlank { "—" },
                    width = GridDims.TenderNoW,
                    isMono = true,
                    fontSize = 10.5f,
                    onClick = { onSelect(); onEdit() }
                )
            }
            // Unit Configuration checkbox matrix (5 or 6 rows)
            Column(
                modifier = Modifier
                    .width(GridDims.CfgLabelW + GridDims.CfgCheckW)
                    .fillMaxHeight()
            ) {
                ConfigMatrixRow(
                    label = "Recording",
                    checked = record.cfgRecording,
                    rowHeight = subRowH,
                    onToggle = {
                        onSelect()
                        onQuickUpdate { it.copy(cfgRecording = !it.cfgRecording) }
                    },
                    testTag = "cfg_recording_${record.slNo}"
                )
                if (design.includeNonRecording) {
                    ConfigMatrixRow(
                        label = "Non Recording",
                        checked = record.cfgNonRecording,
                        rowHeight = subRowH,
                        onToggle = {
                            onSelect()
                            onQuickUpdate { it.copy(cfgNonRecording = !it.cfgNonRecording) }
                        },
                        testTag = "cfg_non_recording_${record.slNo}"
                    )
                }
                ConfigMatrixRow(
                    label = "Laser",
                    checked = record.cfgLaser,
                    rowHeight = subRowH,
                    onToggle = {
                        onSelect()
                        onQuickUpdate { it.copy(cfgLaser = !it.cfgLaser) }
                    },
                    testTag = "cfg_laser_${record.slNo}"
                )
                ConfigMatrixRow(
                    label = "LRF",
                    checked = record.cfgLrf,
                    rowHeight = subRowH,
                    onToggle = {
                        onSelect()
                        onQuickUpdate { it.copy(cfgLrf = !it.cfgLrf) }
                    },
                    testTag = "cfg_lrf_${record.slNo}"
                )
                ConfigMatrixRow(
                    label = "12 Pin LEMO",
                    checked = record.cfg12PinLemo,
                    rowHeight = subRowH,
                    onToggle = {
                        onSelect()
                        onQuickUpdate { it.copy(cfg12PinLemo = !it.cfg12PinLemo) }
                    },
                    testTag = "cfg_12pin_${record.slNo}"
                )
                ConfigMatrixRow(
                    label = "16 Pin LEMO",
                    checked = record.cfg16PinLemo,
                    rowHeight = subRowH,
                    onToggle = {
                        onSelect()
                        onQuickUpdate { it.copy(cfg16PinLemo = !it.cfg16PinLemo) }
                    },
                    testTag = "cfg_16pin_${record.slNo}"
                )
            }
            // OLED Specification (Dropdown Pill)
            GridCellContainer(width = GridDims.OledW, onClick = onSelect) {
                DropdownPillChip(
                    selectedValue = record.oledSpec,
                    options = ProductionOptions.oledSpecs,
                    styleFor = pillStyle(SheetPills::forOled),
                    onSelected = { newVal ->
                        onQuickUpdate { it.copy(oledSpec = newVal) }
                    },
                    testTag = "pill_oled_${record.slNo}",
                    placeholder = "OLED"
                )
            }
            // Sensor Specification (Dropdown Pill)
            GridCellContainer(width = GridDims.SensorW, onClick = onSelect) {
                DropdownPillChip(
                    selectedValue = record.sensorSpec,
                    options = ProductionOptions.sensorSpecs,
                    styleFor = pillStyle(SheetPills::forSensor),
                    onSelected = { newVal ->
                        onQuickUpdate { it.copy(sensorSpec = newVal) }
                    },
                    testTag = "pill_sensor_${record.slNo}",
                    placeholder = "Sensor"
                )
            }
            // Other specification
            GridTextCell(
                text = record.otherSpec,
                width = GridDims.OtherSpecW,
                align = TextAlign.Start,
                onClick = { onSelect(); onEdit() }
            )
            // Build Issues
            val hasIssue = record.buildIssues.isNotBlank()
            Box(
                modifier = Modifier
                    .width(GridDims.BuildIssuesW)
                    .fillMaxHeight()
                    .background(
                        if (hasIssue && design.useColoredPills) SheetPills.IssueTint.background.copy(alpha = 0.55f)
                        else Color.Transparent
                    )
                    .border(0.5.dp, sheetColors.gridLine)
                    .clickable { onSelect(); onEdit() }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = record.buildIssues,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasIssue && design.useColoredPills) SheetPills.IssueTint.content else sheetColors.cellText,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // Status (Dropdown Pill)
            GridCellContainer(width = GridDims.StatusW, onClick = onSelect) {
                DropdownPillChip(
                    selectedValue = record.status,
                    options = ProductionOptions.statuses,
                    styleFor = pillStyle(SheetPills::forStatus),
                    onSelected = { newVal ->
                        onQuickUpdate { it.copy(status = newVal) }
                    },
                    testTag = "pill_status_${record.slNo}",
                    placeholder = "Status"
                )
            }
            // Unit Build by (Dropdown Pill)
            GridCellContainer(width = GridDims.BuiltByW, onClick = onSelect) {
                DropdownPillChip(
                    selectedValue = record.builtBy,
                    options = knownBuilders,
                    styleFor = pillStyle(SheetPills::forBuilder),
                    onSelected = { newVal ->
                        onQuickUpdate { it.copy(builtBy = newVal) }
                    },
                    testTag = "pill_builder_${record.slNo}",
                    placeholder = "Builder"
                )
            }
            // Unit Location (Dropdown Pill)
            GridCellContainer(width = GridDims.LocationW, onClick = onSelect) {
                DropdownPillChip(
                    selectedValue = record.location,
                    options = ProductionOptions.locations,
                    styleFor = pillStyle(SheetPills::forLocation),
                    onSelected = { newVal ->
                        onQuickUpdate { it.copy(location = newVal) }
                    },
                    testTag = "pill_location_${record.slNo}",
                    placeholder = "Location"
                )
            }
            // Remarks
            GridTextCell(
                text = record.remarks,
                width = GridDims.RemarksW,
                align = TextAlign.Start,
                onClick = { onSelect(); onEdit() }
            )
        }
    }
}

@Composable
private fun SubLineListCell(
    lines: List<String>,
    width: Dp,
    visibleSlots: Int,
    subRowHeight: Dp,
    onClick: () -> Unit
) {
    val sheetColors = LocalSheetColors.current
    Column(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .border(0.5.dp, sheetColors.gridLine)
            .clickable(onClick = onClick)
    ) {
        for (slot in 0 until visibleSlots) {
            val text = if (slot == visibleSlots - 1 && lines.size > visibleSlots) {
                "+${lines.size - (visibleSlots - 1)} more"
            } else {
                lines.getOrNull(slot).orEmpty()
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(subRowHeight)
                    .border(0.5.dp, sheetColors.gridLine.copy(alpha = 0.65f))
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.5.sp,
                    color = sheetColors.cellText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ConfigMatrixRow(
    label: String,
    checked: Boolean,
    rowHeight: Dp,
    onToggle: () -> Unit,
    testTag: String
) {
    val sheetColors = LocalSheetColors.current
    Row(
        modifier = Modifier
            .width(GridDims.CfgLabelW + GridDims.CfgCheckW)
            .height(rowHeight)
            .background(if (checked) sheetColors.selectionBorder.copy(alpha = 0.06f) else Color.Transparent)
            .clickable(onClick = onToggle)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(GridDims.CfgLabelW)
                .fillMaxHeight()
                .border(0.5.dp, sheetColors.gridLine)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                color = sheetColors.cellText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .width(GridDims.CfgCheckW)
                .fillMaxHeight()
                .border(0.5.dp, sheetColors.gridLine),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                contentDescription = if (checked) "$label checked" else "$label unchecked",
                tint = if (checked) MaterialTheme.colorScheme.primary else sheetColors.cellMutedText,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun GridCellContainer(
    width: Dp,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val sheetColors = LocalSheetColors.current
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .border(0.5.dp, sheetColors.gridLine)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun GridTextCell(
    text: String,
    width: Dp,
    isMono: Boolean = false,
    isBold: Boolean = false,
    isSelected: Boolean = false,
    strongEnd: Boolean = false,
    align: TextAlign = TextAlign.Center,
    fontSize: Float = 11.5f,
    onClick: () -> Unit
) {
    val sheetColors = LocalSheetColors.current
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .border(0.5.dp, sheetColors.gridLine)
            .then(
                if (strongEnd) Modifier.border(1.dp, sheetColors.gridLineStrong) else Modifier
            )
            .then(
                if (isSelected) Modifier.border(1.5.dp, sheetColors.selectionBorder) else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = if (align == TextAlign.Start) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text = text,
            fontFamily = if (isMono) JetBrainsMonoFamily else MaterialTheme.typography.bodySmall.fontFamily,
            fontSize = fontSize.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            color = sheetColors.cellText,
            textAlign = align,
            maxLines = 6,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyTrailingSheetRow(
    rowNumber: Int,
    design: ResolvedSheetDesign,
    horizontalScrollState: ScrollState,
    onAddRow: () -> Unit
) {
    val sheetColors = LocalSheetColors.current
    val widths = buildList {
        add(GridDims.DateW)
        add(GridDims.WorkOrderW)
        add(GridDims.ModelW)
        add(GridDims.QtyW)
        add(GridDims.BoardNoW)
        add(GridDims.TuveW)
        add(GridDims.UnitSlW)
        if (design.includeWorkAuth) add(GridDims.WorkAuthW)
        if (design.includeTender) add(GridDims.TenderNoW)
        add(GridDims.CfgLabelW)
        add(GridDims.CfgCheckW)
        add(GridDims.OledW)
        add(GridDims.SensorW)
        add(GridDims.OtherSpecW)
        add(GridDims.BuildIssuesW)
        add(GridDims.StatusW)
        add(GridDims.BuiltByW)
        add(GridDims.LocationW)
        add(GridDims.RemarksW)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(GridDims.EmptyRowH)
            .background(sheetColors.cellBackground)
            .clickable { onAddRow() }
    ) {
        Box(
            modifier = Modifier
                .width(GridDims.GutterW)
                .fillMaxHeight()
                .background(sheetColors.columnLetterBg)
                .border(0.5.dp, sheetColors.gridLine),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = (rowNumber + 1).toString(),
                fontFamily = JetBrainsMonoFamily,
                fontSize = 9.5.sp,
                color = sheetColors.columnLetterText.copy(alpha = 0.7f)
            )
        }
        Box(
            modifier = Modifier
                .width(GridDims.SlNoW)
                .fillMaxHeight()
                .border(0.5.dp, sheetColors.gridLineStrong)
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(horizontalScrollState)
        ) {
            widths.forEach { w ->
                Box(
                    modifier = Modifier
                        .width(w)
                        .fillMaxHeight()
                        .border(0.5.dp, sheetColors.gridLine.copy(alpha = 0.55f))
                )
            }
        }
    }
}

@Composable
private fun SheetTabStrip(
    rowCount: Int,
    totalUnits: Int,
    syncPhase: SyncPhase,
    onOpenSync: () -> Unit
) {
    val sheetColors = LocalSheetColors.current
    val (syncText, syncColor) = when (syncPhase) {
        SyncPhase.SYNCED, SyncPhase.LINKED_IDLE -> "Synced" to MaterialTheme.colorScheme.primary
        SyncPhase.SYNCING, SyncPhase.PENDING_PUSH -> "Syncing…" to MaterialTheme.colorScheme.secondary
        SyncPhase.ERROR -> "Sync error" to SheetPills.IssueTint.content
        SyncPhase.DISCONNECTED -> "Connect" to sheetColors.cellMutedText
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(sheetColors.columnLetterBg)
            .border(0.5.dp, sheetColors.gridLine)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .background(sheetColors.cellBackground)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                )
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TableChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Production Line",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Text(
            text = "$rowCount rows • $totalUnits units",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 10.sp,
            color = sheetColors.cellMutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onOpenSync)
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .testTag("strip_sync_status"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (syncPhase == SyncPhase.DISCONNECTED) Icons.Rounded.CloudOff else Icons.Rounded.TableChart,
                contentDescription = syncText,
                tint = syncColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = syncText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = syncColor
            )
        }
    }
}

@Composable
private fun EmptySheetState(
    isFiltered: Boolean,
    onAddRow: () -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (isFiltered) Icons.Rounded.FilterAltOff else Icons.Rounded.TableChart,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            modifier = Modifier.size(48.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (isFiltered) "No matching rows" else "No production records yet",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isFiltered) {
                "Try clearing your search or status filter to view all work orders."
            } else {
                "Tap New Row to add a work order or connect Google Sheets for automatic import."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        if (isFiltered) {
            OutlinedButton(
                onClick = onClearFilters,
                modifier = Modifier.testTag("empty_clear_filters_button")
            ) {
                Text("Clear filters")
            }
        } else {
            Button(
                onClick = onAddRow,
                modifier = Modifier.testTag("empty_add_row_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Row")
            }
        }
    }
}
