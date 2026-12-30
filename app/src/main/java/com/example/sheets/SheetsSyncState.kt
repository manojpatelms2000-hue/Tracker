package com.example.sheets

import androidx.compose.runtime.Immutable

enum class SyncPhase {
    DISCONNECTED,
    LINKED_IDLE,
    SYNCING,
    SYNCED,
    PENDING_PUSH,
    ERROR
}

@Immutable
data class SheetsSyncUiState(
    val phase: SyncPhase = SyncPhase.DISCONNECTED,
    val webAppUrl: String = "",
    val spreadsheetId: String = "",
    val spreadsheetTitle: String = "",
    val sheetName: String = GoogleSheetsWebAppClient.DEFAULT_SHEET_NAME,
    val autoSyncEnabled: Boolean = true,
    val autoImportEnabled: Boolean = true,
    val lastSyncEpochMs: Long = 0L,
    val lastSavedEpochMs: Long = 0L,
    val lastSavedNote: String = "",
    val lastImportedEpochMs: Long = 0L,
    val lastImportedNote: String = "",
    val lastError: String? = null,
    val sheetDesign: SheetDesignConfig = SheetDesignConfig()
) {
    val isLinked: Boolean get() = webAppUrl.isNotBlank()
    val isReadyToSync: Boolean get() = webAppUrl.isNotBlank()
    val isBusy: Boolean get() = phase == SyncPhase.SYNCING

    fun toMetadataConfig(lastSyncedHash: String): SyncMetadataConfig = SyncMetadataConfig(
        webAppUrl = webAppUrl,
        spreadsheetId = spreadsheetId,
        spreadsheetTitle = spreadsheetTitle,
        sheetName = sheetName,
        autoSyncEnabled = autoSyncEnabled,
        autoImportEnabled = autoImportEnabled,
        lastSyncEpochMs = lastSyncEpochMs,
        lastSavedEpochMs = lastSavedEpochMs,
        lastSavedNote = lastSavedNote,
        lastImportedEpochMs = lastImportedEpochMs,
        lastImportedNote = lastImportedNote,
        lastSyncedHash = lastSyncedHash,
        sheetDesign = sheetDesign
    )
}
