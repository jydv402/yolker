import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/core/media_file.dart';
import 'package:yolker/features/media/presentation/media_notifier.dart';
import 'package:yolker/widgets/floating_category_pills.dart';
import 'package:yolker/widgets/media_thumbnail_tile.dart';
import 'package:yolker/widgets/media_viewer_sheet.dart';

class StatusesScreen extends ConsumerStatefulWidget {
  const new({super.key});

  @override
  ConsumerState<StatusesScreen> createState() => _StatusesScreenState();
}

class _StatusesScreenState extends ConsumerState<StatusesScreen> {
  int _selectedTab = 0;
  bool _sortOldest = false;

  @override
  Widget build(BuildContext context) {
    final asyncState = ref.watch(mediaProvider(.statuses));
    final all = asyncState.value?.items ?? const <MediaFile>[];
    final photosCount = all.where((m) => m.kind == .image).length;
    final videosCount = all.where((m) => m.kind == .video).length;
    final visible =
        switch (_selectedTab) {
          2 => all.where((m) => m.kind == .image).toList(),
          3 => all.where((m) => m.kind == .video).toList(),
          _ => [...all],
        }..sort(
          (a, b) => _sortOldest
              ? a.lastModifiedMs.compareTo(b.lastModifiedMs)
              : b.lastModifiedMs.compareTo(a.lastModifiedMs),
        );

    final topInset = FloatingCategoryShell.topInsetOf(context);

    return FloatingCategoryShell(
      tabs: [
        CategoryTab(label: 'Newest', count: all.length),
        CategoryTab(label: 'Oldest', count: all.length),
        CategoryTab(label: 'Photos', count: photosCount),
        CategoryTab(label: 'Videos', count: videosCount),
      ],
      selectedIndex: _selectedTab,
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
          child: Text('No statuses found.'),
        ),
        AsyncData() => RefreshIndicator(
          edgeOffset: topInset,
          onRefresh: () =>
              ref.read(mediaProvider(.statuses).notifier).refresh(),
          child: GridView.builder(
            padding: EdgeInsetsDirectional.fromSTEB(16, topInset, 16, 108),
            gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
              crossAxisCount: 3,
              mainAxisSpacing: 10,
              crossAxisSpacing: 10,
            ),
            itemCount: visible.length,
            itemBuilder: (_, index) {
              final item = visible[index];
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
      },
    );
  }
}
