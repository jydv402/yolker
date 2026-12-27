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

  Future<void> _commitSelected() async {
    final haptics = HapticTheme.of(context);
    fireHaptic(ref, haptics.commit);
    final outcome = await ref.read(keyboardProvider.notifier).commitSelected();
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
    final heightDp = ref.watch(
      keyboardProvider.select((s) => s.keyboardHeightDp),
    );
    final hasAccess = ref.watch(
      keyboardProvider.select((s) => s.hasFolderAccess),
    );
    final isScanning = ref.watch(keyboardProvider.select((s) => s.isScanning));
    final selected = ref.watch(
      keyboardProvider.select((s) => s.selectedSticker),
    );
    final isCommitting = ref.watch(
      keyboardProvider.select((s) => s.isCommitting),
    );
    final errorMessage = ref.watch(
      keyboardProvider.select((s) => s.errorMessage),
    );
    final rejectCount = ref.watch(
      keyboardProvider.select((s) => s.rejectCount),
    );
    final stickers = ref.watch(keyboardProvider.select((s) => s.stickers));

    final transitionDuration = MotionTokens.resolve(
      context,
      MotionTokens.medium,
    );
    final bottomInset = MediaQuery.paddingOf(context).bottom;

    return Align(
      alignment: .bottomCenter,
      child: Material(
        color: colorScheme.surfaceContainerLow,
        child: Padding(
          padding: .only(bottom: bottomInset),
          child: SizedBox(
            height: heightDp.toDouble(),
            width: .infinity,
            child: Column(
              children: [
                Padding(
                  padding: const .symmetric(horizontal: 8, vertical: 2),
                  child: Row(
                    children: [
                      const Text('Yolker'),
                      if (_showSuccessFlash) ...[
                        const SizedBox(width: 8),
                        Icon(
                          Icons.check_circle,
                          size: 18,
                          color: colorScheme.primary,
                        ),
                      ],
                      const Spacer(),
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
                        icon: const Icon(Icons.refresh),
                      ),
                      IconButton(
                        tooltip: 'Open Yolker',
                        onPressed: () {
                          fireHaptic(ref, haptics.select);
                          ref
                              .read(keyboardProvider.notifier)
                              .openApp()
                              .ignore();
                        },
                        icon: const Icon(Icons.open_in_new),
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
                        icon: const Icon(Icons.keyboard),
                      ),
                    ],
                  ),
                ),
                if (isScanning && _isResumed)
                  const LinearProgressIndicator(minHeight: 2)
                else
                  const Divider(height: 2),
                if (errorMessage != null)
                  RejectShake(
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
                                Icons.close,
                                size: 16,
                                color: colorScheme.onErrorContainer,
                              ),
                            ),
                          ],
                        ),
                      ),
                    ),
                  ),
                Expanded(
                  child: AnimatedSwitcher(
                    duration: transitionDuration,
                    child: selected != null
                        ? KeyboardPreviewPane(
                            key: ValueKey('preview_${selected.uri}'),
                            sticker: selected,
                            isCommitting: isCommitting,
                            onCancel: () => ref
                                .read(keyboardProvider.notifier)
                                .cancelPreview(),
                            onConfirmSend: _commitSelected,
                          )
                        : !hasAccess
                        ? Center(
                            key: const ValueKey('no_access'),
                            child: OutlinedButton(
                              onPressed: () => ref
                                  .read(keyboardProvider.notifier)
                                  .openApp()
                                  .ignore(),
                              child: const Text('Grant folder in Yolker'),
                            ),
                          )
                        : stickers.isEmpty
                        ? Center(
                            key: const ValueKey('empty'),
                            child: Text(
                              isScanning
                                  ? 'Loading stickers…'
                                  : 'No stickers found.',
                            ),
                          )
                        : GridView.builder(
                            key: const ValueKey('grid'),
                            padding: const .all(8),
                            gridDelegate:
                                const SliverGridDelegateWithMaxCrossAxisExtent(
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
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
