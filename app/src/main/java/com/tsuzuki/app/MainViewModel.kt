package com.tsuzuki.app

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tsuzuki.app.data.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class ExploreFilter(val label: String, val country: String?, val sort: String) {
    TRENDING("In tendenza", null, "TRENDING_DESC"),
    MANHWA("Manhwa", "KR", "POPULARITY_DESC"),
    MANGA("Manga", "JP", "SCORE_DESC"),
    MANHUA("Manhua", "CN", "POPULARITY_DESC")
}

data class UiFeedback(
    val message: String,
    val undoMangaId: Int? = null,
    val undoPreviousProgress: Int? = null
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = MangaRepository(app.applicationContext)
    private val api = AniListApi()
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

    private val _exploreFilter = MutableStateFlow(ExploreFilter.TRENDING)
    val exploreFilter: StateFlow<ExploreFilter> = _exploreFilter.asStateFlow()

    private val _exploreGenre = MutableStateFlow<String?>(null)
    val exploreGenre: StateFlow<String?> = _exploreGenre.asStateFlow()

    private val _exploreQuery = MutableStateFlow("")
    val exploreQuery: StateFlow<String> = _exploreQuery.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _feedback = MutableSharedFlow<UiFeedback>(extraBufferCapacity = 4)
    val feedback: SharedFlow<UiFeedback> = _feedback.asSharedFlow()

    private var searchJob: Job? = null

    init {
        loadExplore()
        checkForUpdates(silent = true)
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

    fun setExploreFilter(filter: ExploreFilter) {
        _exploreFilter.value = filter
        loadExplore()
    }

    fun setExploreGenre(genre: String?) {
        _exploreGenre.value = if (_exploreGenre.value == genre) null else genre
        loadExplore()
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
                val filter = _exploreFilter.value
                val q = _exploreQuery.value.trim().takeIf { it.isNotBlank() }
                val res = api.searchManga(
                    search = q,
                    countryOfOrigin = if (q == null) filter.country else null,
                    genre = _exploreGenre.value,
                    sort = if (q != null) "SEARCH_MATCH" else filter.sort
                )
                _exploreResults.value = res
            } catch (e: Exception) {
                _feedback.tryEmit(UiFeedback("Errore caricamento Esplora: ${e.message}"))
            } finally {
                _isExploreLoading.value = false
            }
        }
    }

    fun addToLibrary(entry: MangaEntry, status: ReadingStatus = ReadingStatus.READING) {
        viewModelScope.launch {
            val saved = entry.copy(status = status, updatedAt = System.currentTimeMillis())
            repo.upsertManga(saved)
            _feedback.tryEmit(UiFeedback("Aggiunto \"${entry.title}\" (${status.label})"))
            syncEntryToAniList(saved)
        }
    }

    fun incrementOneChapter(manga: MangaEntry) {
        viewModelScope.launch {
            val prev = manga.progress
            val updated = repo.updateProgress(manga.id, prev + 1, logSession = true) ?: return@launch
            _feedback.tryEmit(
                UiFeedback(
                    message = "${manga.title} · Cap. ${updated.progress} segnato",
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
            val delta = newProgress - old
            val msg = when {
                delta > 0 -> "${manga.title}: +$delta capitoli (ora al cap. $newProgress)"
                delta < 0 -> "${manga.title}: aggiornato al cap. $newProgress"
                else -> "${manga.title}: nessuna modifica"
            }
            _feedback.tryEmit(UiFeedback(msg))
            syncEntryToAniList(updated)
        }
    }

    fun updateMangaEntry(entry: MangaEntry) {
        viewModelScope.launch {
            val updated = entry.copy(updatedAt = System.currentTimeMillis())
            repo.upsertManga(updated)
            syncEntryToAniList(updated)
        }
    }

    fun removeFromLibrary(manga: MangaEntry) {
        viewModelScope.launch {
            repo.removeManga(manga.id)
            _feedback.tryEmit(UiFeedback("Rimosso \"${manga.title}\""))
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

    private fun syncEntryToAniList(entry: MangaEntry) {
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
}
