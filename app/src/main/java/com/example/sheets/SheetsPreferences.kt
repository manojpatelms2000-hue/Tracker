package com.example.sheets

import android.content.Context

enum class SyncMode {
    OAUTH,
    WEB_APP
}

data class SyncMetadataConfig(
    val syncMode: SyncMode = SyncMode.OAUTH,
    val webAppUrl: String = "",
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
    val lastSyncedHash: String = ""
) {
    val isLinked: Boolean
        get() = if (syncMode == SyncMode.WEB_APP) {
            webAppUrl.isNotBlank()
        } else {
            spreadsheetId.isNotBlank()
        }
}

class SheetsPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun load(): SyncMetadataConfig {
        val rawMode = prefs.getString(KEY_SYNC_MODE, SyncMode.OAUTH.name).orEmpty()
        val mode = SyncMode.entries.firstOrNull { it.name == rawMode } ?: SyncMode.OAUTH
        val legacySyncMs = prefs.getLong(KEY_LAST_SYNC_MS, 0L)
        return SyncMetadataConfig(
            syncMode = mode,
            webAppUrl = prefs.getString(KEY_WEB_APP_URL, "").orEmpty(),
            spreadsheetId = prefs.getString(KEY_SPREADSHEET_ID, "").orEmpty(),
            spreadsheetTitle = prefs.getString(KEY_SPREADSHEET_TITLE, "").orEmpty(),
            sheetName = prefs.getString(KEY_SHEET_NAME, GoogleSheetsApiClient.DEFAULT_SHEET_NAME)
                .orEmpty()
                .ifBlank { GoogleSheetsApiClient.DEFAULT_SHEET_NAME },
            sheetId = prefs.getInt(KEY_SHEET_ID, 0),
            autoSyncEnabled = prefs.getBoolean(KEY_AUTO_SYNC, true),
            autoImportEnabled = prefs.getBoolean(KEY_AUTO_IMPORT, true),
            lastSyncEpochMs = legacySyncMs,
            lastSavedEpochMs = prefs.getLong(KEY_LAST_SAVED_MS, legacySyncMs),
            lastSavedNote = prefs.getString(KEY_LAST_SAVED_NOTE, "").orEmpty(),
            lastImportedEpochMs = prefs.getLong(KEY_LAST_IMPORTED_MS, legacySyncMs),
            lastImportedNote = prefs.getString(KEY_LAST_IMPORTED_NOTE, "").orEmpty(),
            lastSyncedHash = prefs.getString(KEY_LAST_HASH, "").orEmpty()
        )
    }

    fun save(config: SyncMetadataConfig) {
        prefs.edit()
            .putString(KEY_SYNC_MODE, config.syncMode.name)
            .putString(KEY_WEB_APP_URL, config.webAppUrl)
            .putString(KEY_SPREADSHEET_ID, config.spreadsheetId)
            .putString(KEY_SPREADSHEET_TITLE, config.spreadsheetTitle)
            .putString(KEY_SHEET_NAME, config.sheetName)
            .putInt(KEY_SHEET_ID, config.sheetId)
            .putBoolean(KEY_AUTO_SYNC, config.autoSyncEnabled)
            .putBoolean(KEY_AUTO_IMPORT, config.autoImportEnabled)
            .putLong(KEY_LAST_SYNC_MS, config.lastSyncEpochMs)
            .putLong(KEY_LAST_SAVED_MS, config.lastSavedEpochMs)
            .putString(KEY_LAST_SAVED_NOTE, config.lastSavedNote)
            .putLong(KEY_LAST_IMPORTED_MS, config.lastImportedEpochMs)
            .putString(KEY_LAST_IMPORTED_NOTE, config.lastImportedNote)
            .putString(KEY_LAST_HASH, config.lastSyncedHash)
            .apply()
    }

    fun clearLink() {
        prefs.edit()
            .remove(KEY_WEB_APP_URL)
            .remove(KEY_SPREADSHEET_ID)
            .remove(KEY_SPREADSHEET_TITLE)
            .remove(KEY_SHEET_NAME)
            .remove(KEY_SHEET_ID)
            .remove(KEY_LAST_SYNC_MS)
            .remove(KEY_LAST_SAVED_MS)
            .remove(KEY_LAST_SAVED_NOTE)
            .remove(KEY_LAST_IMPORTED_MS)
            .remove(KEY_LAST_IMPORTED_NOTE)
            .remove(KEY_LAST_HASH)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "linesheet_sync_prefs"
        const val KEY_SYNC_MODE = "sync_mode"
        const val KEY_WEB_APP_URL = "web_app_url"
        const val KEY_SPREADSHEET_ID = "spreadsheet_id"
        const val KEY_SPREADSHEET_TITLE = "spreadsheet_title"
        const val KEY_SHEET_NAME = "sheet_name"
        const val KEY_SHEET_ID = "sheet_id"
        const val KEY_AUTO_SYNC = "auto_sync_enabled"
        const val KEY_AUTO_IMPORT = "auto_import_enabled"
        const val KEY_LAST_SYNC_MS = "last_sync_epoch_ms"
        const val KEY_LAST_SAVED_MS = "last_saved_epoch_ms"
        const val KEY_LAST_SAVED_NOTE = "last_saved_note"
        const val KEY_LAST_IMPORTED_MS = "last_imported_epoch_ms"
        const val KEY_LAST_IMPORTED_NOTE = "last_imported_note"
        const val KEY_LAST_HASH = "last_synced_hash"
    }
}
