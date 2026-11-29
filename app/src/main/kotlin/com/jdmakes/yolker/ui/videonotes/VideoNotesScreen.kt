package com.jdmakes.yolker.ui.videonotes

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.data.ScannedMediaFile
import com.jdmakes.yolker.ui.common.BottomLoadMoreIndicator
import com.jdmakes.yolker.ui.common.EmptyOrErrorState
import com.jdmakes.yolker.ui.common.ExpressiveLoadingState
import com.jdmakes.yolker.ui.common.GooglePhotosMediaCell
import com.jdmakes.yolker.ui.common.LazyGridPrefetchEffect
import com.jdmakes.yolker.ui.common.MediaViewerDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoNotesScreen(
    uiState: VideoNotesUiState,
    initialPickerHintUri: Uri?,
    onFolderPicked: (Uri?) -> Unit,
    onEnsureLoaded: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onShareItem: (ScannedMediaFile) -> Unit,
    onExportItem: (sourceUri: String, destUri: Uri) -> Unit,
    onSnackbarShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var previewedUri by remember { mutableStateOf<String?>(null) }
    var pendingExportUri by remember { mutableStateOf<String?>(null) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = onFolderPicked,
    )

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4"),
    ) { destUri ->
        val src = pendingExportUri
        pendingExportUri = null
        if (src != null && destUri != null) onExportItem(src, destUri)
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

    val previewMedia = remember(uiState.content, previewedUri) {
        val ready = uiState.content as? VideoNotesContentState.Ready
        ready?.sections
            ?.asSequence()
            ?.flatMap { it.items.asSequence() }
            ?.firstOrNull { it.uri == previewedUri }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 76.dp),
            )
        },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    Column {
                        Text("Video Notes", style = MaterialTheme.typography.titleLarge)
                        if (uiState.totalCount > 0) {
                            Text(
                                text = "${uiState.totalCount}${if (uiState.hasMore) "+" else ""} clips",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    if (uiState.folderAccess is FolderAccessState.Ready) {
                        IconButton(onClick = onRefresh, enabled = !uiState.isScanning) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Rescan video notes")
                        }
                    } else {
                        TextButton(onClick = { folderPicker.launch(initialPickerHintUri) }) {
                            Text("Grant folder")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (val content = uiState.content) {
                VideoNotesContentState.Loading -> {
                    ExpressiveLoadingState(message = "Scanning WhatsApp Video Notes…")
                }

                VideoNotesContentState.PermissionRequired -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Choose WhatsApp Media",
                        description = "Grant read access to your WhatsApp \"Media\" folder so Yolker can scan weekly folders and organize video notes by date.",
                        primaryActionLabel = "Select WhatsApp Media",
                        onPrimaryAction = { folderPicker.launch(initialPickerHintUri) },
                    )
                }

                VideoNotesContentState.FolderUnavailable -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.FolderOff,
                        title = "Folder unavailable",
                        description = "The previously selected WhatsApp \"Media\" folder could not be read. Please select it again.",
                        primaryActionLabel = "Re-select folder",
                        onPrimaryAction = { folderPicker.launch(initialPickerHintUri) },
                    )
                }

                VideoNotesContentState.EmptyFolder -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.Videocam,
                        title = "No video notes found",
                        description = "No .mp4 video notes were found inside WhatsApp Video Notes.",
                        primaryActionLabel = "Rescan",
                        onPrimaryAction = onRefresh,
                        secondaryActionLabel = "Change folder",
                        onSecondaryAction = { folderPicker.launch(initialPickerHintUri) },
                    )
                }

                is VideoNotesContentState.Error -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.ErrorOutline,
                        title = "Couldn't read video notes",
                        description = content.message,
                        primaryActionLabel = "Retry",
                        onPrimaryAction = onRefresh,
                    )
                }

                is VideoNotesContentState.Ready -> {
                    val gridState = rememberLazyGridState()
                    val renderedItemCount = remember(content.sections) {
                        content.sections.sumOf { 1 + it.items.size }
                    }
                    LazyGridPrefetchEffect(
                        gridState = gridState,
                        totalCount = renderedItemCount,
                        hasMore = uiState.hasMore,
                        isLoadingMore = uiState.isLoadingMore,
                        onLoadMore = onLoadMore,
                    )

                    PullToRefreshBox(
                        isRefreshing = uiState.isScanning,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(minSize = 110.dp),
                            contentPadding = PaddingValues(bottom = 96.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            content.sections.forEach { section ->
                                item(
                                    key = "header_${section.key}",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = section.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${section.items.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                items(
                                    items = section.items,
                                    key = { it.uri },
                                ) { item ->
                                    GooglePhotosMediaCell(
                                        item = item,
                                        onClick = { previewedUri = item.uri },
                                    )
                                }
                            }
                            if (uiState.isLoadingMore && uiState.hasMore) {
                                item(
                                    key = "video_notes_loading_footer",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    BottomLoadMoreIndicator()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (previewMedia != null) {
        MediaViewerDialog(
            media = previewMedia,
            onShare = { onShareItem(previewMedia) },
            onSaveCopy = {
                pendingExportUri = previewMedia.uri
                exportLauncher.launch(previewMedia.displayName)
            },
            onDismiss = { previewedUri = null },
        )
    }
}
