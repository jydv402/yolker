package com.jdmakes.yolker.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface FolderAccessState {
    data object NotPicked : FolderAccessState
    data object PermissionRevoked : FolderAccessState
    data object FolderUnavailable : FolderAccessState
    data class Ready(val treeUri: Uri) : FolderAccessState
}

sealed interface PickFolderResult {
    data class Accepted(val treeUri: Uri) : PickFolderResult
    data class WrongFolder(val selectedName: String?) : PickFolderResult
    data class Failed(val message: String) : PickFolderResult
}

sealed interface ScanOutcome {
    data class Success(val items: List<ScannedSticker>) : ScanOutcome
    data object PermissionLost : ScanOutcome
    data class Error(val message: String) : ScanOutcome
}

enum class MediaKind {
    Image,
    Video,
    Audio,
}

data class ScannedMediaFile(
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val kind: MediaKind,
)

sealed interface MediaScanOutcome {
    data class Success(val items: List<ScannedMediaFile>) : MediaScanOutcome
    data object PermissionLost : MediaScanOutcome
    data class Error(val message: String) : MediaScanOutcome
}

class SafScanner(
    private val context: Context,
    private val prefsStore: PrefsStore,
) {
    private val contentResolver = context.applicationContext.contentResolver

    fun initialFolderUriHint(folder: WhatsAppMediaFolder): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            DocumentsContract.buildDocumentUri(
                EXTERNAL_STORAGE_AUTHORITY,
                folder.initialDocumentId,
            )
        } else {
            null
        }

    fun initialStickersUriHint(): Uri? = initialFolderUriHint(WhatsAppMediaFolder.Stickers)

    suspend fun inspectAndPersistPickedTree(uri: Uri): PickFolderResult =
        inspectAndPersistPickedTree(WhatsAppMediaFolder.Stickers, uri)

    suspend fun inspectAndPersistPickedTree(
        folder: WhatsAppMediaFolder,
        uri: Uri,
    ): PickFolderResult = withContext(Dispatchers.IO) {
        val displayName = queryTreeRootName(uri)
        if (!isRequiredFolderName(folder, displayName)) {
            return@withContext PickFolderResult.WrongFolder(displayName)
        }

        val previousUri = prefsStore.loadTreeUri(folder)?.let(Uri::parse)
        try {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (se: SecurityException) {
            return@withContext PickFolderResult.Failed(
                se.message ?: "Could not persist read permission for ${folder.requiredFolderName}.",
            )
        }

        if (previousUri != null && previousUri != uri) {
            runCatching {
                contentResolver.releasePersistableUriPermission(
                    previousUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }
        prefsStore.saveTreeUri(folder, uri.toString())
        PickFolderResult.Accepted(uri)
    }

    suspend fun checkAccess(): FolderAccessState = checkAccess(WhatsAppMediaFolder.Stickers)

    suspend fun checkAccess(folder: WhatsAppMediaFolder): FolderAccessState = withContext(Dispatchers.IO) {
        val saved = prefsStore.loadTreeUri(folder) ?: return@withContext FolderAccessState.NotPicked
        val uri = runCatching { Uri.parse(saved) }.getOrNull()
            ?: return@withContext FolderAccessState.FolderUnavailable

        val hasGrant = contentResolver.persistedUriPermissions.any { perm ->
            perm.uri == uri && perm.isReadPermission
        }
        if (!hasGrant) {
            return@withContext FolderAccessState.PermissionRevoked
        }

        val rootName = queryTreeRootName(uri)
        if (!isRequiredFolderName(folder, rootName)) {
            return@withContext FolderAccessState.FolderUnavailable
        }

        FolderAccessState.Ready(uri)
    }

    suspend fun scanStickers(treeUri: Uri): ScanOutcome = withContext(Dispatchers.IO) {
        if (!hasReadGrant(treeUri)) return@withContext ScanOutcome.PermissionLost

        try {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            val results = ArrayList<ScannedSticker>()

            val queried = queryChildren(childrenUri) { docId, displayName, mimeType, sizeBytes, lastModifiedMs ->
                if (!isValidStickerEntry(displayName, mimeType, sizeBytes)) return@queryChildren
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                results.add(
                    ScannedSticker(
                        uri = docUri.toString(),
                        displayName = displayName,
                        sizeBytes = sizeBytes,
                        lastModifiedMs = lastModifiedMs,
                    ),
                )
            }
            if (!queried) {
                return@withContext ScanOutcome.Error("Unable to query WhatsApp Stickers folder.")
            }

            ScanOutcome.Success(results)
        } catch (_: SecurityException) {
            ScanOutcome.PermissionLost
        } catch (t: Throwable) {
            ScanOutcome.Error(t.message ?: "Failed to read stickers folder.")
        }
    }

    suspend fun scanStatuses(treeUri: Uri): MediaScanOutcome = withContext(Dispatchers.IO) {
        if (!hasReadGrant(treeUri)) return@withContext MediaScanOutcome.PermissionLost

        try {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            val results = ArrayList<ScannedMediaFile>()

            val queried = queryChildren(childrenUri) { docId, displayName, mimeType, sizeBytes, lastModifiedMs ->
                val kind = classifyStatusEntry(displayName, mimeType, sizeBytes) ?: return@queryChildren
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                val resolvedMime = when (kind) {
                    MediaKind.Image -> resolveImageMime(displayName, mimeType)
                    MediaKind.Video -> "video/mp4"
                    MediaKind.Audio -> mimeType
                }
                results.add(
                    ScannedMediaFile(
                        uri = docUri.toString(),
                        displayName = displayName,
                        mimeType = resolvedMime,
                        sizeBytes = sizeBytes,
                        lastModifiedMs = lastModifiedMs,
                        kind = kind,
                    ),
                )
            }
            if (!queried) {
                return@withContext MediaScanOutcome.Error("Unable to query .Statuses folder.")
            }

            results.sortWith(
                compareByDescending<ScannedMediaFile> { it.lastModifiedMs }
                    .thenBy { it.displayName },
            )
            MediaScanOutcome.Success(results)
        } catch (_: SecurityException) {
            MediaScanOutcome.PermissionLost
        } catch (t: Throwable) {
            MediaScanOutcome.Error(t.message ?: "Failed to read statuses folder.")
        }
    }

    suspend fun scanNestedMedia(
        treeUri: Uri,
        folder: WhatsAppMediaFolder,
        maxDepth: Int = 2,
    ): MediaScanOutcome = withContext(Dispatchers.IO) {
        if (!hasReadGrant(treeUri)) return@withContext MediaScanOutcome.PermissionLost

        try {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val queue = ArrayDeque<Pair<String, Int>>()
            val visitedDirs = HashSet<String>()
            val results = ArrayList<ScannedMediaFile>()

            queue.add(rootDocId to 0)
            visitedDirs.add(rootDocId)

            while (queue.isNotEmpty()) {
                val (dirDocId, depth) = queue.removeFirst()
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dirDocId)
                val queried = queryChildren(childrenUri) { docId, displayName, mimeType, sizeBytes, lastModifiedMs ->
                    if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (depth < maxDepth && !displayName.startsWith(".") && visitedDirs.add(docId)) {
                            queue.add(docId to (depth + 1))
                        }
                        return@queryChildren
                    }

                    val match = when (folder) {
                        WhatsAppMediaFolder.VideoNotes ->
                            if (isValidVideoNoteEntry(displayName, mimeType, sizeBytes)) {
                                MediaKind.Video to "video/mp4"
                            } else {
                                null
                            }
                        WhatsAppMediaFolder.VoiceNotes ->
                            if (isValidVoiceNoteEntry(displayName, mimeType, sizeBytes)) {
                                MediaKind.Audio to "audio/ogg"
                            } else {
                                null
                            }
                        else -> null
                    } ?: return@queryChildren

                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    results.add(
                        ScannedMediaFile(
                            uri = docUri.toString(),
                            displayName = displayName,
                            mimeType = match.second,
                            sizeBytes = sizeBytes,
                            lastModifiedMs = lastModifiedMs,
                            kind = match.first,
                        ),
                    )
                }
                if (!queried && depth == 0) {
                    return@withContext MediaScanOutcome.Error("Unable to query ${folder.requiredFolderName}.")
                }
            }

            results.sortWith(
                compareByDescending<ScannedMediaFile> { it.lastModifiedMs }
                    .thenBy { it.displayName },
            )
            MediaScanOutcome.Success(results)
        } catch (_: SecurityException) {
            MediaScanOutcome.PermissionLost
        } catch (t: Throwable) {
            MediaScanOutcome.Error(t.message ?: "Failed to read ${folder.requiredFolderName}.")
        }
    }

    private fun hasReadGrant(treeUri: Uri): Boolean =
        contentResolver.persistedUriPermissions.any { perm ->
            perm.uri == treeUri && perm.isReadPermission
        }

    private inline fun queryChildren(
        childrenUri: Uri,
        onRow: (
            docId: String,
            displayName: String,
            mimeType: String,
            sizeBytes: Long,
            lastModifiedMs: Long,
        ) -> Unit,
    ): Boolean {
        val cursor = contentResolver.query(childrenUri, CHILD_PROJECTION, null, null, null) ?: return false
        cursor.use {
            val idCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
            val modCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

            while (it.moveToNext()) {
                val docId = it.getString(idCol) ?: continue
                val displayName = it.getString(nameCol) ?: continue
                val mimeType = it.getString(mimeCol) ?: ""
                val sizeBytes = it.getLong(sizeCol)
                val lastModifiedMs = it.getLong(modCol)
                onRow(docId, displayName, mimeType, sizeBytes, lastModifiedMs)
            }
        }
        return true
    }

    private fun queryTreeRootName(treeUri: Uri): String? = try {
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        contentResolver.query(
            rootDocUri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (_: Throwable) {
        null
    }

    companion object {
        const val REQUIRED_FOLDER_NAME = "WhatsApp Stickers"
        private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

        private val CHILD_PROJECTION = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )

        fun isRequiredStickerFolderName(name: String?): Boolean =
            isRequiredFolderName(WhatsAppMediaFolder.Stickers, name)

        fun isRequiredFolderName(folder: WhatsAppMediaFolder, name: String?): Boolean =
            name == folder.requiredFolderName

        fun isValidStickerEntry(
            displayName: String,
            mimeType: String,
            sizeBytes: Long,
        ): Boolean {
            if (!isRegularVisibleFile(displayName, mimeType, sizeBytes)) return false
            return displayName.endsWith(".webp", ignoreCase = true)
        }

        fun classifyStatusEntry(
            displayName: String,
            mimeType: String,
            sizeBytes: Long,
        ): MediaKind? {
            if (!isRegularVisibleFile(displayName, mimeType, sizeBytes)) return null
            val lower = displayName.lowercase()
            return when {
                lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") -> MediaKind.Image
                lower.endsWith(".mp4") -> MediaKind.Video
                else -> null
            }
        }

        fun isValidVideoNoteEntry(
            displayName: String,
            mimeType: String,
            sizeBytes: Long,
        ): Boolean {
            if (!isRegularVisibleFile(displayName, mimeType, sizeBytes)) return false
            return displayName.endsWith(".mp4", ignoreCase = true)
        }

        fun isValidVoiceNoteEntry(
            displayName: String,
            mimeType: String,
            sizeBytes: Long,
        ): Boolean {
            if (!isRegularVisibleFile(displayName, mimeType, sizeBytes)) return false
            return displayName.endsWith(".opus", ignoreCase = true)
        }

        private fun isRegularVisibleFile(
            displayName: String,
            mimeType: String,
            sizeBytes: Long,
        ): Boolean {
            if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) return false
            if (displayName.startsWith(".")) return false
            return sizeBytes > 0L
        }

        private fun resolveImageMime(displayName: String, fallbackMime: String): String =
            when {
                displayName.endsWith(".png", ignoreCase = true) -> "image/png"
                displayName.endsWith(".jpg", ignoreCase = true) ||
                    displayName.endsWith(".jpeg", ignoreCase = true) -> "image/jpeg"
                fallbackMime.isNotBlank() -> fallbackMime
                else -> "image/jpeg"
            }
    }
}
