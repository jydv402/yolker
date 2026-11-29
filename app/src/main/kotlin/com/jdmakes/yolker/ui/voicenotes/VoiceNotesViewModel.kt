package com.jdmakes.yolker.ui.voicenotes

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.jdmakes.yolker.data.ArrivalDateGrouper
import com.jdmakes.yolker.data.DatedMediaSection
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.data.LiveStickerSource
import com.jdmakes.yolker.data.MediaScanOutcome
import com.jdmakes.yolker.data.SafScanner
import com.jdmakes.yolker.data.ScannedMediaFile
import com.jdmakes.yolker.data.WhatsAppMediaFolder
import com.jdmakes.yolker.share.ShareHelper
import com.jdmakes.yolker.ui.common.BaseMediaFolderViewModel
import com.jdmakes.yolker.ui.common.MediaFolderState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface VoiceNotesContentState {
    data object Loading : VoiceNotesContentState
    data object PermissionRequired : VoiceNotesContentState
    data object FolderUnavailable : VoiceNotesContentState
    data object EmptyFolder : VoiceNotesContentState
    data class Error(val message: String) : VoiceNotesContentState
    data class Ready(val sections: List<DatedMediaSection>) : VoiceNotesContentState
}

data class VoicePlaybackState(
    val activeUri: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

data class VoiceNotesUiState(
    val isScanning: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val totalCount: Int = 0,
    val folderAccess: FolderAccessState = FolderAccessState.NotPicked,
    val content: VoiceNotesContentState = VoiceNotesContentState.Loading,
    val playback: VoicePlaybackState = VoicePlaybackState(),
    val snackbarMessage: String? = null,
)

class VoiceNotesViewModel(
    appContext: Context,
    safScanner: SafScanner,
    liveStickerSource: LiveStickerSource,
    shareHelper: ShareHelper,
) : BaseMediaFolderViewModel(
    folder = WhatsAppMediaFolder.VoiceNotes,
    safScanner = safScanner,
    liveStickerSource = liveStickerSource,
    shareHelper = shareHelper,
) {
    override val usesSubfolderPaging: Boolean = true
    private val playbackState = MutableStateFlow(VoicePlaybackState())
    private var progressTickerJob: Job? = null

    private val player: ExoPlayer = ExoPlayer.Builder(appContext.applicationContext).build()

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            val resolvedDuration = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                ?: playbackState.value.durationMs
            when (state) {
                Player.STATE_BUFFERING -> {
                    playbackState.value = playbackState.value.copy(
                        isBuffering = true,
                        durationMs = resolvedDuration,
                    )
                }

                Player.STATE_READY -> {
                    playbackState.value = playbackState.value.copy(
                        isBuffering = false,
                        durationMs = resolvedDuration,
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                    )
                }

                Player.STATE_ENDED -> {
                    stopProgressTicker()
                    playbackState.value = playbackState.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        positionMs = 0L,
                        durationMs = resolvedDuration,
                    )
                }

                Player.STATE_IDLE -> {
                    stopProgressTicker()
                    playbackState.value = playbackState.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                    )
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            playbackState.value = playbackState.value.copy(
                isPlaying = isPlaying,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                    ?: playbackState.value.durationMs,
            )
            if (isPlaying) {
                startProgressTicker()
            } else {
                stopProgressTicker()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            stopProgressTicker()
            playbackState.value = playbackState.value.copy(
                isPlaying = false,
                isBuffering = false,
            )
            postMessage("Couldn't play voice note (${error.errorCodeName}).")
        }
    }

    init {
        player.addListener(playerListener)
    }

    val uiState: StateFlow<VoiceNotesUiState> = combine(
        folderSnapshotFlow,
        playbackState,
    ) { snapshot, playback ->
        val content = when (val base = snapshot.content) {
            MediaFolderState.Loading -> VoiceNotesContentState.Loading
            MediaFolderState.PermissionRequired -> VoiceNotesContentState.PermissionRequired
            MediaFolderState.FolderUnavailable -> VoiceNotesContentState.FolderUnavailable
            MediaFolderState.EmptyFolder -> VoiceNotesContentState.EmptyFolder
            is MediaFolderState.Error -> VoiceNotesContentState.Error(base.message)
            is MediaFolderState.Ready -> VoiceNotesContentState.Ready(
                ArrivalDateGrouper.groupByArrivalDate(base.items),
            )
        }
        VoiceNotesUiState(
            isScanning = snapshot.isScanning,
            isLoadingMore = snapshot.isLoadingMore,
            hasMore = snapshot.hasMore,
            totalCount = snapshot.allItems.size,
            folderAccess = snapshot.folderAccess,
            content = content,
            playback = playback,
            snackbarMessage = snapshot.snackbarMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VoiceNotesUiState(),
    )

    override suspend fun scanFolder(treeUri: Uri): MediaScanOutcome =
        safScanner.scanNestedMedia(treeUri, WhatsAppMediaFolder.VoiceNotes)

    fun togglePlay(item: ScannedMediaFile) {
        val current = playbackState.value
        if (current.activeUri == item.uri) {
            when {
                player.isPlaying -> player.pause()
                player.playbackState == Player.STATE_ENDED -> {
                    player.seekTo(0L)
                    player.play()
                }
                else -> player.play()
            }
            return
        }

        stopProgressTicker()
        playbackState.value = VoicePlaybackState(
            activeUri = item.uri,
            isPlaying = false,
            isBuffering = true,
            positionMs = 0L,
            durationMs = 0L,
        )
        player.setMediaItem(MediaItem.fromUri(Uri.parse(item.uri)))
        player.prepare()
        player.playWhenReady = true
    }

    fun seekToFraction(fraction: Float) {
        val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
            ?: playbackState.value.durationMs
        if (duration <= 0L) return
        val targetMs = (fraction.coerceIn(0f, 1f) * duration).toLong().coerceIn(0L, duration)
        player.seekTo(targetMs)
        playbackState.value = playbackState.value.copy(
            positionMs = targetMs,
            durationMs = duration,
        )
    }

    fun pausePlayback() {
        if (player.isPlaying) {
            player.pause()
        }
    }

    private fun startProgressTicker() {
        if (progressTickerJob?.isActive == true) return
        progressTickerJob = viewModelScope.launch {
            while (isActive && player.isPlaying) {
                val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                    ?: playbackState.value.durationMs
                playbackState.value = playbackState.value.copy(
                    positionMs = player.currentPosition.coerceAtLeast(0L),
                    durationMs = dur,
                )
                delay(100L)
            }
        }
    }

    private fun stopProgressTicker() {
        progressTickerJob?.cancel()
        progressTickerJob = null
    }

    override fun onCleared() {
        stopProgressTicker()
        player.removeListener(playerListener)
        player.release()
        super.onCleared()
    }

    companion object {
        fun factory(
            appContext: Context,
            safScanner: SafScanner,
            liveStickerSource: LiveStickerSource,
            shareHelper: ShareHelper,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return VoiceNotesViewModel(appContext, safScanner, liveStickerSource, shareHelper) as T
            }
        }
    }
}
