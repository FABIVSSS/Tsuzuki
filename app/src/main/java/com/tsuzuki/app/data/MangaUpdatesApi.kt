package com.tsuzuki.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import kotlin.math.max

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

    suspend fun searchSeries(query: String, perPage: Int = 15): List<MangaEntry> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext emptyList()

        val payload = buildJsonObject {
            put("search", clean)
            put("perpage", perPage)
        }.toString()

        val req = Request.Builder()
            .url("$baseUrl/series/search")
            .post(payload.toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
            .header("User-Agent", "Tsuzuki/1.2")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext emptyList()
            val bodyStr = resp.body?.string().orEmpty()
            val root = json.parseToJsonElement(bodyStr).jsonObject
            val results = root["results"]?.jsonArray ?: return@withContext emptyList()
            results.mapNotNull { el ->
                val rec = el.jsonObject["record"]?.jsonObject ?: return@mapNotNull null
                parseSearchRecord(rec)
            }
        }
    }

    suspend fun fetchSeriesChapters(seriesId: Long): MangaUpdatesChapterInfo? = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/series/$seriesId")
            .get()
            .header("Accept", "application/json")
            .header("User-Agent", "Tsuzuki/1.2")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val bodyStr = resp.body?.string().orEmpty()
            val obj = json.parseToJsonElement(bodyStr).jsonObject
            val latestField = obj["latest_chapter"]?.jsonPrimitive?.intOrNull
            val statusStr = obj["status"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val statusChapters = parseChaptersFromStatus(statusStr)
            val completed = obj["completed"]?.jsonPrimitive?.booleanOrNull ?: false
            val best = listOfNotNull(latestField, statusChapters).filter { it > 0 }.maxOrNull()
            val pubStatus = parsePublicationStatus(statusStr, completed)
            MangaUpdatesChapterInfo(
                seriesId = seriesId,
                latestChapters = best,
                completed = completed,
                publicationStatus = pubStatus
            )
        }
    }

    suspend fun findLatestChaptersFor(
        title: String,
        nativeTitle: String? = null,
        knownMuId: Long? = null
    ): MangaUpdatesChapterInfo? {
        if (knownMuId != null) {
            return fetchSeriesChapters(knownMuId)
        }
        val candidates = searchSeries(title, perPage = 8)
        val best = pickBestMatch(title, nativeTitle, candidates)
            ?: nativeTitle?.takeIf { it.isNotBlank() }?.let { nat ->
                pickBestMatch(title, nat, searchSeries(nat, perPage = 6))
            }
            ?: return null
        val muId = best.mangaUpdatesId ?: return null
        return fetchSeriesChapters(muId)
    }

    private fun parseSearchRecord(rec: JsonObject): MangaEntry? {
        val type = rec["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (type.equals("Novel", ignoreCase = true)) return null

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
        title: String,
        nativeTitle: String?,
        candidates: List<MangaEntry>
    ): MangaEntry? {
        val normTitle = normalizeTitle(title)
        val normNative = nativeTitle?.let { normalizeTitle(it) }
        var best: MangaEntry? = null
        var bestScore = 0.0
        for (c in candidates) {
            val nc = normalizeTitle(c.title)
            val s1 = tokenSimilarity(normTitle, nc)
            val s2 = if (!normNative.isNullOrBlank()) tokenSimilarity(normNative, nc) else 0.0
            val score = max(s1, s2)
            if (score > bestScore) {
                bestScore = score
                best = c
            }
        }
        return if (bestScore >= 0.70) best else null
    }

    companion object {
        fun localIdForMu(seriesId: Long): Int {
            val mixed = ((seriesId xor (seriesId ushr 32)).toInt() and 0x7fffffff).coerceAtLeast(1)
            return -mixed
        }

        fun normalizeTitle(raw: String): String {
            return raw.lowercase()
                .replace(Regex("\\((official|colored|manhwa|manhua|manga|webtoon|full color)\\)"), " ")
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
            if (a.length >= 10 && (a.contains(b) || b.contains(a))) return 0.90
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
