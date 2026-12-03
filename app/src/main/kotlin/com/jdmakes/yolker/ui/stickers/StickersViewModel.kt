package com.jdmakes.yolker.ui.stickers

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jdmakes.yolker.data.DeleteDocumentOutcome
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.data.LiveStickerSource
import com.jdmakes.yolker.data.LiveStickersSnapshot
import com.jdmakes.yolker.data.MediaPagination
import com.jdmakes.yolker.data.PackWriteResult
import com.jdmakes.yolker.data.PickFolderResult
import com.jdmakes.yolker.data.SafScanner
import com.jdmakes.yolker.data.StickerItem
import com.jdmakes.yolker.data.StickerRepository
import com.jdmakes.yolker.data.db.FavoriteStickerEntity
import com.jdmakes.yolker.data.db.PackSummary
import com.jdmakes.yolker.data.enrichStickerUris
import com.jdmakes.yolker.data.toStickerItem
import com.jdmakes.yolker.share.ExportOutcome
import com.jdmakes.yolker.share.ShareHelper
import com.jdmakes.yolker.share.ShareOutcome
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface StickerChipFilter {
    data object All : StickerChipFilter
    data object Favorites : StickerChipFilter
    data class Pack(val packId: Long) : StickerChipFilter
}

sealed interface StickersContentState {
    data object Loading : StickersContentState
    data object PermissionRequired : StickersContentState
    data object FolderUnavailable : StickersContentState
    data object EmptyFolder : StickersContentState
    data object NoFavorites : StickersContentState
    data object EmptyPackFilter : StickersContentState
    data class Error(val message: String) : StickersContentState
    data class Ready(val stickers: List<StickerItem>) : StickersContentState
}

data class StickersUiState(
    val chipFilter: StickerChipFilter = StickerChipFilter.All,
    val isScanning: Boolean = false,
    val isInitialScanComplete: Boolean = true,
    val totalCount: Int = 0,
    val hasMoreStickers: Boolean = false,
    val selectedUris: Set<String> = emptySet(),
    val packs: List<PackSummary> = emptyList(),
    val packDialogError: String? = null,
    val folderAccess: FolderAccessState = FolderAccessState.NotPicked,
    val content: StickersContentState = StickersContentState.Loading,
    val snackbarMessage: String? = null,
    val requiresWritePermissionRegrant: Boolean = false,
) {
    val isSelecting: Boolean get() = selectedUris.isNotEmpty()
}

private data class StickersUiMessages(
    val snackbarMessage: String? = null,
    val packDialogError: String? = null,
    val requiresWritePermissionRegrant: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class StickersViewModel(
    private val repository: StickerRepository,
    private val liveStickerSource: LiveStickerSource,
    private val safScanner: SafScanner,
    private val shareHelper: ShareHelper,
) : ViewModel() {
    private val chipFilter = MutableStateFlow<StickerChipFilter>(StickerChipFilter.All)
    private val selectedUris = MutableStateFlow<Set<String>>(emptySet())
    private val uiMessages = MutableStateFlow(StickersUiMessages())
    private val visibleLimit = MutableStateFlow(MediaPagination.STICKER_PAGE_SIZE)
    private val shareIntentsChannel = Channel<Intent>(Channel.BUFFERED)

    val shareIntents = shareIntentsChannel.receiveAsFlow()

    private val selectedPackUrisFlow = chipFilter.flatMapLatest { filter ->
        when (filter) {
            is StickerChipFilter.Pack -> repository.observePackMediaUris(filter.packId)
            StickerChipFilter.All,
            StickerChipFilter.Favorites,
            -> flowOf(emptyList())
        }
    }

    val uiState: StateFlow<StickersUiState> = combine(
        liveStickerSource.state,
        repository.observeFavoriteStickers(),
        selectedPackUrisFlow,
        repository.observePackSummaries(),
        chipFilter,
        selectedUris,
        uiMessages,
        visibleLimit,
    ) { args ->
        val snapshot = args[0] as LiveStickersSnapshot
        @Suppress("UNCHECKED_CAST")
        val favorites = args[1] as List<FavoriteStickerEntity>
        @Suppress("UNCHECKED_CAST")
        val packUris = args[2] as List<String>
        @Suppress("UNCHECKED_CAST")
        val packs = args[3] as List<PackSummary>
        val rawFilter = args[4] as StickerChipFilter
        @Suppress("UNCHECKED_CAST")
        val selected = args[5] as Set<String>
        val messages = args[6] as StickersUiMessages
        val limit = args[7] as Int

        val effectiveFilter = if (rawFilter is StickerChipFilter.Pack && packs.none { it.id == rawFilter.packId }) {
            chipFilter.value = StickerChipFilter.All
            StickerChipFilter.All
        } else {
            rawFilter
        }

        val favoriteUriSet = favorites.mapTo(HashSet(favorites.size)) { it.uri }
        val allVisibleStickers = when (effectiveFilter) {
            StickerChipFilter.All -> snapshot.stickers.map { scanned ->
                scanned.toStickerItem(isFavorite = scanned.uri in favoriteUriSet)
            }
            StickerChipFilter.Favorites -> enrichStickerUris(
                uris = favorites.map { it.uri },
                favoriteUris = favoriteUriSet,
                scannedByUri = snapshot.stickersByUri,
            )
            is StickerChipFilter.Pack -> enrichStickerUris(
                uris = packUris,
                favoriteUris = favoriteUriSet,
                scannedByUri = snapshot.stickersByUri,
            )
        }

        val visibleUris = allVisibleStickers.asSequence().map { it.uri }.toHashSet()
        val prunedSelection = if (selected.isEmpty()) selected else selected.filterTo(HashSet()) { it in visibleUris }
        val pagedStickers = if (allVisibleStickers.size > limit) {
            allVisibleStickers.take(limit)
        } else {
            allVisibleStickers
        }
        val hasMoreStickers = allVisibleStickers.size > limit ||
            (effectiveFilter == StickerChipFilter.All && !snapshot.isInitialScanComplete && snapshot.stickers.isNotEmpty())

        val contentState = resolveContentState(
            totalCount = snapshot.stickers.size,
            visibleStickers = pagedStickers,
            filter = effectiveFilter,
            snapshot = snapshot,
        )

        StickersUiState(
            chipFilter = effectiveFilter,
            isScanning = snapshot.isScanning,
            isInitialScanComplete = snapshot.isInitialScanComplete,
            totalCount = snapshot.stickers.size,
            hasMoreStickers = hasMoreStickers,
            selectedUris = prunedSelection,
            packs = packs,
            packDialogError = messages.packDialogError,
            folderAccess = snapshot.access,
            content = contentState,
            snackbarMessage = messages.snackbarMessage,
            requiresWritePermissionRegrant = messages.requiresWritePermissionRegrant,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StickersUiState(),
    )

    init {
        ensureAccessAndLoaded()
    }

    fun initialPickerHintUri(): Uri? = safScanner.initialMediaUriHint()

    fun selectChipFilter(filter: StickerChipFilter) {
        chipFilter.value = if (filter != StickerChipFilter.All && chipFilter.value == filter) {
            StickerChipFilter.All
        } else {
            filter
        }
        visibleLimit.value = MediaPagination.STICKER_PAGE_SIZE
        selectedUris.value = emptySet()
    }

    fun showAllStickers() {
        chipFilter.value = StickerChipFilter.All
        visibleLimit.value = MediaPagination.STICKER_PAGE_SIZE
    }

    fun ensureAccessAndLoaded() {
        liveStickerSource.ensureLoaded()
    }

    fun checkAccessAndScanIfReady() {
        visibleLimit.value = MediaPagination.STICKER_PAGE_SIZE
        liveStickerSource.refresh(force = true)
    }

    fun loadMoreStickers() {
        val currentTotal = uiState.value.totalCount.coerceAtLeast(visibleLimit.value + MediaPagination.STICKER_PAGE_SIZE)
        visibleLimit.value = MediaPagination.advancePageLimit(
            currentLimit = visibleLimit.value,
            totalCount = currentTotal,
        )
    }

    fun ensureLimitCoversIndex(targetIndex: Int) {
        val needed = targetIndex + MediaPagination.STICKER_PAGE_SIZE
        if (needed > visibleLimit.value) {
            visibleLimit.value = needed.coerceAtMost(uiState.value.totalCount.coerceAtLeast(needed))
        }
    }

    fun deleteStickerFromDevice(item: StickerItem, onDeleted: () -> Unit) {
        viewModelScope.launch {
            when (val outcome = safScanner.deleteStickerDocument(item.uri)) {
                DeleteDocumentOutcome.Deleted -> {
                    liveStickerSource.removeSticker(item.uri)
                    repository.removeStickerReferences(item.uri)
                    if (item.uri in selectedUris.value) {
                        selectedUris.value = selectedUris.value - item.uri
                    }
                    uiMessages.value = uiMessages.value.copy(
                        snackbarMessage = "Deleted \"${item.displayName}\" from device.",
                        requiresWritePermissionRegrant = false,
                    )
                    onDeleted()
                }

                DeleteDocumentOutcome.WritePermissionRequired -> {
                    uiMessages.value = uiMessages.value.copy(requiresWritePermissionRegrant = true)
                }

                is DeleteDocumentOutcome.Failed -> {
                    uiMessages.value = uiMessages.value.copy(snackbarMessage = outcome.message)
                }
            }
        }
    }

    fun clearWritePermissionRegrantRequest() {
        uiMessages.value = uiMessages.value.copy(requiresWritePermissionRegrant = false)
    }

    fun onFolderPicked(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            when (val pickResult = liveStickerSource.inspectAndScanPickedFolder(uri)) {
                is PickFolderResult.Accepted -> Unit
                is PickFolderResult.WrongFolder,
                is PickFolderResult.MissingSubfolders,
                is PickFolderResult.Failed,
                -> {
                    val errorMsg = SafScanner.formatFolderPickError(pickResult)
                    if (errorMsg != null) {
                        uiMessages.value = uiMessages.value.copy(snackbarMessage = errorMsg)
                    }
                }
            }
        }
    }

    fun toggleFavorite(item: StickerItem) {
        viewModelScope.launch {
            repository.setFavorite(item.uri, !item.isFavorite)
        }
    }

    fun toggleSelection(uri: String) {
        val next = selectedUris.value.toMutableSet()
        if (!next.add(uri)) next.remove(uri)
        selectedUris.value = next
    }

    fun clearSelection() {
        selectedUris.value = emptySet()
    }

    fun shareStickers(stickers: List<StickerItem>, clearSelectionAfter: Boolean) {
        viewModelScope.launch {
            when (val outcome = shareHelper.prepareShareIntent(stickers)) {
                is ShareOutcome.Ready -> {
                    if (clearSelectionAfter) selectedUris.value = emptySet()
                    shareIntentsChannel.send(outcome.chooserIntent)
                }
                is ShareOutcome.Error -> {
                    uiMessages.value = uiMessages.value.copy(snackbarMessage = outcome.message)
                }
            }
        }
    }

    fun shareSelected() {
        val ready = uiState.value.content as? StickersContentState.Ready ?: return
        val selected = uiState.value.selectedUris
        val items = ready.stickers.filter { it.uri in selected }
        shareStickers(items, clearSelectionAfter = true)
    }

    fun exportSticker(sourceUri: String, destinationUri: Uri) {
        viewModelScope.launch {
            val msg = when (val outcome = shareHelper.exportSticker(sourceUri, destinationUri)) {
                ExportOutcome.Saved -> "Sticker saved."
                is ExportOutcome.Error -> outcome.message
            }
            uiMessages.value = uiMessages.value.copy(snackbarMessage = msg)
        }
    }

    fun showMessage(message: String) {
        uiMessages.value = uiMessages.value.copy(snackbarMessage = message)
    }

    fun addStickersToPack(
        pack: PackSummary,
        uris: List<String>,
        clearSelectionAfter: Boolean,
        onDone: () -> Unit,
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val result = repository.addStickersToPack(pack.id, uris)
            val msg = when {
                result.addedCount == 0 -> "All selected stickers are already in \"${pack.name}\"."
                result.alreadyPresentCount == 0 -> "Added ${result.addedCount} to \"${pack.name}\"."
                else -> "Added ${result.addedCount} to \"${pack.name}\" (${result.alreadyPresentCount} already there)."
            }
            if (clearSelectionAfter) selectedUris.value = emptySet()
            uiMessages.value = uiMessages.value.copy(snackbarMessage = msg)
            onDone()
        }
    }

    fun createPackWithStickers(
        name: String,
        uris: List<String>,
        clearSelectionAfter: Boolean,
        onCreated: (Long) -> Unit,
    ) {
        viewModelScope.launch {
            when (val res = repository.createPack(name, uris)) {
                is PackWriteResult.Created -> {
                    if (clearSelectionAfter) selectedUris.value = emptySet()
                    uiMessages.value = uiMessages.value.copy(
                        packDialogError = null,
                        snackbarMessage = "Created pack \"${name.trim()}\".",
                    )
                    onCreated(res.packId)
                }
                PackWriteResult.BlankName -> {
                    uiMessages.value = uiMessages.value.copy(packDialogError = "Pack name cannot be empty.")
                }
                PackWriteResult.DuplicateName -> {
                    uiMessages.value = uiMessages.value.copy(packDialogError = "A pack with that name already exists.")
                }
                PackWriteResult.Renamed -> Unit
            }
        }
    }

    fun clearPackDialogError() {
        uiMessages.value = uiMessages.value.copy(packDialogError = null)
    }

    fun clearSnackbar() {
        uiMessages.value = uiMessages.value.copy(snackbarMessage = null)
    }

    private fun resolveContentState(
        totalCount: Int,
        visibleStickers: List<StickerItem>,
        filter: StickerChipFilter,
        snapshot: LiveStickersSnapshot,
    ): StickersContentState {
        if (!snapshot.checkedOnce && totalCount == 0) {
            return StickersContentState.Loading
        }
        val accessBroken = snapshot.checkedOnce && snapshot.access !is FolderAccessState.Ready
        if (accessBroken && totalCount == 0) {
            return when (snapshot.access) {
                FolderAccessState.NotPicked,
                FolderAccessState.PermissionRevoked,
                -> StickersContentState.PermissionRequired
                FolderAccessState.FolderUnavailable -> StickersContentState.FolderUnavailable
                is FolderAccessState.Ready -> StickersContentState.Loading
            }
        }
        if (totalCount == 0) {
            return when {
                snapshot.isScanning -> StickersContentState.Loading
                snapshot.errorMessage != null -> StickersContentState.Error(snapshot.errorMessage)
                snapshot.access is FolderAccessState.Ready -> StickersContentState.EmptyFolder
                snapshot.access == FolderAccessState.FolderUnavailable -> StickersContentState.FolderUnavailable
                else -> StickersContentState.PermissionRequired
            }
        }
        if (visibleStickers.isEmpty()) {
            return when (filter) {
                StickerChipFilter.Favorites -> StickersContentState.NoFavorites
                is StickerChipFilter.Pack -> StickersContentState.EmptyPackFilter
                StickerChipFilter.All -> StickersContentState.EmptyFolder
            }
        }
        return StickersContentState.Ready(visibleStickers)
    }

    companion object {
        fun factory(
            repository: StickerRepository,
            liveStickerSource: LiveStickerSource,
            safScanner: SafScanner,
            shareHelper: ShareHelper,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return StickersViewModel(repository, liveStickerSource, safScanner, shareHelper) as T
            }
        }
    }
}
