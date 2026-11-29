package com.jdmakes.yolker.ui.videonotes

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jdmakes.yolker.data.ArrivalDateGrouper
import com.jdmakes.yolker.data.DatedMediaSection
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.data.LiveStickerSource
import com.jdmakes.yolker.data.MediaScanOutcome
import com.jdmakes.yolker.data.SafScanner
import com.jdmakes.yolker.data.WhatsAppMediaFolder
import com.jdmakes.yolker.share.ShareHelper
import com.jdmakes.yolker.ui.common.BaseMediaFolderViewModel
import com.jdmakes.yolker.ui.common.MediaFolderState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface VideoNotesContentState {
    data object Loading : VideoNotesContentState
    data object PermissionRequired : VideoNotesContentState
    data object FolderUnavailable : VideoNotesContentState
    data object EmptyFolder : VideoNotesContentState
    data class Error(val message: String) : VideoNotesContentState
    data class Ready(val sections: List<DatedMediaSection>) : VideoNotesContentState
}

data class VideoNotesUiState(
    val isScanning: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val totalCount: Int = 0,
    val folderAccess: FolderAccessState = FolderAccessState.NotPicked,
    val content: VideoNotesContentState = VideoNotesContentState.Loading,
    val snackbarMessage: String? = null,
)

class VideoNotesViewModel(
    safScanner: SafScanner,
    liveStickerSource: LiveStickerSource,
    shareHelper: ShareHelper,
) : BaseMediaFolderViewModel(
    folder = WhatsAppMediaFolder.VideoNotes,
    safScanner = safScanner,
    liveStickerSource = liveStickerSource,
    shareHelper = shareHelper,
) {
    override val usesSubfolderPaging: Boolean = true

    val uiState: StateFlow<VideoNotesUiState> = folderSnapshotFlow
        .map { snapshot ->
            val content = when (val base = snapshot.content) {
                MediaFolderState.Loading -> VideoNotesContentState.Loading
                MediaFolderState.PermissionRequired -> VideoNotesContentState.PermissionRequired
                MediaFolderState.FolderUnavailable -> VideoNotesContentState.FolderUnavailable
                MediaFolderState.EmptyFolder -> VideoNotesContentState.EmptyFolder
                is MediaFolderState.Error -> VideoNotesContentState.Error(base.message)
                is MediaFolderState.Ready -> VideoNotesContentState.Ready(
                    ArrivalDateGrouper.groupByArrivalDate(base.items),
                )
            }
            VideoNotesUiState(
                isScanning = snapshot.isScanning,
                isLoadingMore = snapshot.isLoadingMore,
                hasMore = snapshot.hasMore,
                totalCount = snapshot.allItems.size,
                folderAccess = snapshot.folderAccess,
                content = content,
                snackbarMessage = snapshot.snackbarMessage,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = VideoNotesUiState(),
        )

    override suspend fun scanFolder(treeUri: Uri): MediaScanOutcome =
        safScanner.scanNestedMedia(treeUri, WhatsAppMediaFolder.VideoNotes)

    companion object {
        fun factory(
            safScanner: SafScanner,
            liveStickerSource: LiveStickerSource,
            shareHelper: ShareHelper,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return VideoNotesViewModel(safScanner, liveStickerSource, shareHelper) as T
            }
        }
    }
}
