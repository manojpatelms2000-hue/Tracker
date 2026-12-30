package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ProductionOptions
import com.example.data.ProductionRecord
import com.example.ui.components.TuveBarcodeScannerDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalSheetColors
import com.example.ui.theme.PillStyle
import com.example.ui.theme.SheetPills
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecordEditorSheet(
    initialRecord: ProductionRecord,
    knownModels: List<String>,
    knownBuilders: List<String>,
    onDismiss: () -> Unit,
    onSave: (ProductionRecord) -> Unit,
    onDelete: ((ProductionRecord) -> Unit)?
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetColors = LocalSheetColors.current
    val isEditing = initialRecord.id != 0L

    var slNoText by remember { mutableStateOf(initialRecord.slNo.toString()) }
    var date by remember { mutableStateOf(initialRecord.date) }
    var workOrder by remember { mutableStateOf(initialRecord.workOrder) }
    var modelName by remember { mutableStateOf(initialRecord.modelName) }
    var qtyText by remember { mutableStateOf(initialRecord.qty.toString()) }
    var boardNumbers by remember { mutableStateOf(initialRecord.boardNumbers) }
    var tuveNumbers by remember { mutableStateOf(initialRecord.tuveNumbers) }
    var unitSlNo by remember { mutableStateOf(initialRecord.unitSlNo) }
    var workAuthNo by remember { mutableStateOf(initialRecord.workAuthNo) }
    var tenderNo by remember { mutableStateOf(initialRecord.tenderNo) }

    var cfgRecording by remember { mutableStateOf(initialRecord.cfgRecording) }
    var cfgNonRecording by remember { mutableStateOf(initialRecord.cfgNonRecording) }
    var cfgLaser by remember { mutableStateOf(initialRecord.cfgLaser) }
    var cfgLrf by remember { mutableStateOf(initialRecord.cfgLrf) }
    var cfg12PinLemo by remember { mutableStateOf(initialRecord.cfg12PinLemo) }
    var cfg16PinLemo by remember { mutableStateOf(initialRecord.cfg16PinLemo) }

    var oledSpec by remember { mutableStateOf(initialRecord.oledSpec) }
    var sensorSpec by remember { mutableStateOf(initialRecord.sensorSpec) }
    var otherSpec by remember { mutableStateOf(initialRecord.otherSpec) }
    var buildIssues by remember { mutableStateOf(initialRecord.buildIssues) }
    var status by remember { mutableStateOf(initialRecord.status) }
    var builtBy by remember { mutableStateOf(initialRecord.builtBy) }
    var location by remember { mutableStateOf(initialRecord.location) }
    var remarks by remember { mutableStateOf(initialRecord.remarks) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // Header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(sheetColors.headerBackground.copy(alpha = 0.65f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEditing) "Edit Row #${initialRecord.slNo}" else "New Production Row",
                        style = MaterialTheme.typography.titleMedium,
                        color = sheetColors.headerText
                    )
                    Text(
                        text = "All 20 spreadsheet columns",
                        style = MaterialTheme.typography.labelSmall,
                        color = sheetColors.headerText.copy(alpha = 0.78f)
                    )
                }
                if (isEditing && onDelete != null) {
                    IconButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.testTag("editor_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete row",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close editor")
                }
            }

            // Scrollable form body
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SectionLabel("Work Order & Basics")

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = slNoText,
                        onValueChange = { slNoText = it.filter(Char::isDigit) },
                        label = { Text("SL NO") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .width(92.dp)
                            .testTag("input_sl_no")
                    )
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text("Date (dd/MM/yyyy)") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { showDatePicker = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = "Pick date",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_date")
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = workOrder,
                        onValueChange = { workOrder = it },
                        label = { Text("Work Order") },
                        placeholder = { Text("e.g. TD06") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_work_order")
                    )
                    // Qty Stepper
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    val next = ((qtyText.toIntOrNull() ?: 1) - 1).coerceAtLeast(0)
                                    qtyText = next.toString()
                                },
                                modifier = Modifier.testTag("qty_minus_button")
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "QTY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = qtyText.ifBlank { "0" },
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(
                                onClick = {
                                    val next = (qtyText.toIntOrNull() ?: 0) + 1
                                    qtyText = next.toString()
                                },
                                modifier = Modifier.testTag("qty_plus_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
                            }
                        }
                    }
                }

                // Model Name + Preset Chips
                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("Model Name") },
                    placeholder = { Text("Enter model name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_model_name")
                )
                PillChipSelector(
                    options = knownModels,
                    selected = modelName,
                    styleFor = SheetPills::forModel,
                    onSelect = { modelName = it }
                )

                HorizontalDivider(color = sheetColors.gridLine)
                SectionLabel("Serial Numbers")

                OutlinedTextField(
                    value = unitSlNo,
                    onValueChange = { unitSlNo = it },
                    label = { Text("Unit SL no") },
                    placeholder = { Text("e.g. 139511-139520") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_unit_sl_no")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = workAuthNo,
                        onValueChange = { workAuthNo = it },
                        label = { Text("Work Auth No") },
                        placeholder = { Text("Authorization No") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_work_auth_no")
                    )
                    OutlinedTextField(
                        value = tenderNo,
                        onValueChange = { tenderNo = it },
                        label = { Text("Tender No.") },
                        placeholder = { Text("Tender No.") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_tender_no")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "TUVE SL NO (one per line)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = { showBarcodeScanner = true },
                        modifier = Modifier.testTag("scan_tuve_barcode_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = "Scan TUVE barcode",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Scan Barcode")
                    }
                }

                OutlinedTextField(
                    value = tuveNumbers,
                    onValueChange = { tuveNumbers = it },
                    label = { Text("TUVE SL NO (one per line)") },
                    placeholder = { Text("TUV-9027274\nTUV-9027235") },
                    minLines = 2,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_tuve_numbers")
                )

                OutlinedTextField(
                    value = boardNumbers,
                    onValueChange = { boardNumbers = it },
                    label = { Text("BOARD NO (one per line)") },
                    minLines = 1,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_board_numbers")
                )

                HorizontalDivider(color = sheetColors.gridLine)
                SectionLabel("Unit Configuration")

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, sheetColors.gridLine),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        EditorCheckRow("Recording", cfgRecording, { cfgRecording = it }, "editor_cfg_recording")
                        HorizontalDivider(color = sheetColors.gridLine.copy(alpha = 0.5f))
                        EditorCheckRow("Non Recording", cfgNonRecording, { cfgNonRecording = it }, "editor_cfg_non_recording")
                        HorizontalDivider(color = sheetColors.gridLine.copy(alpha = 0.5f))
                        EditorCheckRow("Laser", cfgLaser, { cfgLaser = it }, "editor_cfg_laser")
                        HorizontalDivider(color = sheetColors.gridLine.copy(alpha = 0.5f))
                        EditorCheckRow("LRF", cfgLrf, { cfgLrf = it }, "editor_cfg_lrf")
                        HorizontalDivider(color = sheetColors.gridLine.copy(alpha = 0.5f))
                        EditorCheckRow("12 Pin LEMO", cfg12PinLemo, { cfg12PinLemo = it }, "editor_cfg_12pin")
                        HorizontalDivider(color = sheetColors.gridLine.copy(alpha = 0.5f))
                        EditorCheckRow("16 Pin LEMO", cfg16PinLemo, { cfg16PinLemo = it }, "editor_cfg_16pin")
                    }
                }

                HorizontalDivider(color = sheetColors.gridLine)
                SectionLabel("OLED Specification")
                PillChipSelector(
                    options = ProductionOptions.oledSpecs,
                    selected = oledSpec,
                    styleFor = SheetPills::forOled,
                    onSelect = { oledSpec = it }
                )

                SectionLabel("Sensor Specification")
                PillChipSelector(
                    options = ProductionOptions.sensorSpecs,
                    selected = sensorSpec,
                    styleFor = SheetPills::forSensor,
                    onSelect = { sensorSpec = it }
                )

                OutlinedTextField(
                    value = otherSpec,
                    onValueChange = { otherSpec = it },
                    label = { Text("Other specification") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_other_spec")
                )

                HorizontalDivider(color = sheetColors.gridLine)
                SectionLabel("Status & Assignment")

                Text(
                    text = "Status",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PillChipSelector(
                    options = ProductionOptions.statuses,
                    selected = status,
                    styleFor = SheetPills::forStatus,
                    onSelect = { status = it }
                )

                Text(
                    text = "Unit Location",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PillChipSelector(
                    options = ProductionOptions.locations,
                    selected = location,
                    styleFor = SheetPills::forLocation,
                    onSelect = { location = it }
                )

                OutlinedTextField(
                    value = builtBy,
                    onValueChange = { builtBy = it },
                    label = { Text("Unit Build by") },
                    placeholder = { Text("Enter builder name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_built_by")
                )
                PillChipSelector(
                    options = knownBuilders,
                    selected = builtBy,
                    styleFor = SheetPills::forBuilder,
                    onSelect = { builtBy = it }
                )

                OutlinedTextField(
                    value = buildIssues,
                    onValueChange = { buildIssues = it },
                    label = { Text("Build Issues") },
                    placeholder = { Text("Leave blank if no issues") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_build_issues")
                )

                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks") },
                    placeholder = { Text("e.g. handed to store") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_remarks")
                )

                Spacer(Modifier.height(8.dp))
            }

            // Sticky footer actions
            HorizontalDivider(color = sheetColors.gridLine)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val saved = initialRecord.copy(
                            slNo = slNoText.toIntOrNull()?.coerceAtLeast(1) ?: initialRecord.slNo,
                            date = date.trim(),
                            workOrder = workOrder.trim(),
                            modelName = modelName.trim(),
                            qty = qtyText.toIntOrNull()?.coerceAtLeast(0) ?: 1,
                            boardNumbers = boardNumbers.trim(),
                            tuveNumbers = tuveNumbers.trim(),
                            unitSlNo = unitSlNo.trim(),
                            workAuthNo = workAuthNo.trim(),
                            tenderNo = tenderNo.trim(),
                            cfgRecording = cfgRecording,
                            cfgNonRecording = cfgNonRecording,
                            cfgLaser = cfgLaser,
                            cfgLrf = cfgLrf,
                            cfg12PinLemo = cfg12PinLemo,
                            cfg16PinLemo = cfg16PinLemo,
                            oledSpec = oledSpec.trim(),
                            sensorSpec = sensorSpec.trim(),
                            otherSpec = otherSpec.trim(),
                            buildIssues = buildIssues.trim(),
                            status = status.trim().ifBlank { ProductionOptions.STATUS_WIP },
                            builtBy = builtBy.trim(),
                            location = location.trim().ifBlank { ProductionOptions.LOC_ASSEMBLY },
                            remarks = remarks.trim()
                        )
                        onSave(saved)
                    },
                    modifier = Modifier
                        .weight(2f)
                        .testTag("save_record_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isEditing) "Save Changes" else "Add to Sheet")
                }
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            date = sdf.format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Set Date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showBarcodeScanner) {
        val currentLines = tuveNumbers.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        TuveBarcodeScannerDialog(
            initialLines = currentLines,
            onDismiss = { showBarcodeScanner = false },
            onDone = { scanned ->
                tuveNumbers = scanned.joinToString("\n")
                showBarcodeScanner = false
            }
        )
    }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete row #${initialRecord.slNo}?") },
            text = { Text("This work order row will be removed from your production sheet.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete(initialRecord)
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(Locale.US),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun EditorCheckRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PillChipSelector(
    options: List<String>,
    selected: String,
    styleFor: (String) -> PillStyle,
    onSelect: (String) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { option ->
            val isSelected = option.equals(selected, ignoreCase = true)
            val style = styleFor(option)
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(option) },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                } else null,
                label = {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = style.background,
                    selectedLabelColor = style.content,
                    selectedLeadingIconColor = style.content
                )
            )
        }
    }
}
