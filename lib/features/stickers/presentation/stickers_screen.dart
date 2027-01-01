import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/core/sticker.dart';
import 'package:yolker/features/stickers/presentation/stickers_notifier.dart';
import 'package:yolker/features/stickers/presentation/widgets/sticker_preview_sheet.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/theme/motion_widgets.dart';
import 'package:yolker/widgets/floating_category_pills.dart';
import 'package:yolker/widgets/pack_picker_sheet.dart';
import 'package:yolker/widgets/sticker_tile.dart';

class StickersScreen extends ConsumerStatefulWidget {
  const new({super.key});

  @override
  ConsumerState<StickersScreen> createState() => _StickersScreenState();
}

class _StickersScreenState extends ConsumerState<StickersScreen> {
  int _selectedTab = 0;
  bool _sortOldest = false;
  Set<String> _selectedKeys = const {};

  bool get _isSelecting => _selectedKeys.isNotEmpty;

  void _openPreview(Sticker sticker) {
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      showDragHandle: true,
      builder: (_) => StickerPreviewSheet(sticker: sticker),
    ).ignore();
  }

  void _toggleSelected(String stickerKey) {
    setState(() {
      final next = {..._selectedKeys};
      if (!next.add(stickerKey)) next.remove(stickerKey);
      _selectedKeys = next;
    });
  }

  void _clearSelection() {
    if (_selectedKeys.isEmpty) return;
    setState(() => _selectedKeys = const {});
  }

  Future<void> _bulkSetLikes(Set<String> likedKeys) async {
    final haptics = HapticTheme.of(context);
    final allLiked = _selectedKeys.every(likedKeys.contains);
    fireHaptic(ref, haptics.commit);
    await ref
        .read(stickerLibraryRepositoryProvider)
        .setLikes(_selectedKeys, isLiked: !allLiked);
    if (!mounted) return;
    fireHaptic(ref, haptics.success);
    _clearSelection();
  }

  Future<void> _bulkAddToPack() async {
    final added = await PackPickerSheet.show(
      context,
      stickerKeys: _selectedKeys.toList(growable: false),
      isBulkMode: true,
    );
    if (!mounted || !added) return;
    _clearSelection();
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
    final likedKeys = ref.watch(
      likedStickerKeysProvider.select((s) => s.value ?? const <String>{}),
    );
    final allStickers = asyncState.value?.stickers ?? const <Sticker>[];
    final likedStickers = [
      for (final sticker in allStickers)
        if (likedKeys.contains(sticker.displayName)) sticker,
    ];
    final visibleStickers =
        [...(_selectedTab == 2 ? likedStickers : allStickers)]..sort(
          (a, b) => _sortOldest
              ? a.lastModifiedMs.compareTo(b.lastModifiedMs)
              : b.lastModifiedMs.compareTo(a.lastModifiedMs),
        );
    final errorMessage = asyncState.value?.errorMessage;
    final rejectCount = asyncState.value?.rejectCount ?? 0;
    final allSelectedLiked =
        _isSelecting && _selectedKeys.every(likedKeys.contains);
    final topInset = FloatingCategoryShell.topInsetOf(context);

    return PopScope(
      canPop: !_isSelecting,
      onPopInvokedWithResult: (didPop, _) {
        if (!didPop && _isSelecting) _clearSelection();
      },
      child: Stack(
        children: [
          FloatingCategoryShell(
            tabs: [
              CategoryTab(label: 'Newest', count: allStickers.length),
              CategoryTab(label: 'Oldest', count: allStickers.length),
              CategoryTab(label: 'Liked', count: likedStickers.length),
            ],
            selectedIndex: _selectedTab,
            onSelect: (index) => setState(() {
              _selectedTab = index;
              if (index == 0) _sortOldest = false;
              if (index == 1) _sortOldest = true;
              _selectedKeys = const {};
            }),
            child: switch (asyncState) {
              AsyncLoading() => const Center(
                child: CircularProgressIndicator(),
              ),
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
                        'Connect your WhatsApp Media folder to browse '
                        'stickers.',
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
              AsyncData() when visibleStickers.isEmpty => Center(
                child: Text(
                  _selectedTab == 2
                      ? 'No liked stickers yet.'
                      : 'No .webp stickers found.',
                ),
              ),
              AsyncData() => RefreshIndicator(
                edgeOffset: topInset,
                onRefresh: () => ref.read(stickersProvider.notifier).refresh(),
                child: GridView.builder(
                  padding: .fromLTRB(
                    16,
                    topInset,
                    16,
                    _isSelecting ? 168 : 108,
                  ),
                  gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
                    crossAxisCount: 3,
                    mainAxisSpacing: 10,
                    crossAxisSpacing: 10,
                  ),
                  itemCount: visibleStickers.length,
                  itemBuilder: (_, index) {
                    final sticker = visibleStickers[index];
                    final key = sticker.displayName;
                    return StickerTile(
                      key: ValueKey(sticker.uri),
                      sticker: sticker,
                      isLiked: likedKeys.contains(key),
                      isSelected: _selectedKeys.contains(key),
                      borderRadius: 24,
                      cacheWidth: 260,
                      onTap: () => _isSelecting
                          ? _toggleSelected(key)
                          : _openPreview(sticker),
                      onLongPress: () => _toggleSelected(key),
                    );
                  },
                ),
              ),
            },
          ),
          if (errorMessage != null)
            Positioned(
              top: topInset,
              left: 16,
              right: 16,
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
          if (_isSelecting)
            Positioned(
              left: 16,
              right: 16,
              bottom: 102,
              child: _MultiSelectBar(
                count: _selectedKeys.length,
                allSelectedLiked: allSelectedLiked,
                onSelectAll: () => setState(() {
                  _selectedKeys = {
                    for (final s in visibleStickers) s.displayName,
                  };
                }),
                onToggleLikes: () => _bulkSetLikes(likedKeys).ignore(),
                onAddToPack: () => _bulkAddToPack().ignore(),
                onClose: _clearSelection,
              ),
            ),
        ],
      ),
    );
  }
}

class _MultiSelectBar extends StatelessWidget {
  const new({
    required this.count,
    required this.allSelectedLiked,
    required this.onSelectAll,
    required this.onToggleLikes,
    required this.onAddToPack,
    required this.onClose,
  });

  final int count;
  final bool allSelectedLiked;
  final VoidCallback onSelectAll;
  final VoidCallback onToggleLikes;
  final VoidCallback onAddToPack;
  final VoidCallback onClose;

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;
    return DecoratedBox(
      decoration: BoxDecoration(
        color: colorScheme.surfaceContainerHigh,
        borderRadius: const .all(.circular(28)),
        border: .all(color: colorScheme.outlineVariant),
      ),
      child: Padding(
        padding: const .symmetric(horizontal: 8, vertical: 6),
        child: Row(
          children: [
            IconButton(
              tooltip: 'Clear selection',
              onPressed: onClose,
              icon: const Icon(Icons.close_rounded),
            ),
            Expanded(
              child: Text(
                '$count selected',
                style: textTheme.titleSmall?.copyWith(fontWeight: .w600),
                maxLines: 1,
                overflow: .ellipsis,
              ),
            ),
            IconButton(
              tooltip: 'Select all',
              onPressed: onSelectAll,
              icon: const Icon(Icons.select_all_rounded),
            ),
            IconButton(
              tooltip: allSelectedLiked ? 'Unlike selected' : 'Like selected',
              onPressed: onToggleLikes,
              icon: Icon(
                allSelectedLiked
                    ? Icons.heart_broken_rounded
                    : Icons.favorite_rounded,
                color: colorScheme.primary,
              ),
            ),
            IconButton(
              tooltip: 'Add to pack',
              onPressed: onAddToPack,
              icon: Icon(
                Icons.collections_bookmark_rounded,
                color: colorScheme.primary,
              ),
            ),
          ],
        ),
      ),
    );
  }
}
