package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sheets.SheetsSyncUiState
import com.example.sheets.SyncPhase
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalSheetColors
import com.example.ui.theme.SheetPills
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleSheetsSyncSheet(
    syncState: SheetsSyncUiState,
    recordCount: Int,
    onDismiss: () -> Unit,
    onConnectGoogle: () -> Unit,
    onCreateNewSheet: (title: String) -> Unit,
    onLinkExistingSheet: (urlOrId: String) -> Unit,
    onRefreshDriveFiles: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onToggleAutoImport: (Boolean) -> Unit,
    onPushNow: () -> Unit,
    onPullNow: () -> Unit,
    onOpenInSheets: () -> Unit,
    onDisconnect: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetColors = LocalSheetColors.current
    var newSheetTitle by remember { mutableStateOf("Trials build tracker - Production Line Status") }
    var existingUrlOrId by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudSync,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Google Sheets Live Sync",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = syncStatusSubtitle(syncState),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close sync panel")
                }
            }

            // Live status banner
            SyncStatusBanner(syncState = syncState)

            // Error banner if present
            syncState.lastError?.let { errorMsg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SheetPills.IssueTint.background.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, SheetPills.IssueTint.content.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = SheetPills.IssueTint.content,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = SheetPills.IssueTint.content,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Step 1: Connect Google Account if not authorized
            if (!syncState.isAuthorized) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, sheetColors.gridLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (syncState.isLinked) {
                                "Reconnect Google Sheets Access"
                            } else {
                                "Connect Your Google Account"
                            },
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (syncState.isLinked) {
                                "Your linked sheet \"${syncState.spreadsheetTitle}\" is saved. Authorize Google Sheets to resume live two-way sync."
                            } else {
                                "Authorize access to Google Sheets and Drive files created or chosen by Trials build tracker. OAuth tokens stay strictly in memory."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onConnectGoogle,
                            enabled = !syncState.isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("connect_google_sheets_button")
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
                            Spacer(Modifier.width(8.dp))
                            Text(if (syncState.isLinked) "Reconnect Google Sheets" else "Authorize Google Sheets")
                        }
                    }
                }
            }

            // Linked Sheet Controls
            if (syncState.isLinked) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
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
                                imageVector = Icons.Rounded.TableView,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = syncState.spreadsheetTitle.ifBlank { "Linked Google Sheet" },
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Tab: ${syncState.sheetName} • $recordCount rows",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onOpenInSheets,
                                modifier = Modifier.testTag("open_in_sheets_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Open in Google Sheets",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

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
                                    text = "Saves edits automatically & on exit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = syncState.autoSyncEnabled,
                                onCheckedChange = onToggleAutoSync,
                                modifier = Modifier.testTag("auto_sync_switch")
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
                                    text = "Imports new & updated rows on open & every 20s",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = syncState.autoImportEnabled,
                                onCheckedChange = onToggleAutoImport,
                                modifier = Modifier.testTag("auto_import_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onPushNow,
                                enabled = syncState.isAuthorized && !syncState.isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sync_push_now_button")
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Now")
                            }
                            OutlinedButton(
                                onClick = onPullNow,
                                enabled = syncState.isAuthorized && !syncState.isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sync_pull_now_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import Now")
                            }
                        }

                        TextButton(
                            onClick = onDisconnect,
                            modifier = Modifier
                                .align(Alignment.End)
                                .testTag("disconnect_sheets_button")
                        ) {
                            Icon(
                                Icons.Rounded.LinkOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Disconnect Sheet", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Create or link a spreadsheet when authorized
            if (syncState.isAuthorized) {
                HorizontalDivider(color = sheetColors.gridLine)

                Text(
                    text = if (syncState.isLinked) "Switch to a New Sheet" else "Create Formatted Google Sheet",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Creates a new sheet with exact peach headers, 6-row checkbox configuration matrix, color pills, and dropdown lists.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = newSheetTitle,
                    onValueChange = { newSheetTitle = it },
                    label = { Text("Spreadsheet Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_sheet_title_input")
                )
                Button(
                    onClick = { onCreateNewSheet(newSheetTitle) },
                    enabled = !syncState.isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_new_sheet_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Create & Sync New Sheet")
                }

                HorizontalDivider(color = sheetColors.gridLine)

                Text(
                    text = "Link Existing Sheet (URL or ID)",
                    style = MaterialTheme.typography.titleSmall
                )
                OutlinedTextField(
                    value = existingUrlOrId,
                    onValueChange = { existingUrlOrId = it },
                    label = { Text("Google Sheets URL or Spreadsheet ID") },
                    placeholder = { Text("https://docs.google.com/spreadsheets/d/...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("existing_sheet_url_input")
                )
                OutlinedButton(
                    onClick = { onLinkExistingSheet(existingUrlOrId) },
                    enabled = !syncState.isBusy && existingUrlOrId.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_existing_sheet_button")
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Connect Existing Sheet")
                }

                // Drive spreadsheets accessible via drive.file scope
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Your App Spreadsheets",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = onRefreshDriveFiles,
                        enabled = !syncState.isLoadingDriveFiles
                    ) {
                        Text("Refresh")
                    }
                }
                if (syncState.isLoadingDriveFiles) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                } else if (syncState.driveFiles.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        syncState.driveFiles.forEach { file ->
                            val isCurrent = file.id == syncState.spreadsheetId
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !syncState.isBusy) {
                                        onLinkExistingSheet(file.id)
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isCurrent) MaterialTheme.colorScheme.primary else sheetColors.gridLine
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isCurrent) Icons.Rounded.CheckCircle else Icons.Rounded.TableView,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = file.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = file.id.take(18) + "…",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
}

@Composable
private fun SyncStatusBanner(syncState: SheetsSyncUiState) {
    val (bg, fg, icon, label) = when (syncState.phase) {
        SyncPhase.SYNCED -> Quad(
            SheetPills.Completed.background,
            SheetPills.Completed.content,
            Icons.Rounded.CloudDone,
            "Synced with Google Sheets"
        )
        SyncPhase.SYNCING -> Quad(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Rounded.CloudSync,
            "Syncing production records…"
        )
        SyncPhase.PENDING_PUSH -> Quad(
            SheetPills.Wip.background,
            SheetPills.Wip.content,
            Icons.Rounded.Sync,
            "Saving changes to Google Sheets…"
        )
        SyncPhase.AUTHORIZING -> Quad(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Rounded.CloudSync,
            "Waiting for Google authorization…"
        )
        SyncPhase.AUTH_REQUIRED -> Quad(
            SheetPills.Wip.background,
            SheetPills.Wip.content,
            Icons.Rounded.WarningAmber,
            "Reconnect required to resume live sync"
        )
        SyncPhase.ERROR -> Quad(
            SheetPills.IssueTint.background,
            SheetPills.IssueTint.content,
            Icons.Rounded.ErrorOutline,
            "Sync paused — see details below"
        )
        SyncPhase.LINKED_IDLE -> Quad(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Rounded.CloudDone,
            "Connected & ready to sync"
        )
        SyncPhase.DISCONNECTED -> Quad(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Rounded.CloudOff,
            "Not connected — local device storage"
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (syncState.isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = fg
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(fg)
                )
            }
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun syncStatusSubtitle(syncState: SheetsSyncUiState): String {
    if (syncState.lastSyncEpochMs <= 0L) {
        return if (syncState.isLinked) "Linked • Not synced yet" else "Two-way sync with Google Sheets"
    }
    val time = SimpleDateFormat("hh:mm a", Locale.US).format(Date(syncState.lastSyncEpochMs))
    return "Last synced at $time"
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
