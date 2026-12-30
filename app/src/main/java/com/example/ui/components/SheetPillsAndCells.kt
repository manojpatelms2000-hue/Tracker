package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ProductionOptions
import com.example.data.ProductionRecord
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalSheetColors
import com.example.ui.theme.PillStyle
import com.example.ui.theme.SheetPills

@Composable
fun StaticPillBadge(
    text: String,
    style: PillStyle,
    modifier: Modifier = Modifier
) {
    val label = text.ifBlank { "—" }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(style.background)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = style.content,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DropdownPillChip(
    selectedValue: String,
    options: List<String>,
    styleFor: (String) -> PillStyle,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "dropdown_pill",
    placeholder: String = "Select"
) {
    var expanded by remember { mutableStateOf(false) }
    val currentStyle = styleFor(selectedValue)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(50))
                .background(currentStyle.background)
                .clickable { expanded = true }
                .testTag(testTag)
                .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = selectedValue.ifBlank { placeholder },
                    color = currentStyle.content,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = "Choose option",
                    tint = currentStyle.content,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            if (options.isEmpty()) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "No presets — edit row to enter",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    onClick = { expanded = false }
                )
            } else {
                options.forEach { option ->
                    val optionStyle = styleFor(option)
                    val isCurrent = option.equals(selectedValue, ignoreCase = true)
                    DropdownMenuItem(
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StaticPillBadge(text = option, style = optionStyle)
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        onClick = {
                            expanded = false
                            onSelected(option)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SearchAndFilterBar(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    statusFilter: String?,
    onStatusSelect: (String?) -> Unit,
    totalCount: Int,
    completedCount: Int,
    wipCount: Int,
    modifier: Modifier = Modifier
) {
    val sheetColors = LocalSheetColors.current
    ColumnOrRowSearch(
        searchQuery = searchQuery,
        onSearchChange = onSearchChange,
        statusFilter = statusFilter,
        onStatusSelect = onStatusSelect,
        totalCount = totalCount,
        completedCount = completedCount,
        wipCount = wipCount,
        borderColor = sheetColors.gridLine,
        modifier = modifier
    )
}

@Composable
private fun ColumnOrRowSearch(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    statusFilter: String?,
    onStatusSelect: (String?) -> Unit,
    totalCount: Int,
    completedCount: Int,
    wipCount: Int,
    borderColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.layout.Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(top = 8.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .height(44.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search WO, Model, TUVE, Unit SL…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchChange("") },
                        modifier = Modifier.testTag("clear_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = statusFilter == null,
                onClick = { onStatusSelect(null) },
                label = {
                    Text(
                        "All ($totalCount)",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.testTag("filter_all")
            )
            FilterChip(
                selected = statusFilter == ProductionOptions.STATUS_COMPLETED,
                onClick = { onStatusSelect(ProductionOptions.STATUS_COMPLETED) },
                label = {
                    Text(
                        "Completed ($completedCount)",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = SheetPills.Completed.background,
                    selectedLabelColor = SheetPills.Completed.content
                ),
                modifier = Modifier.testTag("filter_completed")
            )
            FilterChip(
                selected = statusFilter == ProductionOptions.STATUS_WIP,
                onClick = { onStatusSelect(ProductionOptions.STATUS_WIP) },
                label = {
                    Text(
                        "In Progress ($wipCount)",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = SheetPills.Wip.background,
                    selectedLabelColor = SheetPills.Wip.content
                ),
                modifier = Modifier.testTag("filter_wip")
            )
        }
    }
}

@Composable
fun FormulaBar(
    record: ProductionRecord?,
    onEditClick: (ProductionRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetColors = LocalSheetColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(sheetColors.cellBackground)
            .border(width = 0.5.dp, color = sheetColors.gridLine)
            .clickable(enabled = record != null) { record?.let(onEditClick) }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Functions,
            contentDescription = "Formula bar",
            tint = sheetColors.cellMutedText,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(18.dp)
                .background(sheetColors.gridLine)
        )
        Spacer(Modifier.width(8.dp))
        val preview = if (record != null) {
            buildString {
                append("SL ${record.slNo}")
                if (record.workOrder.isNotBlank()) append(" • WO ${record.workOrder}")
                if (record.modelName.isNotBlank()) append(" • ${record.modelName}")
                append(" • Qty ${record.qty}")
                if (record.unitSlNo.isNotBlank()) append(" • Unit ${record.unitSlNo}")
                if (record.remarks.isNotBlank()) append(" • ${record.remarks}")
            }
        } else {
            "Tap any row to inspect or edit"
        }
        Text(
            text = preview,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            color = if (record != null) sheetColors.cellText else sheetColors.cellMutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (record != null) {
            Text(
                text = "EDIT",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
