import 'dart:io';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import 'package:yolker/app_providers.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/core/sticker.dart';

class StickerPreviewDialog extends ConsumerStatefulWidget {
  const new({required this.sticker, super.key});

  final Sticker sticker;

  @override
  ConsumerState<StickerPreviewDialog> createState() =>
      _StickerPreviewDialogState();
}

class _StickerPreviewDialogState extends ConsumerState<StickerPreviewDialog> {
  String? _filePath;
  bool _hasFailed = false;

  @override
  void initState() {
    super.initState();
    ref.read(nativeGatewayProvider).stageSticker(widget.sticker.uri).then((
      result,
    ) {
      if (!mounted) return;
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
    return Dialog(
      child: Padding(
        padding: const .all(20),
        child: Column(
          mainAxisSize: .min,
          children: [
            SizedBox(
              height: 260,
              width: 260,
              child: RepaintBoundary(
                child: Center(
                  child: switch ((_filePath, _hasFailed)) {
                    (final path?, _) => Image.file(
                      File(path),
                      fit: .contain,
                      gaplessPlayback: true,
                      errorBuilder: (_, _, _) =>
                          const Icon(Icons.broken_image, size: 48),
                    ),
                    (null, true) => const Icon(Icons.broken_image, size: 48),
                    (null, false) => const CircularProgressIndicator(),
                  },
                ),
              ),
            ),
            const SizedBox(height: 12),
            Text(
              widget.sticker.displayName,
              maxLines: 1,
              overflow: .ellipsis,
              style: Theme.of(context).textTheme.bodySmall,
            ),
            const SizedBox(height: 12),
            TextButton(
              onPressed: () => Navigator.of(context).pop(),
              child: const Text('Close'),
            ),
          ],
        ),
      ),
    );
  }
}
