package com.jdmakes.yolker.data

import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class StickerItem(
    val uri: String,
    val displayName: String,
    val sizeBytes: Long = 0L,
    val lastModifiedMs: Long = 0L,
    val isFavorite: Boolean = false,
)

fun ScannedSticker.toStickerItem(isFavorite: Boolean): StickerItem = StickerItem(
    uri = uri,
    displayName = displayName,
    sizeBytes = sizeBytes,
    lastModifiedMs = lastModifiedMs,
    isFavorite = isFavorite,
)

fun enrichStickerUris(
    uris: List<String>,
    favoriteUris: Set<String>,
    scannedByUri: Map<String, ScannedSticker>,
): List<StickerItem> = uris.map { uri ->
    val scanned = scannedByUri[uri]
    val isFav = uri in favoriteUris
    if (scanned != null) {
        scanned.toStickerItem(isFavorite = isFav)
    } else {
        StickerItem(
            uri = uri,
            displayName = extractDisplayNameFromUri(uri),
            isFavorite = isFav,
        )
    }
}

fun extractDisplayNameFromUri(rawUri: String): String {
    if (rawUri.isBlank()) return "sticker.webp"
    val tail = rawUri.substringBefore('?').substringAfterLast('/')
    val decoded = runCatching {
        URLDecoder.decode(tail, StandardCharsets.UTF_8.name())
    }.getOrDefault(tail)
    val fileName = decoded.substringAfterLast('/').substringAfterLast(':').trim()
    return fileName.ifBlank { "sticker.webp" }
}
