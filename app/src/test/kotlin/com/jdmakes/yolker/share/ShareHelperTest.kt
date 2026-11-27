package com.jdmakes.yolker.share

import org.junit.Assert.assertEquals
import org.junit.Test

class ShareHelperTest {
    @Test
    fun `sanitizeFileName enforces webp extension and strips unsafe characters`() {
        assertEquals("0_STK-20260127-WA0001.webp", ShareHelper.sanitizeFileName("STK-20260127-WA0001.webp", 0))
        assertEquals("1_my_sticker.webp", ShareHelper.sanitizeFileName("my sticker", 1))
        assertEquals("2_b.webp", ShareHelper.sanitizeFileName("../a/b", 2))
        assertEquals("3_sticker.webp", ShareHelper.sanitizeFileName("", 3))
    }
}
