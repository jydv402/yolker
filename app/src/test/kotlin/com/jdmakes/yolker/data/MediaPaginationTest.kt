package com.jdmakes.yolker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaPaginationTest {
    @Test
    fun `sorts YYYYWW subfolders newest first cleanly`() {
        val input = listOf(
            SubfolderEntry("d1", "202605"),
            SubfolderEntry("d2", "202648"),
            SubfolderEntry("d3", "202612"),
            SubfolderEntry("d4", "202552"),
        )
        val sorted = MediaPagination.sortSubfoldersNewestFirst(input)
        assertEquals(
            listOf("202648", "202612", "202605", "202552"),
            sorted.map { it.displayName },
        )
    }

    @Test
    fun `prefetch gate respects hasMore, loading state, bounds, and threshold`() {
        assertFalse(
            MediaPagination.shouldTriggerPrefetch(
                lastVisibleIndex = 50,
                totalCount = 60,
                prefetchThreshold = 15,
                hasMore = false,
                isLoadingMore = false,
            ),
        )
        assertFalse(
            MediaPagination.shouldTriggerPrefetch(
                lastVisibleIndex = 50,
                totalCount = 60,
                prefetchThreshold = 15,
                hasMore = true,
                isLoadingMore = true,
            ),
        )
        assertFalse(
            MediaPagination.shouldTriggerPrefetch(
                lastVisibleIndex = 40,
                totalCount = 60,
                prefetchThreshold = 15,
                hasMore = true,
                isLoadingMore = false,
            ),
        )
        assertTrue(
            MediaPagination.shouldTriggerPrefetch(
                lastVisibleIndex = 45,
                totalCount = 60,
                prefetchThreshold = 15,
                hasMore = true,
                isLoadingMore = false,
            ),
        )
        assertTrue(
            MediaPagination.shouldTriggerPrefetch(
                lastVisibleIndex = 0,
                totalCount = 5,
                prefetchThreshold = 15,
                hasMore = true,
                isLoadingMore = false,
            ),
        )
    }

    @Test
    fun `advances sticker page limit in bounded increments`() {
        assertEquals(120, MediaPagination.advancePageLimit(currentLimit = 60, totalCount = 250))
        assertEquals(250, MediaPagination.advancePageLimit(currentLimit = 240, totalCount = 250))
        assertEquals(60, MediaPagination.advancePageLimit(currentLimit = 60, totalCount = 0))
    }
}
