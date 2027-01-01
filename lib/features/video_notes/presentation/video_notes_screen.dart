import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/core/date_grouping.dart';
import 'package:yolker/core/media_file.dart';
import 'package:yolker/features/media/presentation/media_notifier.dart';
import 'package:yolker/widgets/floating_category_pills.dart';
import 'package:yolker/widgets/media_thumbnail_tile.dart';
import 'package:yolker/widgets/media_viewer_sheet.dart';

class VideoNotesScreen extends ConsumerStatefulWidget {
  const new({super.key});

  @override
  ConsumerState<VideoNotesScreen> createState() => _VideoNotesScreenState();
}

class _VideoNotesScreenState extends ConsumerState<VideoNotesScreen> {
  int _selectedTab = 0;
  bool _sortOldest = false;

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;
    final asyncState = ref.watch(mediaProvider(.videoNotes));
    final all = asyncState.value?.items ?? const <MediaFile>[];
    final months =
        asyncState.value?.monthGroups ?? const <(int, String, int)>[];

    final tabs = [
      CategoryTab(label: 'Newest', count: all.length),
      CategoryTab(label: 'Oldest', count: all.length),
      for (final (_, label, count) in months)
        CategoryTab(label: label, count: count),
    ];
    final clampedTab = _selectedTab < tabs.length ? _selectedTab : 0;
    final visible =
        (clampedTab < 2
              ? [...all]
              : all
                    .where(
                      (m) =>
                          monthKeyFromMs(m.lastModifiedMs) ==
                          months[clampedTab - 2].$1,
                    )
                    .toList())
          ..sort(
            (a, b) => _sortOldest
                ? a.lastModifiedMs.compareTo(b.lastModifiedMs)
                : b.lastModifiedMs.compareTo(a.lastModifiedMs),
          );
    final dayGroups = groupMediaByDay(visible);
    final topInset = FloatingCategoryShell.topInsetOf(context);

    return FloatingCategoryShell(
      tabs: tabs,
      selectedIndex: clampedTab,
      onSelect: (index) => setState(() {
        _selectedTab = index;
        if (index == 0) _sortOldest = false;
        if (index == 1) _sortOldest = true;
      }),
      child: switch (asyncState) {
        AsyncLoading() => const Center(child: CircularProgressIndicator()),
        AsyncError(:final error) => Center(
          child: Text('Failed to load: $error'),
        ),
        AsyncData(:final value) when !value.hasFolderAccess => const Center(
          child: Padding(
            padding: .all(32),
            child: Text(
              'Connect your WhatsApp Media folder in Settings.',
              textAlign: .center,
            ),
          ),
        ),
        AsyncData() when visible.isEmpty => const Center(
          child: Text('No video notes found.'),
        ),
        AsyncData() => RefreshIndicator(
          edgeOffset: topInset,
          onRefresh: () =>
              ref.read(mediaProvider(.videoNotes).notifier).refresh(),
          child: CustomScrollView(
            slivers: [
              SliverPadding(padding: EdgeInsets.only(top: topInset)),
              for (final (label, items) in dayGroups) ...[
                SliverToBoxAdapter(
                  child: Padding(
                    padding: const EdgeInsetsDirectional.fromSTEB(
                      20,
                      10,
                      20,
                      8,
                    ),
                    child: Text(
                      label,
                      style: textTheme.labelLarge?.copyWith(
                        fontWeight: .w600,
                        color: colorScheme.onSurfaceVariant,
                      ),
                    ),
                  ),
                ),
                SliverPadding(
                  padding: const EdgeInsetsDirectional.symmetric(
                    horizontal: 16,
                  ),
                  sliver: SliverGrid.builder(
                    gridDelegate:
                        const SliverGridDelegateWithFixedCrossAxisCount(
                          crossAxisCount: 3,
                          mainAxisSpacing: 10,
                          crossAxisSpacing: 10,
                        ),
                    itemCount: items.length,
                    itemBuilder: (_, index) {
                      final item = items[index];
                      return MediaThumbnailTile(
                        key: ValueKey(item.uri),
                        media: item,
                        onTap: () => showModalBottomSheet<void>(
                          context: context,
                          isScrollControlled: true,
                          useSafeArea: true,
                          showDragHandle: true,
                          builder: (_) => MediaViewerSheet(media: item),
                        ).ignore(),
                      );
                    },
                  ),
                ),
              ],
              const SliverPadding(padding: EdgeInsets.only(bottom: 108)),
            ],
          ),
        ),
      },
    );
  }
}
