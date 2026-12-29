package com.jdmakes.yolker

import android.content.Context
import android.util.Log
import java.io.File
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

object StickerNormalizer {
    private const val TAG = "YolkerWebP"
    private const val NORM_CACHE_DIR = "ime_norm"
    private const val MAX_CACHE_BYTES = 50L * 1024L * 1024L

    private val genCounter = AtomicLong(0L)
    private val inFlight = ConcurrentHashMap<String, CompletableFuture<File?>>()
    private val normExecutor = Executors.newSingleThreadExecutor()

    private val isLoaded: Boolean = runCatching {
        System.loadLibrary("yolker_webp")
    }.onFailure {
        Log.e(TAG, "Failed to load libyolker_webp", it)
    }.isSuccess

    /** Starts normalizing in the background while the user views the preview pane. */
    fun prewarm(context: Context, uriString: String) {
        if (!isLoaded) return
        val appContext = context.applicationContext
        val token = genCounter.incrementAndGet()
        runCatching { nativeCancelOlderThan(token) }

        normExecutor.execute {
            val staged = PlatformBridge.stageStickerToCache(appContext, uriString) ?: return@execute
            val cacheKey = buildCacheKey(uriString, staged.length())
            val cachedFile = cachedNormFile(appContext, cacheKey)
            if (cachedFile.exists() && cachedFile.length() > 0L) {
                cachedFile.setLastModified(System.currentTimeMillis())
                return@execute
            }
            if (inFlight.containsKey(cacheKey)) return@execute
            val future = CompletableFuture<File?>()
            if (inFlight.putIfAbsent(cacheKey, future) != null) return@execute
            try {
                future.complete(runNormalize(appContext, staged, cacheKey, token))
            } catch (t: Throwable) {
                future.complete(null)
            } finally {
                inFlight.remove(cacheKey, future)
            }
        }
    }

    /** Returns a cached/normalized 512x512 file for commit, reusing any in-flight prewarm. */
    fun getOrNormalizeForCommit(context: Context, uriString: String, commitStagedFile: File): File {
        if (!isLoaded) return commitStagedFile
        val appContext = context.applicationContext
        val cacheKey = buildCacheKey(uriString, commitStagedFile.length())
        val cachedFile = cachedNormFile(appContext, cacheKey)
        if (cachedFile.exists() && cachedFile.length() > 0L) {
            cachedFile.setLastModified(System.currentTimeMillis())
            return copyToCommitSlot(cachedFile, commitStagedFile)
        }

        // Reuse an active prewarm if one is already encoding this exact sticker.
        inFlight[cacheKey]?.let { existing ->
            val result = runCatching { existing.get() }.getOrNull()
            if (result != null && result.exists() && result.length() > 0L) {
                return copyToCommitSlot(result, commitStagedFile)
            }
        }

        // cancelToken = 0L means non-cancellable user-confirmed send.
        val normalized = runNormalize(appContext, commitStagedFile, cacheKey, cancelToken = 0L)
        return if (normalized != null && normalized.exists() && normalized.length() > 0L) {
            copyToCommitSlot(normalized, commitStagedFile)
        } else {
            commitStagedFile
        }
    }

    private fun runNormalize(
        appContext: Context,
        inputFile: File,
        cacheKey: String,
        cancelToken: Long,
    ): File? {
        val dir = normCacheDir(appContext)
        val tmpOut = File(dir, "tmp_${System.nanoTime()}.webp")
        val targetOut = File(dir, "$cacheKey.webp")
        return when (val code = runCatching {
            nativeNormalizeForWhatsApp(inputFile.absolutePath, tmpOut.absolutePath, cancelToken)
        }.getOrDefault(-1)) {
            1 -> {
                if (tmpOut.renameTo(targetOut)) {
                    evictIfNeeded(dir)
                    targetOut
                } else {
                    tmpOut.copyTo(targetOut, overwrite = true)
                    tmpOut.delete()
                    evictIfNeeded(dir)
                    targetOut
                }
            }
            0 -> {
                tmpOut.delete()
                // Cache compliant reference? Skip duplicating raw already-compliant files.
                null
            }
            2 -> {
                tmpOut.let {
                    if (it.exists() && it.length() > 0L && it.length() < inputFile.length()) {
                        it.copyTo(targetOut, overwrite = true)
                        it.delete()
                        evictIfNeeded(dir)
                        targetOut
                    } else {
                        it.delete()
                        null
                    }
                }
            }
            3 -> {
                tmpOut.delete()
                null
            }
            else -> {
                Log.w(TAG, "Normalization failed (code=$code), falling back to raw file")
                tmpOut.delete()
                null
            }
        }
    }

    /** Copy into the unique per-commit file so WhatsApp never collides on URI caches. */
    private fun copyToCommitSlot(source: File, commitStagedFile: File): File =
        runCatching {
            source.copyTo(commitStagedFile, overwrite = true)
            commitStagedFile
        }.getOrDefault(source)

    private fun buildCacheKey(uriString: String, sizeBytes: Long): String {
        val hash = uriString.hashCode().toUInt().toString(16)
        return "n_${hash}_$sizeBytes"
    }

    private fun normCacheDir(appContext: Context): File =
        File(appContext.cacheDir, NORM_CACHE_DIR).apply { mkdirs() }

    private fun cachedNormFile(appContext: Context, cacheKey: String): File =
        File(normCacheDir(appContext), "$cacheKey.webp")

    private fun evictIfNeeded(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile && !it.name.startsWith("tmp_") } ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_CACHE_BYTES) return
        for (file in files.sortedBy { it.lastModified() }) {
            if (total <= MAX_CACHE_BYTES) break
            val len = file.length()
            if (file.delete()) total -= len
        }
    }

    /** Converts a staged WebP to an animated GIF (cached in ime_norm/, copied to commit slot). */
    fun convertToGifForCommit(context: Context, uriString: String, sourceWebpFile: File): File? {
        if (!isLoaded) return null
        val appContext = context.applicationContext
        val dir = normCacheDir(appContext)
        val cacheKey = "gif_${uriString.hashCode().toUInt().toString(16)}_${sourceWebpFile.length()}"
        val cachedGif = File(dir, "$cacheKey.gif")
        if (cachedGif.exists() && cachedGif.length() > 0L) {
            cachedGif.setLastModified(System.currentTimeMillis())
            return copyToCommitSlot(cachedGif, File(sourceWebpFile.parentFile, "send_${System.nanoTime()}.gif"))
        }
        val tmpOut = File(dir, "tmp_${System.nanoTime()}.gif")
        val code = runCatching {
            nativeConvertWebpToGif(sourceWebpFile.absolutePath, tmpOut.absolutePath)
        }.getOrDefault(-1)
        return if (code == 1 && tmpOut.exists() && tmpOut.length() > 0L) {
            val saved = if (tmpOut.renameTo(cachedGif)) {
                cachedGif
            } else {
                tmpOut.copyTo(cachedGif, overwrite = true)
                tmpOut.delete()
                cachedGif
            }
            evictIfNeeded(dir)
            copyToCommitSlot(saved, File(sourceWebpFile.parentFile, "send_${System.nanoTime()}.gif"))
        } else {
            Log.w(TAG, "WebP->GIF conversion failed (code=$code)")
            tmpOut.delete()
            null
        }
    }

    private external fun nativeCancelOlderThan(generation: Long)
    private external fun nativeNormalizeForWhatsApp(inputPath: String, outputPath: String, cancelToken: Long): Int
    private external fun nativeConvertWebpToGif(inputPath: String, outputPath: String): Int
}
