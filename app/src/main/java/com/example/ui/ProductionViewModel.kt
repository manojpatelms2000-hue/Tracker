package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ProductionOptions
import com.example.data.ProductionRecord
import com.example.data.ProductionRepository
import com.example.sheets.GoogleSheetsApiClient
import com.example.sheets.GoogleSheetsWebAppClient
import com.example.sheets.SheetMetadata
import com.example.sheets.SheetsApiException
import com.example.sheets.SheetsAuthManager
import com.example.sheets.SheetsPreferences
import com.example.sheets.SheetsSyncUiState
import com.example.sheets.SheetsUnauthorizedException
import com.example.sheets.SyncMode
import com.example.sheets.SyncPhase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class AppTab(val label: String) {
    SHEET("Sheet"),
    CARDS("Records"),
    DASHBOARD("Summary")
}

data class ModelBuildStat(
    val modelName: String,
    val totalUnits: Int,
    val completedUnits: Int,
    val wipUnits: Int,
    val orderCount: Int
)

data class ProductionSummary(
    val totalRows: Int = 0,
    val totalQty: Int = 0,
    val completedRows: Int = 0,
    val completedQty: Int = 0,
    val wipRows: Int = 0,
    val wipQty: Int = 0,
    val issuesCount: Int = 0,
    val locationBreakdown: Map<String, Int> = emptyMap(),
    val oledBreakdown: Map<String, Int> = emptyMap(),
    val sensorBreakdown: Map<String, Int> = emptyMap(),
    val builderBreakdown: Map<String, Int> = emptyMap(),
    val modelBreakdown: Map<String, Int> = emptyMap(),
    val modelStats: List<ModelBuildStat> = emptyList()
)

data class LineSheetUiState(
    val allRecords: List<ProductionRecord> = emptyList(),
    val filteredRecords: List<ProductionRecord> = emptyList(),
    val searchQuery: String = "",
    val statusFilter: String? = null,
    val locationFilter: String? = null,
    val selectedRecordId: Long? = null,
    val activeTab: AppTab = AppTab.SHEET,
    val summary: ProductionSummary = ProductionSummary(),
    val knownModels: List<String> = ProductionOptions.modelPresets,
    val knownBuilders: List<String> = ProductionOptions.builderPresets,
    val isLoading: Boolean = true
)

class ProductionViewModel(
    private val repository: ProductionRepository,
    private val sheetsPrefs: SheetsPreferences,
    private val sheetsClient: GoogleSheetsApiClient = GoogleSheetsApiClient(),
    private val webAppClient: GoogleSheetsWebAppClient = GoogleSheetsWebAppClient()
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val statusFilter = MutableStateFlow<String?>(null)
    private val locationFilter = MutableStateFlow<String?>(null)
    private val selectedRecordId = MutableStateFlow<Long?>(null)
    private val activeTab = MutableStateFlow(AppTab.SHEET)
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val syncMutex = Mutex()
    private var lastSyncedHash: String = ""
    private var pushJob: Job? = null
    private var pollJob: Job? = null
    private var isForeground: Boolean = false
    private var latestRecords: List<ProductionRecord> = emptyList()

    private val _syncState = MutableStateFlow(loadInitialSyncState())
    val syncState: StateFlow<SheetsSyncUiState> = _syncState.asStateFlow()

    private fun loadInitialSyncState(): SheetsSyncUiState {
        val cfg = sheetsPrefs.load()
        lastSyncedHash = cfg.lastSyncedHash
        val isAuthorized = SheetsAuthManager.currentInMemoryToken() != null
        val initialPhase = when {
            !cfg.isLinked -> SyncPhase.DISCONNECTED
            cfg.syncMode == SyncMode.WEB_APP -> SyncPhase.LINKED_IDLE
            isAuthorized -> SyncPhase.LINKED_IDLE
            else -> SyncPhase.AUTH_REQUIRED
        }
        return SheetsSyncUiState(
            phase = initialPhase,
            syncMode = cfg.syncMode,
            webAppUrl = cfg.webAppUrl,
            isAuthorized = isAuthorized,
            spreadsheetId = cfg.spreadsheetId,
            spreadsheetTitle = cfg.spreadsheetTitle,
            sheetName = cfg.sheetName,
            sheetId = cfg.sheetId,
            autoSyncEnabled = cfg.autoSyncEnabled,
            autoImportEnabled = cfg.autoImportEnabled,
            lastSyncEpochMs = cfg.lastSyncEpochMs,
            lastSavedEpochMs = cfg.lastSavedEpochMs,
            lastSavedNote = cfg.lastSavedNote,
            lastImportedEpochMs = cfg.lastImportedEpochMs,
            lastImportedNote = cfg.lastImportedNote
        )
    }

    val uiState: StateFlow<LineSheetUiState> = combine(
        repository.allRecords,
        searchQuery,
        statusFilter,
        locationFilter,
        combine(selectedRecordId, activeTab) { sel, tab -> sel to tab }
    ) { records, query, status, location, (selId, tab) ->
        latestRecords = records
        val q = query.trim().lowercase(Locale.US)
        val filtered = records.filter { r ->
            val matchStatus = status == null || r.status.equals(status, ignoreCase = true)
            val matchLoc = location == null || r.location.equals(location, ignoreCase = true)
            val matchQuery = q.isEmpty() || listOf(
                r.slNo.toString(),
                r.date,
                r.workOrder,
                r.modelName,
                r.boardNumbers,
                r.tuveNumbers,
                r.unitSlNo,
                r.oledSpec,
                r.sensorSpec,
                r.otherSpec,
                r.buildIssues,
                r.status,
                r.builtBy,
                r.location,
                r.remarks
            ).any { it.lowercase(Locale.US).contains(q) }
            matchStatus && matchLoc && matchQuery
        }

        val models = (ProductionOptions.modelPresets + records.map { it.modelName })
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.uppercase(Locale.US) }

        val builders = (ProductionOptions.builderPresets + records.map { it.builtBy })
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.uppercase(Locale.US) }

        LineSheetUiState(
            allRecords = records,
            filteredRecords = filtered,
            searchQuery = query,
            statusFilter = status,
            locationFilter = location,
            selectedRecordId = selId ?: records.firstOrNull()?.id,
            activeTab = tab,
            summary = computeSummary(records),
            knownModels = models,
            knownBuilders = builders,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = LineSheetUiState(isLoading = true)
    )

    fun setTab(tab: AppTab) {
        activeTab.value = tab
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun toggleStatusFilter(status: String?) {
        statusFilter.value = if (statusFilter.value == status) null else status
    }

    fun toggleLocationFilter(location: String?) {
        locationFilter.value = if (locationFilter.value == location) null else location
    }

    fun clearFilters() {
        searchQuery.value = ""
        statusFilter.value = null
        locationFilter.value = null
    }

    fun selectRecord(id: Long?) {
        selectedRecordId.value = id
    }

    fun consumeMessage() {
        _message.value = null
    }

    fun postMessage(msg: String) {
        _message.value = msg
    }

    fun createDraftRecord(): ProductionRecord {
        val nextSl = (uiState.value.allRecords.maxOfOrNull { it.slNo } ?: 0) + 1
        val today = SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date())
        return ProductionRecord(
            slNo = nextSl,
            date = today,
            workOrder = "",
            modelName = ProductionOptions.modelPresets.firstOrNull().orEmpty(),
            qty = 1,
            oledSpec = ProductionOptions.OLED_KOPIN,
            sensorSpec = ProductionOptions.SENSOR_ATTO,
            status = ProductionOptions.STATUS_WIP,
            builtBy = "",
            location = ProductionOptions.LOC_ASSEMBLY
        )
    }

    fun saveRecord(record: ProductionRecord, onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            if (record.id == 0L) {
                val newId = repository.insert(record)
                selectedRecordId.value = newId
                _message.value = "Added row #${record.slNo} (${record.workOrder.ifBlank { record.modelName }})"
            } else {
                repository.update(record)
                selectedRecordId.value = record.id
                _message.value = "Updated row #${record.slNo}"
            }
            scheduleAutoPush()
            onSaved?.invoke()
        }
    }

    fun quickUpdate(record: ProductionRecord, transform: (ProductionRecord) -> ProductionRecord) {
        viewModelScope.launch {
            repository.update(transform(record))
            scheduleAutoPush()
        }
    }

    fun duplicateRecord(record: ProductionRecord) {
        viewModelScope.launch {
            val newId = repository.duplicate(record)
            selectedRecordId.value = newId
            _message.value = "Duplicated work order ${record.workOrder.ifBlank { "#${record.slNo}" }}"
            scheduleAutoPush()
        }
    }

    fun deleteRecord(record: ProductionRecord) {
        viewModelScope.launch {
            repository.delete(record)
            if (selectedRecordId.value == record.id) {
                selectedRecordId.value = null
            }
            _message.value = "Deleted row #${record.slNo}"
            scheduleAutoPush()
        }
    }

    // --- Real-Time Google Sheets Sync & Auto-Import Controls ---

    fun setForeground(foreground: Boolean) {
        isForeground = foreground
        if (foreground) {
            val state = _syncState.value
            if (state.isReadyToSync) {
                if (state.autoSyncEnabled && hasUnsavedLocalChanges()) {
                    pushToSheetsNow(silent = true)
                } else if (state.autoImportEnabled) {
                    pullFromSheetsNow(silent = true)
                }
            }
            startPollingIfEligible()
        } else {
            pollJob?.cancel()
            pollJob = null
            val state = _syncState.value
            if (state.isReadyToSync && state.autoSyncEnabled && (pushJob?.isActive == true || hasUnsavedLocalChanges())) {
                pushJob?.cancel()
                pushJob = null
                pushToSheetsNow(silent = true)
            }
        }
    }

    fun onAuthorizationGranted(accessToken: String) {
        SheetsAuthManager.setAccessToken(accessToken)
        _syncState.update { state ->
            state.copy(
                isAuthorized = true,
                lastError = null,
                phase = if (state.isLinked) SyncPhase.LINKED_IDLE else SyncPhase.DISCONNECTED
            )
        }
        refreshDriveSpreadsheets()
        val state = _syncState.value
        if (state.isLinked) {
            startPollingIfEligible()
            if (state.autoSyncEnabled && hasUnsavedLocalChanges()) {
                // Save pending local edits before importing from Google Sheets
                pushToSheetsNow(silent = true)
            } else if (state.autoImportEnabled) {
                // Automatically import latest rows from Google Sheets upon connecting
                pullFromSheetsNow(silent = true)
            } else if (state.autoSyncEnabled) {
                pushToSheetsNow(silent = true)
            }
        }
    }

    private fun hasUnsavedLocalChanges(): Boolean {
        if (latestRecords.isEmpty() || lastSyncedHash.isBlank()) return false
        return GoogleSheetsApiClient.computeRecordsHash(latestRecords) != lastSyncedHash
    }

    fun setAuthorizing(authorizing: Boolean) {
        _syncState.update { state ->
            if (authorizing) {
                state.copy(phase = SyncPhase.AUTHORIZING, lastError = null)
            } else if (state.phase == SyncPhase.AUTHORIZING) {
                state.copy(
                    phase = when {
                        !state.isLinked -> SyncPhase.DISCONNECTED
                        state.isAuthorized -> SyncPhase.LINKED_IDLE
                        else -> SyncPhase.AUTH_REQUIRED
                    }
                )
            } else {
                state
            }
        }
    }

    fun onAuthorizationFailed(reason: String) {
        _syncState.update { state ->
            state.copy(
                isAuthorized = false,
                phase = if (state.isLinked) SyncPhase.AUTH_REQUIRED else SyncPhase.ERROR,
                lastError = reason
            )
        }
    }

    fun refreshDriveSpreadsheets() {
        val token = SheetsAuthManager.currentInMemoryToken() ?: return
        viewModelScope.launch {
            _syncState.update { it.copy(isLoadingDriveFiles = true) }
            try {
                val files = sheetsClient.listAccessibleSpreadsheets(token)
                _syncState.update { it.copy(driveFiles = files, isLoadingDriveFiles = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SheetsUnauthorizedException) {
                handleUnauthorized(e.message)
            } catch (_: Exception) {
                _syncState.update { it.copy(isLoadingDriveFiles = false) }
            }
        }
    }

    fun createAndLinkNewSheet(title: String = "Trials build tracker - Production Line Status") {
        val token = SheetsAuthManager.currentInMemoryToken()
        if (token.isNullOrBlank()) {
            _syncState.update { it.copy(phase = SyncPhase.AUTH_REQUIRED, lastError = "Connect Google Sheets first.") }
            return
        }
        viewModelScope.launch {
            syncMutex.withLock {
                _syncState.update { it.copy(phase = SyncPhase.SYNCING, lastError = null) }
                try {
                    val meta = sheetsClient.createFormattedSpreadsheet(token, title.trim().ifBlank { "Trials build tracker - Production Line Status" })
                    val current = latestRecords
                    sheetsClient.pushRecords(token, meta, current)
                    val hash = GoogleSheetsApiClient.computeRecordsHash(current)
                    val now = System.currentTimeMillis()
                    lastSyncedHash = hash
                    val updated = _syncState.value.copy(
                        phase = SyncPhase.SYNCED,
                        syncMode = SyncMode.OAUTH,
                        isAuthorized = true,
                        spreadsheetId = meta.spreadsheetId,
                        spreadsheetTitle = meta.title,
                        sheetName = meta.sheetName,
                        sheetId = meta.sheetId,
                        lastSyncEpochMs = now,
                        lastSavedEpochMs = now,
                        lastSavedNote = "${current.size} updated",
                        lastError = null
                    )
                    _syncState.value = updated
                    sheetsPrefs.save(updated.toMetadataConfig(hash))
                    _message.value = "Created & synced Google Sheet \"${meta.title}\""
                    refreshDriveSpreadsheets()
                    startPollingIfEligible()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: SheetsUnauthorizedException) {
                    handleUnauthorized(e.message)
                } catch (e: Exception) {
                    _syncState.update {
                        it.copy(
                            phase = SyncPhase.ERROR,
                            lastError = e.message ?: "Failed to create Google Sheet."
                        )
                    }
                }
            }
        }
    }

    fun linkExistingSheet(rawUrlOrId: String) {
        val extractedId = SheetsAuthManager.extractSpreadsheetId(rawUrlOrId)
        if (extractedId == null) {
            _syncState.update {
                it.copy(
                    lastError = "Paste a valid Google Sheets URL or Spreadsheet ID."
                )
            }
            return
        }
        val token = SheetsAuthManager.currentInMemoryToken()
        if (token.isNullOrBlank()) {
            _syncState.update {
                it.copy(phase = SyncPhase.AUTH_REQUIRED, lastError = "Connect Google Sheets first.")
            }
            return
        }
        viewModelScope.launch {
            syncMutex.withLock {
                _syncState.update { it.copy(phase = SyncPhase.SYNCING, lastError = null) }
                try {
                    val meta = sheetsClient.getSpreadsheetMetadata(token, extractedId)
                    val remote = sheetsClient.pullRecords(token, meta)
                    val now = System.currentTimeMillis()
                    val finalHash: String
                    if (remote.isNotEmpty()) {
                        repository.importAll(remote, replaceExisting = true)
                        finalHash = GoogleSheetsApiClient.computeRecordsHash(remote)
                        _message.value = "Linked \"${meta.title}\" & pulled ${remote.size} rows"
                    } else {
                        val local = latestRecords
                        sheetsClient.pushRecords(token, meta, local)
                        finalHash = GoogleSheetsApiClient.computeRecordsHash(local)
                        _message.value = "Linked \"${meta.title}\" & pushed ${local.size} rows"
                    }
                    lastSyncedHash = finalHash
                    val updated = _syncState.value.copy(
                        phase = SyncPhase.SYNCED,
                        syncMode = SyncMode.OAUTH,
                        isAuthorized = true,
                        spreadsheetId = meta.spreadsheetId,
                        spreadsheetTitle = meta.title,
                        sheetName = meta.sheetName,
                        sheetId = meta.sheetId,
                        lastSyncEpochMs = now,
                        lastSavedEpochMs = if (remote.isEmpty()) now else _syncState.value.lastSavedEpochMs,
                        lastSavedNote = if (remote.isEmpty()) "${latestRecords.size} updated" else _syncState.value.lastSavedNote,
                        lastImportedEpochMs = if (remote.isNotEmpty()) now else _syncState.value.lastImportedEpochMs,
                        lastImportedNote = if (remote.isNotEmpty()) "${remote.size} updated" else _syncState.value.lastImportedNote,
                        lastError = null
                    )
                    _syncState.value = updated
                    sheetsPrefs.save(updated.toMetadataConfig(finalHash))
                    startPollingIfEligible()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: SheetsUnauthorizedException) {
                    handleUnauthorized(e.message)
                } catch (e: SheetsApiException) {
                    _syncState.update {
                        it.copy(
                            phase = SyncPhase.ERROR,
                            lastError = e.message ?: "Unable to access spreadsheet."
                        )
                    }
                } catch (e: Exception) {
                    _syncState.update {
                        it.copy(
                            phase = SyncPhase.ERROR,
                            lastError = e.message ?: "Unable to link spreadsheet."
                        )
                    }
                }
            }
        }
    }

    fun switchSyncMode(mode: SyncMode) {
        _syncState.update { state ->
            val nextPhase = when {
                mode == SyncMode.WEB_APP && state.webAppUrl.isNotBlank() -> SyncPhase.LINKED_IDLE
                mode == SyncMode.WEB_APP -> SyncPhase.DISCONNECTED
                state.spreadsheetId.isBlank() -> SyncPhase.DISCONNECTED
                state.isAuthorized -> SyncPhase.LINKED_IDLE
                else -> SyncPhase.AUTH_REQUIRED
            }
            val updated = state.copy(syncMode = mode, phase = nextPhase, lastError = null)
            sheetsPrefs.save(updated.toMetadataConfig(lastSyncedHash))
            updated
        }
        startPollingIfEligible()
    }

    fun saveWebAppConfig(
        rawWebAppUrl: String,
        rawSheetUrlOrId: String,
        rawTabName: String
    ) {
        val cleanUrl = rawWebAppUrl.trim()
        if (!GoogleSheetsWebAppClient.isValidWebAppUrl(cleanUrl)) {
            _syncState.update {
                it.copy(
                    phase = SyncPhase.ERROR,
                    lastError = "Enter a valid Google Apps Script Web App URL (https://script.google.com/macros/s/.../exec)."
                )
            }
            return
        }
        val cleanTab = rawTabName.trim().ifBlank { GoogleSheetsApiClient.DEFAULT_SHEET_NAME }
        val extractedId = rawSheetUrlOrId.trim().takeIf { it.isNotBlank() }?.let {
            SheetsAuthManager.extractSpreadsheetId(it)
        }
        if (rawSheetUrlOrId.isNotBlank() && extractedId == null) {
            _syncState.update {
                it.copy(
                    phase = SyncPhase.ERROR,
                    lastError = "Paste a valid Google Sheet URL or Spreadsheet ID (or leave blank to use the active sheet)."
                )
            }
            return
        }
        _syncState.update { state ->
            val updated = state.copy(
                syncMode = SyncMode.WEB_APP,
                webAppUrl = cleanUrl,
                spreadsheetId = extractedId ?: state.spreadsheetId,
                spreadsheetTitle = state.spreadsheetTitle.ifBlank { "Fixed Google Sheet" },
                sheetName = cleanTab,
                phase = SyncPhase.LINKED_IDLE,
                lastError = null
            )
            sheetsPrefs.save(updated.toMetadataConfig(lastSyncedHash))
            updated
        }
        _message.value = "Google Sheet settings saved (Web App · $cleanTab)"
        startPollingIfEligible()
    }

    fun toggleAutoSync(enabled: Boolean) {
        _syncState.update { state ->
            val updated = state.copy(autoSyncEnabled = enabled)
            sheetsPrefs.save(updated.toMetadataConfig(lastSyncedHash))
            updated
        }
        if (enabled) {
            val state = _syncState.value
            if (state.isReadyToSync) {
                pushJob?.cancel()
                pushJob = null
                pushToSheetsNow(silent = false)
            } else {
                scheduleAutoPush()
            }
        } else {
            pushJob?.cancel()
            pushJob = null
        }
    }

    fun toggleAutoImport(enabled: Boolean) {
        _syncState.update { state ->
            val updated = state.copy(autoImportEnabled = enabled)
            sheetsPrefs.save(updated.toMetadataConfig(lastSyncedHash))
            updated
        }
        if (enabled) {
            startPollingIfEligible()
            val state = _syncState.value
            if (state.isReadyToSync) {
                pullFromSheetsNow(silent = false)
            }
        } else {
            pollJob?.cancel()
            pollJob = null
        }
    }

    fun disconnectSheet(context: Context) {
        pushJob?.cancel()
        pollJob?.cancel()
        sheetsPrefs.clearLink()
        lastSyncedHash = ""
        viewModelScope.launch {
            SheetsAuthManager.invalidateToken(context)
            _syncState.value = SheetsSyncUiState(
                phase = SyncPhase.DISCONNECTED,
                syncMode = _syncState.value.syncMode,
                isAuthorized = false,
                autoSyncEnabled = true,
                autoImportEnabled = _syncState.value.autoImportEnabled
            )
            _message.value = "Disconnected from Google Sheets"
        }
    }

    fun scheduleAutoPush() {
        val state = _syncState.value
        if (!state.isLinked || !state.autoSyncEnabled) return
        if (state.syncMode == SyncMode.OAUTH && SheetsAuthManager.currentInMemoryToken().isNullOrBlank()) {
            _syncState.update { it.copy(phase = SyncPhase.AUTH_REQUIRED) }
            return
        }
        pushJob?.cancel()
        _syncState.update {
            if (it.phase != SyncPhase.SYNCING) it.copy(phase = SyncPhase.PENDING_PUSH) else it
        }
        pushJob = viewModelScope.launch {
            delay(800L)
            pushToSheetsNow(silent = true)
        }
    }

    fun pushToSheetsNow(silent: Boolean = false) {
        val state = _syncState.value
        if (!state.isLinked) return
        val token = if (state.syncMode == SyncMode.OAUTH) {
            val t = SheetsAuthManager.currentInMemoryToken()
            if (t.isNullOrBlank()) {
                _syncState.update { it.copy(phase = SyncPhase.AUTH_REQUIRED) }
                return
            }
            t
        } else {
            ""
        }
        viewModelScope.launch {
            syncMutex.withLock {
                val curState = _syncState.value
                if (!curState.isLinked) return@withLock
                val snapshot = latestRecords
                val hash = GoogleSheetsApiClient.computeRecordsHash(snapshot)
                if (silent && hash == lastSyncedHash && curState.lastSavedEpochMs > 0L) {
                    _syncState.update {
                        it.copy(
                            phase = SyncPhase.SYNCED,
                            lastSavedNote = "up to date",
                            lastError = null
                        )
                    }
                    return@withLock
                }

                _syncState.update { it.copy(phase = SyncPhase.SYNCING, lastError = null) }
                try {
                    val savedCount = if (curState.syncMode == SyncMode.WEB_APP) {
                        webAppClient.pushRecords(
                            webAppUrl = curState.webAppUrl,
                            tabName = curState.sheetName,
                            spreadsheetId = curState.spreadsheetId,
                            records = snapshot
                        )
                    } else {
                        val meta = SheetMetadata(
                            spreadsheetId = curState.spreadsheetId,
                            title = curState.spreadsheetTitle,
                            sheetName = curState.sheetName,
                            sheetId = curState.sheetId
                        )
                        sheetsClient.pushRecords(token, meta, snapshot)
                        snapshot.size
                    }
                    val now = System.currentTimeMillis()
                    val note = if (hash == lastSyncedHash && curState.lastSavedEpochMs > 0L) {
                        "up to date"
                    } else {
                        "$savedCount updated"
                    }
                    lastSyncedHash = hash
                    val updated = _syncState.value.copy(
                        phase = SyncPhase.SYNCED,
                        lastSyncEpochMs = now,
                        lastSavedEpochMs = now,
                        lastSavedNote = note,
                        lastError = null
                    )
                    _syncState.value = updated
                    sheetsPrefs.save(updated.toMetadataConfig(hash))
                    _message.value = if (silent) {
                        "Auto-saved to Google Sheets"
                    } else {
                        "Saved & updated $savedCount record(s) in Google Sheets"
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: SheetsUnauthorizedException) {
                    handleUnauthorized(e.message)
                } catch (e: Exception) {
                    _syncState.update {
                        it.copy(
                            phase = SyncPhase.ERROR,
                            lastError = e.message ?: "Save to Google Sheets failed."
                        )
                    }
                    if (!silent) {
                        _message.value = "Save failed: ${e.message ?: "check connection"}"
                    }
                }
            }
        }
    }

    fun pullFromSheetsNow(silent: Boolean = false) {
        val state = _syncState.value
        if (!state.isLinked) return
        val token = if (state.syncMode == SyncMode.OAUTH) {
            val t = SheetsAuthManager.currentInMemoryToken()
            if (t.isNullOrBlank()) {
                _syncState.update { it.copy(phase = SyncPhase.AUTH_REQUIRED) }
                return
            }
            t
        } else {
            ""
        }
        viewModelScope.launch {
            if (syncMutex.isLocked) return@launch
            syncMutex.withLock {
                val curState = _syncState.value
                if (!curState.isLinked) return@withLock
                // Do not overwrite pending local edits with a background poll
                if (silent && (pushJob?.isActive == true || (curState.autoSyncEnabled && hasUnsavedLocalChanges()))) return@withLock

                if (!silent) {
                    _syncState.update { it.copy(phase = SyncPhase.SYNCING, lastError = null) }
                }
                try {
                    val remote = if (curState.syncMode == SyncMode.WEB_APP) {
                        webAppClient.pullRecords(
                            webAppUrl = curState.webAppUrl,
                            tabName = curState.sheetName,
                            spreadsheetId = curState.spreadsheetId
                        )
                    } else {
                        val meta = SheetMetadata(
                            spreadsheetId = curState.spreadsheetId,
                            title = curState.spreadsheetTitle,
                            sheetName = curState.sheetName,
                            sheetId = curState.sheetId
                        )
                        sheetsClient.pullRecords(token, meta)
                    }
                    val remoteHash = GoogleSheetsApiClient.computeRecordsHash(remote)
                    val now = System.currentTimeMillis()
                    val importNote: String
                    if (remote.isNotEmpty() && remoteHash != lastSyncedHash) {
                        repository.importAll(remote, replaceExisting = true)
                        lastSyncedHash = remoteHash
                        importNote = "${remote.size} updated"
                        _message.value = if (silent) {
                            "Auto-imported ${remote.size} rows from Google Sheets"
                        } else {
                            "Imported ${remote.size} updated rows from Google Sheets"
                        }
                    } else {
                        importNote = "up to date"
                        if (!silent) {
                            _message.value = "Already up to date with Google Sheets"
                        }
                    }
                    val updated = _syncState.value.copy(
                        phase = SyncPhase.SYNCED,
                        lastSyncEpochMs = now,
                        lastImportedEpochMs = now,
                        lastImportedNote = importNote,
                        lastError = null
                    )
                    _syncState.value = updated
                    sheetsPrefs.save(updated.toMetadataConfig(lastSyncedHash))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: SheetsUnauthorizedException) {
                    handleUnauthorized(e.message)
                } catch (e: Exception) {
                    if (!silent) {
                        _syncState.update {
                            it.copy(
                                phase = SyncPhase.ERROR,
                                lastError = e.message ?: "Failed to import from Google Sheets."
                            )
                        }
                    }
                }
            }
        }
    }

    private fun startPollingIfEligible() {
        pollJob?.cancel()
        val state = _syncState.value
        if (!isForeground || !state.isReadyToSync || !state.autoImportEnabled) return
        pollJob = viewModelScope.launch {
            while (isActive) {
                delay(POLL_INTERVAL_MS)
                val s = _syncState.value
                if (!isForeground || !s.isReadyToSync || !s.autoImportEnabled) break
                pullFromSheetsNow(silent = true)
            }
        }
    }

    private fun handleUnauthorized(msg: String?) {
        SheetsAuthManager.clearInMemoryToken()
        pollJob?.cancel()
        pushJob?.cancel()
        _syncState.update {
            it.copy(
                isAuthorized = false,
                phase = SyncPhase.AUTH_REQUIRED,
                lastError = msg ?: "Google authorization expired. Please reconnect."
            )
        }
    }

    private fun computeSummary(records: List<ProductionRecord>): ProductionSummary {
        val completed = records.filter { it.status.equals(ProductionOptions.STATUS_COMPLETED, true) }
        val wip = records.filter { it.status.equals(ProductionOptions.STATUS_WIP, true) }
        val issues = records.count { it.buildIssues.isNotBlank() }

        val byLocation = linkedMapOf<String, Int>()
        ProductionOptions.locations.forEach { byLocation[it] = 0 }
        records.forEach { r ->
            val key = r.location.ifBlank { "Unspecified" }
            byLocation[key] = (byLocation[key] ?: 0) + r.qty
        }

        val byOled = linkedMapOf<String, Int>()
        records.forEach { r ->
            val key = r.oledSpec.ifBlank { "Unspecified" }
            byOled[key] = (byOled[key] ?: 0) + r.qty
        }

        val bySensor = linkedMapOf<String, Int>()
        records.forEach { r ->
            val key = r.sensorSpec.ifBlank { "Unspecified" }
            bySensor[key] = (bySensor[key] ?: 0) + r.qty
        }

        val byBuilder = linkedMapOf<String, Int>()
        records.forEach { r ->
            val key = r.builtBy.ifBlank { "Unassigned" }
            byBuilder[key] = (byBuilder[key] ?: 0) + r.qty
        }

        val modelGroups = linkedMapOf<String, MutableList<ProductionRecord>>()
        val modelDisplayNames = mutableMapOf<String, String>()
        records.forEach { r ->
            val display = r.modelName.trim().ifBlank { "Unspecified" }
            val key = display.uppercase(Locale.US)
            if (key !in modelDisplayNames) {
                modelDisplayNames[key] = display
            }
            modelGroups.getOrPut(key) { mutableListOf() }.add(r)
        }

        val modelStats = modelGroups.map { (key, list) ->
            val totalUnits = list.sumOf { it.qty }
            val completedUnits = list
                .filter { it.status.equals(ProductionOptions.STATUS_COMPLETED, true) }
                .sumOf { it.qty }
            val wipUnits = list
                .filter { it.status.equals(ProductionOptions.STATUS_WIP, true) }
                .sumOf { it.qty }
            ModelBuildStat(
                modelName = modelDisplayNames[key] ?: key,
                totalUnits = totalUnits,
                completedUnits = completedUnits,
                wipUnits = wipUnits,
                orderCount = list.size
            )
        }.sortedWith(compareByDescending<ModelBuildStat> { it.totalUnits }.thenBy { it.modelName.uppercase(Locale.US) })

        val byModel = linkedMapOf<String, Int>()
        modelStats.forEach { stat ->
            byModel[stat.modelName] = stat.totalUnits
        }

        return ProductionSummary(
            totalRows = records.size,
            totalQty = records.sumOf { it.qty },
            completedRows = completed.size,
            completedQty = completed.sumOf { it.qty },
            wipRows = wip.size,
            wipQty = wip.sumOf { it.qty },
            issuesCount = issues,
            locationBreakdown = byLocation,
            oledBreakdown = byOled,
            sensorBreakdown = bySensor,
            builderBreakdown = byBuilder,
            modelBreakdown = byModel,
            modelStats = modelStats
        )
    }

    private companion object {
        const val POLL_INTERVAL_MS = 20_000L
    }

    class Factory(
        private val repository: ProductionRepository,
        private val sheetsPrefs: SheetsPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ProductionViewModel(repository, sheetsPrefs) as T
        }
    }
}
