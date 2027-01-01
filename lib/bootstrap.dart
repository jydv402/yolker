import 'dart:ui';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:liquid_glass_easy/liquid_glass_easy.dart';
import 'package:material_ui/material_ui.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/data/db/app_database.dart';
import 'package:yolker/data/db/connection.dart';
import 'package:yolker/services/native_gateway.dart';

Future<void> bootstrap({
  required NativeGateway gateway,
  required Widget child,
}) async {
  WidgetsFlutterBinding.ensureInitialized();
  FlutterError.onError = FlutterError.presentError;
  PlatformDispatcher.instance.onError = (_, _) => true;

  await LiquidGlassShaders.ensureLoaded();
  final prefs = await SharedPreferences.getInstance();
  final db = AppDatabase(openAppDatabaseConnection());
  runApp(
    ProviderScope(
      overrides: [
        sharedPreferencesProvider.overrideWithValue(prefs),
        nativeGatewayProvider.overrideWithValue(gateway),
        appDatabaseProvider.overrideWithValue(db),
      ],
      child: child,
    ),
  );
}
