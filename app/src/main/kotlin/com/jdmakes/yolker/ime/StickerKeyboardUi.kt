package com.jdmakes.yolker.ime

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.data.MediaPagination
import com.jdmakes.yolker.data.PrefsStore
import com.jdmakes.yolker.data.StickerItem
import com.jdmakes.yolker.data.db.PackSummary
import com.jdmakes.yolker.ui.common.LazyGridPrefetchEffect

sealed interface ImeFilter {
    data object Recent : ImeFilter
    data object Favorites : ImeFilter
    data object All : ImeFilter
    data class Pack(val packId: Long) : ImeFilter
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StickerKeyboardUi(
    activeFilter: ImeFilter,
    packs: List<PackSummary>,
    stickers: List<StickerItem>,
    folderAccess: FolderAccessState,
    isScanning: Boolean,
    previewSticker: StickerItem?,
    isCommitting: Boolean,
    errorBanner: String?,
    onSelectFilter: (ImeFilter) -> Unit,
    onStickerClick: (StickerItem) -> Unit,
    onConfirmSend: (StickerItem) -> Unit,
    onCancelPreview: () -> Unit,
    onShareInstead: (StickerItem) -> Unit,
    onDismissError: () -> Unit,
    onOpenApp: () -> Unit,
    onRefresh: () -> Unit,
    onSwitchKeyboard: () -> Unit,
    keyboardHeight: Dp = PrefsStore.DEFAULT_KEYBOARD_HEIGHT_DP.dp,
    modifier: Modifier = Modifier,
) {
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val effectiveHeight = keyboardHeight.coerceAtMost((screenHeightDp * 0.65f).dp.coerceAtLeast(220.dp))

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(effectiveHeight),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) {
                    item {
                        FilterChip(
                            selected = activeFilter == ImeFilter.Recent,
                            onClick = { onSelectFilter(ImeFilter.Recent) },
                            label = { Text("Recents") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeFilter == ImeFilter.All,
                            onClick = { onSelectFilter(ImeFilter.All) },
                            label = { Text("All") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeFilter == ImeFilter.Favorites,
                            onClick = { onSelectFilter(ImeFilter.Favorites) },
                            label = { Text("Favorites") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                    }
                    items(packs, key = { it.id }) { pack ->
                        FilterChip(
                            selected = activeFilter == ImeFilter.Pack(pack.id),
                            onClick = { onSelectFilter(ImeFilter.Pack(pack.id)) },
                            label = {
                                Text(
                                    text = pack.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
                IconButton(onClick = onRefresh, enabled = !isScanning) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh stickers",
                    )
                }
                IconButton(onClick = onSwitchKeyboard) {
                    Icon(
                        imageVector = Icons.Rounded.Keyboard,
                        contentDescription = "Switch keyboard",
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (errorBanner != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = errorBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        if (previewSticker != null) {
                            TextButton(onClick = { onShareInstead(previewSticker) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Share")
                            }
                        }
                        IconButton(onClick = onDismissError, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    previewSticker != null -> {
                        ImePreviewPane(
                            sticker = previewSticker,
                            isCommitting = isCommitting,
                            onConfirmSend = { onConfirmSend(previewSticker) },
                            onCancel = onCancelPreview,
                        )
                    }
                    activeFilter == ImeFilter.All && isScanning && stickers.isEmpty() -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            LoadingIndicator()
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Loading stickers…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    activeFilter == ImeFilter.All && folderAccess !is FolderAccessState.Ready && stickers.isEmpty() -> {
                        ImeEmptyMessage(
                            message = "Grant access to your WhatsApp Media folder in Yolker to browse stickers here.",
                            actionLabel = "Open Yolker",
                            onAction = onOpenApp,
                        )
                    }
                    stickers.isEmpty() && activeFilter == ImeFilter.All -> {
                        ImeEmptyMessage(
                            message = "No stickers found in your WhatsApp Stickers folder.",
                            actionLabel = "Open Yolker",
                            onAction = onOpenApp,
                        )
                    }
                    stickers.isEmpty() && activeFilter == ImeFilter.Recent -> {
                        ImeEmptyMessage(
                            message = "Stickers you send with this keyboard appear here.",
                            actionLabel = "Browse all",
                            onAction = { onSelectFilter(ImeFilter.All) },
                        )
                    }
                    stickers.isEmpty() && activeFilter == ImeFilter.Favorites -> {
                        ImeEmptyMessage(
                            message = "No favorite stickers yet. Tap the heart on any sticker in Yolker.",
                            actionLabel = "Browse all",
                            onAction = { onSelectFilter(ImeFilter.All) },
                        )
                    }
                    stickers.isEmpty() -> {
                        ImeEmptyMessage(
                            message = "This pack has no stickers yet.",
                            actionLabel = "Browse all",
                            onAction = { onSelectFilter(ImeFilter.All) },
                        )
                    }
                    else -> {
                        val context = LocalContext.current
                        val gridState = rememberLazyGridState()
                        var visibleLimit by remember(activeFilter) {
                            mutableIntStateOf(MediaPagination.STICKER_PAGE_SIZE)
                        }
                        val pagedStickers = remember(stickers, visibleLimit) {
                            if (stickers.size > visibleLimit) stickers.take(visibleLimit) else stickers
                        }
                        val hasMore = stickers.size > visibleLimit

                        LazyGridPrefetchEffect(
                            gridState = gridState,
                            totalCount = pagedStickers.size,
                            hasMore = hasMore,
                            isLoadingMore = false,
                            onLoadMore = {
                                visibleLimit = MediaPagination.advancePageLimit(
                                    currentLimit = visibleLimit,
                                    totalCount = stickers.size,
                                )
                            },
                        )

                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(minSize = 74.dp),
                            contentPadding = PaddingValues(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(pagedStickers, key = { it.uri }) { sticker ->
                                Card(
                                    shape = MaterialTheme.shapes.small,
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clickable { onStickerClick(sticker) },
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val errorPainter = rememberVectorPainter(Icons.Rounded.BrokenImage)
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(sticker.uri)
                                                .size(200)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = sticker.displayName,
                                            contentScale = ContentScale.Fit,
                                            error = errorPainter,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImePreviewPane(
    sticker: StickerItem,
    isCommitting: Boolean,
    onConfirmSend: () -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(sticker.uri)
                .size(512)
                .crossfade(true)
                .build(),
            contentDescription = sticker.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onCancel,
                enabled = !isCommitting,
            ) {
                Text("Cancel")
            }
            Button(
                onClick = onConfirmSend,
                enabled = !isCommitting,
            ) {
                if (isCommitting) {
                    LoadingIndicator(modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sending…")
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Send sticker")
                }
            }
        }
    }
}

@Composable
private fun ImeEmptyMessage(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onAction) {
            Text(actionLabel)
        }
    }
}
