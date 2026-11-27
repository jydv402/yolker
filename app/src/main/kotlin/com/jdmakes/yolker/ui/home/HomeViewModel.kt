package com.jdmakes.yolker.ui.home

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jdmakes.yolker.data.PackWriteResult
import com.jdmakes.yolker.data.StickerRepository
import com.jdmakes.yolker.data.db.MediaItemEntity
import com.jdmakes.yolker.data.db.PackSummary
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

data class HomeUiState(
    val stickerCount: Int = 0,
    val packs: List<PackSummary> = emptyList(),
    val favorites: List<MediaItemEntity> = emptyList(),
    val createPackError: String? = null,
    val snackbarMessage: String? = null,
)

class HomeViewModel(
    private val repository: StickerRepository,
    private val shareHelper: ShareHelper,
) : ViewModel() {
    private val createPackError = MutableStateFlow<String?>(null)
    private val snackbarMessage = MutableStateFlow<String?>(null)
    private val shareIntentsChannel = Channel<Intent>(Channel.BUFFERED)

    val shareIntents = shareIntentsChannel.receiveAsFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeStickerCount(),
        repository.observePackSummaries(),
        repository.observeFavoriteStickers(),
        createPackError,
        snackbarMessage,
    ) { stickerCount, packs, favorites, error, snack ->
        HomeUiState(
            stickerCount = stickerCount,
            packs = packs,
            favorites = favorites.take(12),
            createPackError = error,
            snackbarMessage = snack,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun createEmptyPack(name: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            when (val res = repository.createPack(name)) {
                is PackWriteResult.Created -> {
                    createPackError.value = null
                    onCreated(res.packId)
                }
                PackWriteResult.BlankName -> {
                    createPackError.value = "Pack name cannot be empty."
                }
                PackWriteResult.DuplicateName -> {
                    createPackError.value = "A pack with that name already exists."
                }
                PackWriteResult.Renamed -> Unit
            }
        }
    }

    fun clearCreatePackError() {
        createPackError.value = null
    }

    fun toggleFavorite(item: MediaItemEntity) {
        viewModelScope.launch {
            repository.setFavorite(item.uri, !item.isFavorite)
        }
    }

    fun shareSticker(sticker: MediaItemEntity) {
        viewModelScope.launch {
            when (val outcome = shareHelper.prepareShareIntent(listOf(sticker))) {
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
            repository: StickerRepository,
            shareHelper: ShareHelper,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return HomeViewModel(repository, shareHelper) as T
            }
        }
    }
}
