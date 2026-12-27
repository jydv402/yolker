package com.jdmakes.yolker

import android.content.ClipDescription
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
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
    private var channel: MethodChannel? = null
    private var bottomInsetPx: Int = 0

    override fun onCreateInputView(): View {
        window?.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        val engine = flutterEngine ?: createAndBindEngine()
        val view = FlutterView(this, FlutterTextureView(this))
        view.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            computeDesiredViewHeightPx(),
            Gravity.BOTTOM,
        )
        view.setOnApplyWindowInsetsListener { _, insets ->
            val nextBottom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetBottom
            }
            if (nextBottom != bottomInsetPx) {
                bottomInsetPx = nextBottom
                updateFlutterViewHeight()
            }
            insets
        }
        // Attach synchronously with engine creation so SettingsChannel sends font config before warm-up layout.
        view.attachToFlutterEngine(engine)
        flutterView = view
        return view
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
                    "commitSticker" -> {
                        val uri = call.argument<String>("uri") ?: return@setMethodCallHandler result.success("file_unavailable")
                        handleCommitSticker(uri, result)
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

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        flutterEngine?.lifecycleChannel?.appIsResumed()
        updateFlutterViewHeight()
        flutterView?.requestApplyInsets()
        channel?.invokeMethod("onShow", null)
    }

    override fun onWindowHidden() {
        flutterEngine?.lifecycleChannel?.appIsPaused()
        super.onWindowHidden()
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        val decor = window?.window?.decorView ?: return
        val view = flutterView ?: return
        if (decor.height <= 0 || view.height <= 0) return
        val loc = IntArray(2)
        view.getLocationInWindow(loc)
        // Use the exact top edge of FlutterView so the host app's text field aligns flush with Yolker.
        val top = loc[1].coerceIn(0, decor.height)
        outInsets.contentTopInsets = top
        outInsets.visibleTopInsets = top
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        outInsets.touchableRegion.set(0, top, decor.width, (loc[1] + view.height).coerceAtMost(decor.height))
    }

    private fun computeDesiredViewHeightPx(): Int =
        (PlatformBridge.readKeyboardHeightDp(applicationContext) * resources.displayMetrics.density).toInt() + bottomInsetPx

    private fun updateFlutterViewHeight() {
        val view = flutterView ?: return
        val target = computeDesiredViewHeightPx()
        val lp = view.layoutParams ?: return
        if (lp.height != target) {
            lp.height = target
            view.layoutParams = lp
            view.requestLayout()
        }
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
            mainHandler.post {
                if (stagedFile == null) {
                    result.success("file_unavailable")
                    return@post
                }
                result.success(commitStagedFile(stagedFile))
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
        val editorInfo = currentInputEditorInfo ?: return "unsupported"
        val ic = currentInputConnection ?: return "unsupported"
        val activeMime = resolveTargetMime(editorInfo) ?: return "unsupported"
        val contentUri = runCatching {
            FileProvider.getUriForFile(applicationContext, "$packageName.fileprovider", stagedFile)
        }.getOrNull() ?: return "file_unavailable"
        editorInfo.packageName?.let { host ->
            runCatching { grantUriPermission(host, contentUri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        val info = InputContentInfoCompat(
            contentUri,
            ClipDescription("Sticker", arrayOf(activeMime)),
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
        channel?.setMethodCallHandler(null)
        channel = null
        flutterEngine?.destroy()
        flutterEngine = null
        ioExecutor.shutdownNow()
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL = "com.jdmakes.yolker/ime"
        const val MIME_WA_STICKER = "image/webp.wasticker"
        const val MIME_WEBP = "image/webp"
    }
}
