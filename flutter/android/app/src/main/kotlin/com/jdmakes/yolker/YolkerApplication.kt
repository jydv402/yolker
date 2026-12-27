package com.jdmakes.yolker

import android.app.Application
import io.flutter.embedding.engine.FlutterEngineGroup

class YolkerApplication : Application() {
    val engineGroup: FlutterEngineGroup by lazy { FlutterEngineGroup(this) }
}
