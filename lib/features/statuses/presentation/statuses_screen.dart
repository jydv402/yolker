import 'dart:io';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/core/media_file.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/features/media/presentation/media_notifier.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/theme/motion_widgets.dart';
import 'package:yolker/widgets/category_strip.dart';
import 'package:yolker/widgets/media_viewer_sheet.dart';

class StatusesScreen extends ConsumerStatefulWidget {
  const new({super.key});

  @override
  ConsumerState<StatusesScreen> createState() => _StatusesScreenState();
}

class _StatusesScreenState extends ConsumerState<StatusesScreen> {
  int _selectedTab = 0;

  @override
  Widget build(BuildContext context) {
    final asyncState = ref.watch(mediaProvider(.statuses));
    final all = asyncState.value?.items ?? const <MediaFile>[];
    final photosCount = all.where((m) => m.kind == .image).length;
    final videosCount = all.where((m) => m.kind == .video).length;
    final visible = switch (_selectedTab) {
      1 => all.where((m) => m.kind == .image).toList(),
      2 => all.where((m) => m.kind == .video).toList(),
      _ => all,
    };

    return Column(
      children: [
        CategoryStrip(
          tabs: [
            CategoryTab(label: 'All', count: all.length),
            CategoryTab(label: 'Photos', count: photosCount),
            CategoryTab(label: 'Videos', count: videosCount),
          ],
          selectedIndex: _selectedTab,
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
              child: Text('No statuses found.'),
            ),
            AsyncData() => RefreshIndicator(
              onRefresh: () =>
                  ref.read(mediaProvider(.statuses).notifier).refresh(),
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
                  return _StatusTile(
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
        ),
      ],
    );
  }
}

class _StatusTile extends ConsumerStatefulWidget {
  const new({required this.media, required this.onTap, super.key});

  final MediaFile media;
  final VoidCallback onTap;

  @override
  ConsumerState<_StatusTile> createState() => _StatusTileState();
}

class _StatusTileState extends ConsumerState<_StatusTile> {
  String? _filePath;

  @override
  void initState() {
    super.initState();
    if (widget.media.kind == .image) {
      ref
          .read(nativeGatewayProvider)
          .stageMedia(widget.media.uri, widget.media.extension)
          .then((result) {
            if (!mounted) return;
            if (result case Ok(:final value)) {
              setState(() => _filePath = value);
            }
          })
          .ignore();
    }
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final haptics = HapticTheme.of(context);
    final path = _filePath;

    return PressableScale(
      onTap: () {
        fireHaptic(ref, haptics.select);
        widget.onTap();
      },
      child: DecoratedBox(
        decoration: BoxDecoration(
          color: colorScheme.surfaceContainer,
          borderRadius: const .all(.circular(24)),
          border: .all(color: colorScheme.outlineVariant),
        ),
        child: ClipRRect(
          borderRadius: const .all(.circular(24)),
          child: widget.media.kind == .video
              ? Center(
                  child: Icon(
                    Icons.play_circle_fill_rounded,
                    size: 40,
                    color: colorScheme.primary,
                  ),
                )
              : path != null
              ? Image.file(
                  File(path),
                  fit: .cover,
                  cacheWidth: 260,
                  errorBuilder: (_, _, _) =>
                      const Icon(Icons.broken_image_rounded),
                )
              : const SizedBox.shrink(),
        ),
      ),
    );
  }
}
