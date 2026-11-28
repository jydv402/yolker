package com.jdmakes.yolker.data

import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LiveStickersSnapshot(
    val access: FolderAccessState = FolderAccessState.NotPicked,
    val checkedOnce: Boolean = false,
    val isScanning: Boolean = false,
    val stickers: List<ScannedSticker> = emptyList(),
    val stickersByUri: Map<String, ScannedSticker> = emptyMap(),
    val errorMessage: String? = null,
)

class LiveStickerSource(
    private val safScanner: SafScanner,
    private val repository: StickerRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(LiveStickersSnapshot())
    private var scanJob: Job? = null

    val state: StateFlow<LiveStickersSnapshot> = _state.asStateFlow()

    fun refresh(force: Boolean = false) {
        if (force) {
            scanJob?.cancel()
        } else if (scanJob?.isActive == true) {
            return
        }
        scanJob = scope.launch {
            val access = safScanner.checkMediaAccess()
            if (access is FolderAccessState.Ready) {
                _state.value = _state.value.copy(
                    access = access,
                    checkedOnce = true,
                    isScanning = true,
                    errorMessage = null,
                )
                runScan(access.treeUri)
            } else {
                _state.value = _state.value.copy(
                    access = access,
                    checkedOnce = true,
                    isScanning = false,
                    stickers = emptyList(),
                    stickersByUri = emptyMap(),
                    errorMessage = null,
                )
            }
        }
    }

    suspend fun inspectAndScanPickedFolder(uri: Uri): PickFolderResult {
        val result = safScanner.inspectAndPersistPickedMediaTree(uri)
        if (result is PickFolderResult.Accepted) {
            scanJob?.cancel()
            scanJob = scope.launch {
                _state.value = _state.value.copy(
                    access = FolderAccessState.Ready(result.treeUri),
                    checkedOnce = true,
                    isScanning = true,
                    errorMessage = null,
                )
                runScan(result.treeUri)
            }
        }
        return result
    }

    private suspend fun runScan(treeUri: Uri) {
        when (val outcome = safScanner.scanStickers(treeUri)) {
            is ScanOutcome.Success -> {
                val sorted = outcome.items.sortedWith(
                    compareByDescending<ScannedSticker> { it.lastModifiedMs }
                        .thenBy { it.displayName },
                )
                val byUri = sorted.associateByTo(HashMap(sorted.size)) { it.uri }
                _state.value = LiveStickersSnapshot(
                    access = FolderAccessState.Ready(treeUri),
                    checkedOnce = true,
                    isScanning = false,
                    stickers = sorted,
                    stickersByUri = byUri,
                    errorMessage = null,
                )
                repository.pruneMissingUris(byUri.keys)
            }

            ScanOutcome.PermissionLost -> {
                _state.value = _state.value.copy(
                    access = FolderAccessState.PermissionRevoked,
                    checkedOnce = true,
                    isScanning = false,
                    stickers = emptyList(),
                    stickersByUri = emptyMap(),
                    errorMessage = null,
                )
            }

            is ScanOutcome.Error -> {
                _state.value = _state.value.copy(
                    checkedOnce = true,
                    isScanning = false,
                    errorMessage = outcome.message,
                )
            }
        }
    }
}
