package com.jdmakes.yolker.ui.voicenotes

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jdmakes.yolker.data.ArrivalDateGrouper
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.data.ScannedMediaFile
import com.jdmakes.yolker.ui.common.BottomLoadMoreIndicator
import com.jdmakes.yolker.ui.common.EmptyOrErrorState
import com.jdmakes.yolker.ui.common.ExpressiveLoadingState
import com.jdmakes.yolker.ui.common.LazyListPrefetchEffect

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VoiceNotesScreen(
    uiState: VoiceNotesUiState,
    initialPickerHintUri: Uri?,
    onFolderPicked: (Uri?) -> Unit,
    onEnsureLoaded: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onTogglePlay: (ScannedMediaFile) -> Unit,
    onSeekFraction: (Float) -> Unit,
    onPausePlayback: () -> Unit,
    onShareItem: (ScannedMediaFile) -> Unit,
    onExportItem: (sourceUri: String, destUri: Uri) -> Unit,
    onSnackbarShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingExportUri by remember { mutableStateOf<String?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = onFolderPicked,
    )

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/ogg"),
    ) { destUri ->
        val src = pendingExportUri
        pendingExportUri = null
        if (src != null && destUri != null) onExportItem(src, destUri)
    }

    LifecycleResumeEffect(Unit) {
        onEnsureLoaded()
        onPauseOrDispose {}
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                onPausePlayback()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onPausePlayback()
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onSnackbarShown()
        }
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
                        Text("Voice Notes", style = MaterialTheme.typography.titleLarge)
                        if (uiState.totalCount > 0) {
                            Text(
                                text = "${uiState.totalCount}${if (uiState.hasMore) "+" else ""} voice notes",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    if (uiState.folderAccess is FolderAccessState.Ready) {
                        IconButton(onClick = onRefresh, enabled = !uiState.isScanning) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Rescan voice notes")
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
                VoiceNotesContentState.Loading -> {
                    ExpressiveLoadingState(message = "Scanning WhatsApp Voice Notes…")
                }

                VoiceNotesContentState.PermissionRequired -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Choose WhatsApp Media",
                        description = "Grant read access to your WhatsApp \"Media\" folder to organize weekly .opus voice notes by date and play them inline.",
                        primaryActionLabel = "Select WhatsApp Media",
                        onPrimaryAction = { folderPicker.launch(initialPickerHintUri) },
                    )
                }

                VoiceNotesContentState.FolderUnavailable -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.FolderOff,
                        title = "Folder unavailable",
                        description = "The previously selected WhatsApp \"Media\" folder could not be read. Please select it again.",
                        primaryActionLabel = "Re-select folder",
                        onPrimaryAction = { folderPicker.launch(initialPickerHintUri) },
                    )
                }

                VoiceNotesContentState.EmptyFolder -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.GraphicEq,
                        title = "No voice notes found",
                        description = "No .opus voice notes were found inside WhatsApp Voice Notes.",
                        primaryActionLabel = "Rescan",
                        onPrimaryAction = onRefresh,
                        secondaryActionLabel = "Change folder",
                        onSecondaryAction = { folderPicker.launch(initialPickerHintUri) },
                    )
                }

                is VoiceNotesContentState.Error -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.ErrorOutline,
                        title = "Couldn't read voice notes",
                        description = content.message,
                        primaryActionLabel = "Retry",
                        onPrimaryAction = onRefresh,
                    )
                }

                is VoiceNotesContentState.Ready -> {
                    val listState = rememberLazyListState()
                    val renderedItemCount = remember(content.sections) {
                        content.sections.sumOf { 1 + it.items.size }
                    }
                    LazyListPrefetchEffect(
                        listState = listState,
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
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            content.sections.forEach { section ->
                                item(key = "header_${section.key}") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp, bottom = 6.dp, start = 4.dp, end = 4.dp),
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

                                itemsIndexed(
                                    items = section.items,
                                    key = { _, item -> item.uri },
                                ) { index, item ->
                                    val isActive = uiState.playback.activeUri == item.uri
                                    VoiceNoteRow(
                                        item = item,
                                        index = index,
                                        sectionCount = section.items.size,
                                        isActive = isActive,
                                        playback = uiState.playback,
                                        onTogglePlay = { onTogglePlay(item) },
                                        onSeekFraction = onSeekFraction,
                                        onShare = { onShareItem(item) },
                                        onSaveCopy = {
                                            pendingExportUri = item.uri
                                            exportLauncher.launch(item.displayName)
                                        },
                                    )
                                }
                            }
                            if (uiState.isLoadingMore && uiState.hasMore) {
                                item(key = "voice_notes_loading_footer") {
                                    BottomLoadMoreIndicator()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VoiceNoteRow(
    item: ScannedMediaFile,
    index: Int,
    sectionCount: Int,
    isActive: Boolean,
    playback: VoicePlaybackState,
    onTogglePlay: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onShare: () -> Unit,
    onSaveCopy: () -> Unit,
) {
    val timeLabel = remember(item.lastModifiedMs) {
        ArrivalDateGrouper.formatTimeOfDay(item.lastModifiedMs)
    }
    val sizeLabel = remember(item.sizeBytes) {
        ArrivalDateGrouper.formatFileSize(item.sizeBytes)
    }
    val metaText = if (timeLabel.isNotEmpty()) "$timeLabel • $sizeLabel" else sizeLabel

    val sliderState = rememberSliderState(
        value = if (isActive) playback.progressFraction else 0f,
    )

    if (isActive) {
        LaunchedEffect(playback.positionMs, playback.durationMs) {
            if (!sliderState.isDragging) {
                sliderState.value = playback.progressFraction
            }
        }
    }

    SegmentedListItem(
        onClick = onTogglePlay,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = sectionCount),
        colors = ListItemDefaults.segmentedColors(
            containerColor = if (isActive) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
        ),
        leadingContent = {
            FilledTonalIconButton(onClick = onTogglePlay) {
                Icon(
                    imageVector = if (isActive && playback.isPlaying) {
                        Icons.Rounded.Pause
                    } else {
                        Icons.Rounded.PlayArrow
                    },
                    contentDescription = if (isActive && playback.isPlaying) "Pause" else "Play",
                )
            }
        },
        supportingContent = {
            Column {
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isActive) {
                    val activeFraction = if (sliderState.isDragging) sliderState.value else playback.progressFraction
                    val activePosMs = if (sliderState.isDragging && playback.durationMs > 0L) {
                        (sliderState.value * playback.durationMs).toLong()
                    } else {
                        playback.positionMs
                    }
                    Spacer(Modifier.height(4.dp))
                    Slider(
                        state = sliderState,
                        onValueChange = { sliderState.value = it },
                        onValueChangeFinished = { onSeekFraction(sliderState.value) },
                        track = {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                LinearWavyProgressIndicator(
                                    progress = { activeFraction },
                                    amplitude = { if (playback.isPlaying) 1f else 0f },
                                    stopSize = 0.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = ArrivalDateGrouper.formatDurationMmSs(activePosMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = ArrivalDateGrouper.formatDurationMmSs(playback.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onShare) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share voice note")
                }
                IconButton(onClick = onSaveCopy) {
                    Icon(Icons.Rounded.Download, contentDescription = "Save copy")
                }
            }
        },
    ) {
        Text(
            text = item.displayName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
