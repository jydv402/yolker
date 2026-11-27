package com.jdmakes.yolker.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class BackPolicyTest {
    @Test
    fun `back on nested route pops inside active destination`() {
        assertEquals(
            BackAction.PopInDestination,
            resolveBackAction(Routes.HOME_SETTINGS, YolkerDestination.Home),
        )
        assertEquals(
            BackAction.PopInDestination,
            resolveBackAction(Routes.HOME_SETUP_GUIDE, YolkerDestination.Home),
        )
        assertEquals(
            BackAction.PopInDestination,
            resolveBackAction(Routes.SETTINGS_ABOUT, YolkerDestination.Home),
        )
        assertEquals(
            BackAction.PopInDestination,
            resolveBackAction(Routes.STICKERS_PACK_DETAIL, YolkerDestination.Stickers),
        )
    }

    @Test
    fun `back on non-home root switches to home`() {
        listOf(
            YolkerDestination.Stickers,
            YolkerDestination.Statuses,
            YolkerDestination.VideoNotes,
            YolkerDestination.VoiceNotes,
        ).forEach { destination ->
            assertEquals(
                BackAction.SwitchToHome,
                resolveBackAction(destination.rootRoute, destination),
            )
        }
        assertEquals(
            BackAction.SwitchToHome,
            resolveBackAction(null, YolkerDestination.Stickers),
        )
    }

    @Test
    fun `back on home root exits to background`() {
        assertEquals(
            BackAction.ExitToBackground,
            resolveBackAction(YolkerDestination.Home.rootRoute, YolkerDestination.Home),
        )
        assertEquals(
            BackAction.ExitToBackground,
            resolveBackAction(null, YolkerDestination.Home),
        )
    }
}
