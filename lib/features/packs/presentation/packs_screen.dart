import 'dart:io';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/core/sticker.dart';
import 'package:yolker/features/packs/presentation/pack_detail_screen.dart';
import 'package:yolker/features/stickers/presentation/stickers_notifier.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/theme/motion_widgets.dart';
import 'package:yolker/widgets/floating_category_pills.dart';
import 'package:yolker/widgets/pack_name_dialog.dart';

class PacksScreen extends ConsumerStatefulWidget {
  const new({super.key});

  @override
  ConsumerState<PacksScreen> createState() => _PacksScreenState();
}

class _PacksScreenState extends ConsumerState<PacksScreen> {
  int _selectedTab = 0;
  bool _sortOldest = false;

  Future<void> _createPack() async {
    final repo = ref.read(stickerLibraryRepositoryProvider);
    final haptics = HapticTheme.of(context);
    final created = await PackNameDialog.show(
      context,
      title: 'New pack',
      confirmLabel: 'Create',
      onSubmit: (name) async {
        final result = await repo.createPack(name);
        return switch (result) {
          Ok() => null,
          Err(:final failure) => failure,
        };
      },
    );
    if (created && mounted) fireHaptic(ref, haptics.success);
  }

  void _openPack({
    required PackSource source,
    required String title,
    String? packId,
  }) {
    fireHaptic(ref, HapticTheme.of(context).select);
    Navigator.of(context)
        .push(
          MaterialPageRoute<void>(
            builder: (_) =>
                PackDetailScreen(source: source, title: title, packId: packId),
          ),
        )
        .ignore();
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final isDark = Theme.of(context).brightness == .dark;
    final liveStickers =
        ref.watch(stickersProvider).value?.stickers ?? const <Sticker>[];
    final byKey = {for (final s in liveStickers) s.displayName: s};
    final likedKeys = ref.watch(
      likedStickerKeysOrderedProvider.select((s) => s.value ?? const []),
    );
    final recentKeys = ref.watch(
      recentStickerKeysProvider.select((s) => s.value ?? const []),
    );
    final customPacks = ref.watch(
      stickerPacksProvider.select((s) => s.value ?? const []),
    );

    final favCoverKey = likedKeys.where(byKey.containsKey).firstOrNull;
    final favCount = likedKeys.where(byKey.containsKey).length;
    final recentCoverKey = recentKeys.where(byKey.containsKey).firstOrNull;
    final recentCount = recentKeys.where(byKey.containsKey).length;

    final systemCards = [
      _PackCardData(
        title: 'Favorites',
        count: favCount,
        coverUri: favCoverKey == null ? null : byKey[favCoverKey]?.uri,
        icon: Icons.favorite_rounded,
        colors: isDark
            ? const [Color(0xFF3E300E), Color(0xFF1F1807)]
            : const [Color(0xFFFFE082), Color(0xFFFFF8E1)],
        onTap: () => _openPack(source: .favorites, title: 'Favorites'),
      ),
      _PackCardData(
        title: 'Recents',
        count: recentCount,
        coverUri: recentCoverKey == null ? null : byKey[recentCoverKey]?.uri,
        icon: Icons.history_rounded,
        colors: isDark
            ? const [Color(0xFF2B2418), Color(0xFF14110C)]
            : const [Color(0xFFFFECB3), Color(0xFFF5F1E6)],
        onTap: () => _openPack(source: .recents, title: 'Recents'),
      ),
    ];

    final sortedCustomPacks = [...customPacks]
      ..sort(
        (a, b) => _sortOldest
            ? a.updatedAtUtcMs.compareTo(b.updatedAtUtcMs)
            : b.updatedAtUtcMs.compareTo(a.updatedAtUtcMs),
      );
    final customCards = [
      for (final pack in sortedCustomPacks)
        _PackCardData(
          title: pack.name,
          count: pack.stickerCount,
          coverUri: pack.coverStickerKey == null
              ? null
              : byKey[pack.coverStickerKey]?.uri,
          icon: Icons.collections_bookmark_rounded,
          colors: isDark
              ? const [Color(0xFF262116), Color(0xFF12100B)]
              : const [Color(0xFFFFF3C4), Color(0xFFF7F5EE)],
          onTap: () =>
              _openPack(source: .custom, title: pack.name, packId: pack.id),
        ),
    ];

    final allCount = systemCards.length + customCards.length;
    final cards = _selectedTab == 2
        ? customCards
        : [...systemCards, ...customCards];

    return FloatingCategoryShell(
      tabs: [
        CategoryTab(label: 'Newest', count: allCount),
        CategoryTab(label: 'Oldest', count: allCount),
        CategoryTab(label: 'Custom', count: customCards.length),
      ],
      selectedIndex: _selectedTab,
      onSelect: (index) => setState(() {
        _selectedTab = index;
        if (index == 0) _sortOldest = false;
        if (index == 1) _sortOldest = true;
      }),
      child: GridView.builder(
        padding: .fromLTRB(
          16,
          FloatingCategoryShell.topInsetOf(context),
          16,
          108,
        ),
        gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
          crossAxisCount: 2,
          mainAxisSpacing: 12,
          crossAxisSpacing: 12,
          childAspectRatio: 0.82,
        ),
        itemCount: cards.length + 1,
        itemBuilder: (_, index) {
          if (index == cards.length) {
            return _NewPackCard(
              colorScheme: colorScheme,
              onTap: () => _createPack().ignore(),
            );
          }
          return _PackCard(data: cards[index]);
        },
      ),
    );
  }
}

class _PackCardData {
  const new({
    required this.title,
    required this.count,
    required this.coverUri,
    required this.icon,
    required this.colors,
    required this.onTap,
  });

  final String title;
  final int count;
  final String? coverUri;
  final IconData icon;
  final List<Color> colors;
  final VoidCallback onTap;
}

class _PackCard extends StatelessWidget {
  const new({required this.data});

  final _PackCardData data;

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;
    return PressableScale(
      onTap: data.onTap,
      child: DecoratedBox(
        decoration: BoxDecoration(
          gradient: LinearGradient(
            begin: .topLeft,
            end: .bottomRight,
            colors: data.colors,
          ),
          borderRadius: const .all(.circular(28)),
          border: .all(color: colorScheme.outlineVariant),
        ),
        child: Padding(
          padding: const .all(18),
          child: Column(
            mainAxisAlignment: .spaceBetween,
            children: [
              Column(
                children: [
                  Text(
                    data.title,
                    maxLines: 1,
                    overflow: .ellipsis,
                    style: textTheme.titleMedium?.copyWith(fontWeight: .w600),
                  ),
                  const SizedBox(height: 2),
                  Text(
                    '${data.count} ${data.count == 1 ? 'sticker' : 'stickers'}',
                    style: textTheme.bodySmall?.copyWith(
                      color: colorScheme.onSurfaceVariant,
                    ),
                  ),
                ],
              ),
              Expanded(
                child: Padding(
                  padding: const .symmetric(vertical: 8),
                  child: Center(
                    child: data.coverUri == null
                        ? Icon(data.icon, size: 52, color: colorScheme.primary)
                        : _CoverThumbnail(uri: data.coverUri!),
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _CoverThumbnail extends ConsumerStatefulWidget {
  const new({required this.uri});

  final String uri;

  @override
  ConsumerState<_CoverThumbnail> createState() => _CoverThumbnailState();
}

class _CoverThumbnailState extends ConsumerState<_CoverThumbnail> {
  String? _path;

  @override
  void initState() {
    super.initState();
    _stage();
  }

  @override
  void didUpdateWidget(covariant _CoverThumbnail oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.uri != widget.uri) {
      _path = null;
      _stage();
    }
  }

  void _stage() {
    final uri = widget.uri;
    ref.read(nativeGatewayProvider).stageSticker(uri).then((result) {
      if (!mounted || widget.uri != uri) return;
      if (result case Ok(:final value)) {
        setState(() => _path = value);
      }
    }).ignore();
  }

  @override
  Widget build(BuildContext context) {
    final path = _path;
    if (path == null) return const SizedBox.shrink();
    return Image.file(
      File(path),
      fit: .contain,
      cacheWidth: 260,
      gaplessPlayback: true,
      errorBuilder: (_, _, _) => const Icon(Icons.broken_image_rounded),
    );
  }
}

class _NewPackCard extends StatelessWidget {
  const new({required this.colorScheme, required this.onTap});

  final ColorScheme colorScheme;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final textTheme = Theme.of(context).textTheme;
    return PressableScale(
      onTap: onTap,
      child: DecoratedBox(
        decoration: BoxDecoration(
          color: colorScheme.surfaceContainerLow,
          borderRadius: const .all(.circular(28)),
          border: .all(color: colorScheme.outline),
        ),
        child: Column(
          mainAxisAlignment: .center,
          children: [
            Icon(Icons.add_rounded, size: 40, color: colorScheme.primary),
            const SizedBox(height: 8),
            Text(
              'New pack',
              style: textTheme.titleSmall?.copyWith(fontWeight: .w600),
            ),
          ],
        ),
      ),
    );
  }
}
