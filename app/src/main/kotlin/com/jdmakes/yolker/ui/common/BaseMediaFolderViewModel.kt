package com.jdmakes.yolker.ui.common

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.data.LiveStickerSource
import com.jdmakes.yolker.data.MediaPagination
import com.jdmakes.yolker.data.MediaScanOutcome
import com.jdmakes.yolker.data.PickFolderResult
import com.jdmakes.yolker.data.SafScanner
import com.jdmakes.yolker.data.ScannedMediaFile
import com.jdmakes.yolker.data.SubfolderBatchOutcome
import com.jdmakes.yolker.data.SubfolderScanSession
import com.jdmakes.yolker.data.SubfolderSessionOpenOutcome
import com.jdmakes.yolker.data.WhatsAppMediaFolder
import com.jdmakes.yolker.share.ExportOutcome
import com.jdmakes.yolker.share.ShareHelper
import com.jdmakes.yolker.share.ShareOutcome
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface MediaFolderState {
    data object Loading : MediaFolderState
    data object PermissionRequired : MediaFolderState
    data object FolderUnavailable : MediaFolderState
    data object EmptyFolder : MediaFolderState
    data class Error(val message: String) : MediaFolderState
    data class Ready(val items: List<ScannedMediaFile>) : MediaFolderState
}

data class MediaFolderSnapshot(
    val isScanning: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val folderAccess: FolderAccessState = FolderAccessState.NotPicked,
    val content: MediaFolderState = MediaFolderState.Loading,
    val allItems: List<ScannedMediaFile> = emptyList(),
    val snackbarMessage: String? = null,
)

private data class FolderScanStatus(
    val access: FolderAccessState = FolderAccessState.NotPicked,
    val checkedOnce: Boolean = false,
    val isScanning: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
)

abstract class BaseMediaFolderViewModel(
    private val folder: WhatsAppMediaFolder,
    protected val safScanner: SafScanner,
    private val liveStickerSource: LiveStickerSource,
    private val shareHelper: ShareHelper,
) : ViewModel() {
    private val items = MutableStateFlow<List<ScannedMediaFile>>(emptyList())
    private val scanStatus = MutableStateFlow(FolderScanStatus())
    private val shareIntentsChannel = Channel<Intent>(Channel.BUFFERED)
    private var scanJob: Job? = null
    private var loadMoreJob: Job? = null
    private var activeSession: SubfolderScanSession? = null

    protected open val usesSubfolderPaging: Boolean = false

    val shareIntents = shareIntentsChannel.receiveAsFlow()

    protected val folderSnapshotFlow = combine(
        items,
        scanStatus,
    ) { scannedItems, status ->
        MediaFolderSnapshot(
            isScanning = status.isScanning,
            isLoadingMore = status.isLoadingMore,
            hasMore = status.hasMore,
            folderAccess = status.access,
            content = resolveContentState(scannedItems, status),
            allItems = scannedItems,
            snackbarMessage = status.snackbarMessage,
        )
    }

    init {
        checkAccessAndScanIfReady()
    }

    protected abstract suspend fun scanFolder(treeUri: Uri): MediaScanOutcome

    fun initialPickerHintUri(): Uri? = safScanner.initialMediaUriHint()

    fun ensureAccessAndLoaded() {
        val current = scanStatus.value
        if (current.checkedOnce && current.access is FolderAccessState.Ready && (items.value.isNotEmpty() || !current.hasMore)) {
            return
        }
        checkAccessAndScanIfReady()
    }

    fun checkAccessAndScanIfReady() {
        if (scanJob?.isActive == true) return
        loadMoreJob?.cancel()
        loadMoreJob = null
        activeSession = null
        scanJob = viewModelScope.launch {
            val access = safScanner.checkMediaAccess()
            if (access is FolderAccessState.Ready) {
                scanStatus.value = scanStatus.value.copy(
                    access = access,
                    checkedOnce = true,
                    isScanning = true,
                    isLoadingMore = false,
                    hasMore = false,
                    errorMessage = null,
                )
                runScan(access.treeUri)
            } else {
                items.value = emptyList()
                scanStatus.value = scanStatus.value.copy(
                    access = access,
                    checkedOnce = true,
                    isScanning = false,
                    isLoadingMore = false,
                    hasMore = false,
                    errorMessage = null,
                )
            }
        }
    }

    fun loadMore() {
        if (!usesSubfolderPaging) return
        val session = activeSession ?: return
        if (!scanStatus.value.hasMore || scanStatus.value.isLoadingMore || scanJob?.isActive == true || loadMoreJob?.isActive == true) {
            return
        }
        loadMoreJob = viewModelScope.launch {
            scanStatus.value = scanStatus.value.copy(isLoadingMore = true)
            when (
                val batchOutcome = safScanner.scanNextSubfolderBatch(
                    session = session,
                    targetItems = MediaPagination.MEDIA_BATCH_TARGET_ITEMS,
                )
            ) {
                is SubfolderBatchOutcome.Batch -> {
                    activeSession = batchOutcome.nextSession
                    if (batchOutcome.newItems.isNotEmpty()) {
                        val merged = (items.value + batchOutcome.newItems)
                            .distinctBy { it.uri }
                            .sortedWith(
                                compareByDescending<ScannedMediaFile> { it.lastModifiedMs }
                                    .thenBy { it.displayName },
                            )
                        items.value = merged
                    }
                    scanStatus.value = scanStatus.value.copy(
                        isLoadingMore = false,
                        hasMore = batchOutcome.hasMore,
                    )
                }

                SubfolderBatchOutcome.PermissionLost -> {
                    activeSession = null
                    items.value = emptyList()
                    scanStatus.value = scanStatus.value.copy(
                        access = FolderAccessState.PermissionRevoked,
                        isLoadingMore = false,
                        hasMore = false,
                    )
                }

                is SubfolderBatchOutcome.Error -> {
                    scanStatus.value = scanStatus.value.copy(
                        isLoadingMore = false,
                        snackbarMessage = batchOutcome.message,
                    )
                }
            }
        }
    }

    fun onFolderPicked(uri: Uri?) {
        if (uri == null) return
        scanJob?.cancel()
        loadMoreJob?.cancel()
        loadMoreJob = null
        activeSession = null
        scanJob = viewModelScope.launch {
            when (val result = safScanner.inspectAndPersistPickedMediaTree(uri)) {
                is PickFolderResult.Accepted -> {
                    liveStickerSource.refresh(force = true)
                    scanStatus.value = scanStatus.value.copy(
                        access = FolderAccessState.Ready(result.treeUri),
                        checkedOnce = true,
                        isScanning = true,
                        isLoadingMore = false,
                        hasMore = false,
                        errorMessage = null,
                    )
                    runScan(result.treeUri)
                }

                is PickFolderResult.WrongFolder,
                is PickFolderResult.MissingSubfolders,
                is PickFolderResult.Failed,
                -> {
                    val errorMsg = SafScanner.formatFolderPickError(result)
                    if (errorMsg != null) {
                        scanStatus.value = scanStatus.value.copy(snackbarMessage = errorMsg)
                    }
                }
            }
        }
    }

    fun shareMedia(item: ScannedMediaFile, chooserTitle: String) {
        viewModelScope.launch {
            when (
                val outcome = shareHelper.prepareMediaShareIntent(
                    sourceUri = item.uri,
                    displayName = item.displayName,
                    mimeType = item.mimeType,
                    chooserTitle = chooserTitle,
                )
            ) {
                is ShareOutcome.Ready -> shareIntentsChannel.send(outcome.chooserIntent)
                is ShareOutcome.Error -> postMessage(outcome.message)
            }
        }
    }

    fun exportMedia(sourceUri: String, destinationUri: Uri, itemLabel: String) {
        viewModelScope.launch {
            val message = when (val outcome = shareHelper.exportFile(sourceUri, destinationUri, itemLabel)) {
                ExportOutcome.Saved -> "${itemLabel.replaceFirstChar { it.uppercase() }} saved."
                is ExportOutcome.Error -> outcome.message
            }
            postMessage(message)
        }
    }

    fun showMessage(message: String) {
        postMessage(message)
    }

    fun clearSnackbar() {
        scanStatus.value = scanStatus.value.copy(snackbarMessage = null)
    }

    protected fun postMessage(message: String) {
        scanStatus.value = scanStatus.value.copy(snackbarMessage = message)
    }

    private suspend fun runScan(treeUri: Uri) {
        if (!usesSubfolderPaging) {
            when (val outcome = scanFolder(treeUri)) {
                is MediaScanOutcome.Success -> {
                    items.value = outcome.items
                    scanStatus.value = scanStatus.value.copy(
                        access = FolderAccessState.Ready(treeUri),
                        isScanning = false,
                        hasMore = false,
                        errorMessage = null,
                    )
                }

                MediaScanOutcome.PermissionLost -> {
                    items.value = emptyList()
                    scanStatus.value = scanStatus.value.copy(
                        access = FolderAccessState.PermissionRevoked,
                        isScanning = false,
                        hasMore = false,
                        errorMessage = null,
                    )
                }

                is MediaScanOutcome.Error -> {
                    scanStatus.value = scanStatus.value.copy(
                        isScanning = false,
                        hasMore = false,
                        errorMessage = outcome.message,
                        snackbarMessage = outcome.message,
                    )
                }
            }
            return
        }

        when (val openOutcome = safScanner.openSubfolderSession(treeUri, folder)) {
            is SubfolderSessionOpenOutcome.Ready -> {
                when (
                    val batchOutcome = safScanner.scanNextSubfolderBatch(
                        session = openOutcome.session,
                        targetItems = MediaPagination.MEDIA_BATCH_TARGET_ITEMS,
                    )
                ) {
                    is SubfolderBatchOutcome.Batch -> {
                        activeSession = batchOutcome.nextSession
                        items.value = batchOutcome.newItems
                        scanStatus.value = scanStatus.value.copy(
                            access = FolderAccessState.Ready(treeUri),
                            isScanning = false,
                            isLoadingMore = false,
                            hasMore = batchOutcome.hasMore,
                            errorMessage = null,
                        )
                    }

                    SubfolderBatchOutcome.PermissionLost -> {
                        activeSession = null
                        items.value = emptyList()
                        scanStatus.value = scanStatus.value.copy(
                            access = FolderAccessState.PermissionRevoked,
                            isScanning = false,
                            hasMore = false,
                            errorMessage = null,
                        )
                    }

                    is SubfolderBatchOutcome.Error -> {
                        activeSession = null
                        scanStatus.value = scanStatus.value.copy(
                            isScanning = false,
                            hasMore = false,
                            errorMessage = batchOutcome.message,
                            snackbarMessage = batchOutcome.message,
                        )
                    }
                }
            }

            SubfolderSessionOpenOutcome.PermissionLost -> {
                activeSession = null
                items.value = emptyList()
                scanStatus.value = scanStatus.value.copy(
                    access = FolderAccessState.PermissionRevoked,
                    isScanning = false,
                    hasMore = false,
                    errorMessage = null,
                )
            }

            is SubfolderSessionOpenOutcome.Error -> {
                activeSession = null
                scanStatus.value = scanStatus.value.copy(
                    isScanning = false,
                    hasMore = false,
                    errorMessage = openOutcome.message,
                    snackbarMessage = openOutcome.message,
                )
            }
        }
    }

    private fun resolveContentState(
        scannedItems: List<ScannedMediaFile>,
        status: FolderScanStatus,
    ): MediaFolderState {
        if (!status.checkedOnce && scannedItems.isEmpty()) {
            return MediaFolderState.Loading
        }
        val accessBroken = status.checkedOnce && status.access !is FolderAccessState.Ready
        if (accessBroken) {
            return when (status.access) {
                FolderAccessState.NotPicked,
                FolderAccessState.PermissionRevoked,
                -> MediaFolderState.PermissionRequired
                FolderAccessState.FolderUnavailable -> MediaFolderState.FolderUnavailable
                is FolderAccessState.Ready -> MediaFolderState.Loading
            }
        }
        if (scannedItems.isEmpty()) {
            return when {
                status.isScanning -> MediaFolderState.Loading
                status.errorMessage != null -> MediaFolderState.Error(status.errorMessage)
                else -> MediaFolderState.EmptyFolder
            }
        }
        return MediaFolderState.Ready(scannedItems)
    }
}
