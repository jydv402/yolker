package com.jdmakes.yolker.ui.stickers

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.data.db.MediaItemEntity
import com.jdmakes.yolker.data.db.PackSummary
import com.jdmakes.yolker.ui.common.EmptyOrErrorState
import com.jdmakes.yolker.ui.common.ExpressiveLoadingState
import com.jdmakes.yolker.ui.packs.AddToPackSheet
import com.jdmakes.yolker.ui.packs.PackNameDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickersScreen(
    uiState: StickersUiState,
    initialPickerHintUri: Uri?,
    onFolderPicked: (Uri?) -> Unit,
    onRefresh: () -> Unit,
    onSelectSubTab: (StickersSubTab) -> Unit,
    onSelectChipFilter: (StickerChipFilter) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onToggleSelection: (String) -> Unit,
    onClearSelection: () -> Unit,
    onShareSelected: () -> Unit,
    onShareSingle: (MediaItemEntity) -> Unit,
    onExportSticker: (sourceUri: String, destUri: Uri) -> Unit,
    onAddToPack: (PackSummary, List<String>, Boolean, () -> Unit) -> Unit,
    onCreatePackWithStickers: (String, List<String>, Boolean, (Long) -> Unit) -> Unit,
    onClearPackDialogError: () -> Unit,
    onOpenPack: (Long) -> Unit,
    onSnackbarShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var previewedUri by remember { mutableStateOf<String?>(null) }
    var pendingExportUri by remember { mutableStateOf<String?>(null) }
    var packTargetUris by remember { mutableStateOf<List<String>?>(null) }
    var packTargetClearsSelection by remember { mutableStateOf(false) }
    var showCreatePackForStickersDialog by remember { mutableStateOf(false) }
    var showCreateEmptyPackDialog by remember { mutableStateOf(false) }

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
        onRefresh()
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

    val isSelectionBarVisible =
        uiState.activeSubTab == StickersSubTab.AllStickers && uiState.isSelecting

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (isSelectionBarVisible) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    navigationIcon = {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                        }
                    },
                    title = { Text("${uiState.selectedUris.size} selected") },
                    actions = {
                        IconButton(onClick = onShareSelected) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share selected")
                        }
                        FilledTonalButton(
                            onClick = {
                                packTargetUris = uiState.selectedUris.toList()
                                packTargetClearsSelection = true
                            },
                            modifier = Modifier.padding(end = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CreateNewFolder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Pack")
                        }
                    },
                )
            } else {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                    title = {
                        Column {
                            Text(
                                text = "Stickers",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            val subtitle = when (uiState.activeSubTab) {
                                StickersSubTab.AllStickers -> if (uiState.totalCount > 0) {
                                    "${uiState.totalCount} stickers"
                                } else {
                                    null
                                }
                                StickersSubTab.StickerPacks -> if (uiState.packs.isNotEmpty()) {
                                    if (uiState.packs.size == 1) "1 pack" else "${uiState.packs.size} packs"
                                } else {
                                    null
                                }
                            }
                            if (subtitle != null) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    actions = {
                        when (uiState.activeSubTab) {
                            StickersSubTab.AllStickers -> {
                                if (uiState.folderAccess is FolderAccessState.Ready) {
                                    IconButton(onClick = onRefresh, enabled = !uiState.isScanning) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Rescan stickers",
                                        )
                                    }
                                } else {
                                    TextButton(onClick = { folderPicker.launch(initialPickerHintUri) }) {
                                        Text("Grant folder")
                                    }
                                }
                            }
                            StickersSubTab.StickerPacks -> {
                                FilledTonalButton(
                                    onClick = { showCreateEmptyPackDialog = true },
                                    modifier = Modifier.padding(end = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("New pack")
                                }
                            }
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (!isSelectionBarVisible) {
                PrimaryTabRow(
                    selectedTabIndex = uiState.activeSubTab.ordinal,
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    Tab(
                        selected = uiState.activeSubTab == StickersSubTab.AllStickers,
                        onClick = { onSelectSubTab(StickersSubTab.AllStickers) },
                        text = {
                            Text(
                                text = "All Stickers",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                    Tab(
                        selected = uiState.activeSubTab == StickersSubTab.StickerPacks,
                        onClick = {
                            if (uiState.isSelecting) onClearSelection()
                            onSelectSubTab(StickersSubTab.StickerPacks)
                        },
                        text = {
                            Text(
                                text = "Sticker Packs",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }

            when (uiState.activeSubTab) {
                StickersSubTab.AllStickers -> AllStickersTabContent(
                    uiState = uiState,
                    onRequestPickFolder = { folderPicker.launch(initialPickerHintUri) },
                    onRefresh = onRefresh,
                    onSelectChipFilter = onSelectChipFilter,
                    onStickerClick = { sticker ->
                        if (uiState.isSelecting) {
                            onToggleSelection(sticker.uri)
                        } else {
                            previewedUri = sticker.uri
                        }
                    },
                    onStickerLongClick = { sticker -> onToggleSelection(sticker.uri) },
                )

                StickersSubTab.StickerPacks -> StickerPacksTabContent(
                    packs = uiState.packs,
                    onOpenPack = onOpenPack,
                    onCreatePack = { showCreateEmptyPackDialog = true },
                )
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
            onDismiss = { previewedUri = null },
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

    if (showCreateEmptyPackDialog) {
        PackNameDialog(
            title = "New pack",
            confirmLabel = "Create",
            errorMessage = uiState.packDialogError,
            onClearError = onClearPackDialogError,
            onConfirm = { name ->
                onCreatePackWithStickers(name, emptyList(), false) {
                    showCreateEmptyPackDialog = false
                }
            },
            onDismiss = {
                onClearPackDialogError()
                showCreateEmptyPackDialog = false
            },
        )
    }
}

@Composable
private fun AllStickersTabContent(
    uiState: StickersUiState,
    onRequestPickFolder: () -> Unit,
    onRefresh: () -> Unit,
    onSelectChipFilter: (StickerChipFilter) -> Unit,
    onStickerClick: (MediaItemEntity) -> Unit,
    onStickerLongClick: (MediaItemEntity) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (uiState.folderAccess !is FolderAccessState.Ready && uiState.totalCount > 0) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Folder access lost. Re-grant WhatsApp Stickers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onRequestPickFolder) {
                        Text("Re-grant")
                    }
                }
            }
        }

        if (uiState.totalCount > 0) {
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
                    title = "Choose WhatsApp Stickers",
                    description = "Grant read access strictly to your \"WhatsApp Stickers\" folder so Yolker can index your .webp stickers.",
                    primaryActionLabel = "Select WhatsApp Stickers",
                    onPrimaryAction = onRequestPickFolder,
                )
            }

            StickersContentState.FolderUnavailable -> {
                EmptyOrErrorState(
                    icon = Icons.Rounded.FolderOff,
                    title = "Folder unavailable",
                    description = "The previously selected \"WhatsApp Stickers\" folder could not be read. Please select it again.",
                    primaryActionLabel = "Re-select folder",
                    onPrimaryAction = onRequestPickFolder,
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
                    onSecondaryAction = onRequestPickFolder,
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
                    description = "Add stickers from All Stickers to see them under this pack filter.",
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
                PullToRefreshBox(
                    isRefreshing = uiState.isScanning && !uiState.isSelecting,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 96.dp),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(
                            items = content.stickers,
                            key = { it.uri },
                        ) { sticker ->
                            val isSelected = sticker.uri in uiState.selectedUris
                            StickerGridCell(
                                sticker = sticker,
                                isSelected = isSelected,
                                onClick = { onStickerClick(sticker) },
                                onLongClick = { onStickerLongClick(sticker) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StickerFilterChipsRow(
    activeFilter: StickerChipFilter,
    packs: List<PackSummary>,
    onSelectFilter: (StickerChipFilter) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item(key = "filter_all") {
            FilterChip(
                selected = activeFilter == StickerChipFilter.All,
                onClick = { onSelectFilter(StickerChipFilter.All) },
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

@Composable
private fun StickerPacksTabContent(
    packs: List<PackSummary>,
    onOpenPack: (Long) -> Unit,
    onCreatePack: () -> Unit,
) {
    if (packs.isEmpty()) {
        EmptyOrErrorState(
            icon = Icons.Rounded.CollectionsBookmark,
            title = "No sticker packs yet",
            description = "Group your favorite stickers into named packs for quick browsing and sharing.",
            primaryActionLabel = "Create pack",
            onPrimaryAction = onCreatePack,
        )
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 168.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(
            items = packs,
            key = { it.id },
        ) { pack ->
            StickerPackCard(
                pack = pack,
                onClick = { onOpenPack(pack.id) },
            )
        }
    }
}

@Composable
private fun StickerPackCard(
    pack: PackSummary,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    ElevatedCard(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.2f),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (pack.coverUri != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(pack.coverUri)
                                .size(256)
                                .crossfade(true)
                                .build(),
                            contentDescription = pack.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp)
                                .clip(MaterialTheme.shapes.small),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CollectionsBookmark,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = pack.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (pack.stickerCount == 1) "1 sticker" else "${pack.stickerCount} stickers",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StickerGridCell(
    sticker: MediaItemEntity,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val context = LocalContext.current
    Card(
        shape = MaterialTheme.shapes.medium,
        border = if (isSelected) BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary) else null,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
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
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(sticker.uri)
                    .size(256)
                    .crossfade(true)
                    .build(),
                contentDescription = sticker.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
                error = {
                    Icon(
                        imageVector = Icons.Rounded.BrokenImage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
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
