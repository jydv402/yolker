package com.jdmakes.yolker

import android.app.Application
import android.content.Context
import io.flutter.FlutterInjector
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.embedding.engine.FlutterEngineGroup
import io.flutter.embedding.engine.dart.DartExecutor

class YolkerApplication : Application() {
    private val engineGroup: FlutterEngineGroup by lazy { FlutterEngineGroup(this) }

    fun createEngine(context: Context, entrypoint: String): FlutterEngine {
        val loader = FlutterInjector.instance().flutterLoader()
        if (!loader.initialized()) {
            loader.startInitialization(this)
            loader.ensureInitializationComplete(this, null)
        }
        return engineGroup.createAndRunEngine(
            context,
            DartExecutor.DartEntrypoint(loader.findAppBundlePath(), entrypoint),
        )
    }
}
