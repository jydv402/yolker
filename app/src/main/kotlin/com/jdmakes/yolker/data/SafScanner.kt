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
    data class MissingSubfolders(val selectedName: String?) : PickFolderResult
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

data class SubfolderScanSession(
    val mediaTreeUri: Uri,
    val folder: WhatsAppMediaFolder,
    val rootItems: List<ScannedMediaFile>,
    val sortedSubfolders: List<SubfolderEntry>,
    val nextSubfolderIndex: Int = 0,
    val consumedRootItems: Boolean = false,
)

sealed interface SubfolderSessionOpenOutcome {
    data class Ready(val session: SubfolderScanSession) : SubfolderSessionOpenOutcome
    data object PermissionLost : SubfolderSessionOpenOutcome
    data class Error(val message: String) : SubfolderSessionOpenOutcome
}

sealed interface SubfolderBatchOutcome {
    data class Batch(
        val newItems: List<ScannedMediaFile>,
        val nextSession: SubfolderScanSession,
        val hasMore: Boolean,
    ) : SubfolderBatchOutcome

    data object PermissionLost : SubfolderBatchOutcome
    data class Error(val message: String) : SubfolderBatchOutcome
}

sealed interface DeleteDocumentOutcome {
    data object Deleted : DeleteDocumentOutcome
    data object WritePermissionRequired : DeleteDocumentOutcome
    data class Failed(val message: String) : DeleteDocumentOutcome
}

class SafScanner(
    private val context: Context,
    private val prefsStore: PrefsStore,
) {
    private val contentResolver = context.applicationContext.contentResolver

    fun initialMediaUriHint(): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            DocumentsContract.buildDocumentUri(
                EXTERNAL_STORAGE_AUTHORITY,
                WHATSAPP_MEDIA_DOC_ID,
            )
        } else {
            null
        }

    suspend fun inspectAndPersistPickedMediaTree(uri: Uri): PickFolderResult = withContext(Dispatchers.IO) {
        val displayName = queryTreeRootName(uri)
        if (!isMediaRootFolderName(displayName)) {
            return@withContext PickFolderResult.WrongFolder(displayName)
        }

        val childDirectories = listRootSubdirectoryIds(uri)
        if (!hasRequiredMediaSubfolder(childDirectories.keys)) {
            return@withContext PickFolderResult.MissingSubfolders(displayName)
        }

        val previousUri = prefsStore.loadMediaTreeUri()?.let(Uri::parse)
        try {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (se: SecurityException) {
                return@withContext PickFolderResult.Failed(
                    se.message ?: "Could not persist permission for WhatsApp Media.",
                )
            }
        }

        contentResolver.persistedUriPermissions.forEach { perm ->
            if (perm.uri != uri && perm.isReadPermission && (previousUri == null || perm.uri == previousUri)) {
                runCatching {
                    contentResolver.releasePersistableUriPermission(
                        perm.uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                    )
                }.onFailure {
                    runCatching {
                        contentResolver.releasePersistableUriPermission(
                            perm.uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                }
            }
        }
        prefsStore.saveMediaTreeUri(uri.toString())
        PickFolderResult.Accepted(uri)
    }

    suspend fun checkMediaAccess(): FolderAccessState = withContext(Dispatchers.IO) {
        val saved = prefsStore.loadMediaTreeUri() ?: return@withContext FolderAccessState.NotPicked
        val uri = runCatching { Uri.parse(saved) }.getOrNull()
            ?: return@withContext FolderAccessState.FolderUnavailable

        if (!hasReadGrant(uri)) {
            return@withContext FolderAccessState.PermissionRevoked
        }

        val rootName = queryTreeRootName(uri)
        if (!isMediaRootFolderName(rootName)) {
            return@withContext FolderAccessState.FolderUnavailable
        }

        val subdirs = listRootSubdirectoryIds(uri)
        if (!hasRequiredMediaSubfolder(subdirs.keys)) {
            return@withContext FolderAccessState.FolderUnavailable
        }

        FolderAccessState.Ready(uri)
    }

    suspend fun inspectConnectedSubfolders(mediaTreeUri: Uri): Set<WhatsAppMediaFolder> =
        withContext(Dispatchers.IO) {
            if (!hasReadGrant(mediaTreeUri)) return@withContext emptySet()
            val dirNames = listRootSubdirectoryIds(mediaTreeUri).keys
            WhatsAppMediaFolder.entries.filterTo(LinkedHashSet()) { it.subfolderName in dirNames }
        }

    suspend fun scanStickers(mediaTreeUri: Uri): ScanOutcome =
        streamStickers(mediaTreeUri, firstBatchSize = Int.MAX_VALUE) {}

    suspend fun streamStickers(
        mediaTreeUri: Uri,
        firstBatchSize: Int = MediaPagination.STICKER_PAGE_SIZE,
        onFirstBatch: suspend (List<ScannedSticker>) -> Unit,
    ): ScanOutcome = withContext(Dispatchers.IO) {
        if (!hasReadGrant(mediaTreeUri)) return@withContext ScanOutcome.PermissionLost

        try {
            val subfolderDocId = findSubfolderDocId(mediaTreeUri, WhatsAppMediaFolder.Stickers)
                ?: return@withContext ScanOutcome.Success(emptyList())
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(mediaTreeUri, subfolderDocId)
            val results = ArrayList<ScannedSticker>()
            var firstBatchEmitted = false

            val queried = queryChildren(childrenUri) { docId, displayName, mimeType, sizeBytes, lastModifiedMs ->
                if (!isValidStickerEntry(displayName, mimeType, sizeBytes)) return@queryChildren
                val docUri = DocumentsContract.buildDocumentUriUsingTree(mediaTreeUri, docId)
                results.add(
                    ScannedSticker(
                        uri = docUri.toString(),
                        displayName = displayName,
                        sizeBytes = sizeBytes,
                        lastModifiedMs = lastModifiedMs,
                    ),
                )
                if (!firstBatchEmitted && firstBatchSize in 1..results.size) {
                    firstBatchEmitted = true
                    onFirstBatch(results.toList())
                }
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

    suspend fun scanStatuses(mediaTreeUri: Uri): MediaScanOutcome = withContext(Dispatchers.IO) {
        if (!hasReadGrant(mediaTreeUri)) return@withContext MediaScanOutcome.PermissionLost

        try {
            val subfolderDocId = findSubfolderDocId(mediaTreeUri, WhatsAppMediaFolder.Statuses)
                ?: return@withContext MediaScanOutcome.Success(emptyList())
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(mediaTreeUri, subfolderDocId)
            val results = ArrayList<ScannedMediaFile>()

            val queried = queryChildren(childrenUri) { docId, displayName, mimeType, sizeBytes, lastModifiedMs ->
                val kind = classifyStatusEntry(displayName, mimeType, sizeBytes) ?: return@queryChildren
                val docUri = DocumentsContract.buildDocumentUriUsingTree(mediaTreeUri, docId)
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
        mediaTreeUri: Uri,
        folder: WhatsAppMediaFolder,
        maxDepth: Int = 2,
    ): MediaScanOutcome = withContext(Dispatchers.IO) {
        if (!hasReadGrant(mediaTreeUri)) return@withContext MediaScanOutcome.PermissionLost

        try {
            val subfolderDocId = findSubfolderDocId(mediaTreeUri, folder)
                ?: return@withContext MediaScanOutcome.Success(emptyList())
            val queue = ArrayDeque<Pair<String, Int>>()
            val visitedDirs = HashSet<String>()
            val results = ArrayList<ScannedMediaFile>()

            queue.add(subfolderDocId to 0)
            visitedDirs.add(subfolderDocId)

            while (queue.isNotEmpty()) {
                val (dirDocId, depth) = queue.removeFirst()
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(mediaTreeUri, dirDocId)
                val queried = queryChildren(childrenUri) { docId, displayName, mimeType, sizeBytes, lastModifiedMs ->
                    if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (depth < maxDepth && !displayName.startsWith(".") && visitedDirs.add(docId)) {
                            queue.add(docId to (depth + 1))
                        }
                        return@queryChildren
                    }

                    val match = matchNestedMediaEntry(folder, displayName, mimeType, sizeBytes)
                        ?: return@queryChildren

                    val docUri = DocumentsContract.buildDocumentUriUsingTree(mediaTreeUri, docId)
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
                    return@withContext MediaScanOutcome.Error("Unable to query ${folder.subfolderName}.")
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
            MediaScanOutcome.Error(t.message ?: "Failed to read ${folder.subfolderName}.")
        }
    }

    suspend fun openSubfolderSession(
        mediaTreeUri: Uri,
        folder: WhatsAppMediaFolder,
    ): SubfolderSessionOpenOutcome = withContext(Dispatchers.IO) {
        if (!hasReadGrant(mediaTreeUri)) return@withContext SubfolderSessionOpenOutcome.PermissionLost

        try {
            val subfolderDocId = findSubfolderDocId(mediaTreeUri, folder)
                ?: return@withContext SubfolderSessionOpenOutcome.Ready(
                    SubfolderScanSession(
                        mediaTreeUri = mediaTreeUri,
                        folder = folder,
                        rootItems = emptyList(),
                        sortedSubfolders = emptyList(),
                        consumedRootItems = true,
                    ),
                )
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(mediaTreeUri, subfolderDocId)
            val rootItems = ArrayList<ScannedMediaFile>()
            val childDirs = ArrayList<SubfolderEntry>()

            val queried = queryChildren(childrenUri) { docId, displayName, mimeType, sizeBytes, lastModifiedMs ->
                if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                    if (!displayName.startsWith(".")) {
                        childDirs.add(SubfolderEntry(docId = docId, displayName = displayName))
                    }
                    return@queryChildren
                }
                val match = matchNestedMediaEntry(folder, displayName, mimeType, sizeBytes)
                    ?: return@queryChildren
                val docUri = DocumentsContract.buildDocumentUriUsingTree(mediaTreeUri, docId)
                rootItems.add(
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
            if (!queried) {
                return@withContext SubfolderSessionOpenOutcome.Error("Unable to query ${folder.subfolderName}.")
            }

            rootItems.sortWith(
                compareByDescending<ScannedMediaFile> { it.lastModifiedMs }
                    .thenBy { it.displayName },
            )
            SubfolderSessionOpenOutcome.Ready(
                SubfolderScanSession(
                    mediaTreeUri = mediaTreeUri,
                    folder = folder,
                    rootItems = rootItems,
                    sortedSubfolders = MediaPagination.sortSubfoldersNewestFirst(childDirs),
                ),
            )
        } catch (_: SecurityException) {
            SubfolderSessionOpenOutcome.PermissionLost
        } catch (t: Throwable) {
            SubfolderSessionOpenOutcome.Error(t.message ?: "Failed to read ${folder.subfolderName}.")
        }
    }

    suspend fun scanNextSubfolderBatch(
        session: SubfolderScanSession,
        targetItems: Int = MediaPagination.MEDIA_BATCH_TARGET_ITEMS,
        maxDepth: Int = 2,
    ): SubfolderBatchOutcome = withContext(Dispatchers.IO) {
        if (!hasReadGrant(session.mediaTreeUri)) return@withContext SubfolderBatchOutcome.PermissionLost

        try {
            val collected = ArrayList<ScannedMediaFile>()
            if (!session.consumedRootItems && session.rootItems.isNotEmpty()) {
                collected.addAll(session.rootItems)
            }

            var index = session.nextSubfolderIndex
            while (index < session.sortedSubfolders.size && collected.size < targetItems) {
                val entry = session.sortedSubfolders[index]
                scanSubtreeMedia(
                    mediaTreeUri = session.mediaTreeUri,
                    folder = session.folder,
                    rootSubfolderDocId = entry.docId,
                    maxDepth = maxDepth,
                    sink = collected,
                )
                index += 1
            }

            collected.sortWith(
                compareByDescending<ScannedMediaFile> { it.lastModifiedMs }
                    .thenBy { it.displayName },
            )
            val nextSession = session.copy(
                nextSubfolderIndex = index,
                consumedRootItems = true,
            )
            val hasMore = index < session.sortedSubfolders.size
            SubfolderBatchOutcome.Batch(
                newItems = collected,
                nextSession = nextSession,
                hasMore = hasMore,
            )
        } catch (_: SecurityException) {
            SubfolderBatchOutcome.PermissionLost
        } catch (t: Throwable) {
            SubfolderBatchOutcome.Error(t.message ?: "Failed to read ${session.folder.subfolderName}.")
        }
    }

    private fun scanSubtreeMedia(
        mediaTreeUri: Uri,
        folder: WhatsAppMediaFolder,
        rootSubfolderDocId: String,
        maxDepth: Int,
        sink: MutableList<ScannedMediaFile>,
    ) {
        val queue = ArrayDeque<Pair<String, Int>>()
        val visitedDirs = HashSet<String>()
        queue.add(rootSubfolderDocId to 1)
        visitedDirs.add(rootSubfolderDocId)

        while (queue.isNotEmpty()) {
            val (dirDocId, depth) = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(mediaTreeUri, dirDocId)
            queryChildren(childrenUri) { docId, displayName, mimeType, sizeBytes, lastModifiedMs ->
                if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                    if (depth < maxDepth && !displayName.startsWith(".") && visitedDirs.add(docId)) {
                        queue.add(docId to (depth + 1))
                    }
                    return@queryChildren
                }
                val match = matchNestedMediaEntry(folder, displayName, mimeType, sizeBytes)
                    ?: return@queryChildren
                val docUri = DocumentsContract.buildDocumentUriUsingTree(mediaTreeUri, docId)
                sink.add(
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
        }
    }

    private fun matchNestedMediaEntry(
        folder: WhatsAppMediaFolder,
        displayName: String,
        mimeType: String,
        sizeBytes: Long,
    ): Pair<MediaKind, String>? = when (folder) {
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
        WhatsAppMediaFolder.Stickers,
        WhatsAppMediaFolder.Statuses,
        -> null
    }

    suspend fun deleteStickerDocument(stickerUri: String): DeleteDocumentOutcome =
        withContext(Dispatchers.IO) {
            val savedTree = prefsStore.loadMediaTreeUri()?.let { runCatching { Uri.parse(it) }.getOrNull() }
                ?: return@withContext DeleteDocumentOutcome.WritePermissionRequired
            if (!hasWriteGrant(savedTree)) {
                return@withContext DeleteDocumentOutcome.WritePermissionRequired
            }

            try {
                val docUri = Uri.parse(stickerUri)
                val deleted = DocumentsContract.deleteDocument(contentResolver, docUri)
                if (deleted) {
                    DeleteDocumentOutcome.Deleted
                } else {
                    DeleteDocumentOutcome.Failed("Android could not delete this sticker file.")
                }
            } catch (_: SecurityException) {
                DeleteDocumentOutcome.WritePermissionRequired
            } catch (t: Throwable) {
                DeleteDocumentOutcome.Failed(t.message ?: "Failed to delete sticker.")
            }
        }

    private fun hasReadGrant(treeUri: Uri): Boolean =
        contentResolver.persistedUriPermissions.any { perm ->
            perm.uri == treeUri && perm.isReadPermission
        }

    private fun hasWriteGrant(treeUri: Uri): Boolean =
        contentResolver.persistedUriPermissions.any { perm ->
            perm.uri == treeUri && perm.isWritePermission
        }

    private fun findSubfolderDocId(
        mediaTreeUri: Uri,
        folder: WhatsAppMediaFolder,
    ): String? = listRootSubdirectoryIds(mediaTreeUri)[folder.subfolderName]

    private fun listRootSubdirectoryIds(mediaTreeUri: Uri): Map<String, String> {
        val rootDocId = DocumentsContract.getTreeDocumentId(mediaTreeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(mediaTreeUri, rootDocId)
        val dirs = LinkedHashMap<String, String>()
        queryChildren(childrenUri) { docId, displayName, mimeType, _, _ ->
            if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                dirs[displayName] = docId
            }
        }
        return dirs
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
        const val MEDIA_ROOT_FOLDER_NAME = "Media"
        private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
        private const val WHATSAPP_MEDIA_DOC_ID =
            "primary:Android/media/com.whatsapp/WhatsApp/Media"

        private val CHILD_PROJECTION = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )

        fun isMediaRootFolderName(name: String?): Boolean = name == MEDIA_ROOT_FOLDER_NAME

        fun hasRequiredMediaSubfolder(childDirectoryNames: Collection<String>): Boolean =
            childDirectoryNames.any { dirName ->
                WhatsAppMediaFolder.entries.any { it.subfolderName == dirName }
            }

        fun formatFolderPickError(result: PickFolderResult): String? = when (result) {
            is PickFolderResult.Accepted -> null
            is PickFolderResult.WrongFolder -> {
                val chosen = result.selectedName ?: "selected folder"
                "Selected \"$chosen\". Please select WhatsApp's \"$MEDIA_ROOT_FOLDER_NAME\" folder."
            }
            is PickFolderResult.MissingSubfolders -> {
                "\"${result.selectedName ?: MEDIA_ROOT_FOLDER_NAME}\" has none of WhatsApp Stickers, .Statuses, Video Notes, or Voice Notes. Select WhatsApp's Media folder."
            }
            is PickFolderResult.Failed -> result.message
        }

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
