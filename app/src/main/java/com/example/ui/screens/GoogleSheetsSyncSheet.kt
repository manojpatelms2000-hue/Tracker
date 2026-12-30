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
import com.example.sheets.SyncMode
import com.example.sheets.SyncPhase
import com.example.ui.components.GoogleSheetSyncCard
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
    onSwitchMode: (SyncMode) -> Unit,
    onSaveWebAppConfig: (webAppUrl: String, sheetUrlOrId: String, tabName: String) -> Unit,
    onCopyScriptSuccess: () -> Unit,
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

            // Primary Save & Update Google Sheet card matching the requested layout
            GoogleSheetSyncCard(
                syncState = syncState,
                recordCount = recordCount,
                onSaveAndUpdate = {
                    when {
                        syncState.isReadyToSync -> onPushNow()
                        syncState.syncMode == SyncMode.OAUTH && !syncState.isAuthorized -> onConnectGoogle()
                    }
                },
                onImportNow = {
                    when {
                        syncState.isReadyToSync -> onPullNow()
                        syncState.syncMode == SyncMode.OAUTH && !syncState.isAuthorized -> onConnectGoogle()
                    }
                },
                onOpenSheet = onOpenInSheets,
                onToggleAutoSync = onToggleAutoSync,
                onToggleAutoImport = onToggleAutoImport,
                onSwitchMode = onSwitchMode,
                onSaveWebAppConfig = onSaveWebAppConfig,
                onConnectGoogle = onConnectGoogle,
                onCopyScriptSuccess = onCopyScriptSuccess,
                defaultExpanded = !syncState.isReadyToSync
            )

            // Disconnect button when linked in either mode
            if (syncState.isLinked) {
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

            // Create or link a spreadsheet when authorized in OAuth mode
            if (syncState.syncMode == SyncMode.OAUTH && syncState.isAuthorized) {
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
