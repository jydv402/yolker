import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:liquid_glass_easy/liquid_glass_easy.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/theme/ios_glass_style.dart';

@immutable
class CategoryTab {
  const new({required this.label, required this.count});

  final String label;
  final int count;
}

/// Wraps a scrollable [child] with a subtle [LiquidGlassScrollEdge] fade and
/// large floating iOS liquid-glass category pills pinned below the status bar.
class FloatingCategoryShell extends StatelessWidget {
  const new({
    required this.tabs,
    required this.selectedIndex,
    required this.onSelect,
    required this.child,
    super.key,
  });

  static const double _pillTopGap = 16;
  static const double _pillHeight = 56;
  static const double _contentGap = 16;

  /// Top scroll padding so content starts cleanly beneath the status bar and
  /// [FloatingCategoryPills], and scrolls under them.
  static double topInsetOf(BuildContext context) =>
      MediaQuery.paddingOf(context).top +
      _pillTopGap +
      _pillHeight +
      _contentGap;

  final List<CategoryTab> tabs;
  final int selectedIndex;
  final ValueChanged<int> onSelect;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == .dark;
    final statusBarTop = MediaQuery.paddingOf(context).top;
    final topInset = statusBarTop + _pillTopGap + _pillHeight + _contentGap;

    return Stack(
      children: [
        Positioned.fill(child: child),
        Positioned(
          top: 0,
          left: 0,
          right: 0,
          height: topInset,
          child: LiquidGlassScrollEdge(
            edge: .top,
            color: isDark ? const Color(0xBB000000) : const Color(0xCCFFFFFF),
          ),
        ),
        Positioned(
          top: statusBarTop + _pillTopGap,
          left: 0,
          right: 0,
          child: FloatingCategoryPills(
            tabs: tabs,
            selectedIndex: selectedIndex,
            onSelect: onSelect,
          ),
        ),
      ],
    );
  }
}

/// Isolated row of large (56 dp) floating iOS liquid-glass category pills
/// sharing a single backdrop read via [LiquidGlassBatch].
class FloatingCategoryPills extends ConsumerWidget {
  const new({
    required this.tabs,
    required this.selectedIndex,
    required this.onSelect,
    super.key,
  });

  final List<CategoryTab> tabs;
  final int selectedIndex;
  final ValueChanged<int> onSelect;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final isDark = Theme.of(context).brightness == .dark;
    final reduceMotion = MediaQuery.disableAnimationsOf(context);
    final touchFlex = reduceMotion
        ? null
        : const LiquidGlassTouch.flexing(LiquidGlassFlex());
    final selectedStyle = buildIosGlassStyle(isDark: isDark, isSelected: true);
    final unselectedStyle = buildIosGlassStyle(isDark: isDark);

    return SizedBox(
      height: FloatingCategoryShell._pillHeight,
      child: ScrollConfiguration(
        // Disable Android stretch overscroll so Impeller glass lenses never
        // isolate into a black layer at horizontal scroll edges.
        behavior: const MaterialScrollBehavior().copyWith(overscroll: false),
        child: LiquidGlassBatch(
          child: ListView.separated(
            scrollDirection: .horizontal,
            padding: const .symmetric(horizontal: 16),
            itemCount: tabs.length,
            separatorBuilder: (_, _) => const SizedBox(width: 10),
            itemBuilder: (_, index) {
              final tab = tabs[index];
              final isSelected = index == selectedIndex;
              return _CategoryGlassPill(
                tab: tab,
                isSelected: isSelected,
                style: isSelected ? selectedStyle : unselectedStyle,
                touch: touchFlex,
                onTap: () {
                  fireHaptic(ref, HapticTheme.of(context).select);
                  onSelect(index);
                },
              );
            },
          ),
        ),
      ),
    );
  }
}

class _CategoryGlassPill extends StatelessWidget {
  const new({
    required this.tab,
    required this.isSelected,
    required this.style,
    required this.touch,
    required this.onTap,
  });

  final CategoryTab tab;
  final bool isSelected;
  final LiquidGlassStyle style;
  final LiquidGlassTouch? touch;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;
    final labelColor = isSelected
        ? colorScheme.onSurface
        : colorScheme.onSurfaceVariant;
    final countColor = isSelected
        ? colorScheme.primary
        : colorScheme.onSurfaceVariant.withValues(alpha: 0.75);

    return Semantics(
      button: true,
      selected: isSelected,
      label: '${tab.label}, ${tab.count}',
      child: SizedBox(
        height: 56,
        child: LiquidGlassLens(
          style: style,
          touch: touch,
          child: Material(
            color: Colors.transparent,
            child: InkWell(
              customBorder: const StadiumBorder(),
              onTap: onTap,
              child: Padding(
                padding: const .symmetric(horizontal: 24),
                child: Center(
                  child: Row(
                    crossAxisAlignment: .start,
                    mainAxisSize: .min,
                    children: [
                      Text(
                        tab.label,
                        style: textTheme.titleMedium?.copyWith(
                          fontWeight: isSelected ? .w600 : .w400,
                          color: labelColor,
                          letterSpacing: -0.2,
                        ),
                      ),
                      const SizedBox(width: 4),
                      Text(
                        '${tab.count}',
                        style: textTheme.labelSmall?.copyWith(
                          color: countColor,
                          fontWeight: .w600,
                          fontFeatures: const [.tabularFigures()],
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
  }
}
