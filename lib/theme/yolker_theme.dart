import 'package:material_ui/material_ui.dart';
import 'package:yolker/theme/haptic_theme.dart';

const Color yolkerYellow = Color(0xFFFFD54F);
const Color yolkerInk = Color(0xFF1A1400);

ThemeData buildYolkerDarkTheme() {
  const colorScheme = ColorScheme(
    brightness: .dark,
    primary: yolkerYellow,
    onPrimary: yolkerInk,
    primaryContainer: Color(0xFF2B230B),
    onPrimaryContainer: Color(0xFFFFE082),
    secondary: Color(0xFFFFB74D),
    onSecondary: yolkerInk,
    secondaryContainer: Color(0xFF261E0D),
    onSecondaryContainer: Color(0xFFFFE0B2),
    error: Color(0xFFFFB4AB),
    onError: Color(0xFF690005),
    errorContainer: Color(0xFF3E1010),
    onErrorContainer: Color(0xFFFFDAD6),
    surface: Color(0xFF000000),
    onSurface: Color(0xFFFFFFFF),
    surfaceContainerLowest: Color(0xFF000000),
    surfaceContainerLow: Color(0xFF0C0C0C),
    surfaceContainer: Color(0xFF141414),
    surfaceContainerHigh: Color(0xFF1E1E1E),
    surfaceContainerHighest: Color(0xFF282828),
    onSurfaceVariant: Color(0xFF9A9A9A),
    outline: Color(0xFF333333),
    outlineVariant: Color(0xFF222222),
  );

  return ThemeData(
    useMaterial3: true,
    brightness: .dark,
    colorScheme: colorScheme,
    scaffoldBackgroundColor: const Color(0xFF000000),
    canvasColor: const Color(0xFF000000),
    dividerColor: const Color(0xFF1F1F1F),
    extensions: const [HapticTheme.yolkerDefault],
  );
}

ThemeData buildYolkerLightTheme() {
  const colorScheme = ColorScheme(
    brightness: .light,
    primary: yolkerYellow,
    onPrimary: yolkerInk,
    primaryContainer: Color(0xFFFFF3C4),
    onPrimaryContainer: Color(0xFF261C00),
    secondary: Color(0xFFF5A623),
    onSecondary: yolkerInk,
    secondaryContainer: Color(0xFFFFEFC7),
    onSecondaryContainer: Color(0xFF2B1D00),
    error: Color(0xFFBA1A1A),
    onError: Color(0xFFFFFFFF),
    errorContainer: Color(0xFFFFDAD6),
    onErrorContainer: Color(0xFF410002),
    surface: Color(0xFFFFFFFF),
    onSurface: Color(0xFF000000),
    surfaceContainerLowest: Color(0xFFFFFFFF),
    surfaceContainerLow: Color(0xFFF7F7F7),
    surfaceContainer: Color(0xFFF0F0F0),
    surfaceContainerHigh: Color(0xFFE7E7E7),
    surfaceContainerHighest: Color(0xFFDCDCDC),
    onSurfaceVariant: Color(0xFF666666),
    outline: Color(0xFFD0D0D0),
    outlineVariant: Color(0xFFE6E6E6),
  );

  return ThemeData(
    useMaterial3: true,
    brightness: .light,
    colorScheme: colorScheme,
    scaffoldBackgroundColor: const Color(0xFFFFFFFF),
    canvasColor: const Color(0xFFFFFFFF),
    dividerColor: const Color(0xFFECECEC),
    extensions: const [HapticTheme.yolkerDefault],
  );
}
