import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/core/sticker.dart';
import 'package:yolker/core/sticker_pack.dart';
import 'package:yolker/features/keyboard/presentation/keyboard_notifier.dart';
import 'package:yolker/features/keyboard/presentation/widgets/keyboard_preview_pane.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/theme/motion_tokens.dart';
import 'package:yolker/theme/motion_widgets.dart';
import 'package:yolker/widgets/sticker_tile.dart';

class KeyboardScreen extends ConsumerStatefulWidget {
  const new({super.key});

  @override
  ConsumerState<KeyboardScreen> createState() => _KeyboardScreenState();
}

class _KeyboardScreenState extends ConsumerState<KeyboardScreen> {
  late final AppLifecycleListener _lifecycle;
  bool _isResumed = true;
  bool _showSuccessFlash = false;
  Timer? _successTimer;

  @override
  void initState() {
    super.initState();
    _lifecycle = AppLifecycleListener(
      onResume: () {
        if (mounted) setState(() => _isResumed = true);
      },
      onPause: () {
        if (mounted) setState(() => _isResumed = false);
      },
    );
  }

  @override
  void dispose() {
    _successTimer?.cancel();
    _lifecycle.dispose();
    super.dispose();
  }

  Future<void> _commitSelected({required bool asGif}) async {
    final haptics = HapticTheme.of(context);
    fireHaptic(ref, haptics.commit);
    final notifier = ref.read(keyboardProvider.notifier);
    final outcome = asGif
        ? await notifier.commitSelectedAsGif()
        : await notifier.commitSelected();
    if (!mounted) return;
    switch (outcome) {
      case .committed:
        fireHaptic(ref, haptics.success);
        _successTimer?.cancel();
        setState(() => _showSuccessFlash = true);
        _successTimer = Timer(MotionTokens.long, () {
          if (mounted) setState(() => _showSuccessFlash = false);
        });
      case .rejected:
        fireHaptic(ref, haptics.reject);
      case .idle:
        break;
    }
  }

  List<Sticker> _resolveFilteredStickers({
    required List<Sticker> allStickers,
    required KeyboardFilter filter,
    required bool sortOldest,
    required List<String> likedOrdered,
    required List<String> recentOrdered,
    required List<String> packOrdered,
  }) {
    if (filter is NewestFilter || filter is OldestFilter) {
      return [...allStickers]..sort(
        (a, b) => filter is OldestFilter
            ? a.lastModifiedMs.compareTo(b.lastModifiedMs)
            : b.lastModifiedMs.compareTo(a.lastModifiedMs),
      );
    }
    final keys = switch (filter) {
      NewestFilter() || OldestFilter() => const <String>[],
      FavoritesFilter() => likedOrdered,
      RecentsFilter() => recentOrdered,
      PackFilter() => packOrdered,
    };
    final byKey = {for (final s in allStickers) s.displayName: s};
    final resolved = [for (final key in keys) ?byKey[key]];
    return sortOldest ? resolved.reversed.toList() : resolved;
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final haptics = HapticTheme.of(context);
    final hasAccess = ref.watch(
      keyboardProvider.select((s) => s.hasFolderAccess),
    );
    final isScanning = ref.watch(keyboardProvider.select((s) => s.isScanning));
    final selected = ref.watch(
      keyboardProvider.select((s) => s.selectedSticker),
    );
    final isSelectedAnimated = ref.watch(
      keyboardProvider.select((s) => s.isSelectedAnimated),
    );
    final hostSupportsGif = ref.watch(
      keyboardProvider.select((s) => s.hostSupportsGif),
    );
    final committingMode = ref.watch(
      keyboardProvider.select((s) => s.committingMode),
    );
    final errorMessage = ref.watch(
      keyboardProvider.select((s) => s.errorMessage),
    );
    final rejectCount = ref.watch(
      keyboardProvider.select((s) => s.rejectCount),
    );
    final allStickers = ref.watch(keyboardProvider.select((s) => s.stickers));
    final rawFilter = ref.watch(
      keyboardProvider.select((s) => s.selectedFilter),
    );
    final sortOldest = ref.watch(keyboardProvider.select((s) => s.sortOldest));
    final packs = ref.watch(
      stickerPacksProvider.select((s) => s.value ?? const <StickerPack>[]),
    );
    final likedKeys = ref.watch(
      likedStickerKeysProvider.select((s) => s.value ?? const <String>{}),
    );
    final likedOrdered = ref.watch(
      likedStickerKeysOrderedProvider.select((s) => s.value ?? const []),
    );
    final recentOrdered = ref.watch(
      recentStickerKeysProvider.select((s) => s.value ?? const []),
    );

    final activeFilter = switch (rawFilter) {
      PackFilter(:final packId) when packs.every((p) => p.id != packId) =>
        sortOldest ? const OldestFilter() : const NewestFilter(),
      _ => rawFilter,
    };
    final packOrdered = switch (activeFilter) {
      PackFilter(:final packId) =>
        ref.watch(packStickerKeysProvider(packId)).value ?? const <String>[],
      _ => const <String>[],
    };
    final visibleStickers = _resolveFilteredStickers(
      allStickers: allStickers,
      filter: activeFilter,
      sortOldest: sortOldest,
      likedOrdered: likedOrdered,
      recentOrdered: recentOrdered,
      packOrdered: packOrdered,
    );

    final showProgress = isScanning && _isResumed;
    final canSendAsGif = isSelectedAnimated && hostSupportsGif;

    return Material(
      color: colorScheme.surfaceContainerLow,
      child: SafeArea(
        top: false,
        child: CustomScrollView(
          key: ValueKey(selected == null ? 'ime_grid' : 'ime_preview'),
          slivers: [
            SliverAppBar(
              floating: true,
              snap: true,
              automaticallyImplyLeading: false,
              toolbarHeight: 46,
              backgroundColor: colorScheme.surfaceContainerLow,
              surfaceTintColor: Colors.transparent,
              titleSpacing: 8,
              title: _FilterChipStrip(
                activeFilter: activeFilter,
                packs: packs,
                onSelect: (filter) {
                  fireHaptic(ref, haptics.select);
                  ref.read(keyboardProvider.notifier).setFilter(filter);
                },
              ),
              actions: [
                IconButton(
                  tooltip: 'Refresh stickers',
                  onPressed: isScanning
                      ? null
                      : () {
                          fireHaptic(ref, haptics.select);
                          ref
                              .read(keyboardProvider.notifier)
                              .refresh()
                              .ignore();
                        },
                  icon: Icon(
                    _showSuccessFlash
                        ? Icons.check_circle_rounded
                        : Icons.refresh_rounded,
                    color: _showSuccessFlash ? colorScheme.primary : null,
                  ),
                ),
                IconButton(
                  tooltip: 'Open Yolker',
                  onPressed: () {
                    fireHaptic(ref, haptics.select);
                    ref.read(keyboardProvider.notifier).openApp().ignore();
                  },
                  icon: const Icon(Icons.open_in_new_rounded),
                ),
                IconButton(
                  tooltip: 'Switch keyboard',
                  onPressed: () {
                    fireHaptic(ref, haptics.select);
                    ref
                        .read(keyboardProvider.notifier)
                        .switchKeyboard()
                        .ignore();
                  },
                  icon: const Icon(Icons.keyboard_rounded),
                ),
              ],
              bottom: PreferredSize(
                preferredSize: const .fromHeight(2),
                child: showProgress
                    ? const LinearProgressIndicator(minHeight: 2)
                    : const Divider(height: 2),
              ),
            ),
            if (errorMessage != null)
              SliverToBoxAdapter(
                child: RejectShake(
                  triggerCount: rejectCount,
                  child: ColoredBox(
                    color: colorScheme.errorContainer,
                    child: Padding(
                      padding: const .symmetric(horizontal: 10, vertical: 4),
                      child: Row(
                        children: [
                          Expanded(
                            child: Text(
                              errorMessage,
                              maxLines: 1,
                              overflow: .ellipsis,
                              style: TextStyle(
                                fontSize: 12,
                                color: colorScheme.onErrorContainer,
                              ),
                            ),
                          ),
                          TextButton(
                            onPressed: () {
                              fireHaptic(ref, haptics.select);
                              ref
                                  .read(keyboardProvider.notifier)
                                  .switchKeyboard()
                                  .ignore();
                            },
                            child: Text(
                              'Switch',
                              style: TextStyle(
                                color: colorScheme.onErrorContainer,
                              ),
                            ),
                          ),
                          IconButton(
                            visualDensity: .compact,
                            onPressed: () => ref
                                .read(keyboardProvider.notifier)
                                .dismissError(),
                            icon: Icon(
                              Icons.close_rounded,
                              size: 16,
                              color: colorScheme.onErrorContainer,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ),
                ),
              ),
            if (selected != null)
              SliverToBoxAdapter(
                child: KeyboardPreviewPane(
                  key: ValueKey('preview_${selected.uri}'),
                  sticker: selected,
                  isLiked: likedKeys.contains(selected.displayName),
                  committingMode: committingMode,
                  canSendAsGif: canSendAsGif,
                  onToggleLike: () => ref
                      .read(keyboardProvider.notifier)
                      .toggleLike(selected.displayName),
                  onCancel: () =>
                      ref.read(keyboardProvider.notifier).cancelPreview(),
                  onConfirmSend: () => _commitSelected(asGif: false),
                  onConfirmSendAsGif: () => _commitSelected(asGif: true),
                ),
              )
            else if (!hasAccess)
              SliverFillRemaining(
                hasScrollBody: false,
                child: Center(
                  child: OutlinedButton(
                    onPressed: () =>
                        ref.read(keyboardProvider.notifier).openApp().ignore(),
                    child: const Text('Grant folder in Yolker'),
                  ),
                ),
              )
            else if (visibleStickers.isEmpty)
              SliverFillRemaining(
                hasScrollBody: false,
                child: Center(
                  child: Text(switch (activeFilter) {
                    NewestFilter() || OldestFilter() =>
                      isScanning ? 'Loading stickers…' : 'No stickers found.',
                    FavoritesFilter() => 'No liked stickers yet.',
                    RecentsFilter() => 'No recent stickers yet.',
                    PackFilter() => 'No stickers in this pack yet.',
                  }),
                ),
              )
            else
              SliverPadding(
                padding: const .all(8),
                sliver: SliverGrid.builder(
                  gridDelegate: const SliverGridDelegateWithMaxCrossAxisExtent(
                    maxCrossAxisExtent: 82,
                    mainAxisSpacing: 6,
                    crossAxisSpacing: 6,
                  ),
                  itemCount: visibleStickers.length,
                  itemBuilder: (_, index) {
                    final sticker = visibleStickers[index];
                    return StickerTile(
                      key: ValueKey(sticker.uri),
                      sticker: sticker,
                      isLiked: likedKeys.contains(sticker.displayName),
                      onTap: () => ref
                          .read(keyboardProvider.notifier)
                          .selectSticker(sticker),
                    );
                  },
                ),
              ),
          ],
        ),
      ),
    );
  }
}

class _FilterChipStrip extends StatelessWidget {
  const new({
    required this.activeFilter,
    required this.packs,
    required this.onSelect,
  });

  final KeyboardFilter activeFilter;
  final List<StickerPack> packs;
  final ValueChanged<KeyboardFilter> onSelect;

  @override
  Widget build(BuildContext context) {
    final items = <(KeyboardFilter, String)>[
      (const NewestFilter(), 'Newest'),
      (const OldestFilter(), 'Oldest'),
      (const FavoritesFilter(), 'Favorites'),
      (const RecentsFilter(), 'Recents'),
      for (final pack in packs) (PackFilter(pack.id), pack.name),
    ];

    return SizedBox(
      height: 36,
      child: ListView.separated(
        scrollDirection: .horizontal,
        itemCount: items.length,
        separatorBuilder: (_, _) => const SizedBox(width: 6),
        itemBuilder: (context, index) {
          final (filter, label) = items[index];
          final isSelected = filter == activeFilter;
          final colorScheme = Theme.of(context).colorScheme;
          return ChoiceChip(
            label: Text(label),
            selected: isSelected,
            showCheckmark: false,
            visualDensity: .compact,
            materialTapTargetSize: .shrinkWrap,
            padding: const .symmetric(horizontal: 6),
            shape: const StadiumBorder(),
            selectedColor: colorScheme.primaryContainer,
            labelStyle: TextStyle(
              fontSize: 12,
              fontWeight: isSelected ? .w600 : .w500,
              color: isSelected
                  ? colorScheme.onPrimaryContainer
                  : colorScheme.onSurfaceVariant,
            ),
            onSelected: (_) => onSelect(filter),
          );
        },
      ),
    );
  }
}
