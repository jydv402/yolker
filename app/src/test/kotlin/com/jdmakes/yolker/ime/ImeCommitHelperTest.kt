package com.jdmakes.yolker.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImeCommitHelperTest {
    @Test
    fun `prefers image_webp_wasticker for WhatsApp`() {
        val whatsappMimes = arrayOf(
            "image/gif",
            "video/x.looping_mp4",
            "image/jpeg",
            "image/png",
            "image/webp.wasticker",
        )
        assertEquals(
            ImeCommitHelper.MIME_WHATSAPP_STICKER,
            ImeCommitHelper.resolveTargetMimeType(whatsappMimes),
        )
    }

    @Test
    fun `uses image_webp when supported by other apps`() {
        assertEquals(
            ImeCommitHelper.MIME_WEBP,
            ImeCommitHelper.resolveTargetMimeType(arrayOf("image/png", "image/webp")),
        )
        assertEquals(
            ImeCommitHelper.MIME_WEBP,
            ImeCommitHelper.resolveTargetMimeType(arrayOf("image/*")),
        )
    }

    @Test
    fun `never falls back to image_png so animated stickers never lose motion`() {
        assertNull(ImeCommitHelper.resolveTargetMimeType(arrayOf("image/png", "image/jpeg")))
        assertNull(ImeCommitHelper.resolveTargetMimeType(emptyArray()))
    }
}
