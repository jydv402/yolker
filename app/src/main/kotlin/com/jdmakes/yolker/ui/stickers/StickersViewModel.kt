package com.jdmakes.yolker.ui.stickers

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.data.PackWriteResult
import com.jdmakes.yolker.data.PickFolderResult
import com.jdmakes.yolker.data.SafScanner
import com.jdmakes.yolker.data.ScanOutcome
import com.jdmakes.yolker.data.StickerRepository
import com.jdmakes.yolker.data.db.MediaItemEntity
import com.jdmakes.yolker.data.db.PackSummary
import com.jdmakes.yolker.share.ExportOutcome
import com.jdmakes.yolker.share.ShareHelper
import com.jdmakes.yolker.share.ShareOutcome
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class StickersSubTab {
    AllStickers,
    StickerPacks,
}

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
    data class Ready(val stickers: List<MediaItemEntity>) : StickersContentState
}

data class StickersUiState(
    val activeSubTab: StickersSubTab = StickersSubTab.AllStickers,
    val chipFilter: StickerChipFilter = StickerChipFilter.All,
    val isScanning: Boolean = false,
    val totalCount: Int = 0,
    val selectedUris: Set<String> = emptySet(),
    val packs: List<PackSummary> = emptyList(),
    val packDialogError: String? = null,
    val folderAccess: FolderAccessState = FolderAccessState.NotPicked,
    val content: StickersContentState = StickersContentState.Loading,
    val snackbarMessage: String? = null,
) {
    val isSelecting: Boolean get() = selectedUris.isNotEmpty()
}

private data class ScanStatus(
    val access: FolderAccessState = FolderAccessState.NotPicked,
    val checkedOnce: Boolean = false,
    val isScanning: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val packDialogError: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class StickersViewModel(
    private val repository: StickerRepository,
    private val safScanner: SafScanner,
    private val shareHelper: ShareHelper,
) : ViewModel() {
    private val activeSubTab = MutableStateFlow(StickersSubTab.AllStickers)
    private val chipFilter = MutableStateFlow<StickerChipFilter>(StickerChipFilter.All)
    private val selectedUris = MutableStateFlow<Set<String>>(emptySet())
    private val scanStatus = MutableStateFlow(ScanStatus())
    private val shareIntentsChannel = Channel<Intent>(Channel.BUFFERED)
    private var scanJob: Job? = null

    val shareIntents = shareIntentsChannel.receiveAsFlow()

    private val filteredStickersFlow = chipFilter.flatMapLatest { filter ->
        when (filter) {
            StickerChipFilter.All -> repository.observeAllStickers()
            StickerChipFilter.Favorites -> repository.observeFavoriteStickers()
            is StickerChipFilter.Pack -> repository.observePackStickers(filter.packId)
        }
    }

    val uiState: StateFlow<StickersUiState> = combine(
        repository.observeStickerCount(),
        filteredStickersFlow,
        repository.observePackSummaries(),
        activeSubTab,
        chipFilter,
        selectedUris,
        scanStatus,
    ) { args ->
        val totalCount = args[0] as Int
        @Suppress("UNCHECKED_CAST")
        val filteredStickers = args[1] as List<MediaItemEntity>
        @Suppress("UNCHECKED_CAST")
        val packs = args[2] as List<PackSummary>
        val subTab = args[3] as StickersSubTab
        val rawFilter = args[4] as StickerChipFilter
        @Suppress("UNCHECKED_CAST")
        val selected = args[5] as Set<String>
        val status = args[6] as ScanStatus

        val effectiveFilter = if (rawFilter is StickerChipFilter.Pack && packs.none { it.id == rawFilter.packId }) {
            chipFilter.value = StickerChipFilter.All
            StickerChipFilter.All
        } else {
            rawFilter
        }

        val visibleUris = filteredStickers.asSequence().map { it.uri }.toHashSet()
        val prunedSelection = if (selected.isEmpty()) selected else selected.filterTo(HashSet()) { it in visibleUris }
        val contentState = resolveContentState(
            totalCount = totalCount,
            visibleStickers = filteredStickers,
            filter = effectiveFilter,
            status = status,
        )
        StickersUiState(
            activeSubTab = subTab,
            chipFilter = effectiveFilter,
            isScanning = status.isScanning,
            totalCount = totalCount,
            selectedUris = prunedSelection,
            packs = packs,
            packDialogError = status.packDialogError,
            folderAccess = status.access,
            content = contentState,
            snackbarMessage = status.snackbarMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StickersUiState(),
    )

    init {
        checkAccessAndScanIfReady()
    }

    fun initialPickerHintUri(): Uri? = safScanner.initialStickersUriHint()

    fun selectSubTab(tab: StickersSubTab) {
        activeSubTab.value = tab
        if (tab == StickersSubTab.StickerPacks) {
            selectedUris.value = emptySet()
        }
    }

    fun selectChipFilter(filter: StickerChipFilter) {
        chipFilter.value = if (filter != StickerChipFilter.All && chipFilter.value == filter) {
            StickerChipFilter.All
        } else {
            filter
        }
        selectedUris.value = emptySet()
    }

    fun showAllStickers() {
        chipFilter.value = StickerChipFilter.All
    }

    fun checkAccessAndScanIfReady() {
        if (scanJob?.isActive == true) return
        scanJob = viewModelScope.launch {
            val access = safScanner.checkAccess()
            if (access is FolderAccessState.Ready) {
                scanStatus.value = scanStatus.value.copy(
                    access = access,
                    checkedOnce = true,
                    isScanning = true,
                    errorMessage = null,
                )
                runScan(access.treeUri)
            } else {
                scanStatus.value = scanStatus.value.copy(
                    access = access,
                    checkedOnce = true,
                    isScanning = false,
                )
            }
        }
    }

    fun onFolderPicked(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            when (val pickResult = safScanner.inspectAndPersistPickedTree(uri)) {
                is PickFolderResult.Accepted -> {
                    scanStatus.value = scanStatus.value.copy(
                        access = FolderAccessState.Ready(pickResult.treeUri),
                        checkedOnce = true,
                        isScanning = true,
                        errorMessage = null,
                    )
                    runScan(pickResult.treeUri)
                }
                is PickFolderResult.WrongFolder -> {
                    val chosen = pickResult.selectedName ?: "that folder"
                    scanStatus.value = scanStatus.value.copy(
                        snackbarMessage = "Selected \"$chosen\". Please select the \"${SafScanner.REQUIRED_FOLDER_NAME}\" folder.",
                    )
                }
                is PickFolderResult.Failed -> {
                    scanStatus.value = scanStatus.value.copy(
                        snackbarMessage = pickResult.message,
                    )
                }
            }
        }
    }

    fun toggleFavorite(item: MediaItemEntity) {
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

    fun shareStickers(stickers: List<MediaItemEntity>, clearSelectionAfter: Boolean) {
        viewModelScope.launch {
            when (val outcome = shareHelper.prepareShareIntent(stickers)) {
                is ShareOutcome.Ready -> {
                    if (clearSelectionAfter) selectedUris.value = emptySet()
                    shareIntentsChannel.send(outcome.chooserIntent)
                }
                is ShareOutcome.Error -> {
                    scanStatus.value = scanStatus.value.copy(snackbarMessage = outcome.message)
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
            scanStatus.value = scanStatus.value.copy(snackbarMessage = msg)
        }
    }

    fun showMessage(message: String) {
        scanStatus.value = scanStatus.value.copy(snackbarMessage = message)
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
            scanStatus.value = scanStatus.value.copy(snackbarMessage = msg)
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
                    scanStatus.value = scanStatus.value.copy(
                        packDialogError = null,
                        snackbarMessage = "Created pack \"${name.trim()}\".",
                    )
                    onCreated(res.packId)
                }
                PackWriteResult.BlankName -> {
                    scanStatus.value = scanStatus.value.copy(packDialogError = "Pack name cannot be empty.")
                }
                PackWriteResult.DuplicateName -> {
                    scanStatus.value = scanStatus.value.copy(packDialogError = "A pack with that name already exists.")
                }
                PackWriteResult.Renamed -> Unit
            }
        }
    }

    fun clearPackDialogError() {
        scanStatus.value = scanStatus.value.copy(packDialogError = null)
    }

    fun clearSnackbar() {
        scanStatus.value = scanStatus.value.copy(snackbarMessage = null)
    }

    private suspend fun runScan(treeUri: Uri) {
        when (val outcome = safScanner.scanStickers(treeUri)) {
            is ScanOutcome.Success -> {
                repository.syncScannedStickers(outcome.items)
                scanStatus.value = scanStatus.value.copy(
                    access = FolderAccessState.Ready(treeUri),
                    isScanning = false,
                    errorMessage = null,
                )
            }
            ScanOutcome.PermissionLost -> {
                scanStatus.value = scanStatus.value.copy(
                    access = FolderAccessState.PermissionRevoked,
                    isScanning = false,
                    errorMessage = null,
                )
            }
            is ScanOutcome.Error -> {
                scanStatus.value = scanStatus.value.copy(
                    isScanning = false,
                    errorMessage = outcome.message,
                    snackbarMessage = outcome.message,
                )
            }
        }
    }

    private fun resolveContentState(
        totalCount: Int,
        visibleStickers: List<MediaItemEntity>,
        filter: StickerChipFilter,
        status: ScanStatus,
    ): StickersContentState {
        val accessBroken = status.checkedOnce && status.access !is FolderAccessState.Ready
        if (!status.checkedOnce && totalCount == 0) {
            return StickersContentState.Loading
        }
        if (accessBroken && totalCount == 0) {
            return when (status.access) {
                FolderAccessState.NotPicked,
                FolderAccessState.PermissionRevoked,
                -> StickersContentState.PermissionRequired
                FolderAccessState.FolderUnavailable -> StickersContentState.FolderUnavailable
                is FolderAccessState.Ready -> StickersContentState.Loading
            }
        }
        if (totalCount == 0) {
            return when {
                status.isScanning -> StickersContentState.Loading
                status.errorMessage != null -> StickersContentState.Error(status.errorMessage)
                status.access is FolderAccessState.Ready -> StickersContentState.EmptyFolder
                status.access == FolderAccessState.FolderUnavailable -> StickersContentState.FolderUnavailable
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
            safScanner: SafScanner,
            shareHelper: ShareHelper,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return StickersViewModel(repository, safScanner, shareHelper) as T
            }
        }
    }
}
