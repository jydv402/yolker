import 'dart:io';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import 'package:yolker/app_providers.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/core/sticker.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/theme/motion_widgets.dart';

/// Displays a cached local copy of a SAF sticker URI sized for its display
/// slot.
class StickerTile extends ConsumerStatefulWidget {
  const new({
    required this.sticker,
    required this.onTap,
    super.key,
    this.cacheWidth = 200,
    this.borderRadius = 12,
  });

  final Sticker sticker;
  final VoidCallback onTap;
  final int? cacheWidth;
  final double borderRadius;

  @override
  ConsumerState<StickerTile> createState() => _StickerTileState();
}

class _StickerTileState extends ConsumerState<StickerTile> {
  String? _filePath;
  bool _hasFailed = false;

  @override
  void initState() {
    super.initState();
    _stage();
  }

  @override
  void didUpdateWidget(covariant StickerTile oldWidget) {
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
    return PressableScale(
      onTap: () {
        fireHaptic(ref, haptics.select);
        widget.onTap();
      },
      child: DecoratedBox(
        decoration: BoxDecoration(
          color: colorScheme.surfaceContainer,
          borderRadius: .all(.circular(widget.borderRadius)),
          border: .all(color: colorScheme.outlineVariant),
        ),
        child: Padding(
          padding: const .all(6),
          child: Center(
            child: switch ((_filePath, _hasFailed)) {
              (final path?, _) => Image.file(
                File(path),
                fit: .contain,
                cacheWidth: widget.cacheWidth,
                gaplessPlayback: true,
                errorBuilder: (_, _, _) => const Icon(Icons.broken_image),
              ),
              (null, true) => const Icon(Icons.broken_image),
              (null, false) => const SizedBox.shrink(),
            },
          ),
        ),
      ),
    );
  }
}
