package com.tsuzuki.app.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val versionTag: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String
)

class GitHubUpdater(
    private val owner: String = "FABIVSSS",
    private val repo: String = "Tsuzuki"
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(currentVersion: String): ReleaseInfo? = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("https://api.github.com/repos/$owner/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Tsuzuki-Android/$currentVersion")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val body = resp.body?.string().orEmpty()
            val obj = json.parseToJsonElement(body) as? JsonObject ?: return@withContext null
            val tag = (obj["tag_name"] as? JsonPrimitive)?.contentOrNull ?: return@withContext null
            if (!isNewerVersion(tag, currentVersion)) return@withContext null

            val assets = obj["assets"] as? JsonArray ?: return@withContext null
            val apkAsset = assets.mapNotNull { it as? JsonObject }.firstOrNull { asset ->
                val name = (asset["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                name.endsWith(".apk", ignoreCase = true)
            } ?: return@withContext null

            val url = (apkAsset["browser_download_url"] as? JsonPrimitive)?.contentOrNull ?: return@withContext null
            val name = (apkAsset["name"] as? JsonPrimitive)?.contentOrNull ?: "Tsuzuki-$tag.apk"
            val notes = (obj["body"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()

            ReleaseInfo(
                versionTag = tag,
                notes = notes,
                apkUrl = url,
                apkName = name
            )
        }
    }

    suspend fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean previous cached APKs
        updatesDir.listFiles()?.forEach { it.delete() }
        val target = File(updatesDir, release.apkName)

        val req = Request.Builder()
            .url(release.apkUrl)
            .header("User-Agent", "Tsuzuki-Android")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Download HTTP ${resp.code}")
            val body = resp.body ?: throw IllegalStateException("Corpo risposta vuoto")
            val totalBytes = body.contentLength()
            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buf = ByteArray(16 * 1024)
                    var downloaded = 0L
                    var read: Int
                    while (input.read(buf).also { read = it } != -1) {
                        output.write(buf, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    onProgress(1f)
                }
            }
        }
        target
    }

    fun launchInstaller(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    companion object {
        fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
            val remote = parseSemver(remoteTag)
            val current = parseSemver(currentVersion)
            val maxLen = maxOf(remote.size, current.size)
            for (i in 0 until maxLen) {
                val r = remote.getOrElse(i) { 0 }
                val c = current.getOrElse(i) { 0 }
                if (r != c) return r > c
            }
            return false
        }

        private fun parseSemver(raw: String): List<Int> {
            return raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore("-")
                .split(".")
                .map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        }
    }
}
