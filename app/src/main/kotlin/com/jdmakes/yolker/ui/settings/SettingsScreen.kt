package com.jdmakes.yolker.ui.settings

import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.toShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jdmakes.yolker.YolkerApplication
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.data.PickFolderResult
import com.jdmakes.yolker.data.PrefsStore
import com.jdmakes.yolker.data.SafScanner
import com.jdmakes.yolker.data.WhatsAppMediaFolder
import com.jdmakes.yolker.data.update.AppVersion
import com.jdmakes.yolker.ime.ImeSetupHelper
import com.jdmakes.yolker.ui.theme.ThemeMode
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    stickersFolderAccess: FolderAccessState,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val container = (context.applicationContext as YolkerApplication).container
    val safScanner = container.safScanner
    val prefsStore = container.prefsStore
    val liveStickerSource = container.liveStickerSource
    val appUpdateController = container.appUpdateController
    val updateState by appUpdateController.state.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val versionName = remember(context) { AppVersion.getInstalledVersionName(context) }

    var imeEnabled by remember { mutableStateOf(ImeSetupHelper.isYolkerImeEnabled(context)) }
    var keyboardHeightDp by remember { mutableIntStateOf(prefsStore.loadKeyboardHeightDp()) }
    var mediaFolderAccess by remember { mutableStateOf(stickersFolderAccess) }
    var connectedSubfolders by remember { mutableStateOf<Set<WhatsAppMediaFolder>>(emptySet()) }

    fun refreshMediaFolder() {
        scope.launch {
            val access = safScanner.checkMediaAccess()
            mediaFolderAccess = access
            connectedSubfolders = if (access is FolderAccessState.Ready) {
                safScanner.inspectConnectedSubfolders(access.treeUri)
            } else {
                emptySet()
            }
        }
    }

    LaunchedEffect(stickersFolderAccess) {
        mediaFolderAccess = stickersFolderAccess
        refreshMediaFolder()
    }

    LaunchedEffect(appUpdateController) {
        appUpdateController.statusMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LifecycleResumeEffect(Unit) {
        imeEnabled = ImeSetupHelper.isYolkerImeEnabled(context)
        keyboardHeightDp = prefsStore.loadKeyboardHeightDp()
        refreshMediaFolder()
        onPauseOrDispose {}
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            when (val result = liveStickerSource.inspectAndScanPickedFolder(uri)) {
                is PickFolderResult.Accepted -> {
                    snackbarHostState.showSnackbar("Connected WhatsApp Media.")
                }

                is PickFolderResult.WrongFolder,
                is PickFolderResult.MissingSubfolders,
                is PickFolderResult.Failed,
                -> {
                    SafScanner.formatFolderPickError(result)?.let { message ->
                        snackbarHostState.showSnackbar(message)
                    }
                }
            }
            refreshMediaFolder()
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
                modifier = Modifier.padding(bottom = 84.dp),
            )
        },
        topBar = {
            MediumFlexibleTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = onBack,
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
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
                verticalArrangement = Arrangement.spacedBy(22.dp),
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
                                SettingsLeadingBadge(
                                    icon = Icons.Rounded.DarkMode,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    shape = MaterialShapes.Cookie9Sided.toShape(),
                                )
                            },
                            supportingContent = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "Choose light, dark, or system default",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(
                                            ButtonGroupDefaults.ConnectedSpaceBetween,
                                        ),
                                    ) {
                                        ThemeMode.entries.forEachIndexed { index, mode ->
                                            val selected = mode == themeMode
                                            ToggleButton(
                                                checked = selected,
                                                onCheckedChange = { checked ->
                                                    if (checked) onThemeModeChange(mode)
                                                },
                                                shapes = when (index) {
                                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                                    ThemeMode.entries.lastIndex ->
                                                        ButtonGroupDefaults.connectedTrailingButtonShapes()
                                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .semantics { role = Role.RadioButton },
                                            ) {
                                                if (selected) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(ToggleButtonDefaults.IconSize),
                                                    )
                                                    Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
                                                }
                                                Text(
                                                    text = mode.name,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                        ) {
                            Text("Theme")
                        }

                        val dynamicChecked = supportsDynamicColor && dynamicColor
                        SegmentedListItem(
                            onClick = {
                                if (supportsDynamicColor) onDynamicColorChange(!dynamicColor)
                            },
                            enabled = supportsDynamicColor,
                            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                            colors = rowColors,
                            leadingContent = {
                                SettingsLeadingBadge(
                                    icon = Icons.Rounded.Palette,
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    shape = MaterialShapes.Clover4Leaf.toShape(),
                                )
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
                                    checked = dynamicChecked,
                                    onCheckedChange = null,
                                    enabled = supportsDynamicColor,
                                    thumbContent = {
                                        Icon(
                                            imageVector = if (dynamicChecked) {
                                                Icons.Rounded.Check
                                            } else {
                                                Icons.Rounded.Close
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(SwitchDefaults.IconSize),
                                        )
                                    },
                                )
                            },
                            modifier = Modifier.semantics {
                                role = Role.Switch
                                toggleableState = ToggleableState(dynamicChecked)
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
                                SettingsLeadingBadge(
                                    icon = Icons.Rounded.Keyboard,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    shape = MaterialShapes.SoftBurst.toShape(),
                                )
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    SettingsStatusPill(
                                        text = if (imeEnabled) "Enabled" else "Off",
                                        active = imeEnabled,
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                    )
                                }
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
                                SettingsLeadingBadge(
                                    icon = Icons.Rounded.SwapHoriz,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    shape = CircleShape,
                                )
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
                                SettingsLeadingBadge(
                                    icon = Icons.Rounded.Height,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    shape = MaterialShapes.Sunny.toShape(),
                                )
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
                                        FilledTonalButton(
                                            enabled = imeEnabled &&
                                                keyboardHeightDp != PrefsStore.DEFAULT_KEYBOARD_HEIGHT_DP,
                                            onClick = {
                                                keyboardHeightDp = PrefsStore.DEFAULT_KEYBOARD_HEIGHT_DP
                                                prefsStore.saveKeyboardHeightDp(PrefsStore.DEFAULT_KEYBOARD_HEIGHT_DP)
                                            },
                                            shapes = ButtonDefaults.shapesFor(ButtonDefaults.ExtraSmallContainerHeight),
                                            contentPadding = ButtonDefaults.contentPaddingFor(
                                                ButtonDefaults.ExtraSmallContainerHeight,
                                            ),
                                            modifier = Modifier.height(ButtonDefaults.ExtraSmallContainerHeight),
                                        ) {
                                            Text(
                                                text = "Reset",
                                                style = ButtonDefaults.textStyleFor(
                                                    ButtonDefaults.ExtraSmallContainerHeight,
                                                ),
                                            )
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
                    SettingsSection(title = "WhatsApp Media") {
                        val isReady = mediaFolderAccess is FolderAccessState.Ready
                        val subfolderSummary = remember(connectedSubfolders) {
                            WhatsAppMediaFolder.entries
                                .filter { it in connectedSubfolders }
                                .joinToString(", ") { it.shortLabel }
                        }
                        val statusLabel = when (mediaFolderAccess) {
                            is FolderAccessState.Ready -> {
                                if (subfolderSummary.isNotEmpty()) {
                                    "Connected • $subfolderSummary"
                                } else {
                                    "Connected"
                                }
                            }
                            FolderAccessState.PermissionRevoked -> "Permission revoked — tap to re-grant"
                            FolderAccessState.FolderUnavailable -> "Folder unavailable — tap to re-select"
                            FolderAccessState.NotPicked -> "Not selected — tap to select WhatsApp Media"
                        }
                        SegmentedListItem(
                            onClick = {
                                folderPicker.launch(safScanner.initialMediaUriHint())
                            },
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                            colors = rowColors,
                            leadingContent = {
                                SettingsLeadingBadge(
                                    icon = Icons.Rounded.FolderOpen,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    shape = MaterialShapes.Flower.toShape(),
                                )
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
                                        contentDescription = "Select WhatsApp Media folder",
                                    )
                                }
                            },
                        ) {
                            Text("WhatsApp Media folder")
                        }
                    }
                }

                item(key = "section_updates") {
                    SettingsSection(title = "Updates & Info") {
                        SegmentedListItem(
                            onClick = {
                                appUpdateController.checkManually(
                                    currentVersion = versionName,
                                    supportedAbis = Build.SUPPORTED_ABIS.toList(),
                                )
                            },
                            enabled = !updateState.isChecking,
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                            colors = rowColors,
                            leadingContent = {
                                SettingsLeadingBadge(
                                    icon = Icons.Rounded.SystemUpdate,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    shape = MaterialShapes.Cookie6Sided.toShape(),
                                )
                            },
                            supportingContent = {
                                Text(
                                    if (updateState.isChecking) {
                                        "Checking GitHub Releases…"
                                    } else {
                                        "Check GitHub Releases for a newer version"
                                    },
                                )
                            },
                            trailingContent = {
                                if (updateState.isChecking) {
                                    LoadingIndicator(modifier = Modifier.size(30.dp))
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Check for updates",
                                    )
                                }
                            },
                        ) {
                            Text("Check for updates")
                        }

                        SegmentedListItem(
                            onClick = {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Yolker v$versionName")
                                }
                            },
                            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                            colors = rowColors,
                            leadingContent = {
                                SettingsLeadingBadge(
                                    icon = Icons.Rounded.Verified,
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    shape = CircleShape,
                                )
                            },
                            supportingContent = {
                                Text("Android ${Build.VERSION.RELEASE} • Offline-first WhatsApp companion")
                            },
                            trailingContent = {
                                SettingsStatusPill(
                                    text = "v$versionName",
                                    active = true,
                                )
                            },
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
            modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
        )
        content()
    }
}

@Composable
private fun SettingsLeadingBadge(
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    shape: Shape,
) {
    Surface(
        modifier = Modifier.size(40.dp),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SettingsStatusPill(
    text: String,
    active: Boolean,
) {
    Surface(
        shape = CircleShape,
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        contentColor = if (active) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
