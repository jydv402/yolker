import 'package:material_ui/material_ui.dart';

abstract final class MotionTokens {
  static const Duration shortest = Duration(milliseconds: 80);
  static const Duration short = Duration(milliseconds: 140);
  static const Duration reject = Duration(milliseconds: 180);
  static const Duration medium = Duration(milliseconds: 200);
  static const Duration long = Duration(milliseconds: 320);

  static const Curve standard = Curves.easeOutCubic;
  static const Curve emphasized = Curves.easeOutBack;

  static Duration resolve(BuildContext context, Duration duration) =>
      MediaQuery.disableAnimationsOf(context) ? .zero : duration;
}
