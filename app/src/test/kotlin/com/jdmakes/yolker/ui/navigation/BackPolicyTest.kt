package com.jdmakes.yolker.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class BackPolicyTest {
    @Test
    fun `back on nested route pops inside active tab`() {
        assertEquals(
            BackAction.PopInTab,
            resolveBackAction(Routes.HOME_SETUP_GUIDE, YolkerTab.Home),
        )
        assertEquals(
            BackAction.PopInTab,
            resolveBackAction(Routes.HOME_PACK_DETAIL, YolkerTab.Home),
        )
        assertEquals(
            BackAction.PopInTab,
            resolveBackAction(Routes.SETTINGS_ABOUT, YolkerTab.Settings),
        )
    }

    @Test
    fun `back on non-home root switches to home`() {
        assertEquals(
            BackAction.SwitchToHome,
            resolveBackAction(YolkerTab.Stickers.rootRoute, YolkerTab.Stickers),
        )
        assertEquals(
            BackAction.SwitchToHome,
            resolveBackAction(YolkerTab.Settings.rootRoute, YolkerTab.Settings),
        )
        assertEquals(
            BackAction.SwitchToHome,
            resolveBackAction(null, YolkerTab.Settings),
        )
    }

    @Test
    fun `back on home root exits to background`() {
        assertEquals(
            BackAction.ExitToBackground,
            resolveBackAction(YolkerTab.Home.rootRoute, YolkerTab.Home),
        )
        assertEquals(
            BackAction.ExitToBackground,
            resolveBackAction(null, YolkerTab.Home),
        )
    }
}
