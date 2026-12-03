package com.jdmakes.yolker.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

data class AvailableUpdate(
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val publishedAtIso: String,
    val htmlUrl: String,
    val apkAsset: ReleaseApkAsset?,
)

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class UpdateAvailable(val update: AvailableUpdate) : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

class AppUpdateRepository(
    context: Context,
    private val latestReleaseEndpoint: String = DEFAULT_LATEST_RELEASE_URL,
) {
    private val appContext = context.applicationContext

    suspend fun checkLatestRelease(
        currentVersion: String,
        supportedAbis: List<String>,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(latestReleaseEndpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "Yolker-Android/$currentVersion")
            }
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                return@withContext UpdateCheckResult.Failed(
                    "GitHub returned HTTP $statusCode while checking for updates.",
                )
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            parseReleaseJson(
                jsonBody = body,
                currentVersion = currentVersion,
                supportedAbis = supportedAbis,
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ioe: IOException) {
            UpdateCheckResult.Failed(
                ioe.message?.takeIf { it.isNotBlank() } ?: "Could not reach GitHub Releases.",
            )
        } catch (t: Throwable) {
            UpdateCheckResult.Failed(t.message ?: "Update check failed.")
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun clearDownloadedApks(): Int = withContext(Dispatchers.IO) {
        clearUpdatesDir(File(appContext.cacheDir, UPDATES_DIR_NAME))
    }

    suspend fun downloadApk(
        asset: ReleaseApkAsset,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val updatesDir = File(appContext.cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }
        // Keep only the current download under cacheDir/updates.
        clearUpdatesDir(updatesDir)

        val safeFileName = asset.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val partFile = File(updatesDir, "$safeFileName.part")
        val finalFile = File(updatesDir, safeFileName)

        var connection: HttpURLConnection? = null
        try {
            connection = openFollowingRedirects(asset.downloadUrl)
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                return@withContext Result.failure(
                    IOException("Download failed with HTTP $statusCode."),
                )
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: asset.sizeBytes
            var downloaded = 0L
            var lastReportedBytes = 0L
            onProgress(0L, totalBytes)

            connection.inputStream.use { input ->
                partFile.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded - lastReportedBytes >= PROGRESS_STEP_BYTES ||
                            (totalBytes > 0L && downloaded >= totalBytes)
                        ) {
                            lastReportedBytes = downloaded
                            onProgress(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded <= 0L) {
                partFile.delete()
                return@withContext Result.failure(IOException("Downloaded APK file was empty."))
            }

            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            val contentUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                finalFile,
            )
            Result.success(contentUri)
        } catch (ce: CancellationException) {
            partFile.delete()
            finalFile.delete()
            throw ce
        } catch (t: Throwable) {
            partFile.delete()
            finalFile.delete()
            Result.failure(t)
        } finally {
            connection?.disconnect()
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createInstallIntent(apkUri: Uri): Intent {
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createUnknownSourcesIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    private fun openFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = TIMEOUT_MS
                readTimeout = DOWNLOAD_READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "Yolker-Android")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect response missing Location header.")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IOException("Too many HTTP redirects while downloading APK.")
    }

    companion object {
        const val DEFAULT_LATEST_RELEASE_URL =
            "https://api.github.com/repos/jydv402/yolker/releases/latest"
        private const val UPDATES_DIR_NAME = "updates"
        private const val TIMEOUT_MS = 10_000
        private const val DOWNLOAD_READ_TIMEOUT_MS = 20_000
        private const val MAX_REDIRECTS = 5
        private const val PROGRESS_STEP_BYTES = 48 * 1024L

        internal fun clearUpdatesDir(updatesDir: File): Int {
            if (!updatesDir.exists()) return 0
            var deletedCount = 0
            updatesDir.listFiles()?.forEach { entry ->
                val deleted = runCatching { entry.deleteRecursively() }.getOrDefault(false)
                if (deleted) deletedCount++
            }
            return deletedCount
        }

        fun parseReleaseJson(
            jsonBody: String,
            currentVersion: String,
            supportedAbis: List<String>,
        ): UpdateCheckResult {
            return try {
                val json = JSONObject(jsonBody)
                if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                    return UpdateCheckResult.UpToDate
                }
                val tagName = json.optString("tag_name").trim()
                val parsedRemote = AppVersion.parseSemVer(tagName)
                    ?: return UpdateCheckResult.UpToDate
                if (!AppVersion.isNewerVersion(currentVersion, tagName)) {
                    return UpdateCheckResult.UpToDate
                }

                val assetsJson = json.optJSONArray("assets")
                val assets = buildList {
                    if (assetsJson != null) {
                        for (index in 0 until assetsJson.length()) {
                            val item = assetsJson.optJSONObject(index) ?: continue
                            val name = item.optString("name").trim()
                            val url = item.optString("browser_download_url").trim()
                            val size = item.optLong("size", 0L)
                            if (name.isNotEmpty() && url.isNotEmpty()) {
                                add(ReleaseApkAsset(name = name, downloadUrl = url, sizeBytes = size))
                            }
                        }
                    }
                }

                val matchedAsset = ReleaseAssetMatcher.selectBestApkAsset(assets, supportedAbis)
                val title = json.optString("name").trim().ifEmpty { tagName }
                val notes = json.optString("body").trim()
                val publishedAt = json.optString("published_at").trim()
                val htmlUrl = json.optString("html_url").trim()
                    .ifEmpty { "https://github.com/jydv402/yolker/releases/latest" }

                UpdateCheckResult.UpdateAvailable(
                    AvailableUpdate(
                        tagName = tagName,
                        versionName = parsedRemote.toString(),
                        title = title,
                        releaseNotes = notes,
                        publishedAtIso = publishedAt,
                        htmlUrl = htmlUrl,
                        apkAsset = matchedAsset,
                    ),
                )
            } catch (t: Throwable) {
                UpdateCheckResult.Failed(t.message ?: "Failed to parse GitHub release response.")
            }
        }
    }
}
