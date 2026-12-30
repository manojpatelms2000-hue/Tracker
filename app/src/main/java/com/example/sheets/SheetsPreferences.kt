package com.example.sheets

import android.content.Context

data class SyncMetadataConfig(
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
    val lastSyncedHash: String = "",
    val sheetDesign: SheetDesignConfig = SheetDesignConfig()
) {
    val isLinked: Boolean get() = webAppUrl.isNotBlank()
}

class SheetsPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun load(): SyncMetadataConfig {
        val legacySyncMs = prefs.getLong(KEY_LAST_SYNC_MS, 0L)
        val design = SheetDesignConfig(
            preset = SheetDesignPreset.fromName(prefs.getString(KEY_DESIGN_PRESET, null)),
            headerPalette = SheetHeaderPalette.fromName(prefs.getString(KEY_DESIGN_PALETTE, null)),
            includeWorkAuth = prefs.getBoolean(KEY_DESIGN_WORK_AUTH, true),
            includeTender = prefs.getBoolean(KEY_DESIGN_TENDER, true),
            includeNonRecording = prefs.getBoolean(KEY_DESIGN_NON_RECORDING, false),
            useColoredPills = prefs.getBoolean(KEY_DESIGN_PILLS, true),
            useMergedBlocks = prefs.getBoolean(KEY_DESIGN_MERGED, true),
            useDropdowns = prefs.getBoolean(KEY_DESIGN_DROPDOWNS, true),
            freezeHeaderAndSlNo = prefs.getBoolean(KEY_DESIGN_FREEZE, true),
            rowDensity = SheetRowDensity.fromName(prefs.getString(KEY_DESIGN_DENSITY, null))
        )
        return SyncMetadataConfig(
            webAppUrl = prefs.getString(KEY_WEB_APP_URL, "").orEmpty(),
            spreadsheetId = prefs.getString(KEY_SPREADSHEET_ID, "").orEmpty(),
            spreadsheetTitle = prefs.getString(KEY_SPREADSHEET_TITLE, "").orEmpty(),
            sheetName = prefs.getString(KEY_SHEET_NAME, GoogleSheetsWebAppClient.DEFAULT_SHEET_NAME)
                .orEmpty()
                .ifBlank { GoogleSheetsWebAppClient.DEFAULT_SHEET_NAME },
            autoSyncEnabled = prefs.getBoolean(KEY_AUTO_SYNC, true),
            autoImportEnabled = prefs.getBoolean(KEY_AUTO_IMPORT, true),
            lastSyncEpochMs = legacySyncMs,
            lastSavedEpochMs = prefs.getLong(KEY_LAST_SAVED_MS, legacySyncMs),
            lastSavedNote = prefs.getString(KEY_LAST_SAVED_NOTE, "").orEmpty(),
            lastImportedEpochMs = prefs.getLong(KEY_LAST_IMPORTED_MS, legacySyncMs),
            lastImportedNote = prefs.getString(KEY_LAST_IMPORTED_NOTE, "").orEmpty(),
            lastSyncedHash = prefs.getString(KEY_LAST_HASH, "").orEmpty(),
            sheetDesign = design
        )
    }

    fun save(config: SyncMetadataConfig) {
        val d = config.sheetDesign
        prefs.edit()
            .putString(KEY_WEB_APP_URL, config.webAppUrl)
            .putString(KEY_SPREADSHEET_ID, config.spreadsheetId)
            .putString(KEY_SPREADSHEET_TITLE, config.spreadsheetTitle)
            .putString(KEY_SHEET_NAME, config.sheetName)
            .putBoolean(KEY_AUTO_SYNC, config.autoSyncEnabled)
            .putBoolean(KEY_AUTO_IMPORT, config.autoImportEnabled)
            .putLong(KEY_LAST_SYNC_MS, config.lastSyncEpochMs)
            .putLong(KEY_LAST_SAVED_MS, config.lastSavedEpochMs)
            .putString(KEY_LAST_SAVED_NOTE, config.lastSavedNote)
            .putLong(KEY_LAST_IMPORTED_MS, config.lastImportedEpochMs)
            .putString(KEY_LAST_IMPORTED_NOTE, config.lastImportedNote)
            .putString(KEY_LAST_HASH, config.lastSyncedHash)
            .putString(KEY_DESIGN_PRESET, d.preset.name)
            .putString(KEY_DESIGN_PALETTE, d.headerPalette.name)
            .putBoolean(KEY_DESIGN_WORK_AUTH, d.includeWorkAuth)
            .putBoolean(KEY_DESIGN_TENDER, d.includeTender)
            .putBoolean(KEY_DESIGN_NON_RECORDING, d.includeNonRecording)
            .putBoolean(KEY_DESIGN_PILLS, d.useColoredPills)
            .putBoolean(KEY_DESIGN_MERGED, d.useMergedBlocks)
            .putBoolean(KEY_DESIGN_DROPDOWNS, d.useDropdowns)
            .putBoolean(KEY_DESIGN_FREEZE, d.freezeHeaderAndSlNo)
            .putString(KEY_DESIGN_DENSITY, d.rowDensity.name)
            .apply()
    }

    fun clearLink() {
        prefs.edit()
            .remove(KEY_WEB_APP_URL)
            .remove(KEY_SPREADSHEET_ID)
            .remove(KEY_SPREADSHEET_TITLE)
            .remove(KEY_SHEET_NAME)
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
        const val KEY_WEB_APP_URL = "web_app_url"
        const val KEY_SPREADSHEET_ID = "spreadsheet_id"
        const val KEY_SPREADSHEET_TITLE = "spreadsheet_title"
        const val KEY_SHEET_NAME = "sheet_name"
        const val KEY_AUTO_SYNC = "auto_sync_enabled"
        const val KEY_AUTO_IMPORT = "auto_import_enabled"
        const val KEY_LAST_SYNC_MS = "last_sync_epoch_ms"
        const val KEY_LAST_SAVED_MS = "last_saved_epoch_ms"
        const val KEY_LAST_SAVED_NOTE = "last_saved_note"
        const val KEY_LAST_IMPORTED_MS = "last_imported_epoch_ms"
        const val KEY_LAST_IMPORTED_NOTE = "last_imported_note"
        const val KEY_LAST_HASH = "last_synced_hash"
        const val KEY_DESIGN_PRESET = "sheet_design_preset"
        const val KEY_DESIGN_PALETTE = "sheet_design_palette"
        const val KEY_DESIGN_WORK_AUTH = "sheet_design_work_auth"
        const val KEY_DESIGN_TENDER = "sheet_design_tender"
        const val KEY_DESIGN_NON_RECORDING = "sheet_design_non_recording"
        const val KEY_DESIGN_PILLS = "sheet_design_pills"
        const val KEY_DESIGN_MERGED = "sheet_design_merged"
        const val KEY_DESIGN_DROPDOWNS = "sheet_design_dropdowns"
        const val KEY_DESIGN_FREEZE = "sheet_design_freeze"
        const val KEY_DESIGN_DENSITY = "sheet_design_density"
    }
}
