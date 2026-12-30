import 'package:liquid_glass_easy/liquid_glass_easy.dart';
import 'package:material_ui/material_ui.dart';

/// Shared iOS 26–style Liquid Glass material configuration used by floating
/// navigation chrome and category pills.
LiquidGlassStyle buildIosGlassStyle({
  required bool isDark,
  bool isMenu = false,
  bool isSelected = false,
  double? blurOverride,
}) {
  final tint = switch ((isDark, isMenu, isSelected)) {
    (true, false, true) => const Color(0x38FFD54F),
    (false, false, true) => const Color(0x52FFD54F),
    (true, false, false) => const Color(0x2E181818),
    (true, true, _) => const Color(0x52141414),
    (false, false, false) => const Color(0x42FFFFFF),
    (false, true, _) => const Color(0x78FFFFFF),
  };

  final specularColor = switch ((isDark, isSelected)) {
    (true, true) => const Color(0xAAFFE082),
    (false, true) => const Color(0xCCFFE082),
    (true, false) => const Color(0x88FFFFFF),
    (false, false) => const Color(0xBBFFFFFF),
  };

  return LiquidGlassStyle(
    shape: const .roundedRectangle(),
    specular: .specular(
      thickness: isMenu ? 1.6 : 1.8,
      sharpness: 0.72,
      spread: 0.85,
      intensity: isDark ? 1.15 : 1.0,
      oppositeIntensity: 0.75,
      color: specularColor,
    ),
    glow: .glow(
      thickness: 8,
      spread: 0.55,
      intensity: isDark ? 0.35 : 0.25,
      oppositeIntensity: 0.65,
    ),
    color: tint,
    blur: blurOverride ?? (isMenu ? 8 : 4),
    saturation: 1.35,
    refractionIndex: isMenu ? 1.14 : 1.18,
    refractionWidth: isMenu ? 20 : 22,
    magnification: isMenu ? 1.01 : 1.03,
    dispersion: 2.2,
    shadow: LiquidGlassShadow(
      blur: isDark ? 14 : 18,
      opacity: isDark ? 0.38 : 0.14,
      insideGlass: false,
    ),
  );
}
