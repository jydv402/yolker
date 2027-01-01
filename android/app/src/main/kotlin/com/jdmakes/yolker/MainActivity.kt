package com.jdmakes.yolker

import android.content.Context
import android.view.inputmethod.InputMethodManager
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    override fun provideFlutterEngine(context: Context): FlutterEngine =
        (context.applicationContext as YolkerApplication).createEngine(context, "main")

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL)
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "isImeEnabled" -> {
                        val imm = getSystemService(InputMethodManager::class.java)
                        result.success(
                            imm?.enabledInputMethodList?.any { it.packageName == packageName } ?: false,
                        )
                    }
                    "showImePicker" -> {
                        getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
                        result.success(null)
                    }
                    else -> result.notImplemented()
                }
            }
    }

    private companion object {
        const val CHANNEL = "com.jdmakes.yolker/native"
    }
}
