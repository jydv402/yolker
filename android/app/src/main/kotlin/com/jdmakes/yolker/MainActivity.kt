package com.jdmakes.yolker

import android.app.Activity
import android.content.Context
import android.content.Intent
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import java.util.concurrent.Executors

class MainActivity : FlutterActivity() {
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private var pendingPickResult: MethodChannel.Result? = null

    override fun provideFlutterEngine(context: Context): FlutterEngine =
        (context.applicationContext as YolkerApplication).createEngine(context, "main")

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL).setMethodCallHandler { call, result ->
            when (call.method) {
                "pickMediaFolder" -> {
                    pendingPickResult?.error("cancelled", "Replaced by new folder pick.", null)
                    pendingPickResult = result
                    @Suppress("DEPRECATION")
                    startActivityForResult(PlatformBridge.buildOpenTreeIntent(), REQ_PICK_TREE)
                }
                "hasFolderAccess" -> {
                    val treeUri = call.argument<String>("treeUri") ?: return@setMethodCallHandler result.success(false)
                    runIo(result) { PlatformBridge.hasFolderAccess(applicationContext, treeUri) }
                }
                "listStickers" -> {
                    val treeUri = call.argument<String>("treeUri") ?: return@setMethodCallHandler result.success(emptyList<Map<String, Any>>())
                    runIo(result) { PlatformBridge.listStickers(applicationContext, treeUri) }
                }
                "listMedia" -> {
                    val treeUri = call.argument<String>("treeUri") ?: return@setMethodCallHandler result.success(emptyList<Map<String, Any>>())
                    val folder = call.argument<String>("folder") ?: return@setMethodCallHandler result.success(emptyList<Map<String, Any>>())
                    runIo(result) { PlatformBridge.listMedia(applicationContext, treeUri, folder) }
                }
                "stageSticker" -> {
                    val uri = call.argument<String>("uri") ?: return@setMethodCallHandler result.success(null)
                    runIo(result) { PlatformBridge.stageStickerToCache(applicationContext, uri)?.absolutePath }
                }
                "stageMedia" -> {
                    val uri = call.argument<String>("uri") ?: return@setMethodCallHandler result.success(null)
                    val ext = call.argument<String>("ext") ?: "bin"
                    runIo(result) { PlatformBridge.stageMediaToCache(applicationContext, uri, ext)?.absolutePath }
                }
                "isImeEnabled" -> result.success(PlatformBridge.isImeEnabled(applicationContext))
                "openImeSettings" -> {
                    PlatformBridge.openImeSettings(applicationContext)
                    result.success(null)
                }
                "showImePicker" -> {
                    PlatformBridge.showImePicker(applicationContext)
                    result.success(null)
                }
                else -> result.notImplemented()
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_PICK_TREE) return
        val callback = pendingPickResult ?: return
        pendingPickResult = null
        val uri = data?.data
        if (resultCode != Activity.RESULT_OK || uri == null) {
            callback.success(mapOf("status" to "cancelled"))
            return
        }
        runIo(callback) { PlatformBridge.persistAndValidateMediaTree(applicationContext, uri) }
    }

    private fun runIo(result: MethodChannel.Result, block: () -> Any?) {
        ioExecutor.execute {
            try {
                val value = block()
                runOnUiThread { result.success(value) }
            } catch (t: Throwable) {
                runOnUiThread { result.error("io_error", t.message, null) }
            }
        }
    }

    override fun onDestroy() {
        pendingPickResult = null
        ioExecutor.shutdownNow()
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL = "com.jdmakes.yolker/native"
        const val REQ_PICK_TREE = 4101
    }
}
