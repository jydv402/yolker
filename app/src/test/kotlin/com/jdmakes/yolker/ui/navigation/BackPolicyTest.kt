package com.jdmakes.yolker.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class BackPolicyTest {
    @Test
    fun `back collapses open fab menu before any navigation`() {
        assertEquals(
            BackAction.CollapseFabMenu,
            resolveBackAction(YolkerDestination.Stickers.rootRoute, YolkerDestination.Stickers, isFabMenuExpanded = true),
        )
        assertEquals(
            BackAction.CollapseFabMenu,
            resolveBackAction(Routes.PACK_DETAIL, YolkerDestination.StickerPacks, isFabMenuExpanded = true),
        )
    }

    @Test
    fun `back on pushed route pops inside active destination`() {
        assertEquals(
            BackAction.PopInDestination,
            resolveBackAction(Routes.PACK_DETAIL, YolkerDestination.StickerPacks),
        )
        assertEquals(
            BackAction.PopInDestination,
            resolveBackAction(Routes.SETTINGS_ABOUT, YolkerDestination.Settings),
        )
    }

    @Test
    fun `back on any top-level root exits to background`() {
        YolkerDestination.entries.forEach { destination ->
            assertEquals(
                BackAction.ExitToBackground,
                resolveBackAction(destination.rootRoute, destination),
            )
            assertEquals(
                BackAction.ExitToBackground,
                resolveBackAction(null, destination),
            )
        }
    }

    @Test
    fun `saved destination restores every valid destination and defaults unknown to Stickers`() {
        assertEquals(YolkerDestination.Stickers, resolveSavedDestination(null))
        assertEquals(YolkerDestination.Stickers, resolveSavedDestination("Home"))
        YolkerDestination.entries.forEach { destination ->
            assertEquals(destination, resolveSavedDestination(destination.name))
        }
    }
}
