package com.jdmakes.yolker.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream

object AnimatedWebpInspector {
    private const val HEADER_PEEK_BYTES = 256
    private const val VP8X_ANIM_FLAG = 0x02

    suspend fun isAnimated(context: Context, uriString: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                isAnimatedStream(stream)
            } ?: false
        } catch (_: Throwable) {
            false
        }
    }

    fun isAnimatedStream(input: InputStream): Boolean {
        val header = ByteArray(HEADER_PEEK_BYTES)
        var totalRead = 0
        while (totalRead < header.size) {
            val read = input.read(header, totalRead, header.size - totalRead)
            if (read <= 0) break
            totalRead += read
        }
        return isAnimatedHeader(header, totalRead)
    }

    fun isAnimatedHeader(bytes: ByteArray, length: Int = bytes.size): Boolean {
        if (length < 20) return false
        if (!matchesAscii(bytes, 0, "RIFF") || !matchesAscii(bytes, 8, "WEBP")) return false

        var offset = 12
        while (offset + 8 <= length) {
            val chunkSize = readUInt32LE(bytes, offset + 4)
            if (matchesAscii(bytes, offset, "VP8X")) {
                if (offset + 9 <= length) {
                    val flags = bytes[offset + 8].toInt() and 0xFF
                    if ((flags and VP8X_ANIM_FLAG) != 0) return true
                }
            } else if (matchesAscii(bytes, offset, "ANIM")) {
                return true
            } else if (matchesAscii(bytes, offset, "VP8 ") || matchesAscii(bytes, offset, "VP8L")) {
                return false
            }

            if (chunkSize < 0) return false
            val paddedSize = chunkSize + (chunkSize and 1L)
            val nextOffset = offset.toLong() + 8L + paddedSize
            if (nextOffset > length.toLong() || nextOffset > Int.MAX_VALUE) break
            offset = nextOffset.toInt()
        }
        return false
    }

    private fun matchesAscii(bytes: ByteArray, offset: Int, tag: String): Boolean {
        if (offset + tag.length > bytes.size) return false
        for (i in tag.indices) {
            if (bytes[offset + i].toInt().toChar() != tag[i]) return false
        }
        return true
    }

    private fun readUInt32LE(bytes: ByteArray, offset: Int): Long {
        return (bytes[offset].toLong() and 0xFFL) or
            ((bytes[offset + 1].toLong() and 0xFFL) shl 8) or
            ((bytes[offset + 2].toLong() and 0xFFL) shl 16) or
            ((bytes[offset + 3].toLong() and 0xFFL) shl 24)
    }
}
