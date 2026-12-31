import 'dart:io';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/core/sticker.dart';
import 'package:yolker/features/keyboard/presentation/keyboard_notifier.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/theme/motion_widgets.dart';

class KeyboardPreviewPane extends ConsumerStatefulWidget {
  const new({
    required this.sticker,
    required this.isLiked,
    required this.committingMode,
    required this.canSendAsGif,
    required this.onToggleLike,
    required this.onCancel,
    required this.onConfirmSend,
    required this.onConfirmSendAsGif,
    super.key,
  });

  final Sticker sticker;
  final bool isLiked;
  final CommittingMode committingMode;
  final bool canSendAsGif;
  final VoidCallback onToggleLike;
  final VoidCallback onCancel;
  final VoidCallback onConfirmSend;
  final VoidCallback onConfirmSendAsGif;

  @override
  ConsumerState<KeyboardPreviewPane> createState() =>
      _KeyboardPreviewPaneState();
}

class _KeyboardPreviewPaneState extends ConsumerState<KeyboardPreviewPane> {
  String? _filePath;
  bool _hasFailed = false;

  @override
  void initState() {
    super.initState();
    _stage();
  }

  @override
  void didUpdateWidget(covariant KeyboardPreviewPane oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.sticker.uri != widget.sticker.uri) {
      _filePath = null;
      _hasFailed = false;
      _stage();
    }
  }

  void _stage() {
    final uri = widget.sticker.uri;
    ref.read(nativeGatewayProvider).stageSticker(uri).then((result) {
      if (!mounted || widget.sticker.uri != uri) return;
      setState(() {
        switch (result) {
          case Ok(:final value):
            _filePath = value;
          case Err():
            _hasFailed = true;
        }
      });
    }).ignore();
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final haptics = HapticTheme.of(context);
    final isCommitting = widget.committingMode != .none;

    return Padding(
      padding: const .fromLTRB(12, 8, 12, 12),
      child: Row(
        children: [
          Expanded(
            child: DecoratedBox(
              decoration: BoxDecoration(
                color: colorScheme.surfaceContainer,
                borderRadius: const .all(.circular(20)),
              ),
              child: SizedBox(
                height: 204,
                child: Stack(
                  children: [
                    Positioned.fill(
                      child: RepaintBoundary(
                        child: Padding(
                          padding: const .all(12),
                          child: Center(
                            child: switch ((_filePath, _hasFailed)) {
                              (final path?, _) => Image.file(
                                File(path),
                                fit: .contain,
                                gaplessPlayback: true,
                                errorBuilder: (_, _, _) => const Icon(
                                  Icons.broken_image_rounded,
                                  size: 42,
                                ),
                              ),
                              (null, true) => const Icon(
                                Icons.broken_image_rounded,
                                size: 42,
                              ),
                              (null, false) => const SizedBox.shrink(),
                            },
                          ),
                        ),
                      ),
                    ),
                    Positioned(
                      top: 8,
                      right: 8,
                      child: IconButton.filledTonal(
                        tooltip: widget.isLiked ? 'Unlike' : 'Like',
                        style: IconButton.styleFrom(
                          backgroundColor: widget.isLiked
                              ? colorScheme.primaryContainer
                              : colorScheme.surfaceContainerHigh,
                          foregroundColor: widget.isLiked
                              ? colorScheme.primary
                              : colorScheme.onSurfaceVariant,
                        ),
                        onPressed: isCommitting
                            ? null
                            : () {
                                fireHaptic(ref, haptics.commit);
                                widget.onToggleLike();
                              },
                        icon: Icon(
                          widget.isLiked
                              ? Icons.favorite_rounded
                              : Icons.favorite_border_rounded,
                          size: 20,
                        ),
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
          const SizedBox(width: 12),
          // Stacked M3 Expressive icon-only buttons:
          // Send, [Send as GIF], Cancel.
          SizedBox(
            width: 72,
            child: Column(
              mainAxisSize: .min,
              children: [
                ExpressiveMorphIconButton(
                  icon: Icons.send_rounded,
                  tooltip: 'Send sticker',
                  backgroundColor: colorScheme.primary,
                  foregroundColor: colorScheme.onPrimary,
                  isBusy: widget.committingMode == .sticker,
                  isEnabled: !isCommitting,
                  onTap: widget.onConfirmSend,
                ),
                if (widget.canSendAsGif) ...[
                  const SizedBox(height: 10),
                  ExpressiveMorphIconButton(
                    icon: Icons.gif_box_rounded,
                    tooltip: 'Send as GIF',
                    backgroundColor: colorScheme.secondaryContainer,
                    foregroundColor: colorScheme.onSecondaryContainer,
                    isBusy: widget.committingMode == .gif,
                    isEnabled: !isCommitting,
                    onTap: widget.onConfirmSendAsGif,
                  ),
                ],
                const SizedBox(height: 10),
                ExpressiveMorphIconButton(
                  icon: Icons.close_rounded,
                  tooltip: 'Cancel',
                  backgroundColor: colorScheme.surfaceContainerHigh,
                  foregroundColor: colorScheme.onSurfaceVariant,
                  isEnabled: !isCommitting,
                  onTap: () {
                    fireHaptic(ref, haptics.select);
                    widget.onCancel();
                  },
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
