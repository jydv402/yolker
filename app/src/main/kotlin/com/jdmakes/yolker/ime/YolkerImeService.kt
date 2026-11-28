package com.jdmakes.yolker.ime

import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.jdmakes.yolker.MainActivity
import com.jdmakes.yolker.YolkerApplication
import com.jdmakes.yolker.data.PrefsStore
import com.jdmakes.yolker.data.StickerItem
import com.jdmakes.yolker.data.enrichStickerUris
import com.jdmakes.yolker.data.toStickerItem
import com.jdmakes.yolker.share.ShareOutcome
import com.jdmakes.yolker.ui.theme.ThemeMode
import com.jdmakes.yolker.ui.theme.YolkerTheme
import com.jdmakes.yolker.ui.theme.resolveDarkTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class YolkerImeService : InputMethodService() {
    private val imeLifecycleOwner = ImeLifecycleOwner()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val activeFilter = MutableStateFlow<ImeFilter>(ImeFilter.All)
    private var previewSticker by mutableStateOf<StickerItem?>(null)
    private var isCommitting by mutableStateOf(false)
    private var errorBanner by mutableStateOf<String?>(null)
    private var themeMode by mutableStateOf(ThemeMode.System)
    private var dynamicColor by mutableStateOf(true)
    private var keyboardHeightDp by mutableIntStateOf(PrefsStore.DEFAULT_KEYBOARD_HEIGHT_DP)

    override fun onCreate() {
        super.onCreate()
        imeLifecycleOwner.onCreate()
    }

    override fun onCreateInputView(): View {
        val container = (application as YolkerApplication).container
        val repository = container.stickerRepository
        val liveStickerSource = container.liveStickerSource
        val shareHelper = container.shareHelper
        keyboardHeightDp = container.prefsStore.loadKeyboardHeightDp()
        liveStickerSource.refresh()

        imeLifecycleOwner.attachToDecorView(window?.window?.decorView)
        imeLifecycleOwner.onResume()

        val stickersFlow = activeFilter.flatMapLatest { filter ->
            when (filter) {
                ImeFilter.Recent -> combine(
                    repository.observeRecentUris(),
                    repository.observeFavoriteUris(),
                    liveStickerSource.state,
                ) { uris, favs, live ->
                    enrichStickerUris(uris, favs, live.stickersByUri)
                }

                ImeFilter.Favorites -> combine(
                    repository.observeFavoriteStickers(),
                    liveStickerSource.state,
                ) { favorites, live ->
                    val uris = favorites.map { it.uri }
                    enrichStickerUris(uris, uris.toHashSet(), live.stickersByUri)
                }

                ImeFilter.All -> combine(
                    liveStickerSource.state,
                    repository.observeFavoriteUris(),
                ) { live, favs ->
                    live.stickers.map { it.toStickerItem(isFavorite = it.uri in favs) }
                }

                is ImeFilter.Pack -> combine(
                    repository.observePackMediaUris(filter.packId),
                    repository.observeFavoriteUris(),
                    liveStickerSource.state,
                ) { uris, favs, live ->
                    enrichStickerUris(uris, favs, live.stickersByUri)
                }
            }
        }

        return ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val filter by activeFilter.collectAsState()
                val packs by repository.observePackSummaries().collectAsState(initial = emptyList())
                val stickers by stickersFlow.collectAsState(initial = emptyList())
                val liveSnapshot by liveStickerSource.state.collectAsState()

                YolkerTheme(
                    themeMode = themeMode,
                    dynamicColor = dynamicColor,
                ) {
                    val darkTheme = resolveDarkTheme(themeMode)
                    val navBarColor = MaterialTheme.colorScheme.surfaceContainerLow.toArgb()
                    SideEffect {
                        val imeWindow = window?.window ?: return@SideEffect
                        val decor = imeWindow.decorView
                        WindowCompat.getInsetsController(imeWindow, decor).isAppearanceLightNavigationBars = !darkTheme
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                            @Suppress("DEPRECATION")
                            imeWindow.navigationBarColor = navBarColor
                        }
                    }

                    StickerKeyboardUi(
                        activeFilter = filter,
                        packs = packs,
                        stickers = stickers,
                        folderAccess = liveSnapshot.access,
                        isScanning = liveSnapshot.isScanning,
                        previewSticker = previewSticker,
                        isCommitting = isCommitting,
                        errorBanner = errorBanner,
                        onSelectFilter = { next ->
                            activeFilter.value = next
                            previewSticker = null
                            errorBanner = null
                        },
                        onStickerClick = { sticker ->
                            previewSticker = sticker
                            errorBanner = null
                        },
                        onConfirmSend = { sticker -> commitSticker(sticker) },
                        onCancelPreview = {
                            previewSticker = null
                            errorBanner = null
                        },
                        onShareInstead = { sticker ->
                            serviceScope.launch {
                                when (val outcome = shareHelper.prepareShareIntent(listOf(sticker), newTask = true)) {
                                    is ShareOutcome.Ready -> {
                                        shareHelper.launchChooser(this@YolkerImeService, outcome.chooserIntent)
                                            ?.let { msg -> errorBanner = msg }
                                    }
                                    is ShareOutcome.Error -> errorBanner = outcome.message
                                }
                            }
                        },
                        onDismissError = { errorBanner = null },
                        onOpenApp = {
                            val launch = Intent(this@YolkerImeService, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            startActivity(launch)
                        },
                        onRefresh = { liveStickerSource.refresh(force = true) },
                        onSwitchKeyboard = { switchKeyboard() },
                        keyboardHeight = keyboardHeightDp.dp,
                    )
                }
            }
        }
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        val container = (application as YolkerApplication).container
        val prefs = container.prefsStore
        themeMode = prefs.loadThemeMode()
        dynamicColor = prefs.loadDynamicColor()
        keyboardHeightDp = prefs.loadKeyboardHeightDp()
        container.liveStickerSource.refresh()
        previewSticker = null
        errorBanner = null
        isCommitting = false
        imeLifecycleOwner.onResume()
    }

    override fun onWindowShown() {
        super.onWindowShown()
        (application as YolkerApplication).container.liveStickerSource.refresh()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        previewSticker = null
        errorBanner = null
        isCommitting = false
        super.onFinishInputView(finishingInput)
    }

    private fun commitSticker(sticker: StickerItem) {
        if (isCommitting) return
        val repository = (application as YolkerApplication).container.stickerRepository
        isCommitting = true
        errorBanner = null

        serviceScope.launch {
            val result = ImeCommitHelper.commitSticker(
                context = this@YolkerImeService,
                editorInfo = currentInputEditorInfo,
                inputConnection = currentInputConnection,
                sticker = sticker,
            )
            isCommitting = false
            when (result) {
                ImeCommitResult.Committed -> {
                    repository.markStickerUsed(sticker.uri)
                    previewSticker = null
                }
                ImeCommitResult.UnsupportedByApp -> {
                    errorBanner = "This field doesn't accept WebP stickers."
                }
                ImeCommitResult.RejectedByApp -> {
                    errorBanner = "Couldn't insert sticker here."
                }
                ImeCommitResult.FileUnavailable -> {
                    errorBanner = "Sticker file could not be read."
                }
            }
        }
    }

    private fun switchKeyboard() {
        val imm = getSystemService(InputMethodManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (!switchToPreviousInputMethod()) {
                imm.showInputMethodPicker()
            }
        } else {
            imm.showInputMethodPicker()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        imeLifecycleOwner.onDestroy()
        super.onDestroy()
    }
}
