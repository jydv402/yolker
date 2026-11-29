package com.jdmakes.yolker.data

data class SubfolderEntry(
    val docId: String,
    val displayName: String,
)

object MediaPagination {
    const val STICKER_PAGE_SIZE = 60
    const val MEDIA_BATCH_TARGET_ITEMS = 24
    const val GRID_PREFETCH_THRESHOLD = 15
    const val LIST_PREFETCH_THRESHOLD = 8
    const val SCROLL_PREFETCH_DEBOUNCE_MS = 120L

    fun sortSubfoldersNewestFirst(entries: List<SubfolderEntry>): List<SubfolderEntry> =
        entries.sortedByDescending { it.displayName }

    fun shouldTriggerPrefetch(
        lastVisibleIndex: Int,
        totalCount: Int,
        prefetchThreshold: Int,
        hasMore: Boolean,
        isLoadingMore: Boolean,
    ): Boolean {
        if (!hasMore || isLoadingMore || totalCount <= 0 || lastVisibleIndex < 0) return false
        val triggerIndex = (totalCount - prefetchThreshold).coerceAtLeast(0)
        return lastVisibleIndex >= triggerIndex
    }

    fun advancePageLimit(
        currentLimit: Int,
        totalCount: Int,
        pageSize: Int = STICKER_PAGE_SIZE,
    ): Int {
        if (totalCount <= 0) return pageSize
        return (currentLimit + pageSize).coerceAtMost(totalCount)
    }
}
