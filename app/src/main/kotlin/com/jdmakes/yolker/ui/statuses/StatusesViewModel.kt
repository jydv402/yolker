package com.jdmakes.yolker.ui.statuses

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.data.LiveStickerSource
import com.jdmakes.yolker.data.MediaKind
import com.jdmakes.yolker.data.MediaScanOutcome
import com.jdmakes.yolker.data.SafScanner
import com.jdmakes.yolker.data.ScannedMediaFile
import com.jdmakes.yolker.data.WhatsAppMediaFolder
import com.jdmakes.yolker.share.ShareHelper
import com.jdmakes.yolker.ui.common.BaseMediaFolderViewModel
import com.jdmakes.yolker.ui.common.MediaFolderState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class StatusFilter(val label: String) {
    All("All"),
    Photos("Photos"),
    Videos("Videos"),
}

sealed interface StatusesContentState {
    data object Loading : StatusesContentState
    data object PermissionRequired : StatusesContentState
    data object FolderUnavailable : StatusesContentState
    data object EmptyFolder : StatusesContentState
    data class EmptyFilter(val filter: StatusFilter) : StatusesContentState
    data class Error(val message: String) : StatusesContentState
    data class Ready(val items: List<ScannedMediaFile>) : StatusesContentState
}

data class StatusesUiState(
    val filter: StatusFilter = StatusFilter.All,
    val isScanning: Boolean = false,
    val totalCount: Int = 0,
    val folderAccess: FolderAccessState = FolderAccessState.NotPicked,
    val content: StatusesContentState = StatusesContentState.Loading,
    val snackbarMessage: String? = null,
)

class StatusesViewModel(
    safScanner: SafScanner,
    liveStickerSource: LiveStickerSource,
    shareHelper: ShareHelper,
) : BaseMediaFolderViewModel(
    folder = WhatsAppMediaFolder.Statuses,
    safScanner = safScanner,
    liveStickerSource = liveStickerSource,
    shareHelper = shareHelper,
) {
    private val activeFilter = MutableStateFlow(StatusFilter.All)

    val uiState: StateFlow<StatusesUiState> = combine(
        folderSnapshotFlow,
        activeFilter,
    ) { snapshot, filter ->
        val content = when (val base = snapshot.content) {
            MediaFolderState.Loading -> StatusesContentState.Loading
            MediaFolderState.PermissionRequired -> StatusesContentState.PermissionRequired
            MediaFolderState.FolderUnavailable -> StatusesContentState.FolderUnavailable
            MediaFolderState.EmptyFolder -> StatusesContentState.EmptyFolder
            is MediaFolderState.Error -> StatusesContentState.Error(base.message)
            is MediaFolderState.Ready -> {
                val filtered = when (filter) {
                    StatusFilter.All -> base.items
                    StatusFilter.Photos -> base.items.filter { it.kind == MediaKind.Image }
                    StatusFilter.Videos -> base.items.filter { it.kind == MediaKind.Video }
                }
                if (filtered.isEmpty()) {
                    StatusesContentState.EmptyFilter(filter)
                } else {
                    StatusesContentState.Ready(filtered)
                }
            }
        }
        StatusesUiState(
            filter = filter,
            isScanning = snapshot.isScanning,
            totalCount = snapshot.allItems.size,
            folderAccess = snapshot.folderAccess,
            content = content,
            snackbarMessage = snapshot.snackbarMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatusesUiState(),
    )

    override suspend fun scanFolder(treeUri: Uri): MediaScanOutcome =
        safScanner.scanStatuses(treeUri)

    fun selectFilter(filter: StatusFilter) {
        activeFilter.value = filter
    }

    companion object {
        fun factory(
            safScanner: SafScanner,
            liveStickerSource: LiveStickerSource,
            shareHelper: ShareHelper,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return StatusesViewModel(safScanner, liveStickerSource, shareHelper) as T
            }
        }
    }
}
