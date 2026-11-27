package com.jdmakes.yolker.ui.settings

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jdmakes.yolker.YolkerApplication
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.data.PickFolderResult
import com.jdmakes.yolker.data.WhatsAppMediaFolder
import com.jdmakes.yolker.ime.ImeSetupHelper
import com.jdmakes.yolker.ui.theme.ThemeMode
import kotlinx.coroutines.launch

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    stickersFolderAccess: FolderAccessState,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onStickersFolderPicked: (Uri?) -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val safScanner = (context.applicationContext as YolkerApplication).container.safScanner
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    var imeEnabled by remember { mutableStateOf(ImeSetupHelper.isYolkerImeEnabled(context)) }
    var pendingFolder by remember { mutableStateOf<WhatsAppMediaFolder?>(null) }
    var folderStates by remember {
        mutableStateOf<Map<WhatsAppMediaFolder, FolderAccessState>>(
            mapOf(WhatsAppMediaFolder.Stickers to stickersFolderAccess),
        )
    }

    LaunchedEffect(stickersFolderAccess) {
        folderStates = folderStates + (WhatsAppMediaFolder.Stickers to stickersFolderAccess)
    }

    fun refreshAllFolders() {
        scope.launch {
            val updated = WhatsAppMediaFolder.entries.associateWith { folder ->
                safScanner.checkAccess(folder)
            }
            folderStates = updated
        }
    }

    LifecycleResumeEffect(Unit) {
        imeEnabled = ImeSetupHelper.isYolkerImeEnabled(context)
        refreshAllFolders()
        onPauseOrDispose {}
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        val folder = pendingFolder
        pendingFolder = null
        if (folder == null || uri == null) return@rememberLauncherForActivityResult
        if (folder == WhatsAppMediaFolder.Stickers) {
            onStickersFolderPicked(uri)
        }
        scope.launch {
            if (folder != WhatsAppMediaFolder.Stickers) {
                when (val result = safScanner.inspectAndPersistPickedTree(folder, uri)) {
                    is PickFolderResult.Accepted -> {
                        snackbarHostState.showSnackbar("Connected ${folder.requiredFolderName}.")
                    }
                    is PickFolderResult.WrongFolder -> {
                        val name = result.selectedName ?: "selected folder"
                        snackbarHostState.showSnackbar(
                            "Selected \"$name\" instead of \"${folder.requiredFolderName}\".",
                        )
                    }
                    is PickFolderResult.Failed -> {
                        snackbarHostState.showSnackbar(result.message)
                    }
                }
            }
            refreshAllFolders()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Settings") },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Appearance",
                                style = MaterialTheme.typography.titleMedium,
                            )

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                ThemeMode.entries.forEachIndexed { index, mode ->
                                    ToggleButton(
                                        checked = mode == themeMode,
                                        onCheckedChange = { checked ->
                                            if (checked) onThemeModeChange(mode)
                                        },
                                        shapes = when (index) {
                                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                            ThemeMode.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                        },
                                        modifier = Modifier.semantics { role = Role.RadioButton },
                                    ) {
                                        Text(mode.name)
                                    }
                                }
                            }

                            SegmentedListItem(
                                onClick = {
                                    if (supportsDynamicColor) onDynamicColorChange(!dynamicColor)
                                },
                                enabled = supportsDynamicColor,
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                                colors = ListItemDefaults.segmentedColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ),
                                supportingContent = {
                                    Text(
                                        if (supportsDynamicColor) {
                                            "Match colors to your device wallpaper"
                                        } else {
                                            "Requires Android 12 or higher; using Yolker palette"
                                        },
                                    )
                                },
                                trailingContent = {
                                    Switch(
                                        checked = supportsDynamicColor && dynamicColor,
                                        onCheckedChange = null,
                                        enabled = supportsDynamicColor,
                                    )
                                },
                                modifier = Modifier.semantics {
                                    role = Role.Switch
                                    toggleableState = ToggleableState(supportsDynamicColor && dynamicColor)
                                },
                            ) {
                                Text("Material You dynamic color")
                            }
                        }
                    }
                }

                item {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Sticker Keyboard",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = if (imeEnabled) {
                                    "Yolker Stickers keyboard is enabled. Switch to it inside any WhatsApp chat to send static or animated stickers."
                                } else {
                                    "Enable Yolker Stickers in Android Keyboard Settings to send stickers directly inside WhatsApp chats."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (!imeEnabled) {
                                    Button(onClick = { ImeSetupHelper.openKeyboardSettings(context) }) {
                                        Text("Enable keyboard")
                                    }
                                } else {
                                    OutlinedButton(onClick = { ImeSetupHelper.openKeyboardSettings(context) }) {
                                        Text("Keyboard settings")
                                    }
                                    OutlinedButton(onClick = { ImeSetupHelper.showKeyboardPicker(context) }) {
                                        Text("Switch keyboard")
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "WhatsApp Folder Access",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Column(
                                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                            ) {
                                WhatsAppMediaFolder.entries.forEachIndexed { index, folder ->
                                    val access = folderStates[folder] ?: FolderAccessState.NotPicked
                                    val statusLabel = when (access) {
                                        is FolderAccessState.Ready -> "Connected"
                                        FolderAccessState.PermissionRevoked -> "Permission revoked"
                                        FolderAccessState.FolderUnavailable -> "Folder unavailable"
                                        FolderAccessState.NotPicked -> "Not selected"
                                    }
                                    SegmentedListItem(
                                        onClick = {
                                            pendingFolder = folder
                                            folderPicker.launch(safScanner.initialFolderUriHint(folder))
                                        },
                                        shapes = ListItemDefaults.segmentedShapes(
                                            index = index,
                                            count = WhatsAppMediaFolder.entries.size,
                                        ),
                                        colors = ListItemDefaults.segmentedColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        ),
                                        supportingContent = { Text(statusLabel) },
                                        trailingContent = {
                                            TextButton(
                                                onClick = {
                                                    pendingFolder = folder
                                                    folderPicker.launch(safScanner.initialFolderUriHint(folder))
                                                },
                                            ) {
                                                Text(if (access is FolderAccessState.Ready) "Change" else "Select")
                                            }
                                        },
                                    ) {
                                        Text(folder.displayTitle)
                                    }
                                }
                            }
                            OutlinedButton(onClick = onOpenAbout) {
                                Text("About Yolker")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("About Yolker") },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Material You WhatsApp sticker & media utility with a dedicated sticker keyboard.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
