package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateCheckResult {
    data object Idle : UpdateCheckResult
    data object Checking : UpdateCheckResult
    data class UpToDate(val latestTag: String) : UpdateCheckResult
    data class UpdateAvailable(
        val latestTag: String,
        val releaseUrl: String,
        val title: String,
        val apkUrl: String? = null,
        val apkName: String? = null,
        val apkSizeBytes: Long = 0L
    ) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object ReleaseChecker {
    const val RELEASES_URL = "https://github.com/aikabox/MiatAA/releases"
    private const val API_LATEST_URL = "https://api.github.com/repos/aikabox/MiatAA/releases/latest"

    fun isAllowedGitHubDownloadUrl(rawUrl: String): Boolean {
        val parsed = runCatching { URL(rawUrl) }.getOrNull() ?: return false
        if (!parsed.protocol.equals("https", ignoreCase = true)) return false
        val host = parsed.host.lowercase()
        return host == "github.com" ||
            host == "objects.githubusercontent.com" ||
            host.endsWith(".githubusercontent.com")
    }

    suspend fun checkLatestRelease(): UpdateCheckResult = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(API_LATEST_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "MiatAA/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code == 404) {
                return@withContext UpdateCheckResult.Error("Nessuna release pubblicata su aikabox/MiatAA.")
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("Risposta GitHub HTTP $code.")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name").trim()
            val htmlUrl = json.optString("html_url").ifBlank { RELEASES_URL }
            val name = json.optString("name").ifBlank { tag }
            if (tag.isBlank()) {
                return@withContext UpdateCheckResult.Error("Tag release non leggibile.")
            }

            var apkUrl: String? = null
            var apkName: String? = null
            var apkSize = 0L
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val assetName = asset.optString("name")
                    val dlUrl = asset.optString("browser_download_url")
                    if (assetName.endsWith(".apk", ignoreCase = true) && isAllowedGitHubDownloadUrl(dlUrl)) {
                        apkUrl = dlUrl
                        apkName = assetName
                        apkSize = asset.optLong("size", 0L)
                        break
                    }
                }
            }

            if (isNewerTag(tag, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)) {
                UpdateCheckResult.UpdateAvailable(
                    latestTag = tag,
                    releaseUrl = htmlUrl,
                    title = name,
                    apkUrl = apkUrl,
                    apkName = apkName,
                    apkSizeBytes = apkSize
                )
            } else {
                UpdateCheckResult.UpToDate(tag)
            }
        } catch (_: Exception) {
            UpdateCheckResult.Error("Impossibile contattare GitHub (verifica connessione internet).")
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Compares tags such as "v1.2.0-b3" or "v1.2.0" against the running app's versionName and versionCode.
     */
    private fun isNewerTag(tag: String, currentVersion: String, currentBuild: Int): Boolean {
        val clean = tag.removePrefix("v").removePrefix("V")
        val versionPart = clean.substringBefore("-b").substringBefore("-")
        val buildPart = Regex("""-b(\d+)""").find(clean)?.groupValues?.getOrNull(1)?.toIntOrNull()

        val remoteNums = versionPart.split(".").mapNotNull { it.toIntOrNull() }
        val localNums = currentVersion.split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(remoteNums.size, localNums.size)
        for (i in 0 until maxLen) {
            val r = remoteNums.getOrElse(i) { 0 }
            val l = localNums.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return if (buildPart != null) buildPart > currentBuild else false
    }
}
