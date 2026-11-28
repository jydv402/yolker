package com.jdmakes.yolker.ui.statuses

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.data.MediaKind
import com.jdmakes.yolker.data.ScannedMediaFile
import com.jdmakes.yolker.ui.common.EmptyOrErrorState
import com.jdmakes.yolker.ui.common.ExpressiveLoadingState
import com.jdmakes.yolker.ui.common.GooglePhotosMediaCell
import com.jdmakes.yolker.ui.common.MediaViewerDialog

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun StatusesScreen(
    uiState: StatusesUiState,
    initialPickerHintUri: Uri?,
    onFolderPicked: (Uri?) -> Unit,
    onRefresh: () -> Unit,
    onSelectFilter: (StatusFilter) -> Unit,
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

    val exportImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/*"),
    ) { destUri ->
        val src = pendingExportUri
        pendingExportUri = null
        if (src != null && destUri != null) onExportItem(src, destUri)
    }

    val exportVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4"),
    ) { destUri ->
        val src = pendingExportUri
        pendingExportUri = null
        if (src != null && destUri != null) onExportItem(src, destUri)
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

    val previewMedia = remember(uiState.content, previewedUri) {
        val ready = uiState.content as? StatusesContentState.Ready
        ready?.items?.firstOrNull { it.uri == previewedUri }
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
                        Text("Statuses", style = MaterialTheme.typography.titleLarge)
                        if (uiState.totalCount > 0) {
                            Text(
                                text = "${uiState.totalCount} statuses",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    if (uiState.folderAccess is FolderAccessState.Ready) {
                        IconButton(onClick = onRefresh, enabled = !uiState.isScanning) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Rescan statuses")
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
            if (uiState.totalCount > 0) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                ) {
                    StatusFilter.entries.forEachIndexed { index, filter ->
                        ToggleButton(
                            checked = uiState.filter == filter,
                            onCheckedChange = { checked ->
                                if (checked) onSelectFilter(filter)
                            },
                            shapes = when (index) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                StatusFilter.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            },
                            modifier = Modifier.semantics { role = Role.RadioButton },
                        ) {
                            Text(filter.label)
                        }
                    }
                }
            }

            when (val content = uiState.content) {
                StatusesContentState.Loading -> {
                    ExpressiveLoadingState(message = "Scanning WhatsApp Statuses…")
                }

                StatusesContentState.PermissionRequired -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Choose WhatsApp Media",
                        description = "Grant read access to your WhatsApp \"Media\" folder so Yolker can display recent status photos and videos.",
                        primaryActionLabel = "Select WhatsApp Media",
                        onPrimaryAction = { folderPicker.launch(initialPickerHintUri) },
                    )
                }

                StatusesContentState.FolderUnavailable -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.FolderOff,
                        title = "Folder unavailable",
                        description = "The previously selected WhatsApp \"Media\" folder could not be read. Please select it again.",
                        primaryActionLabel = "Re-select WhatsApp Media",
                        onPrimaryAction = { folderPicker.launch(initialPickerHintUri) },
                    )
                }

                StatusesContentState.EmptyFolder -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.AutoAwesomeMotion,
                        title = "No statuses yet",
                        description = "View statuses inside WhatsApp first so they appear in your .Statuses folder, then rescan.",
                        primaryActionLabel = "Rescan",
                        onPrimaryAction = onRefresh,
                        secondaryActionLabel = "Change folder",
                        onSecondaryAction = { folderPicker.launch(initialPickerHintUri) },
                    )
                }

                is StatusesContentState.EmptyFilter -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.PhotoLibrary,
                        title = "No ${content.filter.label.lowercase()}",
                        description = "No matching status items were found under this filter.",
                        primaryActionLabel = "Show all",
                        onPrimaryAction = { onSelectFilter(StatusFilter.All) },
                    )
                }

                is StatusesContentState.Error -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.ErrorOutline,
                        title = "Couldn't read statuses",
                        description = content.message,
                        primaryActionLabel = "Retry",
                        onPrimaryAction = onRefresh,
                    )
                }

                is StatusesContentState.Ready -> {
                    PullToRefreshBox(
                        isRefreshing = uiState.isScanning,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 110.dp),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 96.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(
                                items = content.items,
                                key = { it.uri },
                            ) { item ->
                                GooglePhotosMediaCell(
                                    item = item,
                                    onClick = { previewedUri = item.uri },
                                )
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
                when (previewMedia.kind) {
                    MediaKind.Video -> exportVideoLauncher.launch(previewMedia.displayName)
                    MediaKind.Image,
                    MediaKind.Audio,
                    -> exportImageLauncher.launch(previewMedia.displayName)
                }
            },
            onDismiss = { previewedUri = null },
        )
    }
}
