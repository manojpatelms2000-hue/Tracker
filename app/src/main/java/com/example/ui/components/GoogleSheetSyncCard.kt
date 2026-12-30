package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sheets.GoogleSheetsWebAppClient
import com.example.sheets.SheetsSyncUiState
import com.example.sheets.SyncMode
import com.example.sheets.SyncPhase
import com.example.ui.theme.LocalSheetColors
import com.example.ui.theme.SheetPills
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GoogleSheetSyncCard(
    syncState: SheetsSyncUiState,
    recordCount: Int,
    onSaveAndUpdate: () -> Unit,
    onImportNow: () -> Unit,
    onOpenSheet: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onToggleAutoImport: (Boolean) -> Unit,
    onSwitchMode: (SyncMode) -> Unit,
    onSaveWebAppConfig: (webAppUrl: String, sheetUrlOrId: String, tabName: String) -> Unit,
    onConnectGoogle: () -> Unit,
    onOpenFullSettings: (() -> Unit)? = null,
    onCopyScriptSuccess: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    defaultExpanded: Boolean = false
) {
    val sheetColors = LocalSheetColors.current
    val clipboard = LocalClipboardManager.current
    var settingsExpanded by remember { mutableStateOf(defaultExpanded) }
    var webAppUrlInput by remember(syncState.webAppUrl) { mutableStateOf(syncState.webAppUrl) }
    var sheetUrlInput by remember(syncState.spreadsheetId) { mutableStateOf(syncState.spreadsheetId) }
    var tabNameInput by remember(syncState.sheetName) { mutableStateOf(syncState.sheetName) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (settingsExpanded) 180f else 0f,
        label = "settings_chevron"
    )

    val modeLabel = if (syncState.syncMode == SyncMode.WEB_APP) {
        "Fixed Sheet & Web App"
    } else {
        "Google Account Sync"
    }
    val tabDisplay = syncState.sheetName.ifBlank { "UnitRecords" }
    val savedText = formatSyncLine(
        prefix = "Last saved to Sheet:",
        emptyText = "Last saved to Sheet: Not saved yet",
        epochMs = syncState.lastSavedEpochMs,
        note = syncState.lastSavedNote
    )
    val importedText = formatSyncLine(
        prefix = "Last imported from Sheet:",
        emptyText = "Last imported from Sheet: Not imported yet",
        epochMs = syncState.lastImportedEpochMs,
        note = syncState.lastImportedNote
    )
    val autoSyncActive = syncState.autoSyncEnabled && syncState.isLinked

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("google_sheet_sync_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
        ),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row: icon tile + title/subtitle + Auto-sync badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TableView,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Save & Update Google Sheet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$modeLabel · Tab: $tabDisplay",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable { onToggleAutoSync(!syncState.autoSyncEnabled) }
                        .testTag("auto_sync_pill_toggle"),
                    shape = RoundedCornerShape(50),
                    color = if (syncState.autoSyncEnabled) {
                        SheetPills.Completed.background
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = if (syncState.autoSyncEnabled) "Auto-sync on" else "Auto-sync off",
                            tint = if (syncState.autoSyncEnabled) {
                                SheetPills.Completed.content
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (syncState.autoSyncEnabled) "Auto-sync" else "Manual",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (syncState.autoSyncEnabled) {
                                SheetPills.Completed.content
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            // Status timestamps
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = savedText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (syncState.lastSavedEpochMs > 0L) {
                        SheetPills.Completed.content
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Text(
                    text = importedText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Error notice if present
            syncState.lastError?.let { errorMsg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SheetPills.IssueTint.background.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, SheetPills.IssueTint.content.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = SheetPills.IssueTint.content,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = SheetPills.IssueTint.content,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (syncState.syncMode == SyncMode.OAUTH) {
                            OutlinedButton(
                                onClick = {
                                    settingsExpanded = true
                                    onSwitchMode(SyncMode.WEB_APP)
                                },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("fallback_webapp_button")
                            ) {
                                Text(
                                    text = "Use Fixed Sheet & Web App instead",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            // Primary full-width pill action: Save & Update N Record(s)
            Button(
                onClick = onSaveAndUpdate,
                enabled = !syncState.isBusy,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("save_update_sheet_button")
            ) {
                if (syncState.phase == SyncPhase.SYNCING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        syncState.isReadyToSync -> "Save & Update $recordCount Record(s)"
                        syncState.syncMode == SyncMode.WEB_APP -> "Configure Fixed Sheet"
                        syncState.isAuthorized -> "Choose or Create Google Sheet"
                        syncState.spreadsheetId.isNotBlank() -> "Reconnect & Save $recordCount Record(s)"
                        else -> "Connect Google Account"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Secondary row: Import & Open Sheet
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onImportNow,
                    enabled = !syncState.isBusy,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, sheetColors.gridLine),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("card_import_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDownload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Import",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onOpenSheet,
                    enabled = syncState.spreadsheetId.isNotBlank(),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, sheetColors.gridLine),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("card_open_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Open Sheet",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }
            }

            HorizontalDivider(color = sheetColors.gridLine.copy(alpha = 0.7f))

            // Collapsible Google Sheet settings row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { settingsExpanded = !settingsExpanded }
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag("google_sheet_settings_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = if (settingsExpanded) "Collapse settings" else "Expand settings",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronRotation)
                )
                Text(
                    text = "Google Sheet settings",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                if (autoSyncActive) {
                    Text(
                        text = "Active",
                        style = MaterialTheme.typography.labelSmall,
                        color = SheetPills.Completed.content
                    )
                }
            }

            AnimatedVisibility(visible = settingsExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Connection Mode Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = syncState.syncMode == SyncMode.WEB_APP,
                            onClick = { onSwitchMode(SyncMode.WEB_APP) },
                            label = { Text("Fixed Sheet & Web App", fontSize = 12.sp, maxLines = 1) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mode_webapp_chip")
                        )
                        FilterChip(
                            selected = syncState.syncMode == SyncMode.OAUTH,
                            onClick = { onSwitchMode(SyncMode.OAUTH) },
                            label = { Text("Google Account", fontSize = 12.sp, maxLines = 1) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mode_oauth_chip")
                        )
                    }

                    // Auto-save & Auto-import toggles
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
                            modifier = Modifier.testTag("card_auto_save_switch")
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
                            modifier = Modifier.testTag("card_auto_import_switch")
                        )
                    }

                    if (syncState.syncMode == SyncMode.WEB_APP) {
                        HorizontalDivider(color = sheetColors.gridLine.copy(alpha = 0.5f))
                        Text(
                            text = "Paste your deployed Google Apps Script Web App URL and optional Fixed Sheet URL/ID to save and import without OAuth setup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = webAppUrlInput,
                            onValueChange = { webAppUrlInput = it },
                            label = { Text("Apps Script Web App URL") },
                            placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("webapp_url_input")
                        )
                        OutlinedTextField(
                            value = sheetUrlInput,
                            onValueChange = { sheetUrlInput = it },
                            label = { Text("Fixed Sheet URL or ID (optional)") },
                            placeholder = { Text("https://docs.google.com/spreadsheets/d/...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fixed_sheet_url_input")
                        )
                        OutlinedTextField(
                            value = tabNameInput,
                            onValueChange = { tabNameInput = it },
                            label = { Text("Sheet Tab Name") },
                            placeholder = { Text("UnitRecords") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fixed_sheet_tab_input")
                        )
                        Button(
                            onClick = { onSaveWebAppConfig(webAppUrlInput, sheetUrlInput, tabNameInput) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("save_webapp_settings_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Sheet Settings")
                        }
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(GoogleSheetsWebAppClient.APPS_SCRIPT_TEMPLATE))
                                onCopyScriptSuccess?.invoke()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("copy_apps_script_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Apps Script Code")
                        }
                    } else {
                        HorizontalDivider(color = sheetColors.gridLine.copy(alpha = 0.5f))
                        if (!syncState.isAuthorized) {
                            Text(
                                text = "Sign in with Google to authorize access to Google Sheets and Drive files created or selected in this app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onConnectGoogle,
                                enabled = !syncState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("connect_google_account_button")
                            ) {
                                if (syncState.phase == SyncPhase.AUTHORIZING) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (syncState.spreadsheetId.isNotBlank()) {
                                        "Reconnect Google Account"
                                    } else {
                                        "Connect Google Account"
                                    }
                                )
                            }
                        } else {
                            Text(
                                text = if (syncState.spreadsheetId.isNotBlank()) {
                                    "Google Account connected · Linked to \"${syncState.spreadsheetTitle.ifBlank { syncState.sheetName }}\"."
                                } else {
                                    "Google Account connected. Create a new sheet or choose an existing one to start syncing."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SheetPills.Completed.content
                            )
                            if (onOpenFullSettings != null) {
                                Button(
                                    onClick = onOpenFullSettings,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("open_full_sheets_sync_button")
                                ) {
                                    Icon(Icons.Rounded.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (syncState.spreadsheetId.isNotBlank()) {
                                            "Manage Linked Sheets"
                                        } else {
                                            "Create or Link Sheet"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatSyncLine(
    prefix: String,
    emptyText: String,
    epochMs: Long,
    note: String
): String {
    if (epochMs <= 0L) return emptyText
    val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
    val ts = fmt.format(Date(epochMs))
    return if (note.isNotBlank()) "$prefix $ts ($note)" else "$prefix $ts"
}
