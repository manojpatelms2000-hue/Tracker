package com.example

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppDatabase
import com.example.data.ProductionRecord
import com.example.data.ProductionRepository
import com.example.sheets.SheetsAuthManager
import com.example.sheets.SheetsAuthManager.findActivity
import com.example.sheets.SheetsPreferences
import com.example.sheets.SyncMode
import com.example.sheets.SyncPhase
import com.example.ui.AppTab
import com.example.ui.ProductionViewModel
import com.example.ui.components.SearchAndFilterBar
import com.example.ui.screens.GoogleSheetsSyncSheet
import com.example.ui.screens.RecordEditorSheet
import com.example.ui.screens.RecordsListScreen
import com.example.ui.screens.SheetGridScreen
import com.example.ui.screens.SummaryDashboardScreen
import com.example.ui.theme.LineSheetTheme
import com.example.ui.theme.LocalSheetColors
import com.example.ui.theme.SheetPills
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val database = AppDatabase.getInstance(applicationContext)
        val repository = ProductionRepository(database.productionDao())
        val sheetsPrefs = SheetsPreferences(applicationContext)

        setContent {
            LineSheetTheme {
                val viewModel: ProductionViewModel = viewModel(
                    factory = ProductionViewModel.Factory(repository, sheetsPrefs)
                )
                LineSheetApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LineSheetApp(viewModel: ProductionViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val sheetColors = LocalSheetColors.current

    var editingRecord by remember { mutableStateOf<ProductionRecord?>(null) }
    var showSyncSheet by remember { mutableStateOf(false) }

    // Pause/resume real-time polling with app lifecycle
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setForeground(true)
                Lifecycle.Event.ON_STOP -> viewModel.setForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        viewModel.setForeground(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.setForeground(false)
        }
    }

    // Back button returns to primary Sheet view from secondary tabs
    BackHandler(
        enabled = uiState.activeTab != AppTab.SHEET &&
            editingRecord == null &&
            !showSyncSheet
    ) {
        viewModel.setTab(AppTab.SHEET)
    }

    // Snackbar feedback
    LaunchedEffect(message) {
        message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    // Google Identity AuthorizationClient consent launcher
    val authorizationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK && activityResult.data != null) {
            try {
                val result = SheetsAuthManager.parseAuthorizationIntent(context, activityResult.data)
                val token = result?.accessToken
                if (!token.isNullOrBlank()) {
                    viewModel.onAuthorizationGranted(token)
                    if (syncState.spreadsheetId.isBlank()) {
                        showSyncSheet = true
                    }
                    viewModel.postMessage("Google Account connected")
                } else {
                    val msg = "Google did not return an access token. Please try again."
                    viewModel.onAuthorizationFailed(msg)
                    viewModel.postMessage(msg)
                }
            } catch (e: ApiException) {
                val msg = SheetsAuthManager.describeAuthError(e)
                viewModel.onAuthorizationFailed(msg)
                viewModel.postMessage(msg)
            } catch (e: Exception) {
                val msg = SheetsAuthManager.describeAuthError(e)
                viewModel.onAuthorizationFailed(msg)
                viewModel.postMessage(msg)
            }
        } else if (activityResult.resultCode == Activity.RESULT_CANCELED) {
            viewModel.setAuthorizing(false)
            viewModel.postMessage("Google Account connection canceled")
        } else {
            val msg = "Google authorization did not return a response."
            viewModel.onAuthorizationFailed(msg)
            viewModel.postMessage(msg)
        }
    }

    fun startGoogleSheetsAuth() {
        val activity = context.findActivity()
        if (activity == null) {
            val msg = "Unable to launch Google authorization without an Activity."
            viewModel.onAuthorizationFailed(msg)
            viewModel.postMessage(msg)
            return
        }
        if (!SheetsAuthManager.isPlayServicesAvailable(context)) {
            val msg = "Google Play Services is unavailable on this device. Use Fixed Sheet & Web App mode instead."
            viewModel.onAuthorizationFailed(msg)
            viewModel.postMessage(msg)
            return
        }
        viewModel.setAuthorizing(true)
        scope.launch {
            try {
                val result = SheetsAuthManager.authorize(activity)
                val pendingIntent = result.pendingIntent
                if (result.hasResolution() && pendingIntent != null) {
                    val req = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                    authorizationLauncher.launch(req)
                } else {
                    val token = result.accessToken
                    if (!token.isNullOrBlank()) {
                        viewModel.onAuthorizationGranted(token)
                        if (syncState.spreadsheetId.isBlank()) {
                            showSyncSheet = true
                        }
                        viewModel.postMessage("Google Account connected")
                    } else {
                        val msg = "No access token returned. Try again or use Fixed Sheet & Web App mode."
                        viewModel.onAuthorizationFailed(msg)
                        viewModel.postMessage(msg)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = SheetsAuthManager.describeAuthError(e)
                viewModel.onAuthorizationFailed(msg)
                viewModel.postMessage(msg)
            }
        }
    }

    fun openLinkedSheet() {
        val url = SheetsAuthManager.buildSafeSpreadsheetUrl(syncState.spreadsheetId)
        if (url == null) {
            viewModel.postMessage("Invalid spreadsheet link")
            return
        }
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            viewModel.postMessage("Unable to open Google Sheets link")
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 720.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GridOn,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Trials build tracker",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${uiState.summary.totalRows} orders • ${uiState.summary.totalQty} units",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        SyncTopBarPill(
                            phase = syncState.phase,
                            onClick = { showSyncSheet = true }
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                )
            },
            bottomBar = {
                if (!isExpanded) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = uiState.activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.setTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (uiState.activeTab != AppTab.DASHBOARD) {
                    FloatingActionButton(
                        onClick = { editingRecord = viewModel.createDraftRecord() },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .padding(bottom = if (uiState.activeTab == AppTab.SHEET) 36.dp else 0.dp)
                            .testTag("fab_add_row")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add new production row"
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.size(8.dp))
                        AppTab.entries.forEach { tab ->
                            val selected = uiState.activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.setTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight(),
                        color = sheetColors.gridLine
                    ) {}
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    if (uiState.activeTab != AppTab.DASHBOARD) {
                        SearchAndFilterBar(
                            searchQuery = uiState.searchQuery,
                            onSearchChange = viewModel::setSearchQuery,
                            statusFilter = uiState.statusFilter,
                            onStatusSelect = viewModel::toggleStatusFilter,
                            totalCount = uiState.summary.totalRows,
                            completedCount = uiState.summary.completedRows,
                            wipCount = uiState.summary.wipRows
                        )
                    }

                    AnimatedContent(
                        targetState = uiState.activeTab,
                        label = "tab_content",
                        modifier = Modifier.weight(1f)
                    ) { tab ->
                        when (tab) {
                            AppTab.SHEET -> {
                                SheetGridScreen(
                                    records = uiState.filteredRecords,
                                    totalRecordsCount = uiState.allRecords.size,
                                    selectedRecordId = uiState.selectedRecordId,
                                    knownModels = uiState.knownModels,
                                    knownBuilders = uiState.knownBuilders,
                                    syncPhase = syncState.phase,
                                    onOpenSync = { showSyncSheet = true },
                                    onSelectRecord = { viewModel.selectRecord(it.id) },
                                    onEditRecord = { editingRecord = it },
                                    onQuickUpdate = viewModel::quickUpdate,
                                    onAddRow = { editingRecord = viewModel.createDraftRecord() },
                                    onClearFilters = viewModel::clearFilters
                                )
                            }

                            AppTab.CARDS -> {
                                RecordsListScreen(
                                    records = uiState.filteredRecords,
                                    totalRecordsCount = uiState.allRecords.size,
                                    onEditRecord = { editingRecord = it },
                                    onDuplicateRecord = viewModel::duplicateRecord,
                                    onDeleteRecord = viewModel::deleteRecord,
                                    onQuickUpdate = viewModel::quickUpdate,
                                    onAddRow = { editingRecord = viewModel.createDraftRecord() },
                                    onClearFilters = viewModel::clearFilters
                                )
                            }

                            AppTab.DASHBOARD -> {
                                SummaryDashboardScreen(
                                    summary = uiState.summary,
                                    records = uiState.allRecords,
                                    syncState = syncState,
                                    onOpenSync = { showSyncSheet = true },
                                    onFilterByStatus = { status ->
                                        viewModel.clearFilters()
                                        viewModel.toggleStatusFilter(status)
                                        viewModel.setTab(AppTab.SHEET)
                                    },
                                    onFilterByModel = { model ->
                                        viewModel.clearFilters()
                                        viewModel.setSearchQuery(model)
                                        viewModel.setTab(AppTab.SHEET)
                                    },
                                    onEditRecord = { editingRecord = it },
                                    onToggleAutoSync = viewModel::toggleAutoSync,
                                    onToggleAutoImport = viewModel::toggleAutoImport,
                                    onSaveAndUpdate = {
                                        when {
                                            syncState.isReadyToSync -> viewModel.pushToSheetsNow(silent = false)
                                            syncState.syncMode == SyncMode.OAUTH && !syncState.isAuthorized -> startGoogleSheetsAuth()
                                            else -> showSyncSheet = true
                                        }
                                    },
                                    onImportNow = {
                                        when {
                                            syncState.isReadyToSync -> viewModel.pullFromSheetsNow(silent = false)
                                            syncState.syncMode == SyncMode.OAUTH && !syncState.isAuthorized -> startGoogleSheetsAuth()
                                            else -> showSyncSheet = true
                                        }
                                    },
                                    onOpenSheet = ::openLinkedSheet,
                                    onSwitchSyncMode = viewModel::switchSyncMode,
                                    onSaveWebAppConfig = viewModel::saveWebAppConfig,
                                    onConnectGoogle = ::startGoogleSheetsAuth,
                                    onCopyScriptSuccess = {
                                        viewModel.postMessage("Copied Apps Script code to clipboard")
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingRecord?.let { record ->
        RecordEditorSheet(
            initialRecord = record,
            knownModels = uiState.knownModels,
            knownBuilders = uiState.knownBuilders,
            onDismiss = { editingRecord = null },
            onSave = { updated ->
                viewModel.saveRecord(updated)
                editingRecord = null
            },
            onDelete = if (record.id != 0L) {
                { toDelete ->
                    viewModel.deleteRecord(toDelete)
                    editingRecord = null
                }
            } else null
        )
    }

    if (showSyncSheet) {
        GoogleSheetsSyncSheet(
            syncState = syncState,
            recordCount = uiState.allRecords.size,
            onDismiss = { showSyncSheet = false },
            onConnectGoogle = ::startGoogleSheetsAuth,
            onCreateNewSheet = viewModel::createAndLinkNewSheet,
            onLinkExistingSheet = viewModel::linkExistingSheet,
            onRefreshDriveFiles = viewModel::refreshDriveSpreadsheets,
            onToggleAutoSync = viewModel::toggleAutoSync,
            onToggleAutoImport = viewModel::toggleAutoImport,
            onSwitchMode = viewModel::switchSyncMode,
            onSaveWebAppConfig = viewModel::saveWebAppConfig,
            onCopyScriptSuccess = {
                viewModel.postMessage("Copied Apps Script code to clipboard")
            },
            onPushNow = { viewModel.pushToSheetsNow(silent = false) },
            onPullNow = { viewModel.pullFromSheetsNow(silent = false) },
            onOpenInSheets = ::openLinkedSheet,
            onDisconnect = { viewModel.disconnectSheet(context) }
        )
    }
}

@Composable
private fun SyncTopBarPill(
    phase: SyncPhase,
    onClick: () -> Unit
) {
    val (bg, fg, label) = when (phase) {
        SyncPhase.SYNCED, SyncPhase.LINKED_IDLE -> Triple(
            SheetPills.Completed.background,
            SheetPills.Completed.content,
            "Saved"
        )
        SyncPhase.SYNCING, SyncPhase.PENDING_PUSH -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            "Saving"
        )
        SyncPhase.AUTHORIZING -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            "Connecting"
        )
        SyncPhase.AUTH_REQUIRED -> Triple(
            SheetPills.Wip.background,
            SheetPills.Wip.content,
            "Reconnect"
        )
        SyncPhase.ERROR -> Triple(
            SheetPills.IssueTint.background,
            SheetPills.IssueTint.content,
            "Error"
        )
        SyncPhase.DISCONNECTED -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "Sync"
        )
    }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(onClick = onClick)
            .testTag("top_sync_pill")
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            when (phase) {
                SyncPhase.SYNCING, SyncPhase.AUTHORIZING -> CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 2.dp,
                    color = fg
                )
                SyncPhase.SYNCED, SyncPhase.LINKED_IDLE -> Icon(
                    Icons.Rounded.CloudDone,
                    contentDescription = "Synced with Google Sheets",
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
                SyncPhase.AUTH_REQUIRED -> Icon(
                    Icons.Rounded.WarningAmber,
                    contentDescription = "Reconnect Google Sheets",
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
                SyncPhase.PENDING_PUSH -> Icon(
                    Icons.Rounded.CloudSync,
                    contentDescription = "Sync pending",
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
                SyncPhase.ERROR -> Icon(
                    Icons.Rounded.CloudOff,
                    contentDescription = "Sync error",
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
                SyncPhase.DISCONNECTED -> Icon(
                    Icons.Rounded.CloudSync,
                    contentDescription = "Connect Google Sheets",
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = fg
            )
        }
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.SHEET -> if (selected) Icons.Rounded.GridOn else Icons.Outlined.GridOn
    AppTab.CARDS -> if (selected) Icons.Rounded.ViewAgenda else Icons.Outlined.ViewAgenda
    AppTab.DASHBOARD -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
}
