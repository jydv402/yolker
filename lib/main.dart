import 'package:material_ui/material_ui.dart';
import 'package:yolker/bootstrap.dart';
import 'package:yolker/features/shell/presentation/yolker_shell_screen.dart';
import 'package:yolker/keyboard_main.dart';
import 'package:yolker/services/method_channel_native_gateway.dart';
import 'package:yolker/theme/yolker_theme.dart';

Future<void> main() async {
  await bootstrap(
    gateway: MethodChannelNativeGateway.app(),
    child: const YolkerApp(),
  );
}

// Declared in the root library so DartEntrypoint("keyboardMain") resolves in
// AOT release builds.
@pragma('vm:entry-point')
Future<void> keyboardMain() => runKeyboardApp();

class YolkerApp extends StatelessWidget {
  const new({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Yolker',
      debugShowCheckedModeBanner: false,
      theme: buildYolkerLightTheme(),
      darkTheme: buildYolkerDarkTheme(),
      home: const YolkerShellScreen(),
    );
  }
}
