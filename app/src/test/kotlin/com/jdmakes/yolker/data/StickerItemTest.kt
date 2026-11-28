package com.jdmakes.yolker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StickerItemTest {
    @Test
    fun `extracts decoded filename from SAF and plain URIs`() {
        assertEquals(
            "STK-20260127-WA0001.webp",
            extractDisplayNameFromUri(
                "content://com.android.externalstorage.documents/tree/primary%3AAndroid%2Fmedia%2FWhatsApp%20Stickers/document/primary%3AAndroid%2Fmedia%2FWhatsApp%20Stickers%2FSTK-20260127-WA0001.webp",
            ),
        )
        assertEquals("meme.webp", extractDisplayNameFromUri("file:///tmp/meme.webp?v=1"))
        assertEquals("sticker.webp", extractDisplayNameFromUri(""))
    }

    @Test
    fun `enriches stored URIs from live scan when available and falls back cleanly`() {
        val live = mapOf(
            "uri://a" to ScannedSticker("uri://a", "real_a.webp", 2048L, 9_000L),
        )
        val items = enrichStickerUris(
            uris = listOf("uri://a", "content://doc/primary%3Afolder%2Fmissing_from_scan.webp"),
            favoriteUris = setOf("uri://a"),
            scannedByUri = live,
        )

        assertEquals(2, items.size)
        assertEquals("real_a.webp", items[0].displayName)
        assertEquals(2048L, items[0].sizeBytes)
        assertTrue(items[0].isFavorite)

        assertEquals("missing_from_scan.webp", items[1].displayName)
        assertEquals(0L, items[1].sizeBytes)
        assertFalse(items[1].isFavorite)
    }
}
