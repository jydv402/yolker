package com.jdmakes.yolker.data

import android.provider.DocumentsContract
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafScannerFilterTest {
    @Test
    fun `folder name must match WhatsApp Stickers exactly`() {
        assertTrue(SafScanner.isRequiredStickerFolderName("WhatsApp Stickers"))
        assertFalse(SafScanner.isRequiredStickerFolderName("Media"))
        assertFalse(SafScanner.isRequiredStickerFolderName("WhatsApp Stickers "))
        assertFalse(SafScanner.isRequiredStickerFolderName("whatsapp stickers"))
        assertFalse(SafScanner.isRequiredStickerFolderName(null))
    }

    @Test
    fun `validates webp entries and skips nomedia was directories and zero byte files`() {
        assertTrue(SafScanner.isValidStickerEntry("STK-1.webp", "image/webp", 1024L))
        assertTrue(SafScanner.isValidStickerEntry("STK-2.WEBP", "application/octet-stream", 512L))

        assertFalse(SafScanner.isValidStickerEntry(".nomedia", "application/octet-stream", 79L))
        assertFalse(SafScanner.isValidStickerEntry(".hidden.webp", "image/webp", 1024L))
        assertFalse(SafScanner.isValidStickerEntry("STK-1.was", "application/octet-stream", 7862L))
        assertFalse(SafScanner.isValidStickerEntry("sub.webp", DocumentsContract.Document.MIME_TYPE_DIR, 100L))
        assertFalse(SafScanner.isValidStickerEntry("empty.webp", "image/webp", 0L))
    }
}
