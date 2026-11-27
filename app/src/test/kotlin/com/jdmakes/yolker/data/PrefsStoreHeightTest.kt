package com.jdmakes.yolker.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PrefsStoreHeightTest {
    @Test
    fun `clamps and snaps keyboard height to 10dp steps within 240 to 420`() {
        assertEquals(240, PrefsStore.snapKeyboardHeightDp(100))
        assertEquals(240, PrefsStore.snapKeyboardHeightDp(240))
        assertEquals(250, PrefsStore.snapKeyboardHeightDp(245))
        assertEquals(330, PrefsStore.snapKeyboardHeightDp(330))
        assertEquals(330, PrefsStore.snapKeyboardHeightDp(334))
        assertEquals(340, PrefsStore.snapKeyboardHeightDp(335))
        assertEquals(420, PrefsStore.snapKeyboardHeightDp(420))
        assertEquals(420, PrefsStore.snapKeyboardHeightDp(500))
    }
}
