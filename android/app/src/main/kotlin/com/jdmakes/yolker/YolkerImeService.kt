package com.jdmakes.yolker

import android.content.ClipDescription
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import io.flutter.embedding.android.FlutterTextureView
import io.flutter.embedding.android.FlutterView
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import java.util.concurrent.Executors

class YolkerImeService : InputMethodService() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private var flutterEngine: FlutterEngine? = null
    private var flutterView: FlutterView? = null
    private var inputContainer: FrameLayout? = null
    private var channel: MethodChannel? = null
    private var bottomInsetPx: Int = 0

    override fun onCreateInputView(): View {
        window?.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        val engine = flutterEngine ?: createAndBindEngine()
        // InputMethodService overwrites the root view's LayoutParams with MATCH_PARENT/WRAP_CONTENT,
        // so enforce exact keyboard height in onMeasure instead of via LayoutParams.
        val container = object : FrameLayout(this) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val desired = computeDesiredViewHeightPx()
                val maxHeight = MeasureSpec.getSize(heightMeasureSpec)
                val finalHeight = if (maxHeight > 0) desired.coerceAtMost(maxHeight) else desired
                super.onMeasure(
                    widthMeasureSpec,
                    MeasureSpec.makeMeasureSpec(finalHeight, MeasureSpec.EXACTLY),
                )
            }
        }
        val view = FlutterView(this, FlutterTextureView(this))
        // Attach synchronously with engine creation so SettingsChannel sends font config before warm-up layout.
        view.attachToFlutterEngine(engine)
        container.addView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        container.setOnApplyWindowInsetsListener { _, insets ->
            val nextBottom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetBottom
            }
            if (nextBottom != bottomInsetPx) {
                bottomInsetPx = nextBottom
                container.requestLayout()
            }
            insets
        }
        flutterView = view
        inputContainer = container
        return container
    }

    private fun createAndBindEngine(): FlutterEngine {
        val engine = (applicationContext as YolkerApplication).createEngine(this, "keyboardMain")
        flutterEngine = engine
        channel = MethodChannel(engine.dartExecutor.binaryMessenger, CHANNEL).also { ch ->
            ch.setMethodCallHandler { call, result ->
                when (call.method) {
                    "hasFolderAccess" -> {
                        val treeUri = call.argument<String>("treeUri") ?: return@setMethodCallHandler result.success(false)
                        runIo(result) { PlatformBridge.hasFolderAccess(applicationContext, treeUri) }
                    }
                    "listStickers" -> {
                        val treeUri = call.argument<String>("treeUri") ?: return@setMethodCallHandler result.success(emptyList<Map<String, Any>>())
                        runIo(result) { PlatformBridge.listStickers(applicationContext, treeUri) }
                    }
                    "stageSticker" -> {
                        val uri = call.argument<String>("uri") ?: return@setMethodCallHandler result.success(null)
                        runIo(result) { PlatformBridge.stageStickerToCache(applicationContext, uri)?.absolutePath }
                    }
                    "prewarmSticker" -> {
                        val uri = call.argument<String>("uri")
                        if (uri != null) StickerNormalizer.prewarm(applicationContext, uri)
                        result.success(null)
                    }
                    "supportsGif" -> {
                        result.success(supportsGifMime(currentInputEditorInfo))
                    }
                    "commitSticker" -> {
                        val uri = call.argument<String>("uri") ?: return@setMethodCallHandler result.success("file_unavailable")
                        handleCommitSticker(uri, result)
                    }
                    "commitStickerAsGif" -> {
                        val uri = call.argument<String>("uri") ?: return@setMethodCallHandler result.success("file_unavailable")
                        handleCommitGif(uri, result)
                    }
                    "switchKeyboard" -> {
                        switchKeyboard()
                        result.success(null)
                    }
                    "openApp" -> {
                        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        result.success(null)
                    }
                    else -> result.notImplemented()
                }
            }
        }
        return engine
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onConfigureWindow(
        win: Window,
        isFullscreen: Boolean,
        isCandidatesOnly: Boolean,
    ) {
        super.onConfigureWindow(win, isFullscreen, isCandidatesOnly)
        // Keep the IME window wrapped to our measured height (never a full-screen overlay).
        win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        flutterEngine?.lifecycleChannel?.appIsResumed()
        inputContainer?.requestLayout()
        inputContainer?.requestApplyInsets()
        window?.window?.decorView?.requestLayout()
        channel?.invokeMethod("onShow", mapOf("supportsGif" to supportsGifMime(editorInfo)))
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        val decor = window?.window?.decorView ?: return
        val container = inputContainer ?: return
        val decorHeight = decor.height
        if (decorHeight <= 0) return

        // AOSP LatinIME / FlorisBoard contract: use the measured container's Y position in the window
        // so contentTopInsets accounts for any system IME nav bar below container too,
        // telling host apps to resize (adjustResize / WindowInsets.Type.ime()).
        val loc = IntArray(2)
        container.getLocationInWindow(loc)
        val contentTop = if (container.height > 0) {
            loc[1].coerceIn(0, decorHeight)
        } else {
            (decorHeight - computeDesiredViewHeightPx()).coerceIn(0, decorHeight)
        }

        outInsets.contentTopInsets = contentTop
        outInsets.visibleTopInsets = contentTop
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_CONTENT

        Log.d(
            TAG,
            "onComputeInsets decorH=$decorHeight containerH=${container.height} " +
                "containerTop=${loc[1]} bottomInset=$bottomInsetPx contentTop=$contentTop",
        )
    }

    override fun onWindowHidden() {
        flutterEngine?.lifecycleChannel?.appIsPaused()
        super.onWindowHidden()
    }

    private fun readNavBarBottomInset(view: View?): Int {
        val insets = view?.rootWindowInsets ?: return bottomInsetPx
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            insets.getInsets(WindowInsets.Type.navigationBars()).bottom
        } else {
            @Suppress("DEPRECATION")
            insets.systemWindowInsetBottom
        }
    }

    private fun computeDesiredViewHeightPx(): Int {
        bottomInsetPx = readNavBarBottomInset(inputContainer)
        return (PlatformBridge.readKeyboardHeightDp(applicationContext) * resources.displayMetrics.density).toInt() + bottomInsetPx
    }

    /**
     * Stages bytes on the IO thread, then reads EditorInfo/InputConnection and
     * invokes commitContent strictly on the main thread (matches Gboard / Android IME contract).
     */
    private fun handleCommitSticker(uriString: String, result: MethodChannel.Result) {
        val targetMime = resolveTargetMime(currentInputEditorInfo)
        if (targetMime == null) {
            result.success("unsupported")
            return
        }
        ioExecutor.execute {
            val stagedFile = PlatformBridge.stageStickerForCommit(applicationContext, uriString)
            val finalFile = if (stagedFile != null && targetMime == MIME_WA_STICKER) {
                StickerNormalizer.getOrNormalizeForCommit(applicationContext, uriString, stagedFile)
            } else {
                stagedFile
            }
            mainHandler.post {
                if (finalFile == null) {
                    result.success("file_unavailable")
                    return@post
                }
                result.success(commitStagedFile(finalFile))
            }
        }
    }

    private fun supportsGifMime(editorInfo: EditorInfo?): Boolean {
        editorInfo ?: return false
        return EditorInfoCompat.getContentMimeTypes(editorInfo)
            .any { ClipDescription.compareMimeTypes(it.trim(), MIME_GIF) }
    }

    private fun handleCommitGif(uriString: String, result: MethodChannel.Result) {
        if (!supportsGifMime(currentInputEditorInfo)) {
            result.success("unsupported")
            return
        }
        ioExecutor.execute {
            val stagedWebp = PlatformBridge.stageStickerForCommit(applicationContext, uriString)
            val gifFile = stagedWebp?.let {
                StickerNormalizer.convertToGifForCommit(applicationContext, uriString, it)
            }
            mainHandler.post {
                if (gifFile == null) {
                    result.success("file_unavailable")
                    return@post
                }
                result.success(commitFileWithMime(gifFile, MIME_GIF, "Sticker GIF"))
            }
        }
    }

    private fun resolveTargetMime(editorInfo: EditorInfo?): String? {
        editorInfo ?: return null
        val mimes = EditorInfoCompat.getContentMimeTypes(editorInfo)
        return when {
            mimes.any { it.trim().equals(MIME_WA_STICKER, ignoreCase = true) } -> MIME_WA_STICKER
            mimes.any { ClipDescription.compareMimeTypes(it.trim(), MIME_WEBP) } -> MIME_WEBP
            else -> null
        }
    }

    private fun commitStagedFile(stagedFile: java.io.File): String {
        val activeMime = resolveTargetMime(currentInputEditorInfo) ?: return "unsupported"
        return commitFileWithMime(stagedFile, activeMime, "Sticker")
    }

    private fun commitFileWithMime(
        file: java.io.File,
        mimeType: String,
        label: String,
    ): String {
        val editorInfo = currentInputEditorInfo ?: return "unsupported"
        val ic = currentInputConnection ?: return "unsupported"
        val contentUri = runCatching {
            FileProvider.getUriForFile(applicationContext, "$packageName.fileprovider", file)
        }.getOrNull() ?: return "file_unavailable"
        editorInfo.packageName?.let { host ->
            runCatching { grantUriPermission(host, contentUri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        val info = InputContentInfoCompat(
            contentUri,
            ClipDescription(label, arrayOf(mimeType)),
            null,
        )
        val ok = runCatching {
            InputConnectionCompat.commitContent(
                ic,
                editorInfo,
                info,
                InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
                null,
            )
        }.getOrDefault(false)
        return if (ok) "committed" else "rejected"
    }

    private fun switchKeyboard() {
        val imm = getSystemService(InputMethodManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (!switchToPreviousInputMethod()) imm.showInputMethodPicker()
        } else {
            imm.showInputMethodPicker()
        }
    }

    private fun runIo(result: MethodChannel.Result, block: () -> Any?) {
        ioExecutor.execute {
            try {
                val value = block()
                mainHandler.post { result.success(value) }
            } catch (t: Throwable) {
                mainHandler.post { result.error("io_error", t.message, null) }
            }
        }
    }

    override fun onDestroy() {
        flutterView?.detachFromFlutterEngine()
        flutterView = null
        inputContainer = null
        channel?.setMethodCallHandler(null)
        channel = null
        flutterEngine?.destroy()
        flutterEngine = null
        ioExecutor.shutdownNow()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "YolkerIME"
        const val CHANNEL = "com.jdmakes.yolker/ime"
        const val MIME_WA_STICKER = "image/webp.wasticker"
        const val MIME_WEBP = "image/webp"
        const val MIME_GIF = "image/gif"
    }
}
