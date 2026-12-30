package com.example.sheets

import androidx.compose.runtime.Immutable

enum class SyncPhase {
    DISCONNECTED,
    AUTHORIZING,
    LINKED_IDLE,
    SYNCING,
    SYNCED,
    PENDING_PUSH,
    AUTH_REQUIRED,
    ERROR
}

@Immutable
data class SheetsSyncUiState(
    val phase: SyncPhase = SyncPhase.DISCONNECTED,
    val syncMode: SyncMode = SyncMode.OAUTH,
    val webAppUrl: String = "",
    val isAuthorized: Boolean = false,
    val spreadsheetId: String = "",
    val spreadsheetTitle: String = "",
    val sheetName: String = GoogleSheetsApiClient.DEFAULT_SHEET_NAME,
    val sheetId: Int = 0,
    val autoSyncEnabled: Boolean = true,
    val autoImportEnabled: Boolean = true,
    val lastSyncEpochMs: Long = 0L,
    val lastSavedEpochMs: Long = 0L,
    val lastSavedNote: String = "",
    val lastImportedEpochMs: Long = 0L,
    val lastImportedNote: String = "",
    val lastError: String? = null,
    val driveFiles: List<DriveSheetFile> = emptyList(),
    val isLoadingDriveFiles: Boolean = false
) {
    val isLinked: Boolean
        get() = if (syncMode == SyncMode.WEB_APP) {
            webAppUrl.isNotBlank()
        } else {
            spreadsheetId.isNotBlank()
        }

    val isReadyToSync: Boolean
        get() = if (syncMode == SyncMode.WEB_APP) {
            webAppUrl.isNotBlank()
        } else {
            spreadsheetId.isNotBlank() && isAuthorized
        }

    val isBusy: Boolean get() = phase == SyncPhase.SYNCING || phase == SyncPhase.AUTHORIZING

    fun toMetadataConfig(lastSyncedHash: String): SyncMetadataConfig = SyncMetadataConfig(
        syncMode = syncMode,
        webAppUrl = webAppUrl,
        spreadsheetId = spreadsheetId,
        spreadsheetTitle = spreadsheetTitle,
        sheetName = sheetName,
        sheetId = sheetId,
        autoSyncEnabled = autoSyncEnabled,
        autoImportEnabled = autoImportEnabled,
        lastSyncEpochMs = lastSyncEpochMs,
        lastSavedEpochMs = lastSavedEpochMs,
        lastSavedNote = lastSavedNote,
        lastImportedEpochMs = lastImportedEpochMs,
        lastImportedNote = lastImportedNote,
        lastSyncedHash = lastSyncedHash
    )
}
