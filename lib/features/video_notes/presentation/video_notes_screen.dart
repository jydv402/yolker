import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/core/media_file.dart';
import 'package:yolker/features/media/presentation/media_notifier.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/theme/motion_widgets.dart';
import 'package:yolker/widgets/category_strip.dart';
import 'package:yolker/widgets/media_viewer_sheet.dart';

class VideoNotesScreen extends ConsumerStatefulWidget {
  const new({super.key});

  @override
  ConsumerState<VideoNotesScreen> createState() => _VideoNotesScreenState();
}

class _VideoNotesScreenState extends ConsumerState<VideoNotesScreen> {
  int _selectedTab = 0;

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;
    final haptics = HapticTheme.of(context);
    final asyncState = ref.watch(mediaProvider(.videoNotes));
    final all = asyncState.value?.items ?? const <MediaFile>[];
    final weeks = asyncState.value?.weekGroups ?? const <(String, int)>[];

    final tabs = [
      CategoryTab(label: 'All', count: all.length),
      for (final (label, count) in weeks)
        CategoryTab(label: label, count: count),
    ];
    final clampedTab = _selectedTab < tabs.length ? _selectedTab : 0;
    final visible = clampedTab == 0
        ? all
        : all.where((m) => m.groupLabel == tabs[clampedTab].label).toList();

    return Column(
      children: [
        CategoryStrip(
          tabs: tabs,
          selectedIndex: clampedTab,
          onSelect: (index) => setState(() => _selectedTab = index),
        ),
        const SizedBox(height: 8),
        Expanded(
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
              onRefresh: () =>
                  ref.read(mediaProvider(.videoNotes).notifier).refresh(),
              child: GridView.builder(
                padding: const .fromLTRB(16, 4, 16, 108),
                gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
                  crossAxisCount: 3,
                  mainAxisSpacing: 10,
                  crossAxisSpacing: 10,
                ),
                itemCount: visible.length,
                itemBuilder: (_, index) {
                  final item = visible[index];
                  return PressableScale(
                    key: ValueKey(item.uri),
                    onTap: () {
                      fireHaptic(ref, haptics.select);
                      showModalBottomSheet<void>(
                        context: context,
                        isScrollControlled: true,
                        useSafeArea: true,
                        showDragHandle: true,
                        builder: (_) => MediaViewerSheet(media: item),
                      ).ignore();
                    },
                    child: DecoratedBox(
                      decoration: BoxDecoration(
                        color: colorScheme.surfaceContainer,
                        borderRadius: const .all(.circular(24)),
                        border: .all(color: colorScheme.outlineVariant),
                      ),
                      child: Padding(
                        padding: const .all(10),
                        child: Column(
                          mainAxisAlignment: .center,
                          children: [
                            Icon(
                              Icons.play_circle_fill_rounded,
                              size: 36,
                              color: colorScheme.primary,
                            ),
                            const SizedBox(height: 6),
                            Text(
                              item.groupLabel.isEmpty
                                  ? 'Video'
                                  : item.groupLabel,
                              maxLines: 1,
                              overflow: .ellipsis,
                              style: textTheme.labelSmall?.copyWith(
                                color: colorScheme.onSurfaceVariant,
                              ),
                            ),
                          ],
                        ),
                      ),
                    ),
                  );
                },
              ),
            ),
          },
        ),
      ],
    );
  }
}
