package com.tsuzuki.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class AniListApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val endpoint = "https://graphql.anilist.co"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private suspend fun executeGraphQl(
        query: String,
        variables: JsonObject = buildJsonObject {},
        token: String? = null
    ): JsonObject = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("query", query)
            put("variables", variables)
        }.toString()

        val reqBuilder = Request.Builder()
            .url(endpoint)
            .post(payload.toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")

        if (!token.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $token")
        }

        client.newCall(reqBuilder.build()).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("AniList HTTP ${resp.code}: ${bodyStr.take(200)}")
            }
            val parsed = json.parseToJsonElement(bodyStr) as? JsonObject ?: buildJsonObject {}
            val errors = parsed["errors"] as? JsonArray
            if (errors != null && errors.isNotEmpty()) {
                val msg = ((errors.first() as? JsonObject)?.get("message") as? JsonPrimitive)?.contentOrNull ?: "Errore AniList"
                throw IllegalStateException(msg)
            }
            (parsed["data"] as? JsonObject) ?: buildJsonObject {}
        }
    }

    suspend fun fetchMediaTags(): List<String> {
        val query = """
            query {
              MediaTagCollection {
                name
              }
            }
        """.trimIndent()
        val data = executeGraphQl(query)
        val arr = data["MediaTagCollection"] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { ((it as? JsonObject)?.get("name") as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { s -> s.isNotBlank() } }
            .distinct()
            .sorted()
    }

    suspend fun searchManga(
        search: String? = null,
        countryOfOrigin: String? = null,
        includedGenres: List<String> = emptyList(),
        excludedGenres: List<String> = emptyList(),
        includedTags: List<String> = emptyList(),
        excludedTags: List<String> = emptyList(),
        statuses: List<String> = emptyList(),
        excludedStatuses: List<String> = emptyList(),
        formats: List<String> = emptyList(),
        sort: String = "TRENDING_DESC",
        page: Int = 1,
        perPage: Int = 30
    ): List<MangaEntry> {
        val query = """
            query (
              ${'$'}page: Int,
              ${'$'}perPage: Int,
              ${'$'}search: String,
              ${'$'}country: CountryCode,
              ${'$'}genreIn: [String],
              ${'$'}genreNotIn: [String],
              ${'$'}tagIn: [String],
              ${'$'}tagNotIn: [String],
              ${'$'}statusIn: [MediaStatus],
              ${'$'}statusNotIn: [MediaStatus],
              ${'$'}formatIn: [MediaFormat],
              ${'$'}sort: [MediaSort]
            ) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                media(
                  type: MANGA,
                  search: ${'$'}search,
                  countryOfOrigin: ${'$'}country,
                  genre_in: ${'$'}genreIn,
                  genre_not_in: ${'$'}genreNotIn,
                  tag_in: ${'$'}tagIn,
                  tag_not_in: ${'$'}tagNotIn,
                  status_in: ${'$'}statusIn,
                  status_not_in: ${'$'}statusNotIn,
                  format_in: ${'$'}formatIn,
                  sort: ${'$'}sort
                ) {
                  id
                  title { romaji english native }
                  synonyms
                  coverImage { extraLarge large }
                  bannerImage
                  description(asHtml: false)
                  countryOfOrigin
                  format
                  status
                  chapters
                  volumes
                  meanScore
                  genres
                }
              }
            }
        """.trimIndent()

        val vars = buildJsonObject {
            put("page", page)
            put("perPage", perPage)
            put("sort", buildJsonArray { add(sort) })
            if (!search.isNullOrBlank()) put("search", search.trim())
            if (!countryOfOrigin.isNullOrBlank()) put("country", countryOfOrigin)
            if (includedGenres.isNotEmpty()) put("genreIn", buildJsonArray { includedGenres.forEach { add(it) } })
            if (excludedGenres.isNotEmpty()) put("genreNotIn", buildJsonArray { excludedGenres.forEach { add(it) } })
            if (includedTags.isNotEmpty()) put("tagIn", buildJsonArray { includedTags.forEach { add(it) } })
            if (excludedTags.isNotEmpty()) put("tagNotIn", buildJsonArray { excludedTags.forEach { add(it) } })
            if (statuses.isNotEmpty()) put("statusIn", buildJsonArray { statuses.forEach { add(it) } })
            if (excludedStatuses.isNotEmpty()) put("statusNotIn", buildJsonArray { excludedStatuses.forEach { add(it) } })
            if (formats.isNotEmpty()) put("formatIn", buildJsonArray { formats.forEach { add(it) } })
        }

        val data = executeGraphQl(query, vars)
        val mediaArr = (data["Page"] as? JsonObject)?.get("media") as? JsonArray ?: return emptyList()
        return mediaArr.mapNotNull { (it as? JsonObject)?.let(::parseMedia) }
    }

    suspend fun fetchViewer(token: String): AniListAccount {
        val query = """
            query {
              Viewer {
                id
                name
                avatar { large }
              }
            }
        """.trimIndent()
        val data = executeGraphQl(query, token = token)
        val viewer = data["Viewer"] as? JsonObject
            ?: throw IllegalStateException("Token AniList non valido")
        return AniListAccount(
            username = (viewer["name"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            userId = (viewer["id"] as? JsonPrimitive)?.intOrNull,
            avatarUrl = ((viewer["avatar"] as? JsonObject)?.get("large") as? JsonPrimitive)?.contentOrNull,
            accessToken = token,
            lastSyncedAt = System.currentTimeMillis()
        )
    }

    suspend fun fetchUserMangaList(
        username: String,
        token: String? = null
    ): List<MangaEntry> {
        val query = """
            query (${'$'}userName: String) {
              MediaListCollection(userName: ${'$'}userName, type: MANGA) {
                lists {
                  entries {
                    id
                    status
                    progress
                    progressVolumes
                    score(format: POINT_10_DECIMAL)
                    updatedAt
                    media {
                      id
                      title { romaji english native }
                      synonyms
                      coverImage { extraLarge large }
                      bannerImage
                      description(asHtml: false)
                      countryOfOrigin
                      format
                      status
                      chapters
                      volumes
                      meanScore
                      genres
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val vars = buildJsonObject {
            put("userName", username.trim())
        }
        val data = executeGraphQl(query, vars, token = token)
        val lists = (data["MediaListCollection"] as? JsonObject)?.get("lists") as? JsonArray ?: return emptyList()

        val map = LinkedHashMap<Int, MangaEntry>()
        for (listEl in lists) {
            val entries = (listEl as? JsonObject)?.get("entries") as? JsonArray ?: continue
            for (entryEl in entries) {
                val e = entryEl as? JsonObject ?: continue
                val mediaObj = e["media"] as? JsonObject ?: continue
                val base = parseMedia(mediaObj) ?: continue
                val updatedSec = (e["updatedAt"] as? JsonPrimitive)?.longOrNull ?: 0L
                val entry = base.copy(
                    aniListEntryId = (e["id"] as? JsonPrimitive)?.intOrNull,
                    status = ReadingStatus.fromAniList((e["status"] as? JsonPrimitive)?.contentOrNull),
                    progress = (e["progress"] as? JsonPrimitive)?.intOrNull ?: 0,
                    progressVolumes = (e["progressVolumes"] as? JsonPrimitive)?.intOrNull ?: 0,
                    score = (e["score"] as? JsonPrimitive)?.doubleOrNull ?: 0.0,
                    updatedAt = if (updatedSec > 0L) updatedSec * 1000L else System.currentTimeMillis()
                )
                map[entry.id] = entry
            }
        }
        return map.values.sortedByDescending { it.updatedAt }
    }

    suspend fun saveMediaListEntry(
        token: String,
        mediaId: Int,
        status: ReadingStatus,
        progress: Int,
        progressVolumes: Int = 0,
        score: Double = 0.0
    ): Int? {
        val mutation = """
            mutation (${'$'}mediaId: Int, ${'$'}status: MediaListStatus, ${'$'}progress: Int, ${'$'}progressVolumes: Int, ${'$'}score: Float) {
              SaveMediaListEntry(mediaId: ${'$'}mediaId, status: ${'$'}status, progress: ${'$'}progress, progressVolumes: ${'$'}progressVolumes, score: ${'$'}score) {
                id
                progress
                status
              }
            }
        """.trimIndent()

        val vars = buildJsonObject {
            put("mediaId", mediaId)
            put("status", status.aniListValue)
            put("progress", progress)
            put("progressVolumes", progressVolumes)
            if (score > 0.0) put("score", score)
        }
        val data = executeGraphQl(mutation, vars, token = token)
        return ((data["SaveMediaListEntry"] as? JsonObject)?.get("id") as? JsonPrimitive)?.intOrNull
    }

    suspend fun deleteMediaListEntry(token: String, entryId: Int) {
        val mutation = """
            mutation (${'$'}id: Int) {
              DeleteMediaListEntry(id: ${'$'}id) {
                deleted
              }
            }
        """.trimIndent()
        val vars = buildJsonObject { put("id", entryId) }
        executeGraphQl(mutation, vars, token = token)
    }

    private fun parseMedia(m: JsonObject): MangaEntry? {
        val id = (m["id"] as? JsonPrimitive)?.intOrNull ?: return null
        val titleObj = m["title"] as? JsonObject
        val title = (titleObj?.get("english") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: (titleObj?.get("romaji") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: (titleObj?.get("native") as? JsonPrimitive)?.contentOrNull
            ?: "Senza titolo"
        val coverObj = m["coverImage"] as? JsonObject
        val cover = (coverObj?.get("extraLarge") as? JsonPrimitive)?.contentOrNull
            ?: (coverObj?.get("large") as? JsonPrimitive)?.contentOrNull
        val rawDesc = (m["description"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val cleanDesc = rawDesc
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]*>"), "")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&#39;", "'")
            .trim()
        val genres = (m["genres"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList()
        val synonyms = (m["synonyms"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { s -> s.isNotBlank() } }
            ?: emptyList()

        return MangaEntry(
            id = id,
            title = title,
            romajiTitle = (titleObj?.get("romaji") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() },
            nativeTitle = (titleObj?.get("native") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() },
            synonyms = synonyms,
            mediaFormat = (m["format"] as? JsonPrimitive)?.contentOrNull,
            coverUrl = cover,
            bannerUrl = (m["bannerImage"] as? JsonPrimitive)?.contentOrNull,
            description = cleanDesc,
            origin = MangaOrigin.fromCountry((m["countryOfOrigin"] as? JsonPrimitive)?.contentOrNull),
            publicationStatus = (m["status"] as? JsonPrimitive)?.contentOrNull ?: "RELEASING",
            totalChapters = (m["chapters"] as? JsonPrimitive)?.intOrNull,
            totalVolumes = (m["volumes"] as? JsonPrimitive)?.intOrNull,
            meanScore = (m["meanScore"] as? JsonPrimitive)?.intOrNull,
            genres = genres
        )
    }
}
