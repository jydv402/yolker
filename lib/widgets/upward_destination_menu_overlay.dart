import 'package:liquid_glass_easy/liquid_glass_easy.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/core/app_destination.dart';
import 'package:yolker/theme/ios_glass_style.dart';
import 'package:yolker/theme/motion_tokens.dart';
import 'package:yolker/widgets/destination_nav_item.dart';

/// Separate floating liquid-glass destination pills that fan upward from the
/// collapsed navigation pill in fixed [AppDestination.values] order.
class UpwardDestinationMenuOverlay extends StatelessWidget {
  const new({
    required this.link,
    required this.width,
    required this.animation,
    required this.current,
    required this.touch,
    required this.onDismiss,
    required this.onSelect,
    super.key,
  });

  static const double _itemGap = 8;

  final LayerLink link;
  final double width;
  final Animation<double> animation;
  final AppDestination current;
  final LiquidGlassTouch? touch;
  final VoidCallback onDismiss;
  final ValueChanged<AppDestination> onSelect;

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final isDark = Theme.of(context).brightness == .dark;
    const destinations = AppDestination.values;
    final count = destinations.length;
    const stepHeight = DestinationNavItem.height + _itemGap;
    final totalHeight =
        count * DestinationNavItem.height + (count - 1) * _itemGap;

    final activeGlassStyle = buildIosGlassStyle(
      isDark: isDark,
      isSelected: true,
    );

    // Prebuild immutable item content once so each animation tick only updates
    // transform and lens opacity.
    final itemContents = [
      for (final dest in destinations)
        Material(
          color: Colors.transparent,
          child: DestinationNavItem(
            destination: dest,
            circleColor: dest == current ? colorScheme.primary : Colors.black,
            iconColor: dest == current
                ? colorScheme.onPrimary
                : colorScheme.primary,
            labelColor: dest == current
                ? colorScheme.onSurface
                : colorScheme.onSurfaceVariant,
            labelWeight: dest == current ? .w600 : .w500,
            trailing: dest == current
                ? Icon(
                    Icons.check_rounded,
                    size: 18,
                    color: colorScheme.primary,
                  )
                : null,
            onTap: () => onSelect(dest),
          ),
        ),
    ];

    // Paint the active pill last so it glides cleanly on top of emerging items.
    final paintOrder = [
      for (var i = 0; i < count; i++)
        if (destinations[i] != current) i,
      for (var i = 0; i < count; i++)
        if (destinations[i] == current) i,
    ];

    return Stack(
      children: [
        Positioned.fill(
          child: GestureDetector(behavior: .translucent, onTap: onDismiss),
        ),
        CompositedTransformFollower(
          link: link,
          targetAnchor: .bottomLeft,
          followerAnchor: .bottomLeft,
          child: SizedBox(
            width: width,
            height: totalHeight,
            // Single shared backdrop read across all 5 separated glass pills.
            child: LiquidGlassBatch(
              child: AnimatedBuilder(
                animation: animation,
                builder: (_, _) {
                  final raw = animation.value.clamp(0.0, 1.0);
                  return Stack(
                    clipBehavior: .none,
                    children: [
                      for (final i in paintOrder)
                        _AnimatedDestinationPill(
                          index: i,
                          count: count,
                          stepHeight: stepHeight,
                          rawProgress: raw,
                          isSelected: destinations[i] == current,
                          isDark: isDark,
                          activeGlassStyle: activeGlassStyle,
                          touch: touch,
                          child: itemContents[i],
                        ),
                    ],
                  );
                },
              ),
            ),
          ),
        ),
      ],
    );
  }
}

class _AnimatedDestinationPill extends StatelessWidget {
  const new({
    required this.index,
    required this.count,
    required this.stepHeight,
    required this.rawProgress,
    required this.isSelected,
    required this.isDark,
    required this.activeGlassStyle,
    required this.touch,
    required this.child,
  });

  static const double _staggerStep = 0.06;

  final int index;
  final int count;
  final double stepHeight;
  final double rawProgress;
  final bool isSelected;
  final bool isDark;
  final LiquidGlassStyle activeGlassStyle;
  final LiquidGlassTouch? touch;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    final fromBottom = count - 1 - index;
    final start = (fromBottom * _staggerStep).clamp(0.0, 0.3);
    final end = (start + 0.72).clamp(0.0, 1.0);
    final local = ((rawProgress - start) / (end - start)).clamp(0.0, 1.0);
    final curved = MotionTokens.emphasized.transform(local);
    final dy = -fromBottom * stepHeight * curved;
    final opacity = isSelected ? 1.0 : local;
    final scale = isSelected ? 1.0 : 0.94 + 0.06 * curved;

    return Positioned(
      left: 0,
      right: 0,
      bottom: 0,
      height: DestinationNavItem.height,
      child: Transform.translate(
        offset: Offset(0, dy),
        child: Transform.scale(
          scale: scale,
          alignment: .bottomCenter,
          child: LiquidGlassLens(
            opacity: opacity,
            touch: touch,
            style: isSelected
                ? activeGlassStyle
                : buildIosGlassStyle(
                    isDark: isDark,
                    isMenu: true,
                    blurOverride: 8 * opacity,
                  ),
            child: Opacity(opacity: opacity, child: child),
          ),
        ),
      ),
    );
  }
}
