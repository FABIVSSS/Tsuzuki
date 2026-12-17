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
            val parsed = json.parseToJsonElement(bodyStr).jsonObject
            val errors = parsed["errors"]?.jsonArray
            if (errors != null && errors.isNotEmpty()) {
                val msg = errors.first().jsonObject["message"]?.jsonPrimitive?.contentOrNull ?: "Errore AniList"
                throw IllegalStateException(msg)
            }
            parsed["data"]?.jsonObject ?: buildJsonObject {}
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
        val arr = data["MediaTagCollection"]?.jsonArray ?: return emptyList()
        return arr.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { s -> s.isNotBlank() } }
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
        val mediaArr = data["Page"]?.jsonObject?.get("media")?.jsonArray ?: return emptyList()
        return mediaArr.mapNotNull { parseMedia(it.jsonObject) }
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
        val viewer = data["Viewer"]?.jsonObject
            ?: throw IllegalStateException("Token AniList non valido")
        return AniListAccount(
            username = viewer["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            userId = viewer["id"]?.jsonPrimitive?.intOrNull,
            avatarUrl = viewer["avatar"]?.jsonObject?.get("large")?.jsonPrimitive?.contentOrNull,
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
        val lists = data["MediaListCollection"]?.jsonObject?.get("lists")?.jsonArray ?: return emptyList()

        val map = LinkedHashMap<Int, MangaEntry>()
        for (listEl in lists) {
            val entries = listEl.jsonObject["entries"]?.jsonArray ?: continue
            for (entryEl in entries) {
                val e = entryEl.jsonObject
                val mediaObj = e["media"]?.jsonObject ?: continue
                val base = parseMedia(mediaObj) ?: continue
                val updatedSec = e["updatedAt"]?.jsonPrimitive?.longOrNull ?: 0L
                val entry = base.copy(
                    aniListEntryId = e["id"]?.jsonPrimitive?.intOrNull,
                    status = ReadingStatus.fromAniList(e["status"]?.jsonPrimitive?.contentOrNull),
                    progress = e["progress"]?.jsonPrimitive?.intOrNull ?: 0,
                    progressVolumes = e["progressVolumes"]?.jsonPrimitive?.intOrNull ?: 0,
                    score = e["score"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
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
        return data["SaveMediaListEntry"]?.jsonObject?.get("id")?.jsonPrimitive?.intOrNull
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
        val id = m["id"]?.jsonPrimitive?.intOrNull ?: return null
        val titleObj = m["title"]?.jsonObject
        val title = titleObj?.get("english")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: titleObj?.get("romaji")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: titleObj?.get("native")?.jsonPrimitive?.contentOrNull
            ?: "Senza titolo"
        val coverObj = m["coverImage"]?.jsonObject
        val cover = coverObj?.get("extraLarge")?.jsonPrimitive?.contentOrNull
            ?: coverObj?.get("large")?.jsonPrimitive?.contentOrNull
        val rawDesc = m["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val cleanDesc = rawDesc
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]*>"), "")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&#39;", "'")
            .trim()
        val genres = m["genres"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
        val synonyms = m["synonyms"]?.jsonArray
            ?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim()?.takeIf { s -> s.isNotBlank() } }
            ?: emptyList()

        return MangaEntry(
            id = id,
            title = title,
            romajiTitle = titleObj?.get("romaji")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
            nativeTitle = titleObj?.get("native")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
            synonyms = synonyms,
            mediaFormat = m["format"]?.jsonPrimitive?.contentOrNull,
            coverUrl = cover,
            bannerUrl = m["bannerImage"]?.jsonPrimitive?.contentOrNull,
            description = cleanDesc,
            origin = MangaOrigin.fromCountry(m["countryOfOrigin"]?.jsonPrimitive?.contentOrNull),
            publicationStatus = m["status"]?.jsonPrimitive?.contentOrNull ?: "RELEASING",
            totalChapters = m["chapters"]?.jsonPrimitive?.intOrNull,
            totalVolumes = m["volumes"]?.jsonPrimitive?.intOrNull,
            meanScore = m["meanScore"]?.jsonPrimitive?.intOrNull,
            genres = genres
        )
    }
}
