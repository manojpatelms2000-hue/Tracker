package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sheets.SheetDesignConfig
import com.example.sheets.SheetDesignPreset
import com.example.sheets.SheetHeaderPalette
import com.example.sheets.SheetRowDensity
import com.example.ui.theme.LocalSheetColors
import com.example.ui.theme.SheetPills

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SheetDesignEditorSection(
    design: SheetDesignConfig,
    onDesignChange: (SheetDesignConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetColors = LocalSheetColors.current
    val resolved = design.resolved()
    val isDark = isSystemInDarkTheme()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Google Sheet Design (4 Options)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = resolved.summaryLabel(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // 2x2 grid of 4 Google Sheet design option cards
        val row1 = listOf(SheetDesignPreset.STANDARD_20, SheetDesignPreset.EXTENDED_20)
        val row2 = listOf(SheetDesignPreset.COMPACT_18, SheetDesignPreset.CUSTOM)

        listOf(row1, row2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { preset ->
                    val isSelected = design.preset == preset
                    val previewConfig = if (preset == SheetDesignPreset.CUSTOM) {
                        design.resolved()
                    } else {
                        SheetDesignConfig(preset = preset).resolved()
                    }
                    val previewBg = if (isDark) previewConfig.headerPalette.darkBg else previewConfig.headerPalette.lightBg
                    val previewFg = if (isDark) previewConfig.headerPalette.darkFg else previewConfig.headerPalette.lightFg

                    DesignPresetCard(
                        preset = preset,
                        isSelected = isSelected,
                        previewHeaderBg = previewBg,
                        previewHeaderFg = previewFg,
                        previewColCount = previewConfig.columnCount,
                        previewMerged = previewConfig.useMergedBlocks,
                        onClick = { onDesignChange(design.withPreset(preset)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Live preview strip showing header swatch & active columns
        val activeHeaderBg = if (isDark) resolved.headerPalette.darkBg else resolved.headerPalette.lightBg
        val activeHeaderFg = if (isDark) resolved.headerPalette.darkFg else resolved.headerPalette.lightFg
        Surface(
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, sheetColors.gridLine),
            color = sheetColors.cellBackground,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(activeHeaderBg)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "SL",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = activeHeaderFg
                    )
                    Text(
                        text = "Model",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = activeHeaderFg
                    )
                    if (resolved.includeWorkAuth) {
                        Text(
                            text = "Work Auth",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = activeHeaderFg
                        )
                    }
                    if (resolved.includeTender) {
                        Text(
                            text = "Tender",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = activeHeaderFg
                        )
                    }
                    Text(
                        text = "Cfg (${resolved.configRowCount})",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = activeHeaderFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "1",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = sheetColors.cellText
                    )
                    MiniPreviewTag(
                        text = "MODEL",
                        bg = if (resolved.useColoredPills) SheetPills.ModelGreen.background else sheetColors.cellAltBackground,
                        fg = if (resolved.useColoredPills) SheetPills.ModelGreen.content else sheetColors.cellText
                    )
                    MiniPreviewTag(
                        text = "OLED",
                        bg = if (resolved.useColoredPills) SheetPills.KopinOled.background else sheetColors.cellAltBackground,
                        fg = if (resolved.useColoredPills) SheetPills.KopinOled.content else sheetColors.cellText
                    )
                    MiniPreviewTag(
                        text = if (resolved.useMergedBlocks) "${resolved.configRowCount}-Row" else "1-Row",
                        bg = MaterialTheme.colorScheme.surfaceVariant,
                        fg = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Editable customization controls when "Custom" (option 4) is selected
        AnimatedVisibility(visible = design.preset == SheetDesignPreset.CUSTOM) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_design_editor_panel")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Customize Sheet Design",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    // Header Color Swatches
                    Text(
                        text = "Header Color",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SheetHeaderPalette.entries.forEach { palette ->
                            val selected = design.headerPalette == palette
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onDesignChange(design.copy(preset = SheetDesignPreset.CUSTOM, headerPalette = palette))
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(palette.lightBg)
                                            .border(1.dp, palette.lightFg.copy(alpha = 0.5f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = palette.lightFg,
                                                modifier = Modifier.size(10.dp)
                                            )
                                        }
                                    }
                                },
                                label = { Text(palette.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("palette_chip_${palette.name.lowercase()}")
                            )
                        }
                    }

                    // Row Density
                    Text(
                        text = "Row Height",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SheetRowDensity.entries.forEach { density ->
                            val selected = design.rowDensity == density
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onDesignChange(design.copy(preset = SheetDesignPreset.CUSTOM, rowDensity = density))
                                },
                                label = {
                                    Text(
                                        text = "${density.label} (${density.sheetRowHeightPx}px)",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("density_chip_${density.name.lowercase()}")
                            )
                        }
                    }

                    HorizontalDivider(color = sheetColors.gridLine.copy(alpha = 0.5f))

                    DesignToggleRow(
                        label = "Work Authorization No column",
                        checked = design.includeWorkAuth,
                        onCheckedChange = {
                            onDesignChange(design.copy(preset = SheetDesignPreset.CUSTOM, includeWorkAuth = it))
                        },
                        testTag = "toggle_work_auth_col"
                    )
                    DesignToggleRow(
                        label = "Tender No. column",
                        checked = design.includeTender,
                        onCheckedChange = {
                            onDesignChange(design.copy(preset = SheetDesignPreset.CUSTOM, includeTender = it))
                        },
                        testTag = "toggle_tender_col"
                    )
                    DesignToggleRow(
                        label = "Include Non Recording row",
                        checked = design.includeNonRecording,
                        onCheckedChange = {
                            onDesignChange(design.copy(preset = SheetDesignPreset.CUSTOM, includeNonRecording = it))
                        },
                        testTag = "toggle_non_recording_row"
                    )
                    DesignToggleRow(
                        label = "Colored pill cells (Model, OLED, Status…)",
                        checked = design.useColoredPills,
                        onCheckedChange = {
                            onDesignChange(design.copy(preset = SheetDesignPreset.CUSTOM, useColoredPills = it))
                        },
                        testTag = "toggle_colored_pills"
                    )
                    DesignToggleRow(
                        label = "Merged multi-row blocks (checkbox grid)",
                        checked = design.useMergedBlocks,
                        onCheckedChange = {
                            onDesignChange(design.copy(preset = SheetDesignPreset.CUSTOM, useMergedBlocks = it))
                        },
                        testTag = "toggle_merged_blocks"
                    )
                    DesignToggleRow(
                        label = "Google Sheets dropdown menus",
                        checked = design.useDropdowns,
                        onCheckedChange = {
                            onDesignChange(design.copy(preset = SheetDesignPreset.CUSTOM, useDropdowns = it))
                        },
                        testTag = "toggle_dropdowns"
                    )
                    DesignToggleRow(
                        label = "Freeze Header row & SL NO column",
                        checked = design.freezeHeaderAndSlNo,
                        onCheckedChange = {
                            onDesignChange(design.copy(preset = SheetDesignPreset.CUSTOM, freezeHeaderAndSlNo = it))
                        },
                        testTag = "toggle_freeze_panes"
                    )
                }
            }
        }
    }
}

@Composable
private fun DesignPresetCard(
    preset: SheetDesignPreset,
    isSelected: Boolean,
    previewHeaderBg: Color,
    previewHeaderFg: Color,
    previewColCount: Int,
    previewMerged: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetColors = LocalSheetColors.current
    Surface(
        modifier = modifier
            .heightIn(min = 82.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("sheet_design_${preset.name.lowercase()}"),
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else sheetColors.gridLine
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = previewHeaderBg,
                    border = BorderStroke(0.5.dp, previewHeaderFg.copy(alpha = 0.25f))
                ) {
                    Text(
                        text = if (preset == SheetDesignPreset.CUSTOM) "${previewColCount}C" else preset.badge,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = previewHeaderFg,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected design",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = preset.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preset.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 13.sp
            )
            if (!previewMerged && preset == SheetDesignPreset.CUSTOM) {
                Spacer(Modifier.height(0.dp))
            }
        }
    }
}

@Composable
private fun MiniPreviewTag(
    text: String,
    bg: Color,
    fg: Color
) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = bg
    ) {
        Text(
            text = text,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun DesignToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
