package com.jdmakes.yolker.share

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.jdmakes.yolker.data.db.MediaItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

sealed interface ShareOutcome {
    data class Ready(val chooserIntent: Intent) : ShareOutcome
    data class Error(val message: String) : ShareOutcome
}

sealed interface ExportOutcome {
    data object Saved : ExportOutcome
    data class Error(val message: String) : ExportOutcome
}

class ShareHelper(private val context: Context) {
    private val appContext = context.applicationContext
    private val authority = "${appContext.packageName}.fileprovider"

    suspend fun prepareShareIntent(
        stickers: List<MediaItemEntity>,
        chooserTitle: String = "Share sticker",
        newTask: Boolean = false,
    ): ShareOutcome = withContext(Dispatchers.IO) {
        if (stickers.isEmpty()) {
            return@withContext ShareOutcome.Error("Nothing selected to share.")
        }

        val shareDir = prepareShareDir()
        val stagedUris = ArrayList<Uri>(stickers.size)
        stickers.forEachIndexed { index, item ->
            val safeName = sanitizeFileName(item.displayName, index)
            val outFile = File(shareDir, safeName)
            if (copyUriToFile(Uri.parse(item.uri), outFile)) {
                stagedUris.add(FileProvider.getUriForFile(appContext, authority, outFile))
            } else {
                outFile.delete()
            }
        }

        if (stagedUris.isEmpty()) {
            return@withContext ShareOutcome.Error("Couldn't read the selected sticker file(s).")
        }

        val sendIntent = if (stagedUris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = MIME_WEBP
                putExtra(Intent.EXTRA_STREAM, stagedUris.first())
                clipData = ClipData.newRawUri("Sticker", stagedUris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            val clip = ClipData.newRawUri("Stickers", stagedUris.first()).apply {
                for (i in 1 until stagedUris.size) {
                    addItem(ClipData.Item(stagedUris[i]))
                }
            }
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = MIME_WEBP
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, stagedUris)
                clipData = clip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (newTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ShareOutcome.Ready(chooser)
    }

    suspend fun prepareMediaShareIntent(
        sourceUri: String,
        displayName: String,
        mimeType: String,
        chooserTitle: String = "Share media",
    ): ShareOutcome = withContext(Dispatchers.IO) {
        val shareDir = prepareShareDir()
        val safeName = sanitizeMediaFileName(displayName, index = 0)
        val outFile = File(shareDir, safeName)
        if (!copyUriToFile(Uri.parse(sourceUri), outFile)) {
            outFile.delete()
            return@withContext ShareOutcome.Error("Couldn't read the selected file.")
        }

        val contentUri = FileProvider.getUriForFile(appContext, authority, outFile)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, contentUri)
            clipData = ClipData.newRawUri(displayName, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ShareOutcome.Ready(chooser)
    }

    suspend fun exportSticker(
        sourceUri: String,
        destinationUri: Uri,
    ): ExportOutcome = exportFile(sourceUri, destinationUri, itemLabel = "sticker")

    suspend fun exportFile(
        sourceUri: String,
        destinationUri: Uri,
        itemLabel: String = "file",
    ): ExportOutcome = withContext(Dispatchers.IO) {
        try {
            val resolver = appContext.contentResolver
            val bytesCopied = resolver.openInputStream(Uri.parse(sourceUri))?.use { input ->
                resolver.openOutputStream(destinationUri, "wt")?.use { output ->
                    input.copyTo(output)
                }
            }
            if (bytesCopied == null || bytesCopied <= 0L) {
                ExportOutcome.Error("Couldn't read or write the $itemLabel file.")
            } else {
                ExportOutcome.Saved
            }
        } catch (_: SecurityException) {
            ExportOutcome.Error("Permission denied while saving $itemLabel.")
        } catch (t: Throwable) {
            ExportOutcome.Error(t.message ?: "Failed to export $itemLabel.")
        }
    }

    fun launchChooser(
        launcherContext: Context,
        chooserIntent: Intent,
    ): String? = try {
        launcherContext.startActivity(chooserIntent)
        null
    } catch (_: ActivityNotFoundException) {
        "No app found to handle sharing."
    }

    private fun prepareShareDir(): File {
        val shareDir = File(appContext.cacheDir, SHARE_DIR).apply { mkdirs() }
        shareDir.listFiles()?.forEach { it.delete() }
        return shareDir
    }

    private fun copyUriToFile(sourceUri: Uri, targetFile: File): Boolean = try {
        val bytes = appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(targetFile).use { output -> input.copyTo(output) }
        } ?: 0L
        bytes > 0L && targetFile.length() > 0L
    } catch (_: Throwable) {
        false
    }

    companion object {
        private const val SHARE_DIR = "share"
        private const val MIME_WEBP = "image/webp"

        fun sanitizeFileName(rawName: String, index: Int): String {
            val base = rawName.substringAfterLast('/').substringAfterLast('\\')
            val cleaned = base.replace("..", "_")
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .trim('_')
                .ifBlank { "sticker.webp" }
            val withExt = if (cleaned.endsWith(".webp", ignoreCase = true)) cleaned else "$cleaned.webp"
            return "${index}_$withExt"
        }

        fun sanitizeMediaFileName(rawName: String, index: Int): String {
            val base = rawName.substringAfterLast('/').substringAfterLast('\\')
            val cleaned = base.replace("..", "_")
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .trim('_')
                .ifBlank { "media" }
            return "${index}_$cleaned"
        }
    }
}
