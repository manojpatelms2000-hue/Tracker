package com.example.sheets

import android.content.Context

data class SyncMetadataConfig(
    val spreadsheetId: String = "",
    val spreadsheetTitle: String = "",
    val sheetName: String = GoogleSheetsApiClient.DEFAULT_SHEET_NAME,
    val sheetId: Int = 0,
    val autoSyncEnabled: Boolean = true,
    val autoImportEnabled: Boolean = true,
    val lastSyncEpochMs: Long = 0L,
    val lastSyncedHash: String = ""
) {
    val isLinked: Boolean get() = spreadsheetId.isNotBlank()
}

class SheetsPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun load(): SyncMetadataConfig = SyncMetadataConfig(
        spreadsheetId = prefs.getString(KEY_SPREADSHEET_ID, "").orEmpty(),
        spreadsheetTitle = prefs.getString(KEY_SPREADSHEET_TITLE, "").orEmpty(),
        sheetName = prefs.getString(KEY_SHEET_NAME, GoogleSheetsApiClient.DEFAULT_SHEET_NAME)
            .orEmpty()
            .ifBlank { GoogleSheetsApiClient.DEFAULT_SHEET_NAME },
        sheetId = prefs.getInt(KEY_SHEET_ID, 0),
        autoSyncEnabled = prefs.getBoolean(KEY_AUTO_SYNC, true),
        autoImportEnabled = prefs.getBoolean(KEY_AUTO_IMPORT, true),
        lastSyncEpochMs = prefs.getLong(KEY_LAST_SYNC_MS, 0L),
        lastSyncedHash = prefs.getString(KEY_LAST_HASH, "").orEmpty()
    )

    fun save(config: SyncMetadataConfig) {
        prefs.edit()
            .putString(KEY_SPREADSHEET_ID, config.spreadsheetId)
            .putString(KEY_SPREADSHEET_TITLE, config.spreadsheetTitle)
            .putString(KEY_SHEET_NAME, config.sheetName)
            .putInt(KEY_SHEET_ID, config.sheetId)
            .putBoolean(KEY_AUTO_SYNC, config.autoSyncEnabled)
            .putBoolean(KEY_AUTO_IMPORT, config.autoImportEnabled)
            .putLong(KEY_LAST_SYNC_MS, config.lastSyncEpochMs)
            .putString(KEY_LAST_HASH, config.lastSyncedHash)
            .apply()
    }

    fun clearLink() {
        prefs.edit()
            .remove(KEY_SPREADSHEET_ID)
            .remove(KEY_SPREADSHEET_TITLE)
            .remove(KEY_SHEET_NAME)
            .remove(KEY_SHEET_ID)
            .remove(KEY_LAST_SYNC_MS)
            .remove(KEY_LAST_HASH)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "linesheet_sync_prefs"
        const val KEY_SPREADSHEET_ID = "spreadsheet_id"
        const val KEY_SPREADSHEET_TITLE = "spreadsheet_title"
        const val KEY_SHEET_NAME = "sheet_name"
        const val KEY_SHEET_ID = "sheet_id"
        const val KEY_AUTO_SYNC = "auto_sync_enabled"
        const val KEY_AUTO_IMPORT = "auto_import_enabled"
        const val KEY_LAST_SYNC_MS = "last_sync_epoch_ms"
        const val KEY_LAST_HASH = "last_synced_hash"
    }
}
