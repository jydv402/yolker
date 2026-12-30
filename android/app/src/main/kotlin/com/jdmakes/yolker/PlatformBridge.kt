package com.jdmakes.yolker

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicLong

object PlatformBridge {
    private val commitSeq = AtomicLong(0L)
    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
    private const val WHATSAPP_MEDIA_DOC_ID = "primary:Android/media/com.whatsapp/WhatsApp/Media"
    private const val STICKERS_SUBFOLDER = "WhatsApp Stickers"
    private const val STATUSES_SUBFOLDER = ".Statuses"
    private const val VIDEO_NOTES_SUBFOLDER = "WhatsApp Video Notes"
    private const val VOICE_NOTES_SUBFOLDER = "WhatsApp Voice Notes"
    private const val IME_CACHE_DIR = "ime_commit"
    private const val MEDIA_CACHE_DIR = "media_cache"
    private const val MAX_MEDIA_CACHE_BYTES = 100L * 1024L * 1024L
    private const val CACHE_TTL_MS = 60L * 60L * 1000L
    private const val FLUTTER_PREFS = "FlutterSharedPreferences"
    private const val KEY_KEYBOARD_HEIGHT = "flutter.keyboard_height_dp"
    const val DEFAULT_KEYBOARD_HEIGHT_DP = 330

    private val requiredSubfolders = setOf(
        "WhatsApp Stickers",
        ".Statuses",
        "WhatsApp Video Notes",
        "WhatsApp Voice Notes",
    )

    fun readKeyboardHeightDp(context: Context): Int {
        val prefs = context.getSharedPreferences(FLUTTER_PREFS, Context.MODE_PRIVATE)
        val raw = runCatching { prefs.getLong(KEY_KEYBOARD_HEIGHT, DEFAULT_KEYBOARD_HEIGHT_DP.toLong()).toInt() }
            .getOrElse {
                runCatching { prefs.getInt(KEY_KEYBOARD_HEIGHT, DEFAULT_KEYBOARD_HEIGHT_DP) }
                    .getOrDefault(DEFAULT_KEYBOARD_HEIGHT_DP)
            }
        return raw.coerceIn(240, 420)
    }

    fun buildOpenTreeIntent(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
        addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            putExtra(
                DocumentsContract.EXTRA_INITIAL_URI,
                DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, WHATSAPP_MEDIA_DOC_ID),
            )
        }
    }

    fun persistAndValidateMediaTree(context: Context, uri: Uri): Map<String, Any?> {
        val resolver = context.contentResolver
        val rootName = queryTreeRootName(context, uri)
        if (!rootName.equals("Media", ignoreCase = true)) {
            return mapOf("status" to "wrong_folder", "detail" to rootName)
        }
        if (listRootSubdirs(context, uri).keys.none { it in requiredSubfolders }) {
            return mapOf("status" to "missing_subfolders", "detail" to rootName)
        }
        return try {
            try {
                resolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            } catch (_: SecurityException) {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            mapOf("status" to "ok", "uri" to uri.toString())
        } catch (se: SecurityException) {
            mapOf("status" to "permission_failed", "detail" to se.message)
        }
    }

    fun hasFolderAccess(context: Context, treeUriString: String): Boolean {
        val uri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return false
        val hasGrant = context.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isReadPermission
        }
        return hasGrant && queryTreeRootName(context, uri).equals("Media", ignoreCase = true)
    }

    fun listStickers(context: Context, treeUriString: String): List<Map<String, Any>> {
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return emptyList()
        val stickersDocId = listRootSubdirs(context, treeUri)[STICKERS_SUBFOLDER] ?: return emptyList()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, stickersDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val items = ArrayList<Map<String, Any>>()
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
            val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val modIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            while (c.moveToNext()) {
                val docId = (if (idIdx >= 0) c.getString(idIdx) else null) ?: continue
                val name = (if (nameIdx >= 0) c.getString(nameIdx) else null) ?: continue
                val mime = (if (mimeIdx >= 0) c.getString(mimeIdx) else null) ?: ""
                val size = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L
                val mod = if (modIdx >= 0) c.getLong(modIdx) else 0L
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR || size <= 0L) continue
                if (!name.endsWith(".webp", ignoreCase = true)) continue
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                items.add(
                    mapOf(
                        "uri" to docUri.toString(),
                        "displayName" to name,
                        "lastModifiedMs" to mod,
                    ),
                )
            }
        }
        return items.sortedByDescending { it["lastModifiedMs"] as Long }
    }

    fun listMedia(context: Context, treeUriString: String, folder: String): List<Map<String, Any>> {
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return emptyList()
        val subdirs = listRootSubdirs(context, treeUri)
        val rootDocId = when (folder) {
            "statuses" -> subdirs[STATUSES_SUBFOLDER]
            "video_notes" -> subdirs[VIDEO_NOTES_SUBFOLDER]
            "voice_notes" -> subdirs[VOICE_NOTES_SUBFOLDER]
            else -> null
        } ?: return emptyList()

        val items = ArrayList<Map<String, Any>>()
        if (folder == "statuses") {
            collectMediaInFolder(context, treeUri, rootDocId, "", folder, items)
        } else {
            collectMediaInFolder(context, treeUri, rootDocId, "", folder, items)
            val weekDirs = listChildSubdirs(context, treeUri, rootDocId)
            for ((name, docId) in weekDirs) {
                collectMediaInFolder(context, treeUri, docId, name, folder, items)
            }
        }
        return items.sortedByDescending { it["lastModifiedMs"] as Long }
    }

    private fun collectMediaInFolder(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        groupLabel: String,
        folder: String,
        out: MutableList<Map<String, Any>>,
    ) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
                val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                while (c.moveToNext()) {
                    val docId = (if (idIdx >= 0) c.getString(idIdx) else null) ?: continue
                    val name = (if (nameIdx >= 0) c.getString(nameIdx) else null) ?: continue
                    val mime = (if (mimeIdx >= 0) c.getString(mimeIdx) else null) ?: ""
                    val size = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L
                    val mod = if (modIdx >= 0) c.getLong(modIdx) else 0L
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR || size <= 0L) continue
                    val lower = name.lowercase()
                    val kind = when (folder) {
                        "statuses" -> when {
                            lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") -> "image"
                            lower.endsWith(".mp4") -> "video"
                            else -> null
                        }
                        "video_notes" -> if (lower.endsWith(".mp4")) "video" else null
                        "voice_notes" -> if (lower.endsWith(".opus")) "audio" else null
                        else -> null
                    } ?: continue
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    out.add(
                        mapOf(
                            "uri" to docUri.toString(),
                            "displayName" to name,
                            "kind" to kind,
                            "sizeBytes" to size,
                            "lastModifiedMs" to mod,
                            "groupLabel" to groupLabel,
                        ),
                    )
                }
            }
        }
    }

    fun stageMediaToCache(context: Context, uriString: String, ext: String): File? {
        val dir = File(context.applicationContext.cacheDir, MEDIA_CACHE_DIR).apply { mkdirs() }
        val safeExt = ext.lowercase().replace(Regex("[^a-z0-9]"), "").ifEmpty { "bin" }
        val hash = uriString.hashCode().toUInt().toString(16)
        val outFile = File(dir, "m_$hash.$safeExt")
        if (outFile.exists() && outFile.length() > 0L) {
            outFile.setLastModified(System.currentTimeMillis())
            return outFile
        }
        val copied = copyUriToFile(context, uriString, outFile) ?: return null
        val files = dir.listFiles()?.filter { it.isFile } ?: return copied
        var total = files.sumOf { it.length() }
        if (total > MAX_MEDIA_CACHE_BYTES) {
            for (f in files.sortedBy { it.lastModified() }) {
                if (total <= MAX_MEDIA_CACHE_BYTES) break
                if (f != copied) {
                    val len = f.length()
                    if (f.delete()) total -= len
                }
            }
        }
        return copied
    }

    fun stageStickerToCache(context: Context, uriString: String): File? {
        val dir = prepareCacheDir(context)
        val hash = uriString.hashCode().toUInt().toString(16)
        val outFile = File(dir, "stk_$hash.webp")
        if (outFile.exists() && outFile.length() > 0L) {
            outFile.setLastModified(System.currentTimeMillis())
            return outFile
        }
        return copyUriToFile(context, uriString, outFile)
    }

    /** Unique file per commit so receiving apps never collide on URI caches or in-flight reads. */
    fun stageStickerForCommit(context: Context, uriString: String, ext: String = "webp"): File? {
        val dir = prepareCacheDir(context)
        val id = "${System.currentTimeMillis()}_${commitSeq.incrementAndGet()}"
        return copyUriToFile(context, uriString, File(dir, "send_$id.$ext"))
    }

    private fun prepareCacheDir(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, IME_CACHE_DIR).apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - CACHE_TTL_MS
        dir.listFiles()?.forEach { if (it.lastModified() < cutoff) it.delete() }
        return dir
    }

    private fun copyUriToFile(context: Context, uriString: String, outFile: File): File? =
        try {
            val uri = Uri.parse(uriString)
            val bytes = context.applicationContext.contentResolver.openInputStream(uri)?.use { input ->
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

    fun isImeEnabled(context: Context): Boolean {
        val imm = context.getSystemService(InputMethodManager::class.java) ?: return false
        return imm.enabledInputMethodList.any { it.packageName == context.packageName }
    }

    fun openImeSettings(context: Context) {
        val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun showImePicker(context: Context) {
        context.getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
    }

    private fun queryTreeRootName(context: Context, treeUri: Uri): String? {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri),
        )
        return runCatching {
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull()
    }

    private fun listRootSubdirs(context: Context, treeUri: Uri): Map<String, String> =
        listChildSubdirs(context, treeUri, DocumentsContract.getTreeDocumentId(treeUri))

    private fun listChildSubdirs(context: Context, treeUri: Uri, parentDocId: String): Map<String, String> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val map = LinkedHashMap<String, String>()
        runCatching {
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                ),
                null,
                null,
                null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val mime = c.getString(2)
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        val id = c.getString(0) ?: continue
                        val name = c.getString(1) ?: continue
                        map[name] = id
                    }
                }
            }
        }
        return map
    }
}
