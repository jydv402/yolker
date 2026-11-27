package com.jdmakes.yolker.ime

import android.content.ClipDescription
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import com.jdmakes.yolker.data.db.MediaItemEntity
import com.jdmakes.yolker.share.ShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

sealed interface ImeCommitResult {
    data object Committed : ImeCommitResult
    data object UnsupportedByApp : ImeCommitResult
    data object RejectedByApp : ImeCommitResult
    data object FileUnavailable : ImeCommitResult
}

object ImeCommitHelper {
    private const val IME_CACHE_DIR = "ime_commit"
    private const val CACHE_TTL_MS = 60_000L
    const val MIME_WHATSAPP_STICKER = "image/webp.wasticker"
    const val MIME_WEBP = "image/webp"

    fun resolveTargetMimeType(supportedMimes: Array<String>): String? = when {
        supportedMimes.any { it.equals(MIME_WHATSAPP_STICKER, ignoreCase = true) } -> MIME_WHATSAPP_STICKER
        supportedMimes.any { it.equals(MIME_WEBP, ignoreCase = true) || it == "image/*" } -> MIME_WEBP
        else -> null
    }

    suspend fun commitSticker(
        context: Context,
        editorInfo: EditorInfo?,
        inputConnection: InputConnection?,
        sticker: MediaItemEntity,
    ): ImeCommitResult {
        if (editorInfo == null || inputConnection == null) {
            return ImeCommitResult.UnsupportedByApp
        }
        val targetMime = resolveTargetMimeType(EditorInfoCompat.getContentMimeTypes(editorInfo))
            ?: return ImeCommitResult.UnsupportedByApp

        val stagedFile = stageStickerFile(context, sticker)
            ?: return ImeCommitResult.FileUnavailable

        val appContext = context.applicationContext
        val contentUri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            stagedFile,
        )

        editorInfo.packageName?.let { hostPkg ->
            runCatching {
                appContext.grantUriPermission(
                    hostPkg,
                    contentUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }

        val inputContent = InputContentInfoCompat(
            contentUri,
            ClipDescription("Sticker", arrayOf(targetMime)),
            null,
        )
        val committed = InputConnectionCompat.commitContent(
            inputConnection,
            editorInfo,
            inputContent,
            InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
            null,
        )
        return if (committed) ImeCommitResult.Committed else ImeCommitResult.RejectedByApp
    }

    private suspend fun stageStickerFile(
        context: Context,
        sticker: MediaItemEntity,
    ): File? = withContext(Dispatchers.IO) {
        val dir = File(context.applicationContext.cacheDir, IME_CACHE_DIR).apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - CACHE_TTL_MS
        dir.listFiles()?.forEach { old ->
            if (old.lastModified() < cutoff) old.delete()
        }

        val fileName = "${System.currentTimeMillis()}_${ShareHelper.sanitizeFileName(sticker.displayName, 0)}"
        val outFile = File(dir, fileName)
        try {
            val bytes = context.applicationContext.contentResolver.openInputStream(Uri.parse(sticker.uri))?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            } ?: 0L
            if (bytes > 0L && outFile.length() > 0L) outFile else {
                outFile.delete()
                null
            }
        } catch (_: Throwable) {
            outFile.delete()
            null
        }
    }
}
