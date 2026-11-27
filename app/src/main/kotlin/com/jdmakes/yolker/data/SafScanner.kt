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

class SafScanner(
    private val context: Context,
    private val prefsStore: PrefsStore,
) {
    private val contentResolver = context.applicationContext.contentResolver

    fun initialStickersUriHint(): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            DocumentsContract.buildDocumentUri(
                EXTERNAL_STORAGE_AUTHORITY,
                WHATSAPP_STICKERS_DOC_ID,
            )
        } else {
            null
        }

    suspend fun inspectAndPersistPickedTree(uri: Uri): PickFolderResult = withContext(Dispatchers.IO) {
        val displayName = queryTreeRootName(uri)
        if (!isRequiredStickerFolderName(displayName)) {
            return@withContext PickFolderResult.WrongFolder(displayName)
        }

        val previousUri = prefsStore.loadStickerTreeUri()?.let(Uri::parse)
        try {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (se: SecurityException) {
            return@withContext PickFolderResult.Failed(
                se.message ?: "Could not persist read permission for WhatsApp Stickers.",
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
        prefsStore.saveStickerTreeUri(uri.toString())
        PickFolderResult.Accepted(uri)
    }

    suspend fun checkAccess(): FolderAccessState = withContext(Dispatchers.IO) {
        val saved = prefsStore.loadStickerTreeUri() ?: return@withContext FolderAccessState.NotPicked
        val uri = runCatching { Uri.parse(saved) }.getOrNull()
            ?: return@withContext FolderAccessState.FolderUnavailable

        val hasGrant = contentResolver.persistedUriPermissions.any { perm ->
            perm.uri == uri && perm.isReadPermission
        }
        if (!hasGrant) {
            return@withContext FolderAccessState.PermissionRevoked
        }

        val rootName = queryTreeRootName(uri)
        if (!isRequiredStickerFolderName(rootName)) {
            return@withContext FolderAccessState.FolderUnavailable
        }

        FolderAccessState.Ready(uri)
    }

    suspend fun scanStickers(treeUri: Uri): ScanOutcome = withContext(Dispatchers.IO) {
        val hasGrant = contentResolver.persistedUriPermissions.any { perm ->
            perm.uri == treeUri && perm.isReadPermission
        }
        if (!hasGrant) return@withContext ScanOutcome.PermissionLost

        try {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            )

            val results = ArrayList<ScannedSticker>()
            contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                val modCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idCol) ?: continue
                    val displayName = cursor.getString(nameCol) ?: continue
                    val mimeType = cursor.getString(mimeCol) ?: ""
                    val sizeBytes = cursor.getLong(sizeCol)
                    val lastModifiedMs = cursor.getLong(modCol)

                    if (!isValidStickerEntry(displayName, mimeType, sizeBytes)) continue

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
            } ?: return@withContext ScanOutcome.Error("Unable to query WhatsApp Stickers folder.")

            ScanOutcome.Success(results)
        } catch (_: SecurityException) {
            ScanOutcome.PermissionLost
        } catch (t: Throwable) {
            ScanOutcome.Error(t.message ?: "Failed to read stickers folder.")
        }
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
        private const val WHATSAPP_STICKERS_DOC_ID =
            "primary:Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers"

        fun isRequiredStickerFolderName(name: String?): Boolean = name == REQUIRED_FOLDER_NAME

        fun isValidStickerEntry(
            displayName: String,
            mimeType: String,
            sizeBytes: Long,
        ): Boolean {
            if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) return false
            if (displayName.startsWith(".")) return false
            if (sizeBytes <= 0L) return false
            return displayName.endsWith(".webp", ignoreCase = true)
        }
    }
}
