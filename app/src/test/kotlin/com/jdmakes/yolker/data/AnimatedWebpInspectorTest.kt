package com.jdmakes.yolker.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimatedWebpInspectorTest {
    @Test
    fun `detects animated WebP via VP8X animation flag and ANIM chunk`() {
        val vp8xAnimated = byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            30, 0, 0, 0,
            'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
            'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), 'X'.code.toByte(),
            10, 0, 0, 0,
            0x02, 0, 0, 0, // ANIM bit set
            0, 0, 0, 0, 0, 0,
        )
        assertTrue(AnimatedWebpInspector.isAnimatedHeader(vp8xAnimated))

        val animChunkAfterVp8xZeroFlag = byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            36, 0, 0, 0,
            'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
            'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), 'X'.code.toByte(),
            10, 0, 0, 0,
            0x10, 0, 0, 0, 0, 0, 0, 0, 0, 0, // Alpha bit only
            'A'.code.toByte(), 'N'.code.toByte(), 'I'.code.toByte(), 'M'.code.toByte(),
            6, 0, 0, 0, 0, 0, 0, 0, 0, 0,
        )
        assertTrue(AnimatedWebpInspector.isAnimatedHeader(animChunkAfterVp8xZeroFlag))
    }

    @Test
    fun `returns false for static WebP and invalid headers`() {
        val staticVp8l = byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            20, 0, 0, 0,
            'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
            'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), 'L'.code.toByte(),
            8, 0, 0, 0,
            0, 0, 0, 0, 0, 0, 0, 0,
        )
        assertFalse(AnimatedWebpInspector.isAnimatedHeader(staticVp8l))
        assertFalse(AnimatedWebpInspector.isAnimatedHeader(byteArrayOf(1, 2, 3)))
    }
}
