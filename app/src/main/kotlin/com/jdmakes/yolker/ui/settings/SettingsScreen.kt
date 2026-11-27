package com.jdmakes.yolker.ui.settings

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.ime.ImeSetupHelper
import com.jdmakes.yolker.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    folderAccess: FolderAccessState,
    initialPickerHintUri: Uri?,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onFolderPicked: (Uri?) -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    var imeEnabled by remember { mutableStateOf(ImeSetupHelper.isYolkerImeEnabled(context)) }

    LifecycleResumeEffect(Unit) {
        imeEnabled = ImeSetupHelper.isYolkerImeEnabled(context)
        onPauseOrDispose {}
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = onFolderPicked,
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                title = { Text("Settings") },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(20.dp),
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
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = "Appearance",
                            style = MaterialTheme.typography.titleMedium,
                        )

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = ThemeMode.entries.size,
                                    ),
                                    onClick = { onThemeModeChange(mode) },
                                    selected = mode == themeMode,
                                    label = { Text(mode.name) },
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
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
                                    onCheckedChange = onDynamicColorChange,
                                    enabled = supportsDynamicColor,
                                )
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
                        modifier = Modifier.padding(20.dp),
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
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Storage & About",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = when (folderAccess) {
                                is FolderAccessState.Ready -> "Folder connected: WhatsApp Stickers"
                                FolderAccessState.PermissionRevoked -> "Folder permission revoked — please re-grant WhatsApp Stickers."
                                FolderAccessState.FolderUnavailable -> "WhatsApp Stickers folder unavailable — please select it again."
                                FolderAccessState.NotPicked -> "No folder selected yet. Pick your WhatsApp Stickers folder."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(onClick = { folderPicker.launch(initialPickerHintUri) }) {
                                Text(
                                    if (folderAccess is FolderAccessState.Ready) {
                                        "Change folder"
                                    } else {
                                        "Select WhatsApp Stickers"
                                    },
                                )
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

@Composable
fun AboutScreen(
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
            text = "About Yolker",
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = "Material You WhatsApp sticker manager & dedicated sticker keyboard.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onBack) {
            Text("Back to Settings")
        }
    }
}
