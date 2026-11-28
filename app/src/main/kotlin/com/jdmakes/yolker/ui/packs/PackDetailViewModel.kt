package com.jdmakes.yolker.ui.packs

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jdmakes.yolker.data.LiveStickerSource
import com.jdmakes.yolker.data.LiveStickersSnapshot
import com.jdmakes.yolker.data.PackWriteResult
import com.jdmakes.yolker.data.StickerItem
import com.jdmakes.yolker.data.StickerRepository
import com.jdmakes.yolker.data.db.PackEntity
import com.jdmakes.yolker.data.enrichStickerUris
import com.jdmakes.yolker.share.ExportOutcome
import com.jdmakes.yolker.share.ShareHelper
import com.jdmakes.yolker.share.ShareOutcome
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PackDetailUiState(
    val isLoading: Boolean = true,
    val pack: PackEntity? = null,
    val stickers: List<StickerItem> = emptyList(),
    val renameError: String? = null,
    val snackbarMessage: String? = null,
    val deleted: Boolean = false,
)

class PackDetailViewModel(
    private val packId: Long,
    private val repository: StickerRepository,
    liveStickerSource: LiveStickerSource,
    private val shareHelper: ShareHelper,
) : ViewModel() {
    private val renameError = MutableStateFlow<String?>(null)
    private val snackbarMessage = MutableStateFlow<String?>(null)
    private val deleted = MutableStateFlow(false)
    private val shareIntentsChannel = Channel<Intent>(Channel.BUFFERED)

    val shareIntents = shareIntentsChannel.receiveAsFlow()

    val uiState: StateFlow<PackDetailUiState> = combine(
        repository.observePack(packId),
        repository.observePackMediaUris(packId),
        repository.observeFavoriteUris(),
        liveStickerSource.state,
        renameError,
        snackbarMessage,
        deleted,
    ) { args ->
        val pack = args[0] as PackEntity?
        @Suppress("UNCHECKED_CAST")
        val packUris = args[1] as List<String>
        @Suppress("UNCHECKED_CAST")
        val favoriteUris = args[2] as Set<String>
        val liveSnapshot = args[3] as LiveStickersSnapshot
        val err = args[4] as String?
        val snack = args[5] as String?
        val isDeleted = args[6] as Boolean

        PackDetailUiState(
            isLoading = false,
            pack = pack,
            stickers = enrichStickerUris(
                uris = packUris,
                favoriteUris = favoriteUris,
                scannedByUri = liveSnapshot.stickersByUri,
            ),
            renameError = err,
            snackbarMessage = snack,
            deleted = isDeleted,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PackDetailUiState(),
    )

    fun renamePack(newName: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            when (repository.renamePack(packId, newName)) {
                PackWriteResult.Renamed -> {
                    renameError.value = null
                    onSuccess()
                }
                PackWriteResult.BlankName -> {
                    renameError.value = "Pack name cannot be empty."
                }
                PackWriteResult.DuplicateName -> {
                    renameError.value = "A pack with that name already exists."
                }
                is PackWriteResult.Created -> Unit
            }
        }
    }

    fun clearRenameError() {
        renameError.value = null
    }

    fun deletePack() {
        viewModelScope.launch {
            repository.deletePack(packId)
            deleted.value = true
        }
    }

    fun removeSticker(uri: String) {
        viewModelScope.launch {
            repository.removeStickerFromPack(packId, uri)
        }
    }

    fun moveSticker(uri: String, delta: Int) {
        val current = uiState.value.stickers.map { it.uri }.toMutableList()
        val index = current.indexOf(uri)
        if (index == -1) return
        val targetIndex = (index + delta).coerceIn(0, current.lastIndex)
        if (targetIndex == index) return
        val moved = current.removeAt(index)
        current.add(targetIndex, moved)
        viewModelScope.launch {
            repository.reorderPackStickers(packId, current)
        }
    }

    fun toggleFavorite(item: StickerItem) {
        viewModelScope.launch {
            repository.setFavorite(item.uri, !item.isFavorite)
        }
    }

    fun sharePack() {
        val stickers = uiState.value.stickers
        val packName = uiState.value.pack?.name ?: "pack"
        shareStickers(stickers, chooserTitle = "Share $packName")
    }

    fun shareSingle(sticker: StickerItem) {
        shareStickers(listOf(sticker), chooserTitle = "Share sticker")
    }

    private fun shareStickers(stickers: List<StickerItem>, chooserTitle: String) {
        viewModelScope.launch {
            when (val outcome = shareHelper.prepareShareIntent(stickers, chooserTitle = chooserTitle)) {
                is ShareOutcome.Ready -> shareIntentsChannel.send(outcome.chooserIntent)
                is ShareOutcome.Error -> snackbarMessage.value = outcome.message
            }
        }
    }

    fun exportSticker(sourceUri: String, destinationUri: Uri) {
        viewModelScope.launch {
            snackbarMessage.value = when (val outcome = shareHelper.exportSticker(sourceUri, destinationUri)) {
                ExportOutcome.Saved -> "Sticker saved."
                is ExportOutcome.Error -> outcome.message
            }
        }
    }

    fun showMessage(message: String) {
        snackbarMessage.value = message
    }

    fun clearSnackbar() {
        snackbarMessage.value = null
    }

    companion object {
        fun factory(
            packId: Long,
            repository: StickerRepository,
            liveStickerSource: LiveStickerSource,
            shareHelper: ShareHelper,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PackDetailViewModel(packId, repository, liveStickerSource, shareHelper) as T
            }
        }
    }
}
