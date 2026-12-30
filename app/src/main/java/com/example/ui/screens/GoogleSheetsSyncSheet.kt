package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.sheets.SheetDesignConfig
import com.example.sheets.SheetsSyncUiState
import com.example.ui.components.GoogleSheetSyncCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleSheetsSyncSheet(
    syncState: SheetsSyncUiState,
    recordCount: Int,
    onDismiss: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onToggleAutoImport: (Boolean) -> Unit,
    onSaveWebAppConfig: (webAppUrl: String, sheetUrlOrId: String, tabName: String) -> Unit,
    onDesignChange: (SheetDesignConfig) -> Unit,
    onCopyScriptSuccess: () -> Unit,
    onPushNow: () -> Unit,
    onPullNow: () -> Unit,
    onOpenInSheets: () -> Unit,
    onDisconnect: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                        text = "Google Sheets Sync",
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

            GoogleSheetSyncCard(
                syncState = syncState,
                recordCount = recordCount,
                onSaveAndUpdate = onPushNow,
                onImportNow = onPullNow,
                onOpenSheet = onOpenInSheets,
                onToggleAutoSync = onToggleAutoSync,
                onToggleAutoImport = onToggleAutoImport,
                onSaveWebAppConfig = onSaveWebAppConfig,
                onDesignChange = onDesignChange,
                onCopyScriptSuccess = onCopyScriptSuccess,
                defaultExpanded = true
            )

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
        }
    }
}

private fun syncStatusSubtitle(syncState: SheetsSyncUiState): String {
    if (syncState.lastSyncEpochMs <= 0L) {
        return if (syncState.isLinked) "Linked • Not synced yet" else "Fixed Sheet & Web App sync"
    }
    val time = SimpleDateFormat("hh:mm a", Locale.US).format(Date(syncState.lastSyncEpochMs))
    return "Last synced at $time"
}
