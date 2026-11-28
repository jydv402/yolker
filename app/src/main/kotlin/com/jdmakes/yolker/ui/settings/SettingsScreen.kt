package com.jdmakes.yolker.ui.settings

import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import com.jdmakes.yolker.data.PrefsStore
import com.jdmakes.yolker.data.WhatsAppMediaFolder
import com.jdmakes.yolker.ime.ImeSetupHelper
import com.jdmakes.yolker.ui.theme.ThemeMode
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
    val container = (context.applicationContext as YolkerApplication).container
    val safScanner = container.safScanner
    val prefsStore = container.prefsStore
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val versionLabel = remember(context) {
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName ?: "1.0.0"
        }.getOrDefault("1.0.0")
    }

    var imeEnabled by remember { mutableStateOf(ImeSetupHelper.isYolkerImeEnabled(context)) }
    var keyboardHeightDp by remember { mutableIntStateOf(prefsStore.loadKeyboardHeightDp()) }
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
        keyboardHeightDp = prefsStore.loadKeyboardHeightDp()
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

    val rowColors = ListItemDefaults.segmentedColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 76.dp),
            )
        },
        topBar = {
            MediumFlexibleTopAppBar(
                scrollBehavior = scrollBehavior,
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
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item(key = "section_appearance") {
                    SettingsSection(title = "Appearance") {
                        SegmentedListItem(
                            onClick = {
                                val next = ThemeMode.entries[(themeMode.ordinal + 1) % ThemeMode.entries.size]
                                onThemeModeChange(next)
                            },
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                            colors = rowColors,
                            leadingContent = {
                                Icon(Icons.Rounded.DarkMode, contentDescription = null)
                            },
                            supportingContent = {
                                Column {
                                    Text(
                                        text = "Choose light, dark, or system default",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(
                                            ButtonGroupDefaults.ConnectedSpaceBetween,
                                        ),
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
                                                    ThemeMode.entries.lastIndex ->
                                                        ButtonGroupDefaults.connectedTrailingButtonShapes()
                                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                                },
                                                modifier = Modifier.semantics { role = Role.RadioButton },
                                            ) {
                                                Text(mode.name)
                                            }
                                        }
                                    }
                                }
                            },
                        ) {
                            Text("Theme")
                        }

                        SegmentedListItem(
                            onClick = {
                                if (supportsDynamicColor) onDynamicColorChange(!dynamicColor)
                            },
                            enabled = supportsDynamicColor,
                            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                            colors = rowColors,
                            leadingContent = {
                                Icon(Icons.Rounded.Palette, contentDescription = null)
                            },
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

                item(key = "section_keyboard") {
                    SettingsSection(title = "Sticker Keyboard") {
                        SegmentedListItem(
                            onClick = { ImeSetupHelper.openKeyboardSettings(context) },
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                            colors = rowColors,
                            leadingContent = {
                                Icon(Icons.Rounded.Keyboard, contentDescription = null)
                            },
                            supportingContent = {
                                Text(
                                    if (imeEnabled) {
                                        "Yolker Stickers is enabled in system keyboard settings"
                                    } else {
                                        "Disabled — tap to turn on in Android keyboard settings"
                                    },
                                )
                            },
                            trailingContent = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                )
                            },
                        ) {
                            Text("Keyboard settings")
                        }

                        SegmentedListItem(
                            onClick = { ImeSetupHelper.showKeyboardPicker(context) },
                            enabled = imeEnabled,
                            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                            colors = rowColors,
                            leadingContent = {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                            },
                            supportingContent = {
                                Text(
                                    if (imeEnabled) {
                                        "Open input method picker to switch keyboards"
                                    } else {
                                        "Enable Yolker Stickers keyboard first"
                                    },
                                )
                            },
                            trailingContent = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                )
                            },
                        ) {
                            Text("Switch keyboard")
                        }

                        val minDp = PrefsStore.MIN_KEYBOARD_HEIGHT_DP
                        val maxDp = PrefsStore.MAX_KEYBOARD_HEIGHT_DP
                        val stepDp = PrefsStore.KEYBOARD_HEIGHT_STEP_DP
                        val spanDp = (maxDp - minDp).toFloat()
                        val heightSteps = ((maxDp - minDp) / stepDp) - 1
                        val targetFraction = ((keyboardHeightDp - minDp) / spanDp).coerceIn(0f, 1f)
                        val heightSliderState = rememberSliderState(
                            value = targetFraction,
                            steps = heightSteps,
                        )

                        LaunchedEffect(keyboardHeightDp) {
                            if (!heightSliderState.isDragging) {
                                heightSliderState.value = targetFraction
                            }
                        }

                        SegmentedListItem(
                            onClick = {
                                val next = if (keyboardHeightDp >= maxDp) minDp else keyboardHeightDp + stepDp
                                keyboardHeightDp = next
                                prefsStore.saveKeyboardHeightDp(next)
                            },
                            enabled = imeEnabled,
                            shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
                            colors = rowColors,
                            leadingContent = {
                                Icon(Icons.Rounded.Height, contentDescription = null)
                            },
                            supportingContent = {
                                Column {
                                    Text(
                                        text = when {
                                            !imeEnabled -> "Enable Yolker Stickers keyboard first"
                                            keyboardHeightDp == PrefsStore.DEFAULT_KEYBOARD_HEIGHT_DP ->
                                                "$keyboardHeightDp dp (Default)"
                                            else -> "$keyboardHeightDp dp"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Slider(
                                        state = heightSliderState,
                                        enabled = imeEnabled,
                                        onValueChange = { fraction ->
                                            heightSliderState.value = fraction
                                            val snapped = PrefsStore.snapKeyboardHeightDp(
                                                minDp + (fraction * spanDp).roundToInt(),
                                            )
                                            keyboardHeightDp = snapped
                                        },
                                        onValueChangeFinished = {
                                            prefsStore.saveKeyboardHeightDp(keyboardHeightDp)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "$minDp–$maxDp dp",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        TextButton(
                                            enabled = imeEnabled &&
                                                keyboardHeightDp != PrefsStore.DEFAULT_KEYBOARD_HEIGHT_DP,
                                            onClick = {
                                                keyboardHeightDp = PrefsStore.DEFAULT_KEYBOARD_HEIGHT_DP
                                                prefsStore.saveKeyboardHeightDp(PrefsStore.DEFAULT_KEYBOARD_HEIGHT_DP)
                                            },
                                        ) {
                                            Text("Reset")
                                        }
                                    }
                                }
                            },
                        ) {
                            Text("Keyboard height")
                        }
                    }
                }

                item(key = "section_folders") {
                    SettingsSection(title = "WhatsApp Folders") {
                        WhatsAppMediaFolder.entries.forEachIndexed { index, folder ->
                            val access = folderStates[folder] ?: FolderAccessState.NotPicked
                            val isReady = access is FolderAccessState.Ready
                            val statusLabel = when (access) {
                                is FolderAccessState.Ready -> "Connected"
                                FolderAccessState.PermissionRevoked -> "Permission revoked — tap to re-grant"
                                FolderAccessState.FolderUnavailable -> "Folder unavailable — tap to re-select"
                                FolderAccessState.NotPicked -> "Not selected — tap to grant access"
                            }
                            val leadingIcon = when (folder) {
                                WhatsAppMediaFolder.Stickers -> Icons.Rounded.Collections
                                WhatsAppMediaFolder.Statuses -> Icons.Rounded.AutoAwesomeMotion
                                WhatsAppMediaFolder.VideoNotes -> Icons.Rounded.Videocam
                                WhatsAppMediaFolder.VoiceNotes -> Icons.Rounded.GraphicEq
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
                                colors = rowColors,
                                leadingContent = {
                                    Icon(leadingIcon, contentDescription = null)
                                },
                                supportingContent = { Text(statusLabel) },
                                trailingContent = {
                                    if (isReady) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Connected",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "Select folder",
                                        )
                                    }
                                },
                            ) {
                                Text(folder.displayTitle)
                            }
                        }
                    }
                }

                item(key = "section_about") {
                    SettingsSection(title = "About") {
                        SegmentedListItem(
                            onClick = onOpenAbout,
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                            colors = rowColors,
                            leadingContent = {
                                Icon(Icons.Rounded.Info, contentDescription = null)
                            },
                            supportingContent = {
                                Text("On-device WhatsApp media & sticker utility")
                            },
                            trailingContent = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                )
                            },
                        ) {
                            Text("About Yolker")
                        }

                        SegmentedListItem(
                            onClick = {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Yolker v$versionLabel")
                                }
                            },
                            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                            colors = rowColors,
                            leadingContent = {
                                Icon(Icons.Rounded.Verified, contentDescription = null)
                            },
                            supportingContent = { Text(versionLabel) },
                        ) {
                            Text("Version")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        content()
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
