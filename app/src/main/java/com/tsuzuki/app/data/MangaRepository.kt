package com.tsuzuki.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class MangaRepository(context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val storageFile = File(context.filesDir, "tsuzuki_state.json")
    private val _state = MutableStateFlow(loadInitial())
    val state: StateFlow<PersistedState> = _state.asStateFlow()

    private fun loadInitial(): PersistedState {
        return try {
            if (storageFile.exists()) {
                json.decodeFromString<PersistedState>(storageFile.readText())
            } else {
                PersistedState()
            }
        } catch (_: Exception) {
            PersistedState()
        }
    }

    private suspend fun persist(newState: PersistedState) = withContext(Dispatchers.IO) {
        val tmp = File(storageFile.parentFile, "tsuzuki_state.tmp")
        tmp.writeText(json.encodeToString(newState))
        tmp.renameTo(storageFile)
    }

    suspend fun updateState(transform: (PersistedState) -> PersistedState) {
        var latest = _state.value
        _state.update { current ->
            val next = transform(current)
            latest = next
            next
        }
        persist(latest)
    }

    suspend fun upsertManga(entry: MangaEntry) {
        updateState { current ->
            val exists = current.library.any { it.id == entry.id }
            val updatedList = if (exists) {
                current.library.map { if (it.id == entry.id) entry else it }
            } else {
                listOf(entry) + current.library
            }
            current.copy(library = updatedList.sortedByDescending { it.updatedAt })
        }
    }

    suspend fun updateProgress(
        mangaId: Int,
        newProgress: Int,
        logSession: Boolean = true
    ): MangaEntry? {
        var result: MangaEntry? = null
        updateState { current ->
            val target = current.library.find { it.id == mangaId } ?: return@updateState current
            val clamped = newProgress.coerceAtLeast(0)
            val old = target.progress
            val total = target.effectiveTotalChapters
            val isFinished = target.isPublicationEnded
            val newStatus = when {
                isFinished && total != null && clamped >= total && total > 0 -> ReadingStatus.COMPLETED
                target.status == ReadingStatus.COMPLETED && (!isFinished || (total != null && total > 0 && clamped < total)) -> ReadingStatus.READING
                target.status == ReadingStatus.PLANNING && clamped > 0 -> ReadingStatus.READING
                else -> target.status
            }
            val updated = target.copy(
                progress = clamped,
                status = newStatus,
                updatedAt = System.currentTimeMillis()
            )
            result = updated
            val newLogs = if (logSession && clamped > old) {
                val entry = ReadLogEntry(
                    id = UUID.randomUUID().toString(),
                    mangaId = target.id,
                    mangaTitle = target.title,
                    coverUrl = target.coverUrl,
                    fromChapter = old,
                    toChapter = clamped
                )
                (listOf(entry) + current.logs).take(1500)
            } else {
                current.logs
            }
            current.copy(
                library = current.library.map { if (it.id == mangaId) updated else it }
                    .sortedByDescending { it.updatedAt },
                logs = newLogs
            )
        }
        return result
    }

    suspend fun removeManga(mangaId: Int) {
        updateState { current ->
            current.copy(
                library = current.library.filterNot { it.id == mangaId },
                collections = current.collections.map { col ->
                    if (col.mangaIds.contains(mangaId)) {
                        col.copy(
                            mangaIds = col.mangaIds.filterNot { it == mangaId },
                            updatedAt = System.currentTimeMillis()
                        )
                    } else col
                }
            )
        }
    }

    suspend fun mergeFromAniList(remoteList: List<MangaEntry>) {
        updateState { current ->
            val localById = current.library.associateBy { it.id }
            val merged = LinkedHashMap<Int, MangaEntry>()
            for (r in remoteList) {
                val local = localById[r.id]
                val baseMerged = if (local != null) {
                    r.copy(
                        customTotalChapters = local.customTotalChapters,
                        mangaUpdatesId = local.mangaUpdatesId,
                        externalChapters = local.externalChapters,
                        externalPublicationStatus = local.externalPublicationStatus,
                        externalChaptersUpdatedAt = local.externalChaptersUpdatedAt,
                        lastNewChapterAt = local.lastNewChapterAt
                    )
                } else {
                    r
                }
                merged[r.id] = if (baseMerged.status == ReadingStatus.COMPLETED && !baseMerged.isPublicationEnded) {
                    baseMerged.copy(status = ReadingStatus.READING)
                } else {
                    baseMerged
                }
            }
            // Keep any local-only items (including MangaUpdates-only entries)
            for (l in current.library) {
                if (!merged.containsKey(l.id)) {
                    merged[l.id] = l
                }
            }
            current.copy(
                library = merged.values.sortedByDescending { it.updatedAt },
                account = current.account.copy(lastSyncedAt = System.currentTimeMillis())
            )
        }
    }

    suspend fun updateExternalChapters(
        mangaId: Int,
        muId: Long?,
        chapters: Int?,
        publicationStatus: String? = null
    ) {
        updateState { current ->
            val now = System.currentTimeMillis()
            current.copy(
                library = current.library.map { item ->
                    if (item.id == mangaId) {
                        val prevKnown = item.effectiveTotalChapters
                        val hasNewChapter = chapters != null && prevKnown != null && chapters > prevKnown
                        val newExternal = chapters ?: item.externalChapters
                        val newTotal = item.customTotalChapters ?: listOfNotNull(item.totalChapters, newExternal).maxOrNull()
                        val newPubStatus = publicationStatus ?: item.externalPublicationStatus ?: item.publicationStatus
                        val newEnded = newPubStatus.equals("FINISHED", ignoreCase = true) ||
                            newPubStatus.equals("CANCELLED", ignoreCase = true)
                        val newStatus = if (
                            item.status == ReadingStatus.COMPLETED &&
                            (!newEnded || (newTotal != null && newTotal > 0 && item.progress < newTotal))
                        ) {
                            ReadingStatus.READING
                        } else {
                            item.status
                        }
                        item.copy(
                            mangaUpdatesId = muId ?: item.mangaUpdatesId,
                            externalChapters = newExternal,
                            externalPublicationStatus = publicationStatus ?: item.externalPublicationStatus,
                            externalChaptersUpdatedAt = now,
                            lastNewChapterAt = if (hasNewChapter) now else item.lastNewChapterAt,
                            status = newStatus
                        )
                    } else {
                        item
                    }
                }
            )
        }
    }

    suspend fun setAccount(account: AniListAccount) {
        updateState { it.copy(account = account) }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        updateState { it.copy(themeMode = mode) }
    }

    suspend fun setThemeAccent(accent: ThemeAccent) {
        updateState { it.copy(themeAccent = accent) }
    }

    suspend fun setThemeBackground(background: ThemeBackground) {
        updateState { it.copy(themeBackground = background) }
    }

    suspend fun createCollection(
        name: String,
        description: String,
        iconKey: String,
        colorKey: String
    ): MangaCollection {
        val now = System.currentTimeMillis()
        val created = MangaCollection(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            description = description.trim(),
            iconKey = iconKey,
            colorKey = colorKey,
            mangaIds = emptyList(),
            createdAt = now,
            updatedAt = now
        )
        updateState { current ->
            current.copy(collections = listOf(created) + current.collections)
        }
        return created
    }

    suspend fun updateCollection(
        id: String,
        name: String,
        description: String,
        iconKey: String,
        colorKey: String
    ) {
        val now = System.currentTimeMillis()
        updateState { current ->
            current.copy(
                collections = current.collections.map { col ->
                    if (col.id == id) {
                        col.copy(
                            name = name.trim(),
                            description = description.trim(),
                            iconKey = iconKey,
                            colorKey = colorKey,
                            updatedAt = now
                        )
                    } else col
                }
            )
        }
    }

    suspend fun deleteCollection(id: String) {
        updateState { current ->
            current.copy(collections = current.collections.filterNot { it.id == id })
        }
    }

    suspend fun toggleMangaInCollection(collectionId: String, mangaId: Int): Boolean {
        var added = false
        val now = System.currentTimeMillis()
        updateState { current ->
            current.copy(
                collections = current.collections.map { col ->
                    if (col.id == collectionId) {
                        val exists = col.mangaIds.contains(mangaId)
                        added = !exists
                        col.copy(
                            mangaIds = if (exists) col.mangaIds.filterNot { it == mangaId }
                            else col.mangaIds + mangaId,
                            updatedAt = now
                        )
                    } else col
                }
            )
        }
        return added
    }

    suspend fun setCollectionMangaIds(collectionId: String, mangaIds: List<Int>) {
        val now = System.currentTimeMillis()
        val distinct = mangaIds.distinct()
        updateState { current ->
            current.copy(
                collections = current.collections.map { col ->
                    if (col.id == collectionId) {
                        col.copy(mangaIds = distinct, updatedAt = now)
                    } else col
                }
            )
        }
    }

    suspend fun setAutoRefreshFrequency(frequency: AutoRefreshFrequency) {
        updateState {
            it.copy(
                autoRefreshFrequency = frequency,
                weeklyAutoRefreshEnabled = frequency != AutoRefreshFrequency.OFF
            )
        }
    }

    suspend fun markWeeklyRefreshDone() {
        updateState { it.copy(lastWeeklyRefreshAt = System.currentTimeMillis()) }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        updateState { it.copy(notificationsEnabled = enabled) }
    }

    suspend fun setHideNovels(hide: Boolean) {
        updateState { it.copy(hideNovels = hide) }
    }

    fun exportJson(): String = json.encodeToString(_state.value)

    fun exportBackupJson(): String {
        val current = _state.value
        val sanitized = current.copy(
            account = current.account.copy(accessToken = "")
        )
        return json.encodeToString(sanitized)
    }

    suspend fun importBackupJson(rawJson: String): Pair<Int, Int> {
        val element = json.parseToJsonElement(rawJson)
        val obj = runCatching { element.jsonObject }.getOrNull()
            ?: throw IllegalArgumentException("Il file selezionato non è un backup Tsuzuki valido")
        if (!obj.containsKey("library") && !obj.containsKey("logs")) {
            throw IllegalArgumentException("Il file selezionato non contiene dati Tsuzuki")
        }
        val parsed = json.decodeFromString<PersistedState>(rawJson)
        var restoredCounts = 0 to 0
        updateState { current ->
            val keepToken = parsed.account.accessToken.ifBlank {
                if (current.account.accessToken.isNotBlank() &&
                    (parsed.account.username.isBlank() ||
                        parsed.account.username.equals(current.account.username, ignoreCase = true))
                ) {
                    current.account.accessToken
                } else {
                    ""
                }
            }
            val next = parsed.copy(
                account = parsed.account.copy(accessToken = keepToken)
            )
            restoredCounts = next.library.size to next.logs.size
            next
        }
        return restoredCounts
    }

    companion object {
        @Volatile
        private var instance: MangaRepository? = null

        fun getInstance(context: Context): MangaRepository {
            return instance ?: synchronized(this) {
                instance ?: MangaRepository(context.applicationContext).also { instance = it }
            }
        }

        fun computeStreakDays(logs: List<ReadLogEntry>): Int {
            if (logs.isEmpty()) return 0
            val zone = ZoneId.systemDefault()
            val days = logs.map {
                Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate()
            }.toSet()
            val today = LocalDate.now(zone)
            var cursor = if (days.contains(today)) today else today.minusDays(1)
            if (!days.contains(cursor)) return 0
            var streak = 0
            while (days.contains(cursor)) {
                streak++
                cursor = cursor.minusDays(1)
            }
            return streak
        }

        fun chaptersReadToday(logs: List<ReadLogEntry>): Int {
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            return logs.filter {
                Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() == today
            }.sumOf { it.delta }
        }

        fun chaptersReadThisWeek(logs: List<ReadLogEntry>): Int {
            val zone = ZoneId.systemDefault()
            val weekAgo = LocalDate.now(zone).minusDays(6)
            return logs.filter {
                !Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate().isBefore(weekAgo)
            }.sumOf { it.delta }
        }
    }
}
