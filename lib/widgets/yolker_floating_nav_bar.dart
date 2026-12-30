import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:liquid_glass_easy/liquid_glass_easy.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/core/app_destination.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/theme/ios_glass_style.dart';
import 'package:yolker/theme/motion_tokens.dart';

/// Isolated bottom floating iOS-style liquid-glass navigation bar passed to
/// `Scaffold.floatingActionButton` with `floatingActionButtonLocation:
/// .centerFloat`.
class YolkerFloatingNavBar extends ConsumerStatefulWidget {
  const new({
    required this.current,
    required this.onSelect,
    required this.onOpenSettings,
    super.key,
  });

  final AppDestination current;
  final ValueChanged<AppDestination> onSelect;
  final VoidCallback onOpenSettings;

  @override
  ConsumerState<YolkerFloatingNavBar> createState() =>
      _YolkerFloatingNavBarState();
}

class _YolkerFloatingNavBarState extends ConsumerState<YolkerFloatingNavBar>
    with SingleTickerProviderStateMixin {
  final LayerLink _pillLink = LayerLink();
  late final AnimationController _menuController = AnimationController(
    vsync: this,
    duration: MotionTokens.short,
  );
  late final Animation<double> _menuAnimation = CurvedAnimation(
    parent: _menuController,
    curve: MotionTokens.standard,
  );

  OverlayEntry? _menuEntry;
  double _pillWidth = 0;

  bool get _isMenuOpen => _menuEntry != null;

  @override
  void dispose() {
    _removeOverlay();
    _menuController.dispose();
    super.dispose();
  }

  void _toggleMenu() {
    fireHaptic(ref, HapticTheme.of(context).select);
    if (_isMenuOpen) {
      _closeMenu().ignore();
    } else {
      _openMenu();
    }
  }

  void _openMenu() {
    if (_isMenuOpen || _pillWidth <= 0) return;
    final duration = MotionTokens.resolve(context, MotionTokens.short);
    _menuController.duration = duration;

    final entry = OverlayEntry(
      builder: (_) => _UpwardDestinationMenuOverlay(
        link: _pillLink,
        width: _pillWidth,
        animation: _menuAnimation,
        current: widget.current,
        onDismiss: () => _closeMenu().ignore(),
        onSelect: (dest) {
          _closeMenu().ignore();
          widget.onSelect(dest);
        },
      ),
    );
    _menuEntry = entry;
    Overlay.of(context).insert(entry);
    setState(() {});
    if (duration == .zero) {
      _menuController.value = 1;
    } else {
      _menuController.forward(from: 0).ignore();
    }
  }

  Future<void> _closeMenu() async {
    if (!_isMenuOpen) return;
    final duration = MotionTokens.resolve(context, MotionTokens.shortest);
    _menuController.duration = duration;
    if (duration == .zero) {
      _menuController.value = 0;
    } else {
      await _menuController.reverse();
    }
    if (!mounted) return;
    _removeOverlay();
    setState(() {});
  }

  void _removeOverlay() {
    _menuEntry?.remove();
    _menuEntry?.dispose();
    _menuEntry = null;
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;
    final isDark = Theme.of(context).brightness == .dark;
    final reduceMotion = MediaQuery.disableAnimationsOf(context);
    final chevronDuration = MotionTokens.resolve(context, MotionTokens.short);
    final barGlassStyle = buildIosGlassStyle(isDark: isDark);
    final touchFlex = reduceMotion
        ? null
        : const LiquidGlassTouch.flexing(LiquidGlassFlex());

    return Padding(
      padding: const .symmetric(horizontal: 16),
      // Single shared backdrop read across both the pill and Settings button.
      child: LiquidGlassBatch(
        child: Row(
          children: [
            Expanded(
              child: LayoutBuilder(
                builder: (_, constraints) {
                  _pillWidth = constraints.maxWidth;
                  return CompositedTransformTarget(
                    link: _pillLink,
                    child: Semantics(
                      button: true,
                      expanded: _isMenuOpen,
                      label:
                          'Switch destination, current ${widget.current.label}',
                      child: SizedBox(
                        height: 75,
                        child: LiquidGlassLens(
                          style: barGlassStyle,
                          touch: touchFlex,
                          child: Material(
                            color: Colors.transparent,
                            child: InkWell(
                              customBorder: const StadiumBorder(),
                              onTap: _toggleMenu,
                              child: Padding(
                                padding: const .symmetric(horizontal: 8),
                                child: Row(
                                  children: [
                                    DecoratedBox(
                                      decoration: BoxDecoration(
                                        color: colorScheme.primary,
                                        shape: .circle,
                                      ),
                                      child: SizedBox(
                                        height: 60,
                                        width: 60,
                                        child: Icon(
                                          widget.current.icon,
                                          size: 20,
                                          color: colorScheme.onPrimary,
                                        ),
                                      ),
                                    ),
                                    const SizedBox(width: 14),
                                    Expanded(
                                      child: Text(
                                        widget.current.label,
                                        maxLines: 1,
                                        overflow: .ellipsis,
                                        style: textTheme.titleMedium?.copyWith(
                                          fontWeight: .w500,
                                          color: colorScheme.onSurface,
                                        ),
                                      ),
                                    ),
                                    Padding(
                                      padding: const .only(right: 10),
                                      child: AnimatedRotation(
                                        turns: _isMenuOpen ? 0.5 : 0,
                                        duration: chevronDuration,
                                        curve: MotionTokens.standard,
                                        child: Icon(
                                          Icons.expand_less_rounded,
                                          color: colorScheme.onSurfaceVariant,
                                        ),
                                      ),
                                    ),
                                  ],
                                ),
                              ),
                            ),
                          ),
                        ),
                      ),
                    ),
                  );
                },
              ),
            ),
            const SizedBox(width: 12),
            _SettingsCircleButton(
              glassStyle: barGlassStyle,
              touch: touchFlex,
              barColor: colorScheme.onSurface,
              onTap: () {
                if (_isMenuOpen) _closeMenu().ignore();
                widget.onOpenSettings();
              },
            ),
          ],
        ),
      ),
    );
  }
}

class _UpwardDestinationMenuOverlay extends StatelessWidget {
  const new({
    required this.link,
    required this.width,
    required this.animation,
    required this.current,
    required this.onDismiss,
    required this.onSelect,
  });

  final LayerLink link;
  final double width;
  final Animation<double> animation;
  final AppDestination current;
  final VoidCallback onDismiss;
  final ValueChanged<AppDestination> onSelect;

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;
    final isDark = Theme.of(context).brightness == .dark;

    return Stack(
      children: [
        Positioned.fill(
          child: GestureDetector(behavior: .translucent, onTap: onDismiss),
        ),
        CompositedTransformFollower(
          link: link,
          followerAnchor: .bottomLeft,
          offset: const Offset(0, -10),
          child: ScaleTransition(
            alignment: .bottomCenter,
            scale: Tween<double>(begin: 0.94, end: 1).animate(animation),
            child: AnimatedBuilder(
              animation: animation,
              builder: (_, child) {
                final t = animation.value.clamp(0.0, 1.0);
                // Fade via lens.opacity instead of Opacity widget so backdrop
                // refraction stays live throughout the transition.
                return SizedBox(
                  width: width,
                  child: LiquidGlassLens(
                    opacity: t,
                    style: buildIosGlassStyle(
                      isDark: isDark,
                      isMenu: true,
                      blurOverride: 8 * t,
                    ),
                    child: Opacity(opacity: t, child: child),
                  ),
                );
              },
              child: Material(
                color: Colors.transparent,
                child: Padding(
                  padding: const .symmetric(vertical: 8),
                  child: Column(
                    mainAxisSize: .min,
                    children: [
                      for (final dest in AppDestination.values)
                        InkWell(
                          onTap: () => onSelect(dest),
                          child: Padding(
                            padding: const .symmetric(
                              horizontal: 16,
                              vertical: 13,
                            ),
                            child: Row(
                              children: [
                                Icon(
                                  dest.icon,
                                  size: 20,
                                  color: dest == current
                                      ? colorScheme.primary
                                      : colorScheme.onSurfaceVariant,
                                ),
                                const SizedBox(width: 14),
                                Expanded(
                                  child: Text(
                                    dest.label,
                                    style: textTheme.bodyLarge?.copyWith(
                                      fontWeight: dest == current
                                          ? .w600
                                          : .w400,
                                      color: dest == current
                                          ? colorScheme.onSurface
                                          : colorScheme.onSurfaceVariant,
                                    ),
                                  ),
                                ),
                                if (dest == current)
                                  Icon(
                                    Icons.check_rounded,
                                    size: 18,
                                    color: colorScheme.primary,
                                  ),
                              ],
                            ),
                          ),
                        ),
                    ],
                  ),
                ),
              ),
            ),
          ),
        ),
      ],
    );
  }
}

class _SettingsCircleButton extends StatelessWidget {
  const new({
    required this.glassStyle,
    required this.touch,
    required this.barColor,
    required this.onTap,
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
        height: 75,
        width: 75,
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
