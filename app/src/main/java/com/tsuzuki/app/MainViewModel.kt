package com.tsuzuki.app

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tsuzuki.app.data.*
import com.tsuzuki.app.ui.screens.LibraryFilterState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ExploreSort(val label: String, val apiValue: String) {
    TRENDING("In tendenza", "TRENDING_DESC"),
    POPULARITY("Più popolari", "POPULARITY_DESC"),
    SCORE("Voto più alto", "SCORE_DESC"),
    FAVOURITES("Più preferiti", "FAVOURITES_DESC"),
    NEWEST("Più recenti", "START_DATE_DESC"),
    UPDATED("Aggiornati", "UPDATED_AT_DESC")
}

enum class ExploreStatus(val label: String, val apiValue: String) {
    RELEASING("In corso", "RELEASING"),
    FINISHED("Completato", "FINISHED"),
    HIATUS("In pausa", "HIATUS"),
    CANCELLED("Cancellato", "CANCELLED"),
    NOT_YET_RELEASED("In arrivo", "NOT_YET_RELEASED")
}

data class ExploreFilterState(
    val includedOrigins: Set<MangaOrigin> = emptySet(),
    val excludedOrigins: Set<MangaOrigin> = emptySet(),
    val sort: ExploreSort = ExploreSort.TRENDING,
    val includedGenres: Set<String> = emptySet(),
    val excludedGenres: Set<String> = emptySet(),
    val includedTags: Set<String> = emptySet(),
    val excludedTags: Set<String> = emptySet(),
    val includedStatuses: Set<ExploreStatus> = emptySet(),
    val excludedStatuses: Set<ExploreStatus> = emptySet(),
    val hideInLibrary: Boolean = false
) {
    val activeCount: Int
        get() = includedOrigins.size +
            excludedOrigins.size +
            (if (sort != ExploreSort.TRENDING) 1 else 0) +
            includedGenres.size +
            excludedGenres.size +
            includedTags.size +
            excludedTags.size +
            includedStatuses.size +
            excludedStatuses.size +
            (if (hideInLibrary) 1 else 0)
}

data class UiFeedback(
    val message: String,
    val undoMangaId: Int? = null,
    val undoPreviousProgress: Int? = null
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = MangaRepository.getInstance(app.applicationContext)
    private val api = AniListApi()
    private val muApi = MangaUpdatesApi()
    private val updater = GitHubUpdater()

    val state: StateFlow<PersistedState> = repo.state

    private val _availableUpdate = MutableStateFlow<ReleaseInfo?>(null)
    val availableUpdate: StateFlow<ReleaseInfo?> = _availableUpdate.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _updateDownloadProgress = MutableStateFlow<Float?>(null)
    val updateDownloadProgress: StateFlow<Float?> = _updateDownloadProgress.asStateFlow()

    private val _exploreResults = MutableStateFlow<List<MangaEntry>>(emptyList())
    val exploreResults: StateFlow<List<MangaEntry>> = _exploreResults.asStateFlow()

    private val _isExploreLoading = MutableStateFlow(false)
    val isExploreLoading: StateFlow<Boolean> = _isExploreLoading.asStateFlow()

    private val _exploreFilterState = MutableStateFlow(ExploreFilterState())
    val exploreFilterState: StateFlow<ExploreFilterState> = _exploreFilterState.asStateFlow()

    private val _availableTags = MutableStateFlow<List<String>>(emptyList())
    val availableTags: StateFlow<List<String>> = _availableTags.asStateFlow()

    private val _exploreQuery = MutableStateFlow("")
    val exploreQuery: StateFlow<String> = _exploreQuery.asStateFlow()

    private val _libraryFilterState = MutableStateFlow(LibraryFilterState())
    val libraryFilterState: StateFlow<LibraryFilterState> = _libraryFilterState.asStateFlow()

    fun setLibraryFilterState(next: LibraryFilterState) {
        _libraryFilterState.value = next
    }

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isRefreshingChapters = MutableStateFlow(false)
    val isRefreshingChapters: StateFlow<Boolean> = _isRefreshingChapters.asStateFlow()

    private val _chapterRefreshStatus = MutableStateFlow<String?>(null)
    val chapterRefreshStatus: StateFlow<String?> = _chapterRefreshStatus.asStateFlow()

    private var chapterRefreshJob: Job? = null

    private val _feedback = MutableSharedFlow<UiFeedback>(extraBufferCapacity = 4)
    val feedback: SharedFlow<UiFeedback> = _feedback.asSharedFlow()

    private val _celebrationManga = MutableStateFlow<MangaEntry?>(null)
    val celebrationManga: StateFlow<MangaEntry?> = _celebrationManga.asStateFlow()

    fun dismissCelebration() {
        _celebrationManga.value = null
    }

    private var searchJob: Job? = null

    init {
        migrateInvalidCompletedEntries()
        loadExplore()
        ensureTagsLoaded()
        checkForUpdates(silent = true)
        setupWeeklyChapterRefresh()
    }

    private fun migrateInvalidCompletedEntries() {
        viewModelScope.launch {
            val invalid = state.value.library.filter {
                it.status == ReadingStatus.COMPLETED && !it.isPublicationEnded
            }
            if (invalid.isEmpty()) return@launch
            val updatedItems = mutableListOf<MangaEntry>()
            repo.updateState { current ->
                current.copy(
                    library = current.library.map { item ->
                        if (item.status == ReadingStatus.COMPLETED && !item.isPublicationEnded) {
                            item.copy(status = ReadingStatus.READING).also { updatedItems.add(it) }
                        } else {
                            item
                        }
                    }
                )
            }
            updatedItems.forEach { syncEntryToAniList(it) }
        }
    }

    fun ensureTagsLoaded() {
        if (_availableTags.value.isNotEmpty()) return
        viewModelScope.launch {
            runCatching { api.fetchMediaTags() }
                .onSuccess { if (it.isNotEmpty()) _availableTags.value = it }
        }
    }

    private fun setupWeeklyChapterRefresh() {
        val st = state.value
        val freq = if (!st.weeklyAutoRefreshEnabled) AutoRefreshFrequency.OFF else st.autoRefreshFrequency
        ChapterRefreshWorker.schedule(getApplication(), freq)
        val hasMissingInitial = st.lastWeeklyRefreshAt <= 0L && st.library.any {
            it.effectiveTotalChapters == null && it.customTotalChapters == null && it.status != ReadingStatus.DROPPED
        }
        if (ChapterRefreshWorker.shouldRunCatchUpNow(st.lastWeeklyRefreshAt, freq) || hasMissingInitial) {
            refreshAllReadingChapters(force = false, silent = true)
        }
    }

    fun setAutoRefreshFrequency(frequency: AutoRefreshFrequency) {
        viewModelScope.launch {
            repo.setAutoRefreshFrequency(frequency)
            ChapterRefreshWorker.schedule(getApplication(), frequency)
            val msg = if (frequency == AutoRefreshFrequency.OFF) {
                "Aggiornamento automatico disattivato"
            } else {
                "Aggiornamento automatico impostato: ${frequency.label.lowercase()}"
            }
            _feedback.tryEmit(UiFeedback(msg))
        }
    }

    fun checkForUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            try {
                val release = updater.checkForUpdate(BuildConfig.VERSION_NAME)
                _availableUpdate.value = release
                if (release == null && !silent) {
                    _feedback.tryEmit(UiFeedback("Tsuzuki v${BuildConfig.VERSION_NAME} è già aggiornata"))
                }
            } catch (e: Exception) {
                if (!silent) {
                    _feedback.tryEmit(UiFeedback("Errore controllo aggiornamenti: ${e.message}"))
                }
            } finally {
                _isCheckingUpdate.value = false
            }
        }
    }

    fun dismissUpdateDialog() {
        _availableUpdate.value = null
    }

    fun downloadAndInstallUpdate(release: ReleaseInfo) {
        viewModelScope.launch {
            _updateDownloadProgress.value = 0f
            try {
                val apkFile = updater.downloadApk(
                    context = getApplication(),
                    release = release,
                    onProgress = { p -> _updateDownloadProgress.value = p }
                )
                _updateDownloadProgress.value = null
                _availableUpdate.value = null
                updater.launchInstaller(getApplication(), apkFile)
            } catch (e: Exception) {
                _updateDownloadProgress.value = null
                _feedback.tryEmit(UiFeedback("Errore download aggiornamento: ${e.message}"))
            }
        }
    }

    fun setExploreFilterState(next: ExploreFilterState) {
        val prev = _exploreFilterState.value
        _exploreFilterState.value = next
        val needsReload = prev.includedOrigins != next.includedOrigins ||
            prev.excludedOrigins != next.excludedOrigins ||
            prev.sort != next.sort ||
            prev.includedGenres != next.includedGenres ||
            prev.excludedGenres != next.excludedGenres ||
            prev.includedTags != next.includedTags ||
            prev.excludedTags != next.excludedTags ||
            prev.includedStatuses != next.includedStatuses ||
            prev.excludedStatuses != next.excludedStatuses
        if (needsReload) {
            loadExplore()
        }
    }

    fun resetExploreFilters() {
        setExploreFilterState(ExploreFilterState())
    }

    fun setExploreQuery(query: String) {
        _exploreQuery.value = query
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(350)
            loadExplore()
        }
    }

    fun loadExplore() {
        viewModelScope.launch {
            _isExploreLoading.value = true
            try {
                val f = _exploreFilterState.value
                val q = _exploreQuery.value.trim().takeIf { it.isNotBlank() }
                val formats = if (state.value.hideNovels) listOf("MANGA", "ONE_SHOT") else emptyList()
                val includedGenres = f.includedGenres.toList()
                val excludedGenres = f.excludedGenres.toList()
                val includedTags = f.includedTags.toList()
                val excludedTags = f.excludedTags.toList()
                val statuses = f.includedStatuses.map { it.apiValue }
                val excludedStatuses = f.excludedStatuses.map { it.apiValue }
                val singleCountry = if (f.includedOrigins.size == 1 && f.excludedOrigins.isEmpty()) {
                    when (f.includedOrigins.first()) {
                        MangaOrigin.MANGA -> "JP"
                        MangaOrigin.MANHWA -> "KR"
                        MangaOrigin.MANHUA -> "CN"
                        MangaOrigin.OTHER -> null
                    }
                } else null
                val needsClientOriginFilter = singleCountry == null &&
                    (f.includedOrigins.isNotEmpty() || f.excludedOrigins.isNotEmpty())
                val perPage = if (needsClientOriginFilter) 50 else 30
                fun matchesOrigin(origin: MangaOrigin): Boolean {
                    val okInc = f.includedOrigins.isEmpty() || origin in f.includedOrigins
                    val okExc = origin !in f.excludedOrigins
                    return okInc && okExc
                }
                val res = if (q != null) {
                    val sortKey = if (f.sort == ExploreSort.TRENDING) "SEARCH_MATCH" else f.sort.apiValue
                    coroutineScope {
                        val alDeferred = async {
                            runCatching {
                                api.searchManga(
                                    search = q,
                                    countryOfOrigin = singleCountry,
                                    includedGenres = includedGenres,
                                    excludedGenres = excludedGenres,
                                    includedTags = includedTags,
                                    excludedTags = excludedTags,
                                    statuses = statuses,
                                    excludedStatuses = excludedStatuses,
                                    formats = formats,
                                    sort = sortKey,
                                    perPage = perPage
                                )
                            }.getOrDefault(emptyList())
                        }
                        val muDeferred = async {
                            runCatching {
                                muApi.searchSeries(query = q, perPage = 12)
                            }.getOrDefault(emptyList())
                        }
                        val alList = alDeferred.await().filter { matchesOrigin(it.origin) }
                        val muList = muDeferred.await()
                        val alNormTitles = alList.map { MangaUpdatesApi.normalizeTitle(it.title) }.toSet()
                        val extraFromMu = if (f.includedTags.isNotEmpty()) emptyList() else muList.filter { mu ->
                            val norm = MangaUpdatesApi.normalizeTitle(mu.title)
                            val matchTitle = norm.isNotBlank() && !alNormTitles.contains(norm)
                            val matchCountry = matchesOrigin(mu.origin)
                            val muGenresLower = mu.genres.map { it.lowercase() }.toSet()
                            val matchIncGenres = f.includedGenres.all { it.lowercase() in muGenresLower }
                            val matchExcGenres = f.excludedGenres.none { it.lowercase() in muGenresLower }
                            val matchStatus = (f.includedStatuses.isEmpty() ||
                                f.includedStatuses.any { it.apiValue.equals(mu.effectivePublicationStatus, ignoreCase = true) }) &&
                                f.excludedStatuses.none { it.apiValue.equals(mu.effectivePublicationStatus, ignoreCase = true) }
                            matchTitle && matchCountry && matchIncGenres && matchExcGenres && matchStatus
                        }
                        alList + extraFromMu
                    }
                } else {
                    api.searchManga(
                        search = null,
                        countryOfOrigin = singleCountry,
                        includedGenres = includedGenres,
                        excludedGenres = excludedGenres,
                        includedTags = includedTags,
                        excludedTags = excludedTags,
                        statuses = statuses,
                        excludedStatuses = excludedStatuses,
                        formats = formats,
                        sort = f.sort.apiValue,
                        perPage = perPage
                    ).filter { matchesOrigin(it.origin) }
                }
                _exploreResults.value = res
            } catch (e: Exception) {
                _feedback.tryEmit(UiFeedback("Errore caricamento Esplora: ${e.message}"))
            } finally {
                _isExploreLoading.value = false
            }
        }
    }

    fun addToLibrary(entry: MangaEntry, status: ReadingStatus = ReadingStatus.PLANNING) {
        viewModelScope.launch {
            val saved = entry.copy(status = status, updatedAt = System.currentTimeMillis())
            repo.upsertManga(saved)
            val sourceTag = if (saved.isAniListBacked) "" else " · locale"
            _feedback.tryEmit(UiFeedback("Aggiunto \"${entry.title}\" (${status.label}$sourceTag)"))
            syncEntryToAniList(saved)
            if (saved.effectiveTotalChapters == null || saved.mangaUpdatesId != null) {
                refreshSingleMangaChapters(saved, silent = true)
            }
        }
    }

    fun refreshSingleMangaChapters(manga: MangaEntry, silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _isRefreshingChapters.value = true
            try {
                val info = muApi.findLatestChaptersFor(
                    title = manga.title,
                    romajiTitle = manga.romajiTitle,
                    nativeTitle = manga.nativeTitle,
                    expectedOrigin = manga.origin,
                    isNovel = manga.mediaFormat.equals("NOVEL", ignoreCase = true),
                    knownMuId = manga.mangaUpdatesId,
                    reSearchIfMissing = !silent || manga.externalChapters == null
                )
                if (info != null) {
                    repo.updateExternalChapters(manga.id, info.seriesId, info.latestChapters, info.publicationStatus)
                    if (!silent) {
                        val msg = if (info.latestChapters != null) {
                            "${manga.title}: trovati ${info.latestChapters} capitoli su MangaUpdates"
                        } else {
                            "Collegato a MangaUpdates, ma nessun numero di capitoli disponibile"
                        }
                        _feedback.tryEmit(UiFeedback(msg))
                    }
                } else if (!silent) {
                    _feedback.tryEmit(UiFeedback("Titolo non trovato su MangaUpdates"))
                }
            } catch (e: Exception) {
                if (!silent) {
                    _feedback.tryEmit(UiFeedback("Errore MangaUpdates: ${e.message}"))
                }
            } finally {
                if (!silent) _isRefreshingChapters.value = false
            }
        }
    }

    suspend fun fetchPreviewChapters(manga: MangaEntry): MangaUpdatesChapterInfo? {
        return runCatching {
            muApi.findLatestChaptersFor(
                title = manga.title,
                romajiTitle = manga.romajiTitle,
                nativeTitle = manga.nativeTitle,
                expectedOrigin = manga.origin,
                isNovel = manga.mediaFormat.equals("NOVEL", ignoreCase = true),
                knownMuId = manga.mangaUpdatesId,
                reSearchIfMissing = true
            )
        }.getOrNull()
    }

    fun refreshAllReadingChapters(force: Boolean = false, silent: Boolean = false) {
        if (_isRefreshingChapters.value) return
        chapterRefreshJob?.cancel()
        chapterRefreshJob = viewModelScope.launch {
            _isRefreshingChapters.value = true
            try {
                val now = System.currentTimeMillis()
                val staleMs = 12L * 60L * 60L * 1000L
                val targets = state.value.library.filter { item ->
                    val isReadingNeedsRefresh = item.status == ReadingStatus.READING &&
                        (force || item.externalChapters == null || item.externalPublicationStatus == null || (now - item.externalChaptersUpdatedAt) > staleMs)
                    val isOtherMissingChapters = item.status != ReadingStatus.READING &&
                        item.status != ReadingStatus.DROPPED &&
                        item.effectiveTotalChapters == null &&
                        item.customTotalChapters == null &&
                        (force || (now - item.externalChaptersUpdatedAt) > staleMs)
                    isReadingNeedsRefresh || isOtherMissingChapters
                }.sortedBy { item ->
                    when (item.status) {
                        ReadingStatus.READING -> 0
                        ReadingStatus.PLANNING -> 1
                        ReadingStatus.PAUSED -> 2
                        ReadingStatus.COMPLETED -> 3
                        ReadingStatus.DROPPED -> 4
                    }
                }
                if (targets.isEmpty()) {
                    repo.markWeeklyRefreshDone()
                    if (!silent) {
                        _feedback.tryEmit(UiFeedback("I capitoli della libreria sono già aggiornati"))
                    }
                    return@launch
                }
                var updatedCount = 0
                targets.forEachIndexed { idx, item ->
                    _chapterRefreshStatus.value = "MangaUpdates: ${idx + 1}/${targets.size}"
                    try {
                        val info = muApi.findLatestChaptersFor(
                            title = item.title,
                            romajiTitle = item.romajiTitle,
                            nativeTitle = item.nativeTitle,
                            expectedOrigin = item.origin,
                            isNovel = item.mediaFormat.equals("NOVEL", ignoreCase = true),
                            knownMuId = item.mangaUpdatesId,
                            reSearchIfMissing = item.externalChapters == null
                        )
                        if (info != null) {
                            repo.updateExternalChapters(item.id, info.seriesId, info.latestChapters, info.publicationStatus)
                            if (info.latestChapters != null) updatedCount++
                        }
                    } catch (_: Exception) {
                    }
                    delay(450)
                }
                repo.markWeeklyRefreshDone()
                if (!silent) {
                    _feedback.tryEmit(UiFeedback("Aggiornati $updatedCount/${targets.size} titoli da MangaUpdates"))
                }
            } finally {
                _chapterRefreshStatus.value = null
                _isRefreshingChapters.value = false
            }
        }
    }

    fun incrementOneChapter(manga: MangaEntry) {
        viewModelScope.launch {
            val prev = manga.progress
            val updated = repo.updateProgress(manga.id, prev + 1, logSession = true) ?: return@launch
            if (manga.status != ReadingStatus.COMPLETED && updated.status == ReadingStatus.COMPLETED) {
                _celebrationManga.value = updated
            }
            val justCaughtUp = !manga.isCaughtUp && updated.isCaughtUp
            val msg = if (justCaughtUp) {
                "Sei in pari con ${manga.title}! (${updated.progress}/${updated.effectiveTotalChapters} cap.)"
            } else {
                "${manga.title} · Cap. ${updated.progress} segnato"
            }
            _feedback.tryEmit(
                UiFeedback(
                    message = msg,
                    undoMangaId = manga.id,
                    undoPreviousProgress = prev
                )
            )
            syncEntryToAniList(updated)
        }
    }

    fun undoProgress(mangaId: Int, previousProgress: Int) {
        viewModelScope.launch {
            val updated = repo.updateProgress(mangaId, previousProgress, logSession = false) ?: return@launch
            syncEntryToAniList(updated)
        }
    }

    fun setBingeProgress(manga: MangaEntry, newProgress: Int) {
        viewModelScope.launch {
            val old = manga.progress
            val updated = repo.updateProgress(manga.id, newProgress, logSession = true) ?: return@launch
            val becameCompleted = manga.status != ReadingStatus.COMPLETED && updated.status == ReadingStatus.COMPLETED
            val reopened = manga.status == ReadingStatus.COMPLETED && updated.status == ReadingStatus.READING
            val justCaughtUp = !manga.isCaughtUp && updated.isCaughtUp
            if (becameCompleted) {
                _celebrationManga.value = updated
            }
            val delta = newProgress - old
            val baseMsg = when {
                justCaughtUp -> "Sei in pari con ${manga.title}! (${updated.progress}/${updated.effectiveTotalChapters} cap.)"
                delta > 0 -> "${manga.title}: +$delta capitoli (ora al cap. $newProgress)"
                delta < 0 -> "${manga.title}: aggiornato al cap. $newProgress"
                else -> "${manga.title}: nessuna modifica"
            }
            val msg = if (reopened) "$baseMsg · spostato in In lettura" else baseMsg
            _feedback.tryEmit(UiFeedback(msg))
            syncEntryToAniList(updated)
        }
    }

    fun updateMangaEntry(entry: MangaEntry) {
        viewModelScope.launch {
            val prev = state.value.library.find { it.id == entry.id }
            val total = entry.effectiveTotalChapters
            if (entry.status == ReadingStatus.PLANNING && entry.progress > 0) {
                if (prev?.status == ReadingStatus.PLANNING) {
                    val started = entry.copy(status = ReadingStatus.READING, updatedAt = System.currentTimeMillis())
                    repo.upsertManga(started)
                    syncEntryToAniList(started)
                    _feedback.tryEmit(UiFeedback("${entry.title} spostato in In lettura (cap. ${entry.progress})"))
                } else {
                    _feedback.tryEmit(UiFeedback("Riporta prima i capitoli a 0 per spostarlo in Da iniziare"))
                }
                return@launch
            }
            if (entry.status == ReadingStatus.COMPLETED && !entry.isPublicationEnded) {
                if (prev?.status == ReadingStatus.COMPLETED) {
                    val reopened = entry.copy(status = ReadingStatus.READING, updatedAt = System.currentTimeMillis())
                    repo.upsertManga(reopened)
                    syncEntryToAniList(reopened)
                    _feedback.tryEmit(UiFeedback("${entry.title} è ancora ${entry.publicationStatusLabel.lowercase()}: spostato in In lettura"))
                } else {
                    _feedback.tryEmit(UiFeedback("Puoi mettere in Completati solo titoli conclusi (${entry.title} è ${entry.publicationStatusLabel.lowercase()})"))
                }
                return@launch
            }
            if (entry.status == ReadingStatus.COMPLETED && total != null && total > 0 && entry.progress < total) {
                if (prev?.status == ReadingStatus.COMPLETED) {
                    val reopened = entry.copy(status = ReadingStatus.READING, updatedAt = System.currentTimeMillis())
                    repo.upsertManga(reopened)
                    syncEntryToAniList(reopened)
                    _feedback.tryEmit(UiFeedback("${entry.title} spostato in In lettura (${entry.progress}/$total cap.)"))
                } else {
                    _feedback.tryEmit(UiFeedback("Segna prima tutti i $total capitoli come letti per spostarlo in Completati"))
                }
                return@launch
            }
            val becameCompleted = prev?.status != ReadingStatus.COMPLETED && entry.status == ReadingStatus.COMPLETED
            val updated = entry.copy(updatedAt = System.currentTimeMillis())
            repo.upsertManga(updated)
            syncEntryToAniList(updated)
            if (becameCompleted) {
                _celebrationManga.value = updated
            }
        }
    }

    fun removeFromLibrary(manga: MangaEntry) {
        viewModelScope.launch {
            repo.removeManga(manga.id)
            _feedback.tryEmit(UiFeedback("Rimosso \"${manga.title}\""))
            if (manga.isAniListBacked) {
                val token = state.value.account.accessToken
                val entryId = manga.aniListEntryId
                if (token.isNotBlank() && entryId != null) {
                    try {
                        api.deleteMediaListEntry(token, entryId)
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private fun syncEntryToAniList(entry: MangaEntry) {
        if (!entry.isAniListBacked) return
        val token = state.value.account.accessToken
        if (token.isBlank()) return
        viewModelScope.launch {
            try {
                val remoteId = api.saveMediaListEntry(
                    token = token,
                    mediaId = entry.id,
                    status = entry.status,
                    progress = entry.progress,
                    progressVolumes = entry.progressVolumes,
                    score = entry.score
                )
                if (remoteId != null && entry.aniListEntryId == null) {
                    repo.upsertManga(entry.copy(aniListEntryId = remoteId))
                }
            } catch (e: Exception) {
                _feedback.tryEmit(UiFeedback("Sync AniList fallita: ${e.message}"))
            }
        }
    }

    fun saveOAuthClientId(clientId: String) {
        viewModelScope.launch {
            repo.setAccount(state.value.account.copy(oauthClientId = clientId.trim()))
        }
    }

    fun handleOAuthRedirect(uri: Uri) {
        val fragment = uri.fragment.orEmpty()
        val token = fragment.split("&")
            .mapNotNull {
                val idx = it.indexOf('=')
                if (idx > 0) it.substring(0, idx) to it.substring(idx + 1) else null
            }
            .firstOrNull { it.first == "access_token" }
            ?.second
        if (!token.isNullOrBlank()) {
            connectWithToken(token)
        }
    }

    fun connectWithToken(rawToken: String) {
        val token = rawToken.trim().removePrefix("Bearer ").trim()
        if (token.isBlank()) {
            _feedback.tryEmit(UiFeedback("Inserisci un token AniList valido"))
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val viewer = api.fetchViewer(token)
                val mergedAccount = viewer.copy(oauthClientId = state.value.account.oauthClientId)
                repo.setAccount(mergedAccount)
                val list = api.fetchUserMangaList(mergedAccount.username, token = token)
                repo.mergeFromAniList(list)
                _feedback.tryEmit(UiFeedback("Collegato come ${mergedAccount.username} · ${list.size} serie sincronizzate!"))
                refreshAllReadingChapters(force = false, silent = true)
            } catch (e: Exception) {
                _feedback.tryEmit(UiFeedback("Errore collegamento AniList: ${e.message}"))
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun importByUsername(rawUsername: String) {
        val username = rawUsername.trim()
        if (username.isBlank()) {
            _feedback.tryEmit(UiFeedback("Inserisci il tuo username AniList"))
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val list = api.fetchUserMangaList(username, token = state.value.account.accessToken.takeIf { it.isNotBlank() })
                repo.setAccount(state.value.account.copy(username = username, lastSyncedAt = System.currentTimeMillis()))
                repo.mergeFromAniList(list)
                _feedback.tryEmit(UiFeedback("Importate ${list.size} serie manga/manhwa da @$username"))
                refreshAllReadingChapters(force = false, silent = true)
            } catch (e: Exception) {
                _feedback.tryEmit(UiFeedback("Errore import AniList: ${e.message}"))
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun syncNow() {
        val acc = state.value.account
        if (acc.username.isBlank() && acc.accessToken.isBlank()) {
            _feedback.tryEmit(UiFeedback("Collega prima il tuo account AniList"))
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val username = if (acc.username.isNotBlank()) acc.username else {
                    val v = api.fetchViewer(acc.accessToken)
                    repo.setAccount(v.copy(oauthClientId = acc.oauthClientId))
                    v.username
                }
                val list = api.fetchUserMangaList(username, token = acc.accessToken.takeIf { it.isNotBlank() })
                repo.mergeFromAniList(list)
                _feedback.tryEmit(UiFeedback("Sincronizzate ${list.size} serie con AniList"))
                refreshAllReadingChapters(force = false, silent = true)
            } catch (e: Exception) {
                _feedback.tryEmit(UiFeedback("Errore sync: ${e.message}"))
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun disconnectAniList() {
        viewModelScope.launch {
            repo.setAccount(AniListAccount())
            _feedback.tryEmit(UiFeedback("Account AniList scollegato"))
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repo.setThemeMode(mode)
        }
    }

    fun setThemeAccent(accent: ThemeAccent) {
        viewModelScope.launch {
            repo.setThemeAccent(accent)
        }
    }

    fun setThemeBackground(background: ThemeBackground) {
        viewModelScope.launch {
            repo.setThemeBackground(background)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repo.setNotificationsEnabled(enabled)
            val msg = if (enabled) "Notifiche nuovi capitoli attivate" else "Notifiche nuovi capitoli disattivate"
            _feedback.tryEmit(UiFeedback(msg))
        }
    }

    fun setHideNovels(hide: Boolean) {
        viewModelScope.launch {
            repo.setHideNovels(hide)
            loadExplore()
        }
    }

    fun createCollection(
        name: String,
        description: String,
        iconKey: String,
        colorKey: String,
        initialMangaId: Int? = null
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val created = repo.createCollection(name, description, iconKey, colorKey)
            if (initialMangaId != null) {
                repo.toggleMangaInCollection(created.id, initialMangaId)
            }
            _feedback.tryEmit(UiFeedback("Raccolta \"${created.name}\" creata"))
        }
    }

    fun updateCollection(
        id: String,
        name: String,
        description: String,
        iconKey: String,
        colorKey: String
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repo.updateCollection(id, name, description, iconKey, colorKey)
            _feedback.tryEmit(UiFeedback("Raccolta aggiornata"))
        }
    }

    fun deleteCollection(id: String) {
        viewModelScope.launch {
            repo.deleteCollection(id)
            _feedback.tryEmit(UiFeedback("Raccolta eliminata"))
        }
    }

    fun toggleMangaInCollection(collectionId: String, mangaId: Int) {
        viewModelScope.launch {
            val added = repo.toggleMangaInCollection(collectionId, mangaId)
            val colName = state.value.collections.firstOrNull { it.id == collectionId }?.name
            if (colName != null) {
                val msg = if (added) "Aggiunto a \"$colName\"" else "Rimosso da \"$colName\""
                _feedback.tryEmit(UiFeedback(msg))
            }
        }
    }

    fun setCollectionMangaIds(collectionId: String, mangaIds: List<Int>) {
        viewModelScope.launch {
            repo.setCollectionMangaIds(collectionId, mangaIds)
            _feedback.tryEmit(UiFeedback("Titoli raccolta aggiornati (${mangaIds.distinct().size})"))
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                val payload = repo.exportBackupJson()
                val st = state.value
                withContext(Dispatchers.IO) {
                    val out = getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Impossibile aprire il file di destinazione")
                    out.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                }
                _feedback.tryEmit(UiFeedback("Backup salvato (${st.library.size} serie, ${st.logs.size} sessioni)"))
            } catch (e: Exception) {
                _feedback.tryEmit(UiFeedback("Errore esportazione backup: ${e.message}"))
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                val raw = withContext(Dispatchers.IO) {
                    val input = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Impossibile leggere il file selezionato")
                    input.bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
                val (libCount, logCount) = repo.importBackupJson(raw)
                val restoredFreq = if (!state.value.weeklyAutoRefreshEnabled) {
                    AutoRefreshFrequency.OFF
                } else {
                    state.value.autoRefreshFrequency
                }
                ChapterRefreshWorker.schedule(getApplication(), restoredFreq)
                val colCount = state.value.collections.size
                val colPart = if (colCount > 0) ", $colCount raccolte" else ""
                _feedback.tryEmit(UiFeedback("Backup ripristinato: $libCount serie$colPart, $logCount sessioni"))
            } catch (e: Exception) {
                _feedback.tryEmit(UiFeedback("Errore ripristino backup: ${e.message}"))
            }
        }
    }
}
