import 'package:liquid_glass_easy/liquid_glass_easy.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/widgets/destination_nav_item.dart';

/// Circular liquid-glass settings button paired with the floating nav pill.
class SettingsCircleButton extends StatelessWidget {
  const new({
    required this.glassStyle,
    required this.touch,
    required this.barColor,
    required this.onTap,
    super.key,
  });

  final LiquidGlassStyle glassStyle;
  final LiquidGlassTouch? touch;
  final Color barColor;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      button: true,
      label: 'Settings',
      child: SizedBox(
        height: DestinationNavItem.height,
        width: DestinationNavItem.height,
        child: LiquidGlassLens(
          style: glassStyle,
          touch: touch,
          child: Material(
            color: Colors.transparent,
            child: InkWell(
              customBorder: const CircleBorder(),
              onTap: onTap,
              child: Center(
                child: Column(
                  mainAxisSize: .min,
                  children: [
                    DecoratedBox(
                      decoration: BoxDecoration(
                        color: barColor,
                        borderRadius: const .all(.circular(2)),
                      ),
                      child: const SizedBox(width: 18, height: 2),
                    ),
                    const SizedBox(height: 5),
                    DecoratedBox(
                      decoration: BoxDecoration(
                        color: barColor,
                        borderRadius: const .all(.circular(2)),
                      ),
                      child: const SizedBox(width: 18, height: 2),
                    ),
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
