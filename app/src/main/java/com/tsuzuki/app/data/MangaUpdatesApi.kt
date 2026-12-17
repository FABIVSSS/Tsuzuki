package com.tsuzuki.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.Normalizer
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min

data class MangaUpdatesChapterInfo(
    val seriesId: Long,
    val latestChapters: Int?,
    val completed: Boolean,
    val publicationStatus: String = if (completed) "FINISHED" else "RELEASING"
)

class MangaUpdatesApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val baseUrl = "https://api.mangaupdates.com/v1"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private data class SearchCandidate(
        val entry: MangaEntry,
        val hitTitle: String?
    )

    private suspend fun executeWithRetry(req: Request, maxRetries: Int = 2): String? = withContext(Dispatchers.IO) {
        var attempt = 0
        while (attempt <= maxRetries) {
            var waitMs: Long? = null
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    return@withContext resp.body?.string().orEmpty()
                }
                if ((resp.code == 429 || resp.code == 503) && attempt < maxRetries) {
                    val retryAfterSec = resp.header("Retry-After")?.toLongOrNull()
                    waitMs = if (retryAfterSec != null && retryAfterSec in 1..10) {
                        retryAfterSec * 1000L
                    } else {
                        1500L * (attempt + 1)
                    }
                } else {
                    return@withContext null
                }
            }
            val sleepMs = waitMs ?: return@withContext null
            attempt++
            delay(sleepMs)
        }
        null
    }

    suspend fun searchSeries(query: String, perPage: Int = 15): List<MangaEntry> {
        return searchCandidates(query = query, perPage = perPage, allowNovel = false)
            .map { it.entry }
            .take(perPage)
    }

    private suspend fun searchCandidates(
        query: String,
        perPage: Int = 15,
        allowNovel: Boolean = false
    ): List<SearchCandidate> {
        val clean = query.trim()
        if (clean.isBlank()) return emptyList()

        val types = if (allowNovel) {
            listOf("Novel")
        } else {
            listOf("Manga", "Manhwa", "Manhua", "OEL", "One-shot")
        }

        val payload = buildJsonObject {
            put("search", clean)
            put("perpage", perPage)
            put("type", buildJsonArray { types.forEach { add(it) } })
        }.toString()

        val req = Request.Builder()
            .url("$baseUrl/series/search")
            .post(payload.toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
            .header("User-Agent", "Tsuzuki/1.3")
            .build()

        val bodyStr = executeWithRetry(req) ?: return emptyList()
        val root = json.parseToJsonElement(bodyStr).jsonObject
        val results = root["results"]?.jsonArray ?: return emptyList()
        return results.mapNotNull { el ->
            val obj = el.jsonObject
            val rec = obj["record"]?.jsonObject ?: return@mapNotNull null
            val entry = parseSearchRecord(rec, allowNovel = allowNovel) ?: return@mapNotNull null
            val hitTitle = obj["hit_title"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            SearchCandidate(entry = entry, hitTitle = hitTitle)
        }
    }

    suspend fun fetchSeriesChapters(seriesId: Long): MangaUpdatesChapterInfo? {
        val req = Request.Builder()
            .url("$baseUrl/series/$seriesId")
            .get()
            .header("Accept", "application/json")
            .header("User-Agent", "Tsuzuki/1.3")
            .build()

        val bodyStr = executeWithRetry(req) ?: return null
        val obj = json.parseToJsonElement(bodyStr).jsonObject
        val latestField = obj["latest_chapter"]?.jsonPrimitive?.intOrNull
        val statusStr = obj["status"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val statusChapters = parseChaptersFromStatus(statusStr)
        val completed = obj["completed"]?.jsonPrimitive?.booleanOrNull ?: false
        val best = listOfNotNull(latestField, statusChapters).filter { it > 0 }.maxOrNull()
        val pubStatus = parsePublicationStatus(statusStr, completed)
        return MangaUpdatesChapterInfo(
            seriesId = seriesId,
            latestChapters = best,
            completed = completed,
            publicationStatus = pubStatus
        )
    }

    suspend fun findLatestChaptersFor(
        title: String,
        romajiTitle: String? = null,
        nativeTitle: String? = null,
        expectedOrigin: MangaOrigin? = null,
        isNovel: Boolean = false,
        knownMuId: Long? = null,
        reSearchIfMissing: Boolean = false
    ): MangaUpdatesChapterInfo? {
        var existingInfo: MangaUpdatesChapterInfo? = null
        if (knownMuId != null) {
            existingInfo = fetchSeriesChapters(knownMuId)
            if (existingInfo != null && (existingInfo.latestChapters != null || !reSearchIfMissing)) {
                return existingInfo
            }
        }

        val queryTitles = listOfNotNull(
            title.takeIf { it.isNotBlank() },
            romajiTitle?.takeIf { it.isNotBlank() },
            nativeTitle?.takeIf { it.isNotBlank() }
        ).distinctBy { normalizeTitle(it) }

        if (queryTitles.isEmpty()) return existingInfo

        val seenIds = HashSet<Long>()
        val allCandidates = ArrayList<SearchCandidate>()
        for (q in queryTitles) {
            val found = searchCandidates(query = q, perPage = 10, allowNovel = isNovel)
            for (c in found) {
                val id = c.entry.mangaUpdatesId ?: continue
                if (seenIds.add(id)) allCandidates.add(c)
            }
            val earlyBest = pickBestMatch(queryTitles, expectedOrigin, allCandidates)
            if (earlyBest != null && earlyBest.second >= 0.90) {
                val muId = earlyBest.first.entry.mangaUpdatesId ?: break
                val info = fetchSeriesChapters(muId)
                if (info != null && (info.latestChapters != null || existingInfo == null)) return info
            }
        }

        val best = pickBestMatch(queryTitles, expectedOrigin, allCandidates)?.first ?: return existingInfo
        val muId = best.entry.mangaUpdatesId ?: return existingInfo
        if (muId == knownMuId) return existingInfo
        return fetchSeriesChapters(muId) ?: existingInfo
    }

    private fun parseSearchRecord(rec: JsonObject, allowNovel: Boolean = false): MangaEntry? {
        val type = rec["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (type.equals("Novel", ignoreCase = true) && !allowNovel) return null
        if (type.equals("Doujinshi", ignoreCase = true)) return null

        val seriesId = rec["series_id"]?.jsonPrimitive?.longOrNull ?: return null
        val title = rec["title"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
            ?: return null

        val cover = rec["image"]?.jsonObject
            ?.get("url")?.jsonObject
            ?.let { u ->
                u["original"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: u["thumb"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            }

        val rawDesc = rec["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val cleanDesc = rawDesc
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]*>"), "")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&#39;", "'")
            .trim()

        val genres = rec["genres"]?.jsonArray
            ?.mapNotNull { it.jsonObject["genre"]?.jsonPrimitive?.contentOrNull }
            ?: emptyList()

        val rating = rec["bayesian_rating"]?.jsonPrimitive?.doubleOrNull
            ?.let { (it * 10.0).toInt().coerceIn(0, 100) }

        val origin = when (type.lowercase()) {
            "manhwa" -> MangaOrigin.MANHWA
            "manhua" -> MangaOrigin.MANHUA
            "manga", "doujinshi" -> MangaOrigin.MANGA
            else -> MangaOrigin.OTHER
        }

        return MangaEntry(
            id = localIdForMu(seriesId),
            source = CatalogSource.MANGAUPDATES,
            mangaUpdatesId = seriesId,
            title = title,
            coverUrl = cover,
            description = cleanDesc,
            origin = origin,
            publicationStatus = "RELEASING",
            meanScore = rating,
            genres = genres
        )
    }

    private fun pickBestMatch(
        queryTitles: List<String>,
        expectedOrigin: MangaOrigin?,
        candidates: List<SearchCandidate>
    ): Pair<SearchCandidate, Double>? {
        val normQueries = queryTitles.map { normalizeTitle(it) }.filter { it.isNotBlank() }
        if (normQueries.isEmpty()) return null
        var best: SearchCandidate? = null
        var bestScore = 0.0
        for (c in candidates) {
            val candidateTitles = listOfNotNull(
                normalizeTitle(c.entry.title).takeIf { it.isNotBlank() },
                c.hitTitle?.let { normalizeTitle(it) }?.takeIf { it.isNotBlank() }
            )
            var score = 0.0
            for (nq in normQueries) {
                for (nc in candidateTitles) {
                    val s = tokenSimilarity(nq, nc)
                    if (s > score) score = s
                }
            }
            if (score >= 0.70 && expectedOrigin != null && expectedOrigin != MangaOrigin.OTHER && c.entry.origin == expectedOrigin) {
                score = (score + 0.03).coerceAtMost(1.0)
            }
            if (score > bestScore) {
                bestScore = score
                best = c
            }
        }
        return if (best != null && bestScore >= 0.70) best to bestScore else null
    }

    companion object {
        fun localIdForMu(seriesId: Long): Int {
            val mixed = ((seriesId xor (seriesId ushr 32)).toInt() and 0x7fffffff).coerceAtLeast(1)
            return -mixed
        }

        fun normalizeTitle(raw: String): String {
            return Normalizer.normalize(raw, Normalizer.Form.NFKC)
                .lowercase()
                .replace(Regex("\\((official|colored|manhwa|manhua|manga|webtoon|full color|novel|light novel)\\)"), " ")
                .replace("&", " and ")
                .replace(Regex("[^\\p{L}\\p{Nd}\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        private fun tokenSimilarity(a: String, b: String): Double {
            if (a.isBlank() || b.isBlank()) return 0.0
            if (a == b) return 1.0
            val aNoThe = a.removePrefix("the ").trim()
            val bNoThe = b.removePrefix("the ").trim()
            if (aNoThe == bNoThe) return 0.98
            val aCompact = a.replace(" ", "")
            val bCompact = b.replace(" ", "")
            if (aCompact.length >= 6 && aCompact == bCompact) return 0.97
            val minLen = min(a.length, b.length)
            val maxLen = max(a.length, b.length)
            if (minLen >= 8 && minLen.toDouble() / maxLen >= 0.75 && (a.contains(b) || b.contains(a))) {
                return 0.90
            }
            val ta = a.split(" ").filter { it.isNotBlank() }.toSet()
            val tb = b.split(" ").filter { it.isNotBlank() }.toSet()
            if (ta.isEmpty() || tb.isEmpty()) return 0.0
            val inter = ta.intersect(tb).size.toDouble()
            val union = ta.union(tb).size.toDouble()
            return inter / union
        }

        fun parsePublicationStatus(status: String, completed: Boolean): String {
            val head = status.lines().take(2).joinToString(" ").lowercase()
            return when {
                head.contains("cancelled") || head.contains("canceled") || head.contains("discontinued") || head.contains("axed") -> "CANCELLED"
                head.contains("hiatus") -> "HIATUS"
                head.contains("ongoing") -> "RELEASING"
                completed || head.contains("complete") -> "FINISHED"
                else -> "RELEASING"
            }
        }

        fun parseChaptersFromStatus(status: String): Int? {
            if (status.isBlank()) return null
            // Look at first 2 lines for patterns like "250 Chapters (Ongoing)", "Prologue + 244 Chapters", "120 Chapters (Complete)"
            val head = status.lines().take(3).joinToString(" ")
            val directMatches = Regex("(\\d{1,5})\\+?\\s*Chapters?", RegexOption.IGNORE_CASE)
                .findAll(head)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .toList()
            // Also check range endings like "(176-225)" or "(226-)" in the full status text
            val rangeMatches = Regex("\\(\\d+\\s*-\\s*(\\d{1,5})\\)")
                .findAll(status)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .toList()
            return (directMatches + rangeMatches).filter { it in 1..20000 }.maxOrNull()
        }
    }
}
