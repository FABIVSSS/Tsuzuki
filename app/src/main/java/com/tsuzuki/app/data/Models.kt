package com.tsuzuki.app.data

import kotlinx.serialization.Serializable
import java.text.Normalizer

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
    val romajiTitle: String? = null,
    val nativeTitle: String? = null,
    val synonyms: List<String> = emptyList(),
    val mediaFormat: String? = null, // e.g. MANGA, NOVEL, ONE_SHOT
    val coverUrl: String? = null,
    val bannerUrl: String? = null,
    val description: String = "",
    val origin: MangaOrigin = MangaOrigin.MANGA,
    val publicationStatus: String = "RELEASING",
    val externalPublicationStatus: String? = null, // from MangaUpdates (preferred)
    val totalChapters: Int? = null, // from AniList
    val externalChapters: Int? = null, // auto-enriched from MangaUpdates
    val externalChaptersUpdatedAt: Long = 0L,
    val lastNewChapterAt: Long = 0L,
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

    val isNovel: Boolean
        get() = mediaFormat.equals("NOVEL", ignoreCase = true)

    val mediaFormatLabel: String?
        get() = when (mediaFormat?.uppercase()) {
            "NOVEL" -> "Novel"
            "ONE_SHOT" -> "One-shot"
            else -> null
        }

    val alternativeTitles: List<String>
        get() {
            val primaryKey = title.trim().lowercase()
            return (listOfNotNull(romajiTitle, nativeTitle) + synonyms)
                .map { it.trim() }
                .filter { it.isNotBlank() && it.lowercase() != primaryKey }
                .distinctBy { it.lowercase() }
        }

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

    val isPublicationEnded: Boolean
        get() = when (effectivePublicationStatus.uppercase()) {
            "FINISHED", "CANCELLED" -> true
            else -> false
        }

    val isCaughtUp: Boolean
        get() = status == ReadingStatus.READING &&
            !isPublicationEnded &&
            (effectiveTotalChapters ?: 0) > 0 &&
            remainingChapters == 0

    fun matchesQuery(rawQuery: String): Boolean {
        val q = normalizeSearch(rawQuery)
        if (q.isBlank()) return true
        val qCompact = q.replace(" ", "")
        val candidates = sequenceOf(title, romajiTitle, nativeTitle) + synonyms.asSequence()
        return candidates.filterNotNull().any { raw ->
            val n = normalizeSearch(raw)
            n.contains(q) || (qCompact.length >= 2 && n.replace(" ", "").contains(qCompact))
        }
    }

    companion object {
        private fun normalizeSearch(raw: String): String {
            return Normalizer.normalize(raw, Normalizer.Form.NFKC)
                .lowercase()
                .replace(Regex("[\\p{Punct}\\s]+"), " ")
                .trim()
        }
    }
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
data class MangaCollection(
    val id: String,
    val name: String,
    val description: String = "",
    val iconKey: String = "bookmark",
    val colorKey: String = "CORAL",
    val mangaIds: List<Int> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
enum class ThemeMode(val label: String) {
    AMOLED("AMOLED"),
    DARK("Scuro"),
    LIGHT("Chiaro"),
    DYNAMIC("Dinamico")
}

@Serializable
enum class ThemeAccent(
    val label: String,
    val swatchHex: Long
) {
    CORAL("Corallo", 0xFFFF7A59),
    CRIMSON("Cremisi", 0xFFFF5C77),
    SAKURA("Sakura", 0xFFF48FB1),
    VIOLET("Viola", 0xFFB388FF),
    INDIGO("Indaco", 0xFF8C9EFF),
    CYAN("Ciano", 0xFF4DD0E1),
    TEAL("Ottanio", 0xFF4DB6AC),
    EMERALD("Smeraldo", 0xFF69F0AE),
    AMBER("Ambra", 0xFFFFCA28),
    SLATE("Ardesia", 0xFF90A4AE)
}

@Serializable
enum class AutoRefreshFrequency(val label: String, val intervalDays: Long) {
    DAILY("Ogni giorno", 1L),
    EVERY_3_DAYS("Ogni 3 giorni", 3L),
    WEEKLY("Settimanale", 7L),
    OFF("Disattivato", 0L)
}

@Serializable
enum class ThemeBackground(
    val label: String,
    val darkHex: Long,
    val lightHex: Long
) {
    DEFAULT("Predefinito", 0xFF141418, 0xFFFAF9FC),
    PURE_BLACK("Nero / Bianco", 0xFF000000, 0xFFFFFFFF),
    CHARCOAL("Carbone", 0xFF1E2026, 0xFFE8E9EE),
    MIDNIGHT("Notte", 0xFF12214A, 0xFFDCE6FA),
    SLATE("Ardesia", 0xFF1B2B3C, 0xFFDDE7F0),
    ABYSS("Abisso", 0xFF0F353B, 0xFFD5EFF2),
    FOREST("Foresta", 0xFF143524, 0xFFD8EFE0),
    PLUM("Prugna", 0xFF2D1942, 0xFFEADDF8),
    BURGUNDY("Bordeaux", 0xFF3E1624, 0xFFF7DCE4),
    SEPIA("Seppia", 0xFF342719, 0xFFF3E4CE)
}

@Serializable
data class PersistedState(
    val library: List<MangaEntry> = emptyList(),
    val logs: List<ReadLogEntry> = emptyList(),
    val account: AniListAccount = AniListAccount(),
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val themeAccent: ThemeAccent = ThemeAccent.CORAL,
    val themeBackground: ThemeBackground = ThemeBackground.DEFAULT,
    val collections: List<MangaCollection> = emptyList(),
    val weeklyAutoRefreshEnabled: Boolean = true,
    val autoRefreshFrequency: AutoRefreshFrequency = AutoRefreshFrequency.DAILY,
    val lastWeeklyRefreshAt: Long = 0L,
    val notificationsEnabled: Boolean = false,
    val hideNovels: Boolean = false
)
