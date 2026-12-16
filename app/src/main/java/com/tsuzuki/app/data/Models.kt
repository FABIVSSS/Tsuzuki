package com.tsuzuki.app.data

import kotlinx.serialization.Serializable

@Serializable
enum class ReadingStatus(val label: String, val aniListValue: String) {
    READING("In lettura", "CURRENT"),
    PLANNING("Da iniziare", "PLANNING"),
    COMPLETED("Completati", "COMPLETED"),
    PAUSED("In pausa", "PAUSED"),
    DROPPED("Abbandonati", "DROPPED");

    companion object {
        fun fromAniList(raw: String?): ReadingStatus = when (raw?.uppercase()) {
            "CURRENT", "REPEATING" -> READING
            "PLANNING" -> PLANNING
            "COMPLETED" -> COMPLETED
            "PAUSED" -> PAUSED
            "DROPPED" -> DROPPED
            else -> READING
        }
    }
}

@Serializable
enum class MangaOrigin(val label: String) {
    MANGA("Manga"),
    MANHWA("Manhwa"),
    MANHUA("Manhua"),
    OTHER("Altro");

    companion object {
        fun fromCountry(country: String?): MangaOrigin = when (country?.uppercase()) {
            "KR" -> MANHWA
            "CN", "TW" -> MANHUA
            "JP" -> MANGA
            else -> OTHER
        }
    }
}

@Serializable
enum class CatalogSource(val label: String) {
    ANILIST("AniList"),
    MANGAUPDATES("MangaUpdates")
}

@Serializable
data class MangaEntry(
    val id: Int, // Positive = AniList Media ID, Negative = Local/MangaUpdates ID
    val aniListEntryId: Int? = null,
    val source: CatalogSource = CatalogSource.ANILIST,
    val mangaUpdatesId: Long? = null,
    val title: String,
    val nativeTitle: String? = null,
    val coverUrl: String? = null,
    val bannerUrl: String? = null,
    val description: String = "",
    val origin: MangaOrigin = MangaOrigin.MANGA,
    val publicationStatus: String = "RELEASING",
    val externalPublicationStatus: String? = null, // from MangaUpdates (preferred)
    val totalChapters: Int? = null, // from AniList
    val externalChapters: Int? = null, // auto-enriched from MangaUpdates
    val externalChaptersUpdatedAt: Long = 0L,
    val customTotalChapters: Int? = null,
    val totalVolumes: Int? = null,
    val progress: Int = 0, // chapters read
    val progressVolumes: Int = 0,
    val score: Double = 0.0, // 0..10
    val meanScore: Int? = null,
    val genres: List<String> = emptyList(),
    val status: ReadingStatus = ReadingStatus.READING,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isAniListBacked: Boolean
        get() = source == CatalogSource.ANILIST && id > 0

    val effectivePublicationStatus: String
        get() = externalPublicationStatus ?: publicationStatus

    val publicationStatusLabel: String
        get() = when (effectivePublicationStatus.uppercase()) {
            "FINISHED" -> "Completato"
            "HIATUS" -> "In pausa"
            "CANCELLED" -> "Cancellato"
            "NOT_YET_RELEASED" -> "In arrivo"
            else -> "In corso"
        }

    val effectiveTotalChapters: Int?
        get() = customTotalChapters ?: listOfNotNull(totalChapters, externalChapters).maxOrNull()

    val nextChapter: Int
        get() = progress + 1

    val remainingChapters: Int?
        get() = effectiveTotalChapters?.let { (it - progress).coerceAtLeast(0) }
}

@Serializable
data class ReadLogEntry(
    val id: String,
    val mangaId: Int,
    val mangaTitle: String,
    val coverUrl: String? = null,
    val fromChapter: Int,
    val toChapter: Int,
    val timestamp: Long = System.currentTimeMillis()
) {
    val delta: Int get() = (toChapter - fromChapter).coerceAtLeast(0)
}

@Serializable
data class AniListAccount(
    val username: String = "",
    val userId: Int? = null,
    val avatarUrl: String? = null,
    val accessToken: String = "",
    val oauthClientId: String = "",
    val lastSyncedAt: Long = 0L
) {
    val isAuthenticated: Boolean get() = accessToken.isNotBlank()
    val hasUsername: Boolean get() = username.isNotBlank()
}

@Serializable
enum class ThemeMode(val label: String) {
    AMOLED("AMOLED Scuro"),
    DYNAMIC("Material You (Dinamico)"),
    LIGHT("Chiaro")
}

@Serializable
enum class AutoRefreshFrequency(val label: String, val intervalDays: Long) {
    DAILY("Ogni giorno", 1L),
    EVERY_3_DAYS("Ogni 3 giorni", 3L),
    WEEKLY("Settimanale", 7L),
    OFF("Disattivato", 0L)
}

@Serializable
data class PersistedState(
    val library: List<MangaEntry> = emptyList(),
    val logs: List<ReadLogEntry> = emptyList(),
    val account: AniListAccount = AniListAccount(),
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val weeklyAutoRefreshEnabled: Boolean = true,
    val autoRefreshFrequency: AutoRefreshFrequency = AutoRefreshFrequency.DAILY,
    val lastWeeklyRefreshAt: Long = 0L
)
