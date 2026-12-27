import 'package:material_ui/material_ui.dart';

import 'package:yolker/theme/haptic_theme.dart';

const Color yolkerSeedColor = Color(0xFFFFD54F);

ThemeData buildYolkerTheme() => ThemeData(
  useMaterial3: true,
  colorScheme: .fromSeed(seedColor: yolkerSeedColor, brightness: .dark),
  extensions: const [HapticTheme.yolkerDefault],
);
