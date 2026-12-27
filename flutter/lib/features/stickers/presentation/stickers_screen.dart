import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import 'package:yolker/core/sticker.dart';
import 'package:yolker/features/settings/presentation/settings_notifier.dart';
import 'package:yolker/features/settings/presentation/widgets/controls_bar.dart';
import 'package:yolker/features/stickers/presentation/stickers_notifier.dart';
import 'package:yolker/features/stickers/presentation/widgets/sticker_preview_dialog.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/theme/motion_tokens.dart';
import 'package:yolker/theme/motion_widgets.dart';
import 'package:yolker/widgets/sticker_tile.dart';

class StickersScreen extends ConsumerStatefulWidget {
  const new({super.key});

  @override
  ConsumerState<StickersScreen> createState() => _StickersScreenState();
}

class _StickersScreenState extends ConsumerState<StickersScreen> {
  late final AppLifecycleListener _lifecycle;
  bool _isActive = true;

  @override
  void initState() {
    super.initState();
    _lifecycle = AppLifecycleListener(
      onResume: () {
        if (!mounted) return;
        setState(() => _isActive = true);
        ref.read(settingsProvider.notifier).refreshImeStatus().ignore();
      },
      onHide: () {
        if (mounted) setState(() => _isActive = false);
      },
    );
  }

  @override
  void dispose() {
    _lifecycle.dispose();
    super.dispose();
  }

  void _openPreview(Sticker sticker) {
    final duration = MotionTokens.resolve(context, MotionTokens.short);
    showGeneralDialog<void>(
      context: context,
      barrierDismissible: true,
      barrierLabel: 'Dismiss preview',
      transitionDuration: duration,
      pageBuilder: (_, _, _) => StickerPreviewDialog(sticker: sticker),
      transitionBuilder: (_, animation, _, child) => FadeTransition(
        opacity: animation,
        child: ScaleTransition(
          scale: Tween<double>(begin: 0.97, end: 1).animate(animation),
          child: child,
        ),
      ),
    ).ignore();
  }

  Future<void> _pickFolder() async {
    final haptics = HapticTheme.of(context);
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
    final asyncState = ref.watch(stickersProvider);
    final hasAccess = asyncState.value?.hasFolderAccess ?? false;
    final errorMessage = asyncState.value?.errorMessage;
    final rejectCount = asyncState.value?.rejectCount ?? 0;

    return Scaffold(
      appBar: AppBar(
        title: const Text('Yolker'),
        actions: [
          IconButton(
            tooltip: 'Refresh stickers',
            onPressed: () {
              fireHaptic(ref, HapticTheme.of(context).select);
              ref.read(stickersProvider.notifier).refresh().ignore();
            },
            icon: const Icon(Icons.refresh),
          ),
        ],
      ),
      body: SafeArea(
        child: Column(
          children: [
            ControlsBar(hasFolderAccess: hasAccess, onPickFolder: _pickFolder),
            if (errorMessage != null)
              RejectShake(
                triggerCount: rejectCount,
                child: ColoredBox(
                  color: Theme.of(context).colorScheme.errorContainer,
                  child: Padding(
                    padding: const .symmetric(horizontal: 12, vertical: 8),
                    child: SizedBox(
                      width: .infinity,
                      child: Text(
                        errorMessage,
                        style: TextStyle(
                          color: Theme.of(context).colorScheme.onErrorContainer,
                        ),
                      ),
                    ),
                  ),
                ),
              ),
            Expanded(
              child: switch (asyncState) {
                AsyncLoading() => Center(
                  child: _isActive
                      ? const CircularProgressIndicator()
                      : const Text('Loading…'),
                ),
                AsyncError(:final error) => Center(
                  child: Text('Failed to load: $error'),
                ),
                AsyncData(:final value) when !value.hasFolderAccess =>
                  const Center(
                    child: Padding(
                      padding: .all(24),
                      child: Text(
                        'Tap "Pick Media folder" and choose WhatsApp/Media.',
                        textAlign: .center,
                      ),
                    ),
                  ),
                AsyncData(:final value) when value.stickers.isEmpty =>
                  const Center(child: Text('No .webp stickers found.')),
                AsyncData(:final value) => GridView.builder(
                  padding: const .all(10),
                  gridDelegate: const SliverGridDelegateWithMaxCrossAxisExtent(
                    maxCrossAxisExtent: 96,
                    mainAxisSpacing: 8,
                    crossAxisSpacing: 8,
                  ),
                  itemCount: value.stickers.length,
                  itemBuilder: (_, index) {
                    final sticker = value.stickers[index];
                    return StickerTile(
                      key: ValueKey(sticker.uri),
                      sticker: sticker,
                      onTap: () => _openPreview(sticker),
                    );
                  },
                ),
              },
            ),
          ],
        ),
      ),
    );
  }
}
