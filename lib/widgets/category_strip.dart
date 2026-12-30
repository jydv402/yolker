import 'package:material_ui/material_ui.dart';

@immutable
class CategoryTab {
  const new({required this.label, required this.count});

  final String label;
  final int count;
}

/// Reference-inspired horizontal category bar with superscript counts.
class CategoryStrip extends StatelessWidget {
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
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;

    return SizedBox(
      height: 44,
      child: ListView.separated(
        scrollDirection: .horizontal,
        padding: const .symmetric(horizontal: 20),
        itemCount: tabs.length,
        separatorBuilder: (_, _) => const SizedBox(width: 24),
        itemBuilder: (_, index) {
          final tab = tabs[index];
          final isSelected = index == selectedIndex;
          final labelColor = isSelected
              ? colorScheme.onSurface
              : colorScheme.onSurfaceVariant;
          final countColor = isSelected
              ? colorScheme.primary
              : colorScheme.onSurfaceVariant.withValues(alpha: 0.7);

          return GestureDetector(
            behavior: .opaque,
            onTap: () => onSelect(index),
            child: Center(
              child: Row(
                crossAxisAlignment: .start,
                mainAxisSize: .min,
                children: [
                  Text(
                    tab.label,
                    style: textTheme.titleLarge?.copyWith(
                      fontWeight: isSelected ? .w600 : .w400,
                      color: labelColor,
                      letterSpacing: -0.3,
                    ),
                  ),
                  const SizedBox(width: 3),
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
          );
        },
      ),
    );
  }
}
