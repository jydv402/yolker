import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/core/sticker.dart';
import 'package:yolker/features/stickers/presentation/stickers_notifier.dart';
import 'package:yolker/features/stickers/presentation/widgets/sticker_preview_sheet.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/widgets/pack_name_dialog.dart';
import 'package:yolker/widgets/sticker_tile.dart';

enum PackSource { favorites, recents, custom }

class PackDetailScreen extends ConsumerWidget {
  const new({
    required this.source,
    required this.title,
    this.packId,
    super.key,
  });

  final PackSource source;
  final String title;
  final String? packId;

  Future<void> _rename(BuildContext context, WidgetRef ref, String id) async {
    final repo = ref.read(stickerLibraryRepositoryProvider);
    final haptics = HapticTheme.of(context);
    final ok = await PackNameDialog.show(
      context,
      title: 'Rename pack',
      confirmLabel: 'Save',
      initialName: title,
      onSubmit: (name) async {
        final result = await repo.renamePack(id, name);
        return switch (result) {
          Ok() => null,
          Err(:final failure) => failure,
        };
      },
    );
    if (ok && context.mounted) fireHaptic(ref, haptics.success);
  }

  Future<void> _delete(BuildContext context, WidgetRef ref, String id) async {
    final haptics = HapticTheme.of(context);
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Delete pack?'),
        content: Text('Delete "$title"? Your stickers stay in WhatsApp Media.'),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.of(dialogContext).pop(true),
            child: const Text('Delete'),
          ),
        ],
      ),
    );
    if (confirmed != true || !context.mounted) return;
    final navigator = Navigator.of(context);
    await ref.read(stickerLibraryRepositoryProvider).deletePack(id);
    if (!context.mounted) return;
    fireHaptic(ref, haptics.commit);
    navigator.pop();
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final keysAsync = switch (source) {
      .favorites => ref.watch(likedStickerKeysOrderedProvider),
      .recents => ref.watch(recentStickerKeysProvider),
      .custom => ref.watch(packStickerKeysProvider(packId!)),
    };
    final liveStickers =
        ref.watch(stickersProvider).value?.stickers ?? const <Sticker>[];
    final byKey = {for (final s in liveStickers) s.displayName: s};
    final likedKeys = ref.watch(
      likedStickerKeysProvider.select((s) => s.value ?? const <String>{}),
    );

    final livePackTitle = switch ((source, packId)) {
      (.custom, final id?) =>
        ref
                .watch(stickerPacksProvider)
                .value
                ?.where((p) => p.id == id)
                .map((p) => p.name)
                .firstOrNull ??
            title,
      _ => title,
    };

    return Scaffold(
      appBar: AppBar(
        title: Text(livePackTitle),
        actions: [
          if (source == .custom && packId != null) ...[
            IconButton(
              tooltip: 'Rename pack',
              onPressed: () => _rename(context, ref, packId!).ignore(),
              icon: const Icon(Icons.edit_rounded),
            ),
            IconButton(
              tooltip: 'Delete pack',
              onPressed: () => _delete(context, ref, packId!).ignore(),
              icon: const Icon(Icons.delete_outline_rounded),
            ),
          ],
        ],
      ),
      body: switch (keysAsync) {
        AsyncLoading() => const Center(child: CircularProgressIndicator()),
        AsyncError(:final error) => Center(child: Text('Failed: $error')),
        AsyncData(:final value) => () {
          final stickers = [for (final key in value) ?byKey[key]];
          if (stickers.isEmpty) {
            return Center(
              child: Text(switch (source) {
                .favorites => 'No liked stickers yet.',
                .recents => 'No stickers sent from the keyboard yet.',
                .custom => 'No stickers in this pack yet.',
              }),
            );
          }
          return GridView.builder(
            padding: const .all(16),
            gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
              crossAxisCount: 3,
              mainAxisSpacing: 10,
              crossAxisSpacing: 10,
            ),
            itemCount: stickers.length,
            itemBuilder: (_, index) {
              final sticker = stickers[index];
              final key = sticker.displayName;
              final onRemove = source == .custom && packId != null
                  ? () => ref
                        .read(stickerLibraryRepositoryProvider)
                        .removeStickerFromPack(packId!, key)
                        .ignore()
                  : null;
              return StickerTile(
                key: ValueKey(sticker.uri),
                sticker: sticker,
                isLiked: likedKeys.contains(key),
                borderRadius: 24,
                cacheWidth: 260,
                onTap: () {
                  showModalBottomSheet<void>(
                    context: context,
                    isScrollControlled: true,
                    useSafeArea: true,
                    showDragHandle: true,
                    builder: (_) => StickerPreviewSheet(
                      sticker: sticker,
                      onRemoveFromPack: onRemove,
                    ),
                  ).ignore();
                },
                onLongPress: onRemove,
              );
            },
          );
        }(),
      },
    );
  }
}
