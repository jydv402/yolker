package com.jdmakes.yolker.ui.update

import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.SecurityUpdateGood
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jdmakes.yolker.data.update.ApkDownloadState
import com.jdmakes.yolker.data.update.AvailableUpdate
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdateAvailableSheet(
    currentVersionName: String,
    update: AvailableUpdate,
    downloadState: ApkDownloadState,
    onUpdateNow: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallApk: (Uri) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val motionScheme = MaterialTheme.motionScheme

    val openGitHubRelease: () -> Unit = {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(update.htmlUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    val publishedDateLabel = remember(update.publishedAtIso) {
        update.publishedAtIso.substringBefore('T').takeIf { it.length == 10 }
    }

    val apkSubtitle = remember(update.apkAsset, context) {
        val asset = update.apkAsset ?: return@remember "Download available on GitHub Releases"
        val sizeText = if (asset.sizeBytes > 0L) {
            " • ${Formatter.formatShortFileSize(context, asset.sizeBytes)}"
        } else {
            ""
        }
        "${asset.name}$sizeText"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    modifier = Modifier.size(52.dp),
                    shape = MaterialShapes.Cookie9Sided.toShape(),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Update available",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ) {
                            Text(
                                text = "v$currentVersionName → v${update.versionName}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                        if (publishedDateLabel != null) {
                            Text(
                                text = publishedDateLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = update.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Text(
                        text = apkSubtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    val notesText = update.releaseNotes.ifBlank {
                        "Bug fixes and performance improvements."
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 190.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = notesText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = downloadState,
                transitionSpec = {
                    fadeIn(motionScheme.fastEffectsSpec()) togetherWith
                        fadeOut(motionScheme.fastEffectsSpec())
                },
                label = "update_sheet_footer",
            ) { state ->
                when (state) {
                    ApkDownloadState.Idle -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = onDismiss,
                                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
                                ) {
                                    Text("Not now")
                                }

                                Button(
                                    onClick = {
                                        if (update.apkAsset != null) {
                                            onUpdateNow()
                                        } else {
                                            openGitHubRelease()
                                        }
                                    },
                                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                                    contentPadding = ButtonDefaults.contentPaddingFor(
                                        ButtonDefaults.MediumContainerHeight,
                                        hasStartIcon = true,
                                    ),
                                    modifier = Modifier.height(ButtonDefaults.MediumContainerHeight),
                                ) {
                                    Icon(
                                        imageVector = if (update.apkAsset != null) {
                                            Icons.Rounded.Download
                                        } else {
                                            Icons.AutoMirrored.Rounded.OpenInNew
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)),
                                    )
                                    Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(ButtonDefaults.MediumContainerHeight)))
                                    Text(
                                        text = if (update.apkAsset != null) "Update now" else "Open release",
                                        style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
                                    )
                                }
                            }

                            TextButton(
                                onClick = openGitHubRelease,
                                modifier = Modifier.align(Alignment.Start),
                            ) {
                                Text("Open on GitHub")
                            }
                        }
                    }

                    is ApkDownloadState.Downloading -> {
                        val fraction = state.fraction
                        val progressLabel = if (fraction != null && state.totalBytes > 0L) {
                            val pct = (fraction * 100f).roundToInt()
                            val downloadedStr = Formatter.formatShortFileSize(context, state.downloadedBytes)
                            val totalStr = Formatter.formatShortFileSize(context, state.totalBytes)
                            "Downloading APK… $pct% ($downloadedStr / $totalStr)"
                        } else {
                            val downloadedStr = Formatter.formatShortFileSize(context, state.downloadedBytes)
                            "Downloading APK… $downloadedStr"
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = progressLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            if (fraction != null) {
                                LinearWavyProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                LinearWavyProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(
                                    onClick = onCancelDownload,
                                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
                                ) {
                                    Text("Cancel")
                                }
                            }
                        }
                    }

                    is ApkDownloadState.NeedsInstallPermission -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Allow \"Install unknown apps\" for Yolker in Android settings to finish installing the downloaded APK.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = onDismiss,
                                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
                                ) {
                                    Text("Not now")
                                }
                                Button(
                                    onClick = { onInstallApk(state.apkUri) },
                                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                                    modifier = Modifier.height(ButtonDefaults.MediumContainerHeight),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SecurityUpdateGood,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Allow & install")
                                }
                            }
                        }
                    }

                    is ApkDownloadState.ReadyToInstall -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "APK downloaded and ready to install.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = onDismiss,
                                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
                                ) {
                                    Text("Not now")
                                }
                                Button(
                                    onClick = { onInstallApk(state.apkUri) },
                                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                                    modifier = Modifier.height(ButtonDefaults.MediumContainerHeight),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.InstallMobile,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Install update")
                                }
                            }
                        }
                    }

                    is ApkDownloadState.Failed -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = openGitHubRelease,
                                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
                                ) {
                                    Text("Open on GitHub")
                                }
                                Button(
                                    onClick = onUpdateNow,
                                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
                                ) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
