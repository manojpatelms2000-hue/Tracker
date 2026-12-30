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
    val isAuthorized: Boolean = false,
    val spreadsheetId: String = "",
    val spreadsheetTitle: String = "",
    val sheetName: String = GoogleSheetsApiClient.DEFAULT_SHEET_NAME,
    val sheetId: Int = 0,
    val autoSyncEnabled: Boolean = true,
    val autoImportEnabled: Boolean = true,
    val lastSyncEpochMs: Long = 0L,
    val lastError: String? = null,
    val driveFiles: List<DriveSheetFile> = emptyList(),
    val isLoadingDriveFiles: Boolean = false
) {
    val isLinked: Boolean get() = spreadsheetId.isNotBlank()
    val isBusy: Boolean get() = phase == SyncPhase.SYNCING || phase == SyncPhase.AUTHORIZING

    fun toMetadataConfig(lastSyncedHash: String): SyncMetadataConfig = SyncMetadataConfig(
        spreadsheetId = spreadsheetId,
        spreadsheetTitle = spreadsheetTitle,
        sheetName = sheetName,
        sheetId = sheetId,
        autoSyncEnabled = autoSyncEnabled,
        autoImportEnabled = autoImportEnabled,
        lastSyncEpochMs = lastSyncEpochMs,
        lastSyncedHash = lastSyncedHash
    )
}
