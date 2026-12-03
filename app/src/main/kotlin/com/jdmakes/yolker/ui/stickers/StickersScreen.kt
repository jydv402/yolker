package com.jdmakes.yolker.ui.stickers

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.data.StickerItem
import com.jdmakes.yolker.data.db.PackSummary
import com.jdmakes.yolker.ui.common.BottomLoadMoreIndicator
import com.jdmakes.yolker.ui.common.EmptyOrErrorState
import com.jdmakes.yolker.ui.common.ExpressiveLoadingState
import com.jdmakes.yolker.ui.common.LazyGridPrefetchEffect
import com.jdmakes.yolker.ui.packs.AddToPackSheet
import com.jdmakes.yolker.ui.packs.PackNameDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StickersScreen(
    uiState: StickersUiState,
    initialPickerHintUri: Uri?,
    onFolderPicked: (Uri?) -> Unit,
    onEnsureLoaded: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMoreStickers: () -> Unit,
    onEnsureIndexLoaded: (Int) -> Unit,
    onSelectChipFilter: (StickerChipFilter) -> Unit,
    onToggleFavorite: (StickerItem) -> Unit,
    onToggleSelection: (String) -> Unit,
    onClearSelection: () -> Unit,
    onShareSelected: () -> Unit,
    onShareSingle: (StickerItem) -> Unit,
    onExportSticker: (sourceUri: String, destUri: Uri) -> Unit,
    onDeleteFromDevice: (StickerItem, onDeleted: () -> Unit) -> Unit,
    onClearWriteRegrantRequest: () -> Unit,
    onAddToPack: (PackSummary, List<String>, Boolean, () -> Unit) -> Unit,
    onCreatePackWithStickers: (String, List<String>, Boolean, (Long) -> Unit) -> Unit,
    onClearPackDialogError: () -> Unit,
    onSnackbarShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val motionScheme = MaterialTheme.motionScheme

    var previewedUri by remember { mutableStateOf<String?>(null) }
    var pendingExportUri by remember { mutableStateOf<String?>(null) }
    var packTargetUris by remember { mutableStateOf<List<String>?>(null) }
    var packTargetClearsSelection by remember { mutableStateOf(false) }
    var showCreatePackForStickersDialog by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = onFolderPicked,
    )

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/webp"),
    ) { destUri ->
        val src = pendingExportUri
        pendingExportUri = null
        if (src != null && destUri != null) {
            onExportSticker(src, destUri)
        }
    }

    BackHandler(enabled = uiState.isSelecting) {
        onClearSelection()
    }

    LifecycleResumeEffect(Unit) {
        onEnsureLoaded()
        onPauseOrDispose {}
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onSnackbarShown()
        }
    }

    val previewSticker = remember(uiState.content, previewedUri) {
        val ready = uiState.content as? StickersContentState.Ready
        ready?.stickers?.firstOrNull { it.uri == previewedUri }
    }

    val activeFilterLabel = remember(uiState.chipFilter, uiState.packs) {
        when (val filter = uiState.chipFilter) {
            StickerChipFilter.All -> "All stickers"
            StickerChipFilter.Favorites -> "Favorites"
            is StickerChipFilter.Pack ->
                uiState.packs.firstOrNull { it.id == filter.packId }?.name ?: "Pack"
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 84.dp),
            )
        },
        topBar = {
            AnimatedContent(
                targetState = uiState.isSelecting,
                transitionSpec = {
                    fadeIn(motionScheme.fastEffectsSpec()) togetherWith
                        fadeOut(motionScheme.fastEffectsSpec())
                },
                label = "stickers_top_bar_mode",
            ) { isSelecting ->
                if (isSelecting) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = onClearSelection,
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                            }
                        },
                        title = { Text("${uiState.selectedUris.size} selected") },
                        actions = {
                            IconButton(
                                onClick = onShareSelected,
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share selected")
                            }
                            FilledTonalButton(
                                onClick = {
                                    packTargetUris = uiState.selectedUris.toList()
                                    packTargetClearsSelection = true
                                },
                                shapes = ButtonDefaults.shapesFor(ButtonDefaults.ExtraSmallContainerHeight),
                                contentPadding = ButtonDefaults.contentPaddingFor(
                                    ButtonDefaults.ExtraSmallContainerHeight,
                                    hasStartIcon = true,
                                ),
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .height(ButtonDefaults.ExtraSmallContainerHeight),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CreateNewFolder,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Pack",
                                    style = ButtonDefaults.textStyleFor(ButtonDefaults.ExtraSmallContainerHeight),
                                )
                            }
                        },
                    )
                } else {
                    MediumFlexibleTopAppBar(
                        scrollBehavior = scrollBehavior,
                        navigationIcon = {
                            Surface(
                                modifier = Modifier
                                    .padding(start = 12.dp, end = 4.dp)
                                    .size(36.dp),
                                shape = MaterialShapes.Cookie9Sided.toShape(),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Collections,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        },
                        title = { Text("Stickers") },
                        subtitle = {
                            val subtitleText = if (uiState.totalCount > 0) {
                                "${uiState.totalCount}${if (!uiState.isInitialScanComplete) "+" else ""} • $activeFilterLabel"
                            } else {
                                "WhatsApp Media"
                            }
                            Text(subtitleText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        actions = {
                            if (uiState.folderAccess is FolderAccessState.Ready) {
                                FilledTonalIconButton(
                                    onClick = onRefresh,
                                    enabled = !uiState.isScanning,
                                    shapes = IconButtonDefaults.shapes(),
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ),
                                    modifier = Modifier.padding(end = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Rescan stickers",
                                    )
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = { folderPicker.launch(initialPickerHintUri) },
                                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.ExtraSmallContainerHeight),
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .height(ButtonDefaults.ExtraSmallContainerHeight),
                                ) {
                                    Text("Grant Media")
                                }
                            }
                        },
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (uiState.folderAccess !is FolderAccessState.Ready && uiState.totalCount > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Folder access lost. Re-grant WhatsApp Media.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { folderPicker.launch(initialPickerHintUri) }) {
                            Text("Re-grant")
                        }
                    }
                }
            }

            if (uiState.totalCount > 0 && uiState.content !is StickersContentState.Ready) {
                StickerFilterChipsRow(
                    activeFilter = uiState.chipFilter,
                    packs = uiState.packs,
                    onSelectFilter = onSelectChipFilter,
                )
            }

            when (val content = uiState.content) {
                StickersContentState.Loading -> {
                    ExpressiveLoadingState(message = "Scanning WhatsApp Stickers…")
                }

                StickersContentState.PermissionRequired -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Choose WhatsApp Media",
                        description = "Grant read and write access to your WhatsApp \"Media\" folder so Yolker can browse and manage your stickers.",
                        primaryActionLabel = "Select WhatsApp Media",
                        onPrimaryAction = { folderPicker.launch(initialPickerHintUri) },
                    )
                }

                StickersContentState.FolderUnavailable -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.FolderOff,
                        title = "Folder unavailable",
                        description = "The previously selected WhatsApp \"Media\" folder could not be read. Please select it again.",
                        primaryActionLabel = "Re-select folder",
                        onPrimaryAction = { folderPicker.launch(initialPickerHintUri) },
                    )
                }

                StickersContentState.EmptyFolder -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.SentimentSatisfied,
                        title = "No stickers found",
                        description = "No .webp files were found inside WhatsApp Stickers.",
                        primaryActionLabel = "Rescan",
                        onPrimaryAction = onRefresh,
                        secondaryActionLabel = "Change folder",
                        onSecondaryAction = { folderPicker.launch(initialPickerHintUri) },
                    )
                }

                StickersContentState.NoFavorites -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.FavoriteBorder,
                        title = "No favorite stickers",
                        description = "Tap any sticker to open its preview and mark it as a favorite.",
                        primaryActionLabel = "Show all stickers",
                        onPrimaryAction = { onSelectChipFilter(StickerChipFilter.All) },
                    )
                }

                StickersContentState.EmptyPackFilter -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.CollectionsBookmark,
                        title = "No stickers in this pack",
                        description = "Add stickers from Stickers or Pack Detail to see them under this pack filter.",
                        primaryActionLabel = "Show all stickers",
                        onPrimaryAction = { onSelectChipFilter(StickerChipFilter.All) },
                    )
                }

                is StickersContentState.Error -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.ErrorOutline,
                        title = "Couldn't read stickers",
                        description = content.message,
                        primaryActionLabel = "Retry",
                        onPrimaryAction = onRefresh,
                    )
                }

                is StickersContentState.Ready -> {
                    val isActivelyFetchingMore = !uiState.isInitialScanComplete && uiState.hasMoreStickers
                    var isDraggingScrollbar by remember { mutableStateOf(false) }

                    val showScrollToTop by remember {
                        derivedStateOf {
                            gridState.firstVisibleItemIndex >= 4 && !isDraggingScrollbar
                        }
                    }

                    LazyGridPrefetchEffect(
                        gridState = gridState,
                        totalCount = content.stickers.size + 1,
                        hasMore = uiState.hasMoreStickers,
                        isLoadingMore = false,
                        onLoadMore = onLoadMoreStickers,
                    )

                    Box(modifier = Modifier.fillMaxSize()) {
                        PullToRefreshBox(
                            isRefreshing = uiState.isScanning && !uiState.isSelecting,
                            onRefresh = onRefresh,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            LazyVerticalGrid(
                                state = gridState,
                                columns = GridCells.Adaptive(minSize = 96.dp),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    top = 4.dp,
                                    end = 20.dp,
                                    bottom = 96.dp,
                                ),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                if (uiState.totalCount > 0) {
                                    item(
                                        key = "stickers_filter_strip",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        StickerFilterChipsRow(
                                            activeFilter = uiState.chipFilter,
                                            packs = uiState.packs,
                                            onSelectFilter = onSelectChipFilter,
                                        )
                                    }
                                }

                                items(
                                    items = content.stickers,
                                    key = { it.uri },
                                ) { sticker ->
                                    val isSelected = sticker.uri in uiState.selectedUris
                                    StickerGridCell(
                                        sticker = sticker,
                                        isSelected = isSelected,
                                        isScrolling = gridState.isScrollInProgress,
                                        onClick = {
                                            if (uiState.isSelecting) {
                                                onToggleSelection(sticker.uri)
                                            } else {
                                                previewedUri = sticker.uri
                                            }
                                        },
                                        onLongClick = { onToggleSelection(sticker.uri) },
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = motionScheme.fastEffectsSpec(),
                                            placementSpec = motionScheme.defaultSpatialSpec(),
                                            fadeOutSpec = motionScheme.fastEffectsSpec(),
                                        ),
                                    )
                                }

                                if (isActivelyFetchingMore) {
                                    item(
                                        key = "stickers_loading_footer",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        BottomLoadMoreIndicator()
                                    }
                                }
                            }
                        }

                        InteractiveStickerScrollbar(
                            gridState = gridState,
                            displayedCount = content.stickers.size,
                            totalKnownCount = uiState.totalCount.coerceAtLeast(content.stickers.size),
                            hasMore = uiState.hasMoreStickers,
                            onDraggingChanged = { isDraggingScrollbar = it },
                            onEnsureIndexLoaded = onEnsureIndexLoaded,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(top = 12.dp, bottom = 92.dp, end = 4.dp),
                        )

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showScrollToTop,
                            enter = fadeIn(motionScheme.fastEffectsSpec()) +
                                scaleIn(
                                    initialScale = 0.82f,
                                    animationSpec = motionScheme.fastSpatialSpec(),
                                ) +
                                slideInVertically(
                                    initialOffsetY = { -it / 2 },
                                    animationSpec = motionScheme.fastSpatialSpec(),
                                ),
                            exit = fadeOut(motionScheme.fastEffectsSpec()) +
                                scaleOut(
                                    targetScale = 0.85f,
                                    animationSpec = motionScheme.fastSpatialSpec(),
                                ) +
                                slideOutVertically(
                                    targetOffsetY = { -it / 2 },
                                    animationSpec = motionScheme.fastSpatialSpec(),
                                ),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp),
                        ) {
                            ScrollToTopMorphButton(
                                onClick = {
                                    scope.launch {
                                        scrollBehavior.state.heightOffset = 0f
                                        gridState.animateScrollToItem(0)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (previewSticker != null) {
        StickerPreviewSheet(
            sticker = previewSticker,
            onToggleFavorite = { onToggleFavorite(previewSticker) },
            onShare = { onShareSingle(previewSticker) },
            onSaveCopy = {
                pendingExportUri = previewSticker.uri
                exportLauncher.launch(previewSticker.displayName)
            },
            onAddToPack = {
                val uri = previewSticker.uri
                previewedUri = null
                packTargetUris = listOf(uri)
                packTargetClearsSelection = false
            },
            onDeleteFromDevice = {
                onDeleteFromDevice(previewSticker) {
                    previewedUri = null
                }
            },
            onDismiss = { previewedUri = null },
        )
    }

    if (uiState.requiresWritePermissionRegrant) {
        AlertDialog(
            onDismissRequest = onClearWriteRegrantRequest,
            title = { Text("Allow delete access") },
            text = {
                Text(
                    "Your current WhatsApp Media permission is read-only. Re-select your WhatsApp \"Media\" folder once so Yolker can also delete stickers from storage.",
                )
            },
            dismissButton = {
                TextButton(
                    onClick = onClearWriteRegrantRequest,
                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearWriteRegrantRequest()
                        folderPicker.launch(initialPickerHintUri)
                    },
                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
                ) {
                    Text("Re-grant folder")
                }
            },
        )
    }

    val targets = packTargetUris
    if (targets != null) {
        AddToPackSheet(
            targetCount = targets.size,
            packs = uiState.packs,
            onSelectPack = { pack ->
                onAddToPack(pack, targets, packTargetClearsSelection) {
                    packTargetUris = null
                }
            },
            onCreatePackClick = { showCreatePackForStickersDialog = true },
            onDismiss = { packTargetUris = null },
        )
    }

    if (showCreatePackForStickersDialog && targets != null) {
        PackNameDialog(
            title = "New pack",
            confirmLabel = "Create",
            errorMessage = uiState.packDialogError,
            onClearError = onClearPackDialogError,
            onConfirm = { name ->
                onCreatePackWithStickers(name, targets, packTargetClearsSelection) {
                    showCreatePackForStickersDialog = false
                    packTargetUris = null
                }
            },
            onDismiss = {
                onClearPackDialogError()
                showCreatePackForStickersDialog = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScrollToTopMorphButton(
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapesFor(ButtonDefaults.ExtraSmallContainerHeight),
        colors = ButtonDefaults.elevatedButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        elevation = ButtonDefaults.elevatedButtonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
        ),
        contentPadding = ButtonDefaults.contentPaddingFor(
            ButtonDefaults.ExtraSmallContainerHeight,
            hasStartIcon = true,
        ),
        modifier = Modifier.height(36.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.ArrowUpward,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "Scroll to top",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InteractiveStickerScrollbar(
    gridState: LazyGridState,
    displayedCount: Int,
    totalKnownCount: Int,
    hasMore: Boolean,
    onDraggingChanged: (Boolean) -> Unit,
    onEnsureIndexLoaded: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeItemCount = if (hasMore) totalKnownCount else displayedCount
    if (activeItemCount <= 24) return

    val scope = rememberCoroutineScope()
    val motionScheme = MaterialTheme.motionScheme
    val density = LocalDensity.current

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var isVisible by remember { mutableStateOf(false) }

    LaunchedEffect(gridState.isScrollInProgress, isDragging) {
        if (gridState.isScrollInProgress || isDragging) {
            isVisible = true
        } else {
            delay(1_100L)
            isVisible = false
        }
    }

    val scrollFraction by remember(activeItemCount) {
        derivedStateOf {
            val layout = gridState.layoutInfo
            val visibleCount = layout.visibleItemsInfo.size.coerceAtLeast(1)
            val maxFirstIndex = (activeItemCount - visibleCount).coerceAtLeast(1)
            (gridState.firstVisibleItemIndex.toFloat() / maxFirstIndex.toFloat()).coerceIn(0f, 1f)
        }
    }

    val effectiveFraction = if (isDragging) dragFraction else scrollFraction
    val barAlpha by animateFloatAsState(
        targetValue = if (isVisible || isDragging) 1f else 0f,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "scrollbar_alpha",
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (isDragging) 10.dp else 5.dp,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "scrollbar_thumb_width",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (isDragging) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "scrollbar_thumb_color",
    )

    BoxWithConstraints(
        modifier = modifier
            .width(28.dp)
            .fillMaxHeight()
            .alpha(barAlpha)
            .pointerInput(activeItemCount, displayedCount) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        onDraggingChanged(true)
                        val fraction = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        dragFraction = fraction
                        val targetIndex = (fraction * (activeItemCount - 1)).roundToInt()
                            .coerceIn(0, (activeItemCount - 1).coerceAtLeast(0))
                        onEnsureIndexLoaded(targetIndex)
                        scope.launch {
                            gridState.scrollToItem(targetIndex.coerceAtMost((displayedCount - 1).coerceAtLeast(0)))
                        }
                    },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        val fraction = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        dragFraction = fraction
                        val targetIndex = (fraction * (activeItemCount - 1)).roundToInt()
                            .coerceIn(0, (activeItemCount - 1).coerceAtLeast(0))
                        onEnsureIndexLoaded(targetIndex)
                        scope.launch {
                            gridState.scrollToItem(targetIndex.coerceAtMost((displayedCount - 1).coerceAtLeast(0)))
                        }
                    },
                    onDragEnd = {
                        isDragging = false
                        onDraggingChanged(false)
                    },
                    onDragCancel = {
                        isDragging = false
                        onDraggingChanged(false)
                    },
                )
            },
    ) {
        val trackHeightPx = with(density) { maxHeight.toPx() }
        val thumbHeightDp = 44.dp
        val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
        val maxOffsetPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(0f)
        val thumbOffsetPx = (effectiveFraction * maxOffsetPx).roundToInt()

        if (isDragging) {
            val previewItem = ((effectiveFraction * (activeItemCount - 1)).roundToInt() + 1)
                .coerceIn(1, activeItemCount)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                tonalElevation = 4.dp,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset {
                        IntOffset(
                            x = with(density) { (-34).dp.roundToPx() },
                            y = (thumbOffsetPx + (thumbHeightPx / 4f).roundToInt()).coerceIn(0, maxOffsetPx.roundToInt()),
                        )
                    },
            ) {
                Text(
                    text = "$previewItem / $activeItemCount",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, thumbOffsetPx) }
                .padding(end = 2.dp)
                .size(width = thumbWidth, height = thumbHeightDp)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StickerFilterChipsRow(
    activeFilter: StickerChipFilter,
    packs: List<PackSummary>,
    onSelectFilter: (StickerChipFilter) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item(key = "filter_all") {
            val selected = activeFilter == StickerChipFilter.All
            FilterChip(
                selected = selected,
                onClick = { onSelectFilter(StickerChipFilter.All) },
                shape = FilterChipDefaults.shape,
                label = { Text("All", maxLines = 1) },
            )
        }
        item(key = "filter_favorites") {
            val isFav = activeFilter == StickerChipFilter.Favorites
            FilterChip(
                selected = isFav,
                onClick = { onSelectFilter(StickerChipFilter.Favorites) },
                label = { Text("Favorites", maxLines = 1) },
                leadingIcon = {
                    Icon(
                        imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
        }
        items(
            items = packs,
            key = { "filter_pack_${it.id}" },
        ) { pack ->
            FilterChip(
                selected = activeFilter == StickerChipFilter.Pack(pack.id),
                onClick = { onSelectFilter(StickerChipFilter.Pack(pack.id)) },
                label = {
                    Text(
                        text = "${pack.name} (${pack.stickerCount})",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StickerGridCell(
    sticker: StickerItem,
    isSelected: Boolean,
    isScrolling: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val motionScheme = MaterialTheme.motionScheme

    val cellScale by animateFloatAsState(
        targetValue = when {
            isSelected -> 0.93f
            isScrolling -> 0.97f
            else -> 1f
        },
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "sticker_cell_scale",
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isSelected) 22.dp else 14.dp,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "sticker_cell_corner",
    )

    Card(
        shape = RoundedCornerShape(cornerRadius),
        border = if (isSelected) BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary) else null,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
        ),
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = cellScale
                scaleY = cellScale
            }
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val errorPainter = rememberVectorPainter(Icons.Rounded.BrokenImage)
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(sticker.uri)
                    .size(256)
                    .crossfade(true)
                    .build(),
                contentDescription = sticker.displayName,
                contentScale = ContentScale.Fit,
                error = errorPainter,
                modifier = Modifier.fillMaxSize(),
            )
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp),
                )
            } else if (sticker.isFavorite) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = "Favorite",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(16.dp),
                )
            }
        }
    }
}
