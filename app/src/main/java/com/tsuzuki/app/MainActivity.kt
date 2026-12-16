package com.tsuzuki.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.tsuzuki.app.data.MangaEntry
import com.tsuzuki.app.ui.components.AniListProfileSheet
import com.tsuzuki.app.ui.components.BingeReadingSheet
import com.tsuzuki.app.ui.screens.*
import com.tsuzuki.app.ui.theme.TsuzukiTheme

enum class AppTab(val label: String, val icon: ImageVector) {
    TO_READ("Da Leggere", Icons.Rounded.MenuBook),
    EXPLORE("Esplora", Icons.Rounded.Explore),
    HISTORY("Cronologia", Icons.Rounded.Schedule),
    LIBRARY("Libreria", Icons.Rounded.Layers)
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
            val exploreFilter by vm.exploreFilter.collectAsState()
            val exploreGenre by vm.exploreGenre.collectAsState()
            val exploreQuery by vm.exploreQuery.collectAsState()
            val isSyncing by vm.isSyncing.collectAsState()
            val isRefreshingChapters by vm.isRefreshingChapters.collectAsState()
            val chapterRefreshStatus by vm.chapterRefreshStatus.collectAsState()
            val availableUpdate by vm.availableUpdate.collectAsState()
            val isCheckingUpdate by vm.isCheckingUpdate.collectAsState()
            val updateDownloadProgress by vm.updateDownloadProgress.collectAsState()

            var currentTab by remember { mutableStateOf(AppTab.TO_READ) }
            var detailManga by remember { mutableStateOf<MangaEntry?>(null) }
            var bingeTarget by remember { mutableStateOf<MangaEntry?>(null) }
            var showAniListSheet by remember { mutableStateOf(false) }

            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(Unit) {
                vm.feedback.collect { fb ->
                    val res = snackbarHostState.showSnackbar(
                        message = fb.message,
                        actionLabel = if (fb.undoMangaId != null) "Annulla" else null,
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed && fb.undoMangaId != null && fb.undoPreviousProgress != null) {
                        vm.undoProgress(fb.undoMangaId, fb.undoPreviousProgress)
                    }
                }
            }

            // Keep detailManga in sync with live library changes
            val activeDetail = detailManga?.let { sel ->
                persisted.library.find { it.id == sel.id } ?: sel
            }

            TsuzukiTheme(themeMode = persisted.themeMode) {
                if (activeDetail != null) {
                    val inLib = persisted.library.any { it.id == activeDetail.id }
                    MangaDetailScreen(
                        manga = activeDetail,
                        inLibrary = inLib,
                        isRefreshingChapters = isRefreshingChapters,
                        onBack = { detailManga = null },
                        onAddToLibrary = { st -> vm.addToLibrary(activeDetail, st) },
                        onUpdate = { updated -> vm.updateMangaEntry(updated) },
                        onRefreshChapters = { silent -> vm.refreshSingleMangaChapters(activeDetail, silent = silent) },
                        onOpenBinge = { bingeTarget = activeDetail },
                        onRemove = {
                            vm.removeFromLibrary(activeDetail)
                            detailManga = null
                        }
                    )
                } else {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                AppTab.entries.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) },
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
                                    onIncrementOne = { vm.incrementOneChapter(it) },
                                    onOpenBinge = { bingeTarget = it },
                                    onOpenDetail = { detailManga = it },
                                    onOpenStats = { currentTab = AppTab.HISTORY },
                                    onOpenExplore = { currentTab = AppTab.EXPLORE },
                                    onOpenAniList = { showAniListSheet = true }
                                )

                                AppTab.EXPLORE -> ExploreScreen(
                                    results = exploreResults,
                                    libraryIds = persisted.library.map { it.id }.toSet(),
                                    isLoading = isExploreLoading,
                                    query = exploreQuery,
                                    activeFilter = exploreFilter,
                                    activeGenre = exploreGenre,
                                    onQueryChange = { vm.setExploreQuery(it) },
                                    onFilterChange = { vm.setExploreFilter(it) },
                                    onGenreToggle = { vm.setExploreGenre(it) },
                                    onAdd = { item, status -> vm.addToLibrary(item, status) },
                                    onOpenDetail = { detailManga = it }
                                )

                                AppTab.HISTORY -> HistoryStatsScreen(
                                    library = persisted.library,
                                    logs = persisted.logs
                                )

                                AppTab.LIBRARY -> LibraryScreen(
                                    library = persisted.library,
                                    account = persisted.account,
                                    onOpenDetail = { detailManga = it },
                                    onOpenBinge = { bingeTarget = it },
                                    onOpenAniList = { showAniListSheet = true }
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

                // AniList Connection, Theme & Updates Sheet
                if (showAniListSheet) {
                    AniListProfileSheet(
                        account = persisted.account,
                        themeMode = persisted.themeMode,
                        isSyncing = isSyncing,
                        isRefreshingChapters = isRefreshingChapters,
                        chapterRefreshStatus = chapterRefreshStatus,
                        weeklyAutoRefreshEnabled = persisted.weeklyAutoRefreshEnabled,
                        lastWeeklyRefreshAt = persisted.lastWeeklyRefreshAt,
                        isCheckingUpdate = isCheckingUpdate,
                        currentVersion = BuildConfig.VERSION_NAME,
                        onDismiss = { showAniListSheet = false },
                        onImportUsername = { vm.importByUsername(it) },
                        onConnectToken = { vm.connectWithToken(it) },
                        onSaveClientId = { vm.saveOAuthClientId(it) },
                        onSyncNow = { vm.syncNow() },
                        onRefreshChapters = { vm.refreshAllReadingChapters(force = false) },
                        onToggleWeeklyAutoRefresh = { vm.setWeeklyAutoRefresh(it) },
                        onDisconnect = { vm.disconnectAniList() },
                        onThemeChange = { vm.setThemeMode(it) },
                        onCheckUpdate = { vm.checkForUpdates(silent = false) }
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
