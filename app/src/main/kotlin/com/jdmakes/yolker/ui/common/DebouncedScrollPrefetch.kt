package com.jdmakes.yolker.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jdmakes.yolker.data.MediaPagination
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

@OptIn(FlowPreview::class)
@Composable
fun LazyGridPrefetchEffect(
    gridState: LazyGridState,
    totalCount: Int,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    prefetchThreshold: Int = MediaPagination.GRID_PREFETCH_THRESHOLD,
    onLoadMore: () -> Unit,
) {
    val latestTotal by rememberUpdatedState(totalCount)
    val latestHasMore by rememberUpdatedState(hasMore)
    val latestLoadingMore by rememberUpdatedState(isLoadingMore)
    val latestOnLoadMore by rememberUpdatedState(onLoadMore)

    LaunchedEffect(gridState, hasMore, totalCount) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible to info.totalItemsCount
        }
            .distinctUntilChanged()
            .debounce(MediaPagination.SCROLL_PREFETCH_DEBOUNCE_MS)
            .filter { (lastVisible, layoutTotal) ->
                val effectiveTotal = if (latestTotal > 0) latestTotal else layoutTotal
                MediaPagination.shouldTriggerPrefetch(
                    lastVisibleIndex = lastVisible,
                    totalCount = effectiveTotal,
                    prefetchThreshold = prefetchThreshold,
                    hasMore = latestHasMore,
                    isLoadingMore = latestLoadingMore,
                )
            }
            .collect {
                latestOnLoadMore()
            }
    }
}

@OptIn(FlowPreview::class)
@Composable
fun LazyListPrefetchEffect(
    listState: LazyListState,
    totalCount: Int,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    prefetchThreshold: Int = MediaPagination.LIST_PREFETCH_THRESHOLD,
    onLoadMore: () -> Unit,
) {
    val latestTotal by rememberUpdatedState(totalCount)
    val latestHasMore by rememberUpdatedState(hasMore)
    val latestLoadingMore by rememberUpdatedState(isLoadingMore)
    val latestOnLoadMore by rememberUpdatedState(onLoadMore)

    LaunchedEffect(listState, hasMore, totalCount) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible to info.totalItemsCount
        }
            .distinctUntilChanged()
            .debounce(MediaPagination.SCROLL_PREFETCH_DEBOUNCE_MS)
            .filter { (lastVisible, layoutTotal) ->
                val effectiveTotal = if (latestTotal > 0) latestTotal else layoutTotal
                MediaPagination.shouldTriggerPrefetch(
                    lastVisibleIndex = lastVisible,
                    totalCount = effectiveTotal,
                    prefetchThreshold = prefetchThreshold,
                    hasMore = latestHasMore,
                    isLoadingMore = latestLoadingMore,
                )
            }
            .collect {
                latestOnLoadMore()
            }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BottomLoadMoreIndicator(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        LoadingIndicator(modifier = Modifier.size(32.dp))
    }
}
