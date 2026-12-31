package com.jdmakes.yolker

import android.content.ClipDescription
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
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
import java.io.File

class YolkerImeService : InputMethodService() {
    private var flutterEngine: FlutterEngine? = null
    private var flutterView: FlutterView? = null
    private var inputContainer: FrameLayout? = null
    private var channel: MethodChannel? = null
    private var bottomInsetPx: Int = 0

    override fun onCreateInputView(): View {
        window?.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        val engine = flutterEngine ?: createAndBindEngine()
        // InputMethodService overwrites root LayoutParams, so enforce height in onMeasure.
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
        // Attach synchronously so SettingsChannel sends font config before warm-up layout.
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
                    "supportsGif" -> result.success(supportsGifMime(currentInputEditorInfo))
                    "targetStickerMime" -> result.success(resolveTargetMime(currentInputEditorInfo))
                    "commitFile" -> {
                        val path = call.argument<String>("path")
                        val mimeType = call.argument<String>("mimeType")
                        val label = call.argument<String>("label") ?: "Sticker"
                        if (path.isNullOrEmpty() || mimeType.isNullOrEmpty()) {
                            result.success("file_unavailable")
                        } else {
                            result.success(commitFileWithMime(File(path), mimeType, label))
                        }
                    }
                    "switchKeyboard" -> {
                        switchKeyboard()
                        result.success(null)
                    }
                    "openApp" -> {
                        startActivity(
                            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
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
        return (readKeyboardHeightDp() * resources.displayMetrics.density).toInt() + bottomInsetPx
    }

    private fun readKeyboardHeightDp(): Int {
        val prefs = getSharedPreferences(FLUTTER_PREFS, Context.MODE_PRIVATE)
        val raw = runCatching { prefs.getLong(KEY_KEYBOARD_HEIGHT, DEFAULT_KEYBOARD_HEIGHT_DP.toLong()).toInt() }
            .getOrElse {
                runCatching { prefs.getInt(KEY_KEYBOARD_HEIGHT, DEFAULT_KEYBOARD_HEIGHT_DP) }
                    .getOrDefault(DEFAULT_KEYBOARD_HEIGHT_DP)
            }
        return raw.coerceIn(240, 420)
    }

    private fun supportsGifMime(editorInfo: EditorInfo?): Boolean {
        editorInfo ?: return false
        return EditorInfoCompat.getContentMimeTypes(editorInfo)
            .any { ClipDescription.compareMimeTypes(it.trim(), MIME_GIF) }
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

    private fun commitFileWithMime(file: File, mimeType: String, label: String): String {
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

    override fun onDestroy() {
        flutterView?.detachFromFlutterEngine()
        flutterView = null
        inputContainer = null
        channel?.setMethodCallHandler(null)
        channel = null
        flutterEngine?.destroy()
        flutterEngine = null
        super.onDestroy()
    }

    private companion object {
        const val TAG = "YolkerIME"
        const val CHANNEL = "com.jdmakes.yolker/ime"
        const val MIME_WA_STICKER = "image/webp.wasticker"
        const val MIME_WEBP = "image/webp"
        const val MIME_GIF = "image/gif"
        const val FLUTTER_PREFS = "FlutterSharedPreferences"
        const val KEY_KEYBOARD_HEIGHT = "flutter.keyboard_height_dp"
        const val DEFAULT_KEYBOARD_HEIGHT_DP = 330
    }
}
