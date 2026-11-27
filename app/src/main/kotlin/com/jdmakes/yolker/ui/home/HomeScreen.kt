package com.jdmakes.yolker.ui.home

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jdmakes.yolker.data.db.MediaItemEntity
import com.jdmakes.yolker.data.db.PackSummary
import com.jdmakes.yolker.ime.ImeSetupHelper
import com.jdmakes.yolker.ui.packs.PackNameDialog
import com.jdmakes.yolker.ui.stickers.StickerPreviewSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onOpenStickersTab: () -> Unit,
    onOpenPack: (Long) -> Unit,
    onCreatePack: (String, (Long) -> Unit) -> Unit,
    onClearCreatePackError: () -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onShareSticker: (MediaItemEntity) -> Unit,
    onExportSticker: (sourceUri: String, destUri: Uri) -> Unit,
    onSnackbarShown: () -> Unit,
    onOpenSetupGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showCreatePackDialog by remember { mutableStateOf(false) }
    var previewedUri by remember { mutableStateOf<String?>(null) }
    var pendingExportUri by remember { mutableStateOf<String?>(null) }
    var imeEnabled by remember { mutableStateOf(ImeSetupHelper.isYolkerImeEnabled(context)) }

    LifecycleResumeEffect(Unit) {
        imeEnabled = ImeSetupHelper.isYolkerImeEnabled(context)
        onPauseOrDispose {}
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

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onSnackbarShown()
        }
    }

    val previewSticker = remember(uiState.favorites, previewedUri) {
        uiState.favorites.firstOrNull { it.uri == previewedUri }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    Column {
                        Text(
                            text = "Yolker",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${uiState.stickerCount} stickers · ${uiState.packs.size} packs",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSetupGuide) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = "How Yolker works",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { showCreatePackDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New pack")
                    }
                    FilledTonalButton(
                        onClick = onOpenStickersTab,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Collections, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Stickers")
                    }
                }
            }

            if (!imeEnabled) {
                item {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Enable Sticker Keyboard",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = "Turn on Yolker Stickers in Keyboard Settings to drop static and animated stickers right inside WhatsApp chats.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Button(onClick = { ImeSetupHelper.openKeyboardSettings(context) }) {
                                Text("Enable in Keyboard Settings")
                            }
                        }
                    }
                }
            }

            if (uiState.favorites.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Favorites",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(uiState.favorites, key = { it.uri }) { sticker ->
                                FavoriteTile(
                                    sticker = sticker,
                                    onClick = { previewedUri = sticker.uri },
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Packs",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            if (uiState.packs.isEmpty()) {
                item {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "No packs yet",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Create a pack or long-press stickers in the Stickers tab to group your favorites.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(uiState.packs, key = { it.id }) { pack ->
                    PackSummaryCard(
                        pack = pack,
                        onClick = { onOpenPack(pack.id) },
                    )
                }
            }
        }
    }

    if (showCreatePackDialog) {
        PackNameDialog(
            title = "New pack",
            confirmLabel = "Create",
            errorMessage = uiState.createPackError,
            onClearError = onClearCreatePackError,
            onConfirm = { name ->
                onCreatePack(name) { packId ->
                    showCreatePackDialog = false
                    onOpenPack(packId)
                }
            },
            onDismiss = {
                onClearCreatePackError()
                showCreatePackDialog = false
            },
        )
    }

    if (previewSticker != null) {
        StickerPreviewSheet(
            sticker = previewSticker,
            onToggleFavorite = { onToggleFavorite(previewSticker) },
            onShare = { onShareSticker(previewSticker) },
            onSaveCopy = {
                pendingExportUri = previewSticker.uri
                exportLauncher.launch(previewSticker.displayName)
            },
            onDismiss = { previewedUri = null },
        )
    }
}

@Composable
private fun FavoriteTile(
    sticker: MediaItemEntity,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    ElevatedCard(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        modifier = Modifier
            .size(80.dp)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(sticker.uri)
                .size(200)
                .crossfade(true)
                .build(),
            contentDescription = sticker.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
        )
    }
}

@Composable
private fun PackSummaryCard(
    pack: PackSummary,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (pack.coverUri != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(pack.coverUri)
                                .size(160)
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CollectionsBookmark,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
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
                )
            }
        }
    }
}

@Composable
fun SetupGuideScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "How Yolker works",
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = "1. Grant access to your WhatsApp Stickers folder.\n" +
                "2. Long-press stickers to curate named packs.\n" +
                "3. Forward to apps via Share Sheet or send directly into WhatsApp chats from the Yolker sticker keyboard.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onBack) {
            Text("Back to Home")
        }
    }
}
