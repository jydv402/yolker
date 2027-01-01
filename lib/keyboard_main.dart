import 'package:material_ui/material_ui.dart';

import 'package:yolker/bootstrap.dart';
import 'package:yolker/features/keyboard/presentation/keyboard_screen.dart';
import 'package:yolker/services/method_channel_native_gateway.dart';
import 'package:yolker/theme/yolker_theme.dart';

Future<void> runKeyboardApp() async {
  await bootstrap(
    gateway: MethodChannelNativeGateway.ime(),
    child: const _YolkerKeyboardApp(),
  );
}

class _YolkerKeyboardApp extends StatelessWidget {
  const new();

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      debugShowCheckedModeBanner: false,
      theme: buildYolkerLightTheme(),
      darkTheme: buildYolkerDarkTheme(),
      color: const Color(0x00000000),
      builder: (context, child) {
        final media = MediaQuery.of(context);
        // shortcut: avoids Flutter 3.50 IME SystemTextScaler crash when
        // SettingsChannel configId is -2147483648 on Android 14+ warm-up;
        // remove once Flutter fixes the secondary-engine race.
        final factor = View.of(context).platformDispatcher.textScaleFactor;
        return MediaQuery(
          data: media.copyWith(textScaler: .linear(factor)),
          child: child ?? const SizedBox.shrink(),
        );
      },
      home: const KeyboardScreen(),
    );
  }
}
