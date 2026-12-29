import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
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
    final stickers = ref.watch(keyboardProvider.select((s) => s.stickers));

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
              titleSpacing: 12,
              title: Row(
                children: [
                  const Text('Yolker'),
                  if (_showSuccessFlash) ...[
                    const SizedBox(width: 8),
                    Icon(
                      Icons.check_circle_rounded,
                      size: 18,
                      color: colorScheme.primary,
                    ),
                  ],
                ],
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
                  icon: const Icon(Icons.refresh_rounded),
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
                  committingMode: committingMode,
                  canSendAsGif: canSendAsGif,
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
            else if (stickers.isEmpty)
              SliverFillRemaining(
                hasScrollBody: false,
                child: Center(
                  child: Text(
                    isScanning ? 'Loading stickers…' : 'No stickers found.',
                  ),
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
                  itemCount: stickers.length,
                  itemBuilder: (_, index) {
                    final sticker = stickers[index];
                    return StickerTile(
                      key: ValueKey(sticker.uri),
                      sticker: sticker,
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
