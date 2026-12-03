package com.jdmakes.yolker.data.update

import android.content.Intent
import android.net.Uri
import com.jdmakes.yolker.data.PrefsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState

    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : ApkDownloadState {
        val fraction: Float?
            get() = if (totalBytes > 0L) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
    }

    data class NeedsInstallPermission(val apkUri: Uri) : ApkDownloadState
    data class ReadyToInstall(val apkUri: Uri) : ApkDownloadState
    data class Failed(val message: String) : ApkDownloadState
}

data class AppUpdateUiState(
    val isChecking: Boolean = false,
    val activeUpdate: AvailableUpdate? = null,
    val downloadState: ApkDownloadState = ApkDownloadState.Idle,
)

class AppUpdateController(
    private val repository: AppUpdateRepository,
    private val prefsStore: PrefsStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow(AppUpdateUiState())
    private val statusMessagesChannel = Channel<String>(Channel.BUFFERED)
    private val launchIntentsChannel = Channel<Intent>(Channel.BUFFERED)

    private var hasCheckedStartupThisSession = false
    private var hasCleanedStartupThisSession = false
    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    val state: StateFlow<AppUpdateUiState> = mutableState.asStateFlow()
    val statusMessages = statusMessagesChannel.receiveAsFlow()
    val launchIntents = launchIntentsChannel.receiveAsFlow()

    fun cleanupStaleApksOnStartup() {
        if (hasCleanedStartupThisSession) return
        hasCleanedStartupThisSession = true
        if (downloadJob?.isActive == true) return
        when (mutableState.value.downloadState) {
            is ApkDownloadState.Downloading,
            is ApkDownloadState.NeedsInstallPermission,
            is ApkDownloadState.ReadyToInstall,
            -> return

            ApkDownloadState.Idle,
            is ApkDownloadState.Failed,
            -> Unit
        }
        scope.launch {
            repository.clearDownloadedApks()
        }
    }

    fun checkOnStartupIfDue(
        currentVersion: String,
        supportedAbis: List<String>,
    ) {
        if (hasCheckedStartupThisSession || checkJob?.isActive == true) return
        hasCheckedStartupThisSession = true

        val now = System.currentTimeMillis()
        val lastChecked = prefsStore.loadLastUpdateCheckMs()
        if (!PrefsStore.shouldAutoCheckForUpdate(lastChecked, now)) return

        checkJob = scope.launch {
            mutableState.value = mutableState.value.copy(isChecking = true)
            when (val result = repository.checkLatestRelease(currentVersion, supportedAbis)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    prefsStore.saveLastUpdateCheckMs(System.currentTimeMillis())
                    mutableState.value = mutableState.value.copy(
                        isChecking = false,
                        activeUpdate = result.update,
                        downloadState = ApkDownloadState.Idle,
                    )
                }

                UpdateCheckResult.UpToDate -> {
                    prefsStore.saveLastUpdateCheckMs(System.currentTimeMillis())
                    mutableState.value = mutableState.value.copy(isChecking = false)
                }

                is UpdateCheckResult.Failed -> {
                    // Silent on background startup failures.
                    mutableState.value = mutableState.value.copy(isChecking = false)
                }
            }
        }
    }

    fun checkManually(
        currentVersion: String,
        supportedAbis: List<String>,
    ) {
        if (checkJob?.isActive == true) return
        checkJob = scope.launch {
            mutableState.value = mutableState.value.copy(isChecking = true)
            when (val result = repository.checkLatestRelease(currentVersion, supportedAbis)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    prefsStore.saveLastUpdateCheckMs(System.currentTimeMillis())
                    mutableState.value = mutableState.value.copy(
                        isChecking = false,
                        activeUpdate = result.update,
                        downloadState = ApkDownloadState.Idle,
                    )
                }

                UpdateCheckResult.UpToDate -> {
                    prefsStore.saveLastUpdateCheckMs(System.currentTimeMillis())
                    mutableState.value = mutableState.value.copy(isChecking = false)
                    statusMessagesChannel.send("You're on the latest version (v$currentVersion).")
                }

                is UpdateCheckResult.Failed -> {
                    mutableState.value = mutableState.value.copy(isChecking = false)
                    statusMessagesChannel.send(result.message)
                }
            }
        }
    }

    fun startDownload() {
        val asset = mutableState.value.activeUpdate?.apkAsset ?: return
        if (downloadJob?.isActive == true) return

        downloadJob = scope.launch {
            mutableState.value = mutableState.value.copy(
                downloadState = ApkDownloadState.Downloading(0L, asset.sizeBytes),
            )
            val result = repository.downloadApk(asset) { downloaded, total ->
                mutableState.value = mutableState.value.copy(
                    downloadState = ApkDownloadState.Downloading(downloaded, total),
                )
            }
            result.fold(
                onSuccess = { apkUri ->
                    dispatchInstallOrPermission(apkUri)
                },
                onFailure = { err ->
                    if (err is CancellationException) {
                        mutableState.value = mutableState.value.copy(downloadState = ApkDownloadState.Idle)
                    } else {
                        mutableState.value = mutableState.value.copy(
                            downloadState = ApkDownloadState.Failed(
                                err.message ?: "Could not download the update APK.",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        mutableState.value = mutableState.value.copy(downloadState = ApkDownloadState.Idle)
    }

    fun requestInstallOrLaunch(apkUri: Uri) {
        scope.launch {
            dispatchInstallOrPermission(apkUri)
        }
    }

    fun onAppResumed() {
        val pending = mutableState.value.downloadState as? ApkDownloadState.NeedsInstallPermission ?: return
        if (repository.canRequestPackageInstalls()) {
            scope.launch {
                dispatchInstallOrPermission(pending.apkUri)
            }
        }
    }

    fun dismissSheet() {
        val activeDownload = downloadJob
        downloadJob = null
        mutableState.value = mutableState.value.copy(
            activeUpdate = null,
            downloadState = ApkDownloadState.Idle,
        )
        scope.launch {
            activeDownload?.cancelAndJoin()
            repository.clearDownloadedApks()
        }
    }

    private suspend fun dispatchInstallOrPermission(apkUri: Uri) {
        if (repository.canRequestPackageInstalls()) {
            mutableState.value = mutableState.value.copy(
                downloadState = ApkDownloadState.ReadyToInstall(apkUri),
            )
            launchIntentsChannel.send(repository.createInstallIntent(apkUri))
        } else {
            mutableState.value = mutableState.value.copy(
                downloadState = ApkDownloadState.NeedsInstallPermission(apkUri),
            )
            launchIntentsChannel.send(repository.createUnknownSourcesIntent())
        }
    }
}
