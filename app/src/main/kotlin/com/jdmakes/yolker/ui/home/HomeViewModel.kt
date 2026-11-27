package com.jdmakes.yolker.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jdmakes.yolker.data.StickerRepository
import com.jdmakes.yolker.data.db.PackSummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val stickerCount: Int = 0,
    val packs: List<PackSummary> = emptyList(),
)

class HomeViewModel(
    repository: StickerRepository,
) : ViewModel() {
    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeStickerCount(),
        repository.observePackSummaries(),
    ) { stickerCount, packs ->
        HomeUiState(
            stickerCount = stickerCount,
            packs = packs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    companion object {
        fun factory(
            repository: StickerRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return HomeViewModel(repository) as T
            }
        }
    }
}
