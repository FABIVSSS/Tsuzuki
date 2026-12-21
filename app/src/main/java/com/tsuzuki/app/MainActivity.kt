package com.tsuzuki.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.tsuzuki.app.data.MangaEntry
import com.tsuzuki.app.ui.components.BingeReadingSheet
import com.tsuzuki.app.ui.components.CompletionCelebrationOverlay
import com.tsuzuki.app.ui.screens.*
import com.tsuzuki.app.ui.theme.TsuzukiTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

enum class AppTab(val label: String, val icon: ImageVector) {
    TO_READ("In lettura", Icons.AutoMirrored.Rounded.MenuBook),
    EXPLORE("Esplora", Icons.Rounded.Explore),
    HISTORY("Cronologia", Icons.Rounded.Schedule),
    LIBRARY("Libreria", Icons.Rounded.Layers),
    SETTINGS("Impostazioni", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        intent?.data?.let { vm.handleOAuthRedirect(it) }

        setContent {
            val persisted by vm.state.collectAsState()
            val exploreResults by vm.exploreResults.collectAsState()
            val isExploreLoading by vm.isExploreLoading.collectAsState()
            val exploreFilterState by vm.exploreFilterState.collectAsState()
            val availableTags by vm.availableTags.collectAsState()
            val exploreQuery by vm.exploreQuery.collectAsState()
            val libraryFilterState by vm.libraryFilterState.collectAsState()
            val isSyncing by vm.isSyncing.collectAsState()
            val isRefreshingChapters by vm.isRefreshingChapters.collectAsState()
            val chapterRefreshStatus by vm.chapterRefreshStatus.collectAsState()
            val availableUpdate by vm.availableUpdate.collectAsState()
            val isCheckingUpdate by vm.isCheckingUpdate.collectAsState()
            val updateDownloadProgress by vm.updateDownloadProgress.collectAsState()
            val celebrationManga by vm.celebrationManga.collectAsState()

            var currentTab by remember { mutableStateOf(AppTab.TO_READ) }
            var detailManga by remember { mutableStateOf<MangaEntry?>(null) }
            var bingeTarget by remember { mutableStateOf<MangaEntry?>(null) }

            val toReadListState = rememberLazyListState()
            val exploreListState = rememberLazyListState()
            val historyListState = rememberLazyListState()
            val libraryTitlesListState = rememberLazyListState()
            val libraryCollectionsListState = rememberLazyListState()
            val libraryCollectionDetailListState = rememberLazyListState()
            val settingsListState = rememberLazyListState()
            val uiScope = rememberCoroutineScope()

            var lastOpenedCollectionId by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(libraryFilterState.openCollectionId) {
                val cur = libraryFilterState.openCollectionId
                if (cur != null && cur != lastOpenedCollectionId) {
                    libraryCollectionDetailListState.scrollToItem(0)
                }
                lastOpenedCollectionId = cur
            }

            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(Unit) {
                vm.feedback.collectLatest { fb ->
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val dismissJob = launch {
                        delay(2000L)
                        snackbarHostState.currentSnackbarData?.dismiss()
                    }
                    try {
                        val res = snackbarHostState.showSnackbar(
                            message = fb.message,
                            actionLabel = if (fb.undoMangaId != null) "Annulla" else null,
                            duration = SnackbarDuration.Indefinite
                        )
                        if (res == SnackbarResult.ActionPerformed && fb.undoMangaId != null && fb.undoPreviousProgress != null) {
                            vm.undoProgress(fb.undoMangaId, fb.undoPreviousProgress)
                        }
                    } finally {
                        dismissJob.cancel()
                    }
                }
            }

            // Keep detailManga in sync with live library changes
            val activeDetail = detailManga?.let { sel ->
                persisted.library.find { it.id == sel.id } ?: sel
            }

            // Enrich non-library detail preview with MangaUpdates chapters/status
            LaunchedEffect(detailManga?.id, persisted.library.size) {
                val sel = detailManga ?: return@LaunchedEffect
                val inLib = persisted.library.any { it.id == sel.id }
                if (!inLib && sel.externalChapters == null && sel.externalPublicationStatus == null) {
                    val info = vm.fetchPreviewChapters(sel)
                    if (info != null && detailManga?.id == sel.id) {
                        detailManga = sel.copy(
                            mangaUpdatesId = info.seriesId,
                            externalChapters = info.latestChapters ?: sel.externalChapters,
                            externalPublicationStatus = info.publicationStatus
                        )
                    }
                }
            }

            BackHandler(enabled = activeDetail != null || (currentTab == AppTab.LIBRARY && libraryFilterState.openCollectionId != null)) {
                if (activeDetail != null) {
                    detailManga = null
                } else if (currentTab == AppTab.LIBRARY && libraryFilterState.openCollectionId != null) {
                    vm.setLibraryFilterState(libraryFilterState.copy(openCollectionId = null))
                }
            }

            TsuzukiTheme(
                themeMode = persisted.themeMode,
                themeAccent = persisted.themeAccent,
                themeBackground = persisted.themeBackground
            ) {
                if (activeDetail != null) {
                    val inLib = persisted.library.any { it.id == activeDetail.id }
                    MangaDetailScreen(
                        manga = activeDetail,
                        inLibrary = inLib,
                        isRefreshingChapters = isRefreshingChapters,
                        collections = persisted.collections,
                        snackbarHostState = snackbarHostState,
                        onBack = { detailManga = null },
                        onAddToLibrary = { st -> vm.addToLibrary(activeDetail, st) },
                        onUpdate = { updated -> vm.updateMangaEntry(updated) },
                        onRefreshChapters = { silent -> vm.refreshSingleMangaChapters(activeDetail, silent = silent) },
                        onToggleCollection = { colId -> vm.toggleMangaInCollection(colId, activeDetail.id) },
                        onCreateCollection = { name, desc, iconKey, colorKey ->
                            vm.createCollection(name, desc, iconKey, colorKey, initialMangaId = activeDetail.id)
                        },
                        onOpenBinge = { bingeTarget = activeDetail },
                        onRemove = {
                            vm.removeFromLibrary(activeDetail)
                            detailManga = null
                        }
                    )
                } else {
                    Scaffold(
                        snackbarHost = {
                            SnackbarHost(snackbarHostState) { data ->
                                Snackbar(
                                    snackbarData = data,
                                    shape = RoundedCornerShape(16.dp),
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    actionColor = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        bottomBar = {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                AppTab.entries.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentTab == tab,
                                        onClick = {
                                            if (currentTab == tab) {
                                                uiScope.launch {
                                                    when (tab) {
                                                        AppTab.TO_READ -> toReadListState.animateScrollToItem(0)
                                                        AppTab.EXPLORE -> exploreListState.animateScrollToItem(0)
                                                        AppTab.HISTORY -> historyListState.animateScrollToItem(0)
                                                        AppTab.LIBRARY -> {
                                                            when {
                                                                libraryFilterState.openCollectionId != null ->
                                                                    libraryCollectionDetailListState.animateScrollToItem(0)
                                                                libraryFilterState.showCollections ->
                                                                    libraryCollectionsListState.animateScrollToItem(0)
                                                                else -> libraryTitlesListState.animateScrollToItem(0)
                                                            }
                                                        }
                                                        AppTab.SETTINGS -> settingsListState.animateScrollToItem(0)
                                                    }
                                                }
                                            } else {
                                                currentTab = tab
                                            }
                                        },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label, maxLines = 1) },
                                        alwaysShowLabel = false
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = innerPadding.calculateBottomPadding())
                        ) {
                            when (currentTab) {
                                AppTab.TO_READ -> ToReadScreen(
                                    library = persisted.library,
                                    logs = persisted.logs,
                                    listState = toReadListState,
                                    onIncrementOne = { vm.incrementOneChapter(it) },
                                    onOpenBinge = { bingeTarget = it },
                                    onOpenDetail = { detailManga = it },
                                    onOpenStats = { currentTab = AppTab.HISTORY },
                                    onOpenExplore = { currentTab = AppTab.EXPLORE },
                                    onOpenAniList = { currentTab = AppTab.SETTINGS }
                                )

                                AppTab.EXPLORE -> ExploreScreen(
                                    results = exploreResults,
                                    libraryIds = persisted.library.map { it.id }.toSet(),
                                    isLoading = isExploreLoading,
                                    query = exploreQuery,
                                    filterState = exploreFilterState,
                                    availableTags = availableTags,
                                    hideNovels = persisted.hideNovels,
                                    listState = exploreListState,
                                    onQueryChange = { vm.setExploreQuery(it) },
                                    onFilterStateChange = { vm.setExploreFilterState(it) },
                                    onResetFilters = { vm.resetExploreFilters() },
                                    onLoadTags = { vm.ensureTagsLoaded() },
                                    onToggleHideNovels = { vm.setHideNovels(!persisted.hideNovels) },
                                    onAdd = { item, status -> vm.addToLibrary(item, status) },
                                    onOpenDetail = { detailManga = it }
                                )

                                AppTab.HISTORY -> HistoryStatsScreen(
                                    library = persisted.library,
                                    logs = persisted.logs,
                                    listState = historyListState,
                                    onOpenDetail = { detailManga = it }
                                )

                                AppTab.LIBRARY -> LibraryScreen(
                                    library = persisted.library,
                                    collections = persisted.collections,
                                    account = persisted.account,
                                    filterState = libraryFilterState,
                                    onFilterStateChange = { vm.setLibraryFilterState(it) },
                                    hideNovels = persisted.hideNovels,
                                    onToggleHideNovels = { vm.setHideNovels(!persisted.hideNovels) },
                                    titlesListState = libraryTitlesListState,
                                    collectionsListState = libraryCollectionsListState,
                                    collectionDetailListState = libraryCollectionDetailListState,
                                    onOpenDetail = { detailManga = it },
                                    onOpenBinge = { bingeTarget = it },
                                    onOpenSettings = { currentTab = AppTab.SETTINGS },
                                    onCreateCollection = { name, desc, iconKey, colorKey ->
                                        vm.createCollection(name, desc, iconKey, colorKey)
                                    },
                                    onUpdateCollection = { id, name, desc, iconKey, colorKey ->
                                        vm.updateCollection(id, name, desc, iconKey, colorKey)
                                    },
                                    onDeleteCollection = { id -> vm.deleteCollection(id) },
                                    onToggleMangaInCollection = { colId, mangaId ->
                                        vm.toggleMangaInCollection(colId, mangaId)
                                    },
                                    onSetCollectionMangaIds = { colId, ids ->
                                        vm.setCollectionMangaIds(colId, ids)
                                    }
                                )

                                AppTab.SETTINGS -> SettingsScreen(
                                    account = persisted.account,
                                    themeMode = persisted.themeMode,
                                    themeAccent = persisted.themeAccent,
                                    themeBackground = persisted.themeBackground,
                                    isSyncing = isSyncing,
                                    isRefreshingChapters = isRefreshingChapters,
                                    chapterRefreshStatus = chapterRefreshStatus,
                                    autoRefreshFrequency = persisted.autoRefreshFrequency,
                                    lastWeeklyRefreshAt = persisted.lastWeeklyRefreshAt,
                                    notificationsEnabled = persisted.notificationsEnabled,
                                    isCheckingUpdate = isCheckingUpdate,
                                    currentVersion = BuildConfig.VERSION_NAME,
                                    listState = settingsListState,
                                    onImportUsername = { vm.importByUsername(it) },
                                    onConnectToken = { vm.connectWithToken(it) },
                                    onSaveClientId = { vm.saveOAuthClientId(it) },
                                    onSyncNow = { vm.syncNow() },
                                    onRefreshChapters = { vm.refreshAllReadingChapters(force = false) },
                                    onAutoRefreshFrequencyChange = { vm.setAutoRefreshFrequency(it) },
                                    onNotificationsEnabledChange = { vm.setNotificationsEnabled(it) },
                                    onDisconnect = { vm.disconnectAniList() },
                                    onThemeModeChange = { vm.setThemeMode(it) },
                                    onThemeAccentChange = { vm.setThemeAccent(it) },
                                    onThemeBackgroundChange = { vm.setThemeBackground(it) },
                                    onExportBackup = { vm.exportBackup(it) },
                                    onImportBackup = { vm.importBackup(it) },
                                    onCheckUpdate = { vm.checkForUpdates(silent = false) }
                                )
                            }
                        }
                    }
                }

                // Binge Reading Sheet (100% Free!)
                bingeTarget?.let { target ->
                    val latest = persisted.library.find { it.id == target.id } ?: target
                    BingeReadingSheet(
                        manga = latest,
                        onDismiss = { bingeTarget = null },
                        onConfirm = { newChapter ->
                            vm.setBingeProgress(latest, newChapter)
                            bingeTarget = null
                        }
                    )
                }

                // Completion Celebration Overlay
                celebrationManga?.let { completed ->
                    CompletionCelebrationOverlay(
                        manga = completed,
                        onDismiss = { vm.dismissCelebration() }
                    )
                }

                // GitHub Auto-Update Dialog
                availableUpdate?.let { release ->
                    AlertDialog(
                        onDismissRequest = {
                            if (updateDownloadProgress == null) vm.dismissUpdateDialog()
                        },
                        icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
                        title = { Text("Aggiornamento ${release.versionTag}") },
                        text = {
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            ) {
                                Text(
                                    if (release.notes.isNotBlank()) release.notes
                                    else "È disponibile una nuova versione di Tsuzuki su GitHub."
                                )
                                updateDownloadProgress?.let { progress ->
                                    Spacer(Modifier.height(14.dp))
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "Download in corso: ${(progress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = { vm.downloadAndInstallUpdate(release) },
                                enabled = updateDownloadProgress == null
                            ) {
                                Text(if (updateDownloadProgress == null) "Scarica e installa" else "Download...")
                            }
                        },
                        dismissButton = {
                            if (updateDownloadProgress == null) {
                                TextButton(onClick = { vm.dismissUpdateDialog() }) {
                                    Text("Più tardi")
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.data?.let { vm.handleOAuthRedirect(it) }
    }
}
