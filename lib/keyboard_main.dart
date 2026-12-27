import 'package:material_ui/material_ui.dart';

import 'package:yolker/bootstrap.dart';
import 'package:yolker/features/keyboard/presentation/keyboard_screen.dart';
import 'package:yolker/services/method_channel_native_gateway.dart';
import 'package:yolker/theme/yolker_theme.dart';

@pragma('vm:entry-point')
Future<void> keyboardMain() async {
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
      theme: buildYolkerTheme(),
      color: const Color(0x00000000),
      home: const KeyboardScreen(),
    );
  }
}
