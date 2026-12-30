import 'package:material_ui/material_ui.dart';
import 'package:yolker/widgets/category_strip.dart';

class PacksScreen extends StatelessWidget {
  const new({super.key});

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;
    final isDark = Theme.of(context).brightness == .dark;

    final cards = isDark
        ? const [
            (
              'Favorites',
              '0 stickers',
              [Color(0xFF3E300E), Color(0xFF1F1807)],
              Icons.favorite_rounded,
            ),
            (
              'Recents',
              '0 stickers',
              [Color(0xFF2B2418), Color(0xFF14110C)],
              Icons.history_rounded,
            ),
          ]
        : const [
            (
              'Favorites',
              '0 stickers',
              [Color(0xFFFFE082), Color(0xFFFFF8E1)],
              Icons.favorite_rounded,
            ),
            (
              'Recents',
              '0 stickers',
              [Color(0xFFFFECB3), Color(0xFFF5F1E6)],
              Icons.history_rounded,
            ),
          ];

    return Column(
      children: [
        CategoryStrip(
          tabs: const [CategoryTab(label: 'All', count: 0)],
          selectedIndex: 0,
          onSelect: (_) {},
        ),
        const SizedBox(height: 8),
        Expanded(
          child: GridView.builder(
            padding: const .fromLTRB(16, 4, 16, 108),
            gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
              crossAxisCount: 2,
              mainAxisSpacing: 12,
              crossAxisSpacing: 12,
              childAspectRatio: 0.82,
            ),
            itemCount: cards.length,
            itemBuilder: (_, index) {
              final (title, subtitle, colors, icon) = cards[index];
              return DecoratedBox(
                decoration: BoxDecoration(
                  gradient: LinearGradient(
                    begin: .topLeft,
                    end: .bottomRight,
                    colors: colors,
                  ),
                  borderRadius: const .all(.circular(28)),
                  border: .all(color: colorScheme.outlineVariant),
                ),
                child: Padding(
                  padding: const .all(20),
                  child: Column(
                    mainAxisAlignment: .spaceBetween,
                    children: [
                      Column(
                        children: [
                          Text(
                            title,
                            style: textTheme.titleMedium?.copyWith(
                              fontWeight: .w600,
                            ),
                          ),
                          const SizedBox(height: 2),
                          Text(
                            subtitle,
                            style: textTheme.bodySmall?.copyWith(
                              color: colorScheme.onSurfaceVariant,
                            ),
                          ),
                        ],
                      ),
                      Icon(icon, size: 52, color: colorScheme.primary),
                      Text(
                        'Coming with Drift',
                        style: textTheme.labelSmall?.copyWith(
                          color: colorScheme.onSurfaceVariant,
                        ),
                      ),
                    ],
                  ),
                ),
              );
            },
          ),
        ),
      ],
    );
  }
}
