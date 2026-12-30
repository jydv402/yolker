import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/core/sticker.dart';
import 'package:yolker/features/stickers/presentation/stickers_notifier.dart';
import 'package:yolker/features/stickers/presentation/widgets/sticker_preview_sheet.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/theme/motion_widgets.dart';
import 'package:yolker/widgets/category_strip.dart';
import 'package:yolker/widgets/sticker_tile.dart';

class StickersScreen extends ConsumerStatefulWidget {
  const new({super.key});

  @override
  ConsumerState<StickersScreen> createState() => _StickersScreenState();
}

class _StickersScreenState extends ConsumerState<StickersScreen> {
  int _selectedTab = 0;

  void _openPreview(Sticker sticker) {
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      showDragHandle: true,
      builder: (_) => StickerPreviewSheet(sticker: sticker),
    ).ignore();
  }

  Future<void> _pickFolder() async {
    final haptics = HapticTheme.of(context);
    fireHaptic(ref, haptics.commit);
    final ok = await ref.read(stickersProvider.notifier).pickFolder();
    if (!mounted) return;
    if (ok) {
      fireHaptic(ref, haptics.success);
    } else if (ref.read(stickersProvider).value?.errorMessage != null) {
      fireHaptic(ref, haptics.reject);
    }
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final asyncState = ref.watch(stickersProvider);
    final stickersCount = asyncState.value?.stickers.length ?? 0;
    final errorMessage = asyncState.value?.errorMessage;
    final rejectCount = asyncState.value?.rejectCount ?? 0;

    return Column(
      children: [
        CategoryStrip(
          tabs: [CategoryTab(label: 'All', count: stickersCount)],
          selectedIndex: _selectedTab,
          onSelect: (index) => setState(() => _selectedTab = index),
        ),
        const SizedBox(height: 8),
        if (errorMessage != null)
          Padding(
            padding: const .fromLTRB(16, 0, 16, 8),
            child: RejectShake(
              triggerCount: rejectCount,
              child: DecoratedBox(
                decoration: BoxDecoration(
                  color: colorScheme.errorContainer,
                  borderRadius: const .all(.circular(16)),
                ),
                child: Padding(
                  padding: const .symmetric(horizontal: 14, vertical: 10),
                  child: SizedBox(
                    width: .infinity,
                    child: Text(
                      errorMessage,
                      style: TextStyle(color: colorScheme.onErrorContainer),
                    ),
                  ),
                ),
              ),
            ),
          ),
        Expanded(
          child: switch (asyncState) {
            AsyncLoading() => const Center(child: CircularProgressIndicator()),
            AsyncError(:final error) => Center(
              child: Text('Failed to load: $error'),
            ),
            AsyncData(:final value) when !value.hasFolderAccess => Center(
              child: Padding(
                padding: const .all(32),
                child: Column(
                  mainAxisSize: .min,
                  children: [
                    Icon(
                      Icons.folder_open_rounded,
                      size: 48,
                      color: colorScheme.primary,
                    ),
                    const SizedBox(height: 16),
                    const Text(
                      'Connect your WhatsApp Media folder to browse stickers.',
                      textAlign: .center,
                    ),
                    const SizedBox(height: 20),
                    FilledButton(
                      onPressed: _pickFolder,
                      style: FilledButton.styleFrom(
                        minimumSize: const Size(200, 52),
                        shape: const StadiumBorder(),
                      ),
                      child: const Text('Pick Media folder'),
                    ),
                  ],
                ),
              ),
            ),
            AsyncData(:final value) when value.stickers.isEmpty => const Center(
              child: Text('No .webp stickers found.'),
            ),
            AsyncData(:final value) => RefreshIndicator(
              onRefresh: () => ref.read(stickersProvider.notifier).refresh(),
              child: GridView.builder(
                padding: const .fromLTRB(16, 4, 16, 108),
                gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
                  crossAxisCount: 3,
                  mainAxisSpacing: 10,
                  crossAxisSpacing: 10,
                ),
                itemCount: value.stickers.length,
                itemBuilder: (_, index) {
                  final sticker = value.stickers[index];
                  return StickerTile(
                    key: ValueKey(sticker.uri),
                    sticker: sticker,
                    borderRadius: 24,
                    cacheWidth: 260,
                    onTap: () => _openPreview(sticker),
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
