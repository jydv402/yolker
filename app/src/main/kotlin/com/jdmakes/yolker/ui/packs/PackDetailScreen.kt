package com.jdmakes.yolker.ui.packs

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.jdmakes.yolker.data.StickerItem
import com.jdmakes.yolker.ui.common.EmptyOrErrorState
import com.jdmakes.yolker.ui.common.ExpressiveLoadingState
import com.jdmakes.yolker.ui.stickers.StickerPreviewSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PackDetailScreen(
    uiState: PackDetailUiState,
    onBack: () -> Unit,
    onOpenStickersTab: () -> Unit,
    onRenamePack: (String, onSuccess: () -> Unit) -> Unit,
    onClearRenameError: () -> Unit,
    onDeletePack: () -> Unit,
    onRemoveSticker: (String) -> Unit,
    onMoveSticker: (String, Int) -> Unit,
    onToggleFavorite: (StickerItem) -> Unit,
    onSharePack: () -> Unit,
    onShareSingle: (StickerItem) -> Unit,
    onExportSticker: (sourceUri: String, destUri: Uri) -> Unit,
    onSnackbarShown: () -> Unit,
    onEditOrderModeChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isEditOrderMode by remember { mutableStateOf(false) }
    var selectedUriForOrder by remember { mutableStateOf<String?>(null) }
    var previewedUri by remember { mutableStateOf<String?>(null) }
    var pendingExportUri by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isEditOrderMode) {
        onEditOrderModeChange(isEditOrderMode)
    }
    DisposableEffect(Unit) {
        onDispose { onEditOrderModeChange(false) }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/webp"),
    ) { destUri ->
        val src = pendingExportUri
        pendingExportUri = null
        if (src != null && destUri != null) {
            onExportSticker(src, destUri)
        }
    }

    LaunchedEffect(uiState.deleted, uiState.isLoading, uiState.pack) {
        if (uiState.deleted || (!uiState.isLoading && uiState.pack == null)) {
            onBack()
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onSnackbarShown()
        }
    }

    BackHandler(enabled = isEditOrderMode) {
        isEditOrderMode = false
        selectedUriForOrder = null
    }

    val previewSticker = remember(uiState.stickers, previewedUri) {
        uiState.stickers.firstOrNull { it.uri == previewedUri }
    }
    val orderedSelectionIndex = remember(uiState.stickers, selectedUriForOrder) {
        uiState.stickers.indexOfFirst { it.uri == selectedUriForOrder }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = if (isEditOrderMode) 0.dp else 76.dp),
            )
        },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(onClick = {
                        if (isEditOrderMode) {
                            isEditOrderMode = false
                            selectedUriForOrder = null
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(
                            imageVector = if (isEditOrderMode) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (isEditOrderMode) "Done editing" else "Back",
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = if (isEditOrderMode) "Reorder pack" else (uiState.pack?.name ?: "Pack"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${uiState.stickers.size} stickers",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    if (uiState.stickers.isNotEmpty() && !isEditOrderMode) {
                        IconButton(onClick = onSharePack) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share pack")
                        }
                    }
                    if (uiState.stickers.isNotEmpty()) {
                        IconButton(onClick = {
                            isEditOrderMode = !isEditOrderMode
                            selectedUriForOrder = if (isEditOrderMode) uiState.stickers.firstOrNull()?.uri else null
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Reorder stickers",
                            )
                        }
                    }
                    IconButton(onClick = { showRenameDialog = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Rename pack")
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete pack")
                    }
                },
            )
        },
        bottomBar = {
            if (isEditOrderMode && selectedUriForOrder != null && orderedSelectionIndex >= 0) {
                val activeUri = selectedUriForOrder!!
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 4.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(
                                onClick = { onMoveSticker(activeUri, -1) },
                                enabled = orderedSelectionIndex > 0,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Move earlier")
                            }
                            IconButton(
                                onClick = { onMoveSticker(activeUri, +1) },
                                enabled = orderedSelectionIndex < uiState.stickers.lastIndex,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Move later")
                            }
                        }
                        TextButton(
                            onClick = {
                                onRemoveSticker(activeUri)
                                selectedUriForOrder = null
                            },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                            Text("Remove")
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                uiState.isLoading -> ExpressiveLoadingState("Loading pack…")
                uiState.stickers.isEmpty() -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.CollectionsBookmark,
                        title = "Pack is empty",
                        description = "Long-press stickers in the Stickers tab to add them to this pack.",
                        primaryActionLabel = "Browse Stickers",
                        onPrimaryAction = onOpenStickersTab,
                    )
                }
                else -> {
                    val context = LocalContext.current
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 96.dp),
                        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(uiState.stickers, key = { it.uri }) { sticker ->
                            val isOrderSelected = isEditOrderMode && sticker.uri == selectedUriForOrder
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                border = if (isOrderSelected) {
                                    BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                },
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clickable {
                                        if (isEditOrderMode) {
                                            selectedUriForOrder = sticker.uri
                                        } else {
                                            previewedUri = sticker.uri
                                        }
                                    },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(sticker.uri)
                                            .size(256)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = sticker.displayName,
                                        contentScale = ContentScale.Fit,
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

    if (previewSticker != null) {
        StickerPreviewSheet(
            sticker = previewSticker,
            onToggleFavorite = { onToggleFavorite(previewSticker) },
            onShare = { onShareSingle(previewSticker) },
            onSaveCopy = {
                pendingExportUri = previewSticker.uri
                exportLauncher.launch(previewSticker.displayName)
            },
            onRemoveFromPack = {
                onRemoveSticker(previewSticker.uri)
                previewedUri = null
            },
            onDismiss = { previewedUri = null },
        )
    }

    if (showRenameDialog) {
        PackNameDialog(
            title = "Rename pack",
            confirmLabel = "Save",
            initialName = uiState.pack?.name.orEmpty(),
            errorMessage = uiState.renameError,
            onClearError = onClearRenameError,
            onConfirm = { next ->
                onRenamePack(next) { showRenameDialog = false }
            },
            onDismiss = {
                onClearRenameError()
                showRenameDialog = false
            },
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete pack?") },
            text = {
                Text("This removes the pack \"${uiState.pack?.name.orEmpty()}\". Your original sticker files on disk are never deleted.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeletePack()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
