import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:liquid_glass_easy/liquid_glass_easy.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/core/app_destination.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/theme/ios_glass_style.dart';
import 'package:yolker/theme/motion_tokens.dart';
import 'package:yolker/widgets/destination_nav_item.dart';
import 'package:yolker/widgets/settings_circle_button.dart';
import 'package:yolker/widgets/upward_destination_menu_overlay.dart';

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
    duration: MotionTokens.long,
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
    final duration = MotionTokens.resolve(context, MotionTokens.long);
    final reduceMotion = MediaQuery.disableAnimationsOf(context);
    final touchFlex = reduceMotion
        ? null
        : const LiquidGlassTouch.flexing(LiquidGlassFlex());
    _menuController.duration = duration;

    final entry = OverlayEntry(
      builder: (_) => UpwardDestinationMenuOverlay(
        link: _pillLink,
        width: _pillWidth,
        animation: _menuController,
        current: widget.current,
        touch: touchFlex,
        onDismiss: () => _closeMenu().ignore(),
        onSelect: (dest) {
          _closeMenu().ignore();
          if (dest != widget.current) widget.onSelect(dest);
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
    final duration = MotionTokens.resolve(context, MotionTokens.medium);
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
                      child: Visibility(
                        visible: !_isMenuOpen,
                        maintainSize: true,
                        maintainAnimation: true,
                        maintainState: true,
                        child: SizedBox(
                          height: DestinationNavItem.height,
                          child: LiquidGlassLens(
                            style: barGlassStyle,
                            touch: touchFlex,
                            child: Material(
                              color: Colors.transparent,
                              child: DestinationNavItem(
                                destination: widget.current,
                                circleColor: colorScheme.primary,
                                iconColor: colorScheme.onPrimary,
                                labelColor: colorScheme.onSurface,
                                trailing: AnimatedRotation(
                                  turns: _isMenuOpen ? 0.5 : 0,
                                  duration: chevronDuration,
                                  curve: MotionTokens.standard,
                                  child: Icon(
                                    Icons.expand_less_rounded,
                                    color: colorScheme.onSurfaceVariant,
                                  ),
                                ),
                                onTap: _toggleMenu,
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
            SettingsCircleButton(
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
