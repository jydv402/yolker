package com.jdmakes.yolker.data

import android.provider.DocumentsContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafScannerFilterTest {
    @Test
    fun `folder name must match expected WhatsApp folder exactly`() {
        assertTrue(SafScanner.isRequiredStickerFolderName("WhatsApp Stickers"))
        assertFalse(SafScanner.isRequiredStickerFolderName("Media"))
        assertFalse(SafScanner.isRequiredStickerFolderName("WhatsApp Stickers "))
        assertFalse(SafScanner.isRequiredStickerFolderName("whatsapp stickers"))
        assertFalse(SafScanner.isRequiredStickerFolderName(null))

        assertTrue(SafScanner.isRequiredFolderName(WhatsAppMediaFolder.Statuses, ".Statuses"))
        assertFalse(SafScanner.isRequiredFolderName(WhatsAppMediaFolder.Statuses, "Statuses"))
        assertTrue(SafScanner.isRequiredFolderName(WhatsAppMediaFolder.VideoNotes, "WhatsApp Video Notes"))
        assertTrue(SafScanner.isRequiredFolderName(WhatsAppMediaFolder.VoiceNotes, "WhatsApp Voice Notes"))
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

    @Test
    fun `validates status photos and videos and skips dotfiles`() {
        assertEquals(MediaKind.Image, SafScanner.classifyStatusEntry("abc.jpg", "image/jpeg", 100L))
        assertEquals(MediaKind.Image, SafScanner.classifyStatusEntry("abc.JPEG", "image/jpeg", 100L))
        assertEquals(MediaKind.Image, SafScanner.classifyStatusEntry("abc.png", "image/png", 100L))
        assertEquals(MediaKind.Video, SafScanner.classifyStatusEntry("vid.mp4", "video/mp4", 500L))
        assertNull(SafScanner.classifyStatusEntry(".nomedia", "application/octet-stream", 71L))
        assertNull(SafScanner.classifyStatusEntry("empty.jpg", "image/jpeg", 0L))
        assertNull(SafScanner.classifyStatusEntry("note.opus", "audio/ogg", 500L))
    }

    @Test
    fun `validates video notes and voice notes entries`() {
        assertTrue(SafScanner.isValidVideoNoteEntry("PTV-20260427-WA0011.mp4", "video/mp4", 4096L))
        assertFalse(SafScanner.isValidVideoNoteEntry(".nomedia", "application/octet-stream", 82L))
        assertFalse(SafScanner.isValidVideoNoteEntry("clip.jpg", "image/jpeg", 4096L))

        assertTrue(SafScanner.isValidVoiceNoteEntry("PTT-20260302-WA0007.opus", "audio/ogg", 2048L))
        assertFalse(SafScanner.isValidVoiceNoteEntry(".nomedia", "application/octet-stream", 82L))
        assertFalse(SafScanner.isValidVoiceNoteEntry("empty.opus", "audio/ogg", 0L))
        assertFalse(SafScanner.isValidVoiceNoteEntry("audio.m4a", "audio/mp4", 2048L))
    }
}
