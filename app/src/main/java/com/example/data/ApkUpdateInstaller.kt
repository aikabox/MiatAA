package com.example.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Downloads a release APK from GitHub Releases into cache/updates and launches
 * the stock Android package installer passing the classic KingInstaller attribution extras:
 *  - Intent.EXTRA_INSTALLER_PACKAGE_NAME = "com.android.vending"
 *  - Intent.EXTRA_NOT_UNKNOWN_SOURCE = true
 * Optionally wraps the intent in Intent.createChooser (Oppo / Realme / OnePlus mode).
 */
object ApkUpdateInstaller {
    private const val APK_MIME = "application/vnd.android.package-archive"
    private const val PLAY_STORE_PACKAGE = "com.android.vending"
    private const val MAX_REDIRECTS = 5

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        suggestedFileName: String?,
        onProgress: (Float?) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!ReleaseChecker.isAllowedGitHubDownloadUrl(downloadUrl)) {
            return@withContext Result.failure(IllegalArgumentException("URL download non valido."))
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean up older downloaded APKs to keep cache lean
        updatesDir.listFiles()?.forEach { old -> runCatching { old.delete() } }

        val safeName = (suggestedFileName ?: "MiatAA-update.apk")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
        val targetFile = File(updatesDir, safeName)

        var conn: HttpURLConnection? = null
        try {
            var currentUrl = downloadUrl
            var redirects = 0
            while (true) {
                if (!ReleaseChecker.isAllowedGitHubDownloadUrl(currentUrl)) {
                    return@withContext Result.failure(SecurityException("Redirect non consentito."))
                }
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 10_000
                    readTimeout = 20_000
                    setRequestProperty("User-Agent", "MiatAA-Updater")
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location")
                        ?: return@withContext Result.failure(IllegalStateException("Redirect senza destinazione."))
                    conn.disconnect()
                    redirects++
                    if (redirects > MAX_REDIRECTS) {
                        return@withContext Result.failure(IllegalStateException("Troppi redirect."))
                    }
                    currentUrl = URL(URL(currentUrl), location).toString()
                    continue
                }
                if (code !in 200..299) {
                    return@withContext Result.failure(IllegalStateException("Download fallito (HTTP $code)."))
                }
                break
            }

            val totalBytes = conn.contentLengthLong
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        } else {
                            onProgress(null)
                        }
                    }
                    output.flush()
                }
            }
            Result.success(targetFile)
        } catch (e: Exception) {
            runCatching { targetFile.delete() }
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    fun launchKingStyleInstall(
        context: Context,
        apkFile: File,
        oppoMode: Boolean
    ): Result<Unit> {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = buildInstallIntent(Intent.ACTION_INSTALL_PACKAGE, uri)
            val launched = tryStartInstaller(context, installIntent, oppoMode)
            if (!launched) {
                val viewIntent = buildInstallIntent(Intent.ACTION_VIEW, uri)
                if (!tryStartInstaller(context, viewIntent, oppoMode)) {
                    return Result.failure(IllegalStateException("Nessun installer disponibile."))
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @Suppress("DEPRECATION")
    private fun buildInstallIntent(action: String, uri: Uri): Intent =
        Intent(action).apply {
            setDataAndType(uri, APK_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            putExtra(Intent.EXTRA_INSTALLER_PACKAGE_NAME, PLAY_STORE_PACKAGE)
        }

    private fun tryStartInstaller(context: Context, intent: Intent, oppoMode: Boolean): Boolean {
        return try {
            if (oppoMode) {
                val chooser = Intent.createChooser(intent, "Scegli Package Installer").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(chooser)
            } else {
                context.startActivity(intent)
            }
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
