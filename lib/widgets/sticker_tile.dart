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
    this.onLongPress,
    this.isLiked = false,
    this.isSelected = false,
    this.cacheWidth = 200,
    this.borderRadius = 12,
  });

  final Sticker sticker;
  final VoidCallback onTap;
  final VoidCallback? onLongPress;
  final bool isLiked;
  final bool isSelected;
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
      onLongPress: widget.onLongPress == null
          ? null
          : () {
              fireHaptic(ref, haptics.commit);
              widget.onLongPress?.call();
            },
      child: DecoratedBox(
        decoration: BoxDecoration(
          color: colorScheme.surfaceContainer,
          borderRadius: .all(.circular(widget.borderRadius)),
          border: .all(
            color: widget.isSelected
                ? colorScheme.primary
                : colorScheme.outlineVariant,
            width: widget.isSelected ? 2.5 : 1,
          ),
        ),
        child: Stack(
          fit: .expand,
          children: [
            Padding(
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
            if (widget.isSelected)
              Positioned(
                top: 6,
                right: 6,
                child: DecoratedBox(
                  decoration: BoxDecoration(
                    color: colorScheme.primary,
                    shape: .circle,
                  ),
                  child: Padding(
                    padding: const .all(3),
                    child: Icon(
                      Icons.check_rounded,
                      size: 14,
                      color: colorScheme.onPrimary,
                    ),
                  ),
                ),
              )
            else if (widget.isLiked)
              Positioned(
                top: 6,
                right: 6,
                child: DecoratedBox(
                  decoration: const BoxDecoration(
                    color: Color(0x99000000),
                    shape: .circle,
                  ),
                  child: Padding(
                    padding: const .all(4),
                    child: Icon(
                      Icons.favorite_rounded,
                      size: 13,
                      color: colorScheme.primary,
                    ),
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }
}
