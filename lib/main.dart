import 'package:material_ui/material_ui.dart';

import 'package:yolker/bootstrap.dart';
import 'package:yolker/features/stickers/presentation/stickers_screen.dart';
import 'package:yolker/services/method_channel_native_gateway.dart';
import 'package:yolker/theme/yolker_theme.dart';

// Keep keyboardMain reachable for AOT compilation.
export 'package:yolker/keyboard_main.dart' show keyboardMain;

Future<void> main() async {
  await bootstrap(
    gateway: MethodChannelNativeGateway.app(),
    child: const YolkerApp(),
  );
}

class YolkerApp extends StatelessWidget {
  const new({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Yolker',
      debugShowCheckedModeBanner: false,
      theme: buildYolkerTheme(),
      home: const StickersScreen(),
    );
  }
}
