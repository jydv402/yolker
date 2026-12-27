import 'dart:io';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import 'package:yolker/app_providers.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/core/sticker.dart';
import 'package:yolker/theme/haptic_theme.dart';

class KeyboardPreviewPane extends ConsumerStatefulWidget {
  const new({
    required this.sticker,
    required this.isCommitting,
    required this.onCancel,
    required this.onConfirmSend,
    super.key,
  });

  final Sticker sticker;
  final bool isCommitting;
  final VoidCallback onCancel;
  final VoidCallback onConfirmSend;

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
    final haptics = HapticTheme.of(context);
    return Padding(
      padding: const .all(12),
      child: Column(
        children: [
          Expanded(
            child: RepaintBoundary(
              child: Center(
                child: switch ((_filePath, _hasFailed)) {
                  (final path?, _) => Image.file(
                    File(path),
                    fit: .contain,
                    gaplessPlayback: true,
                    errorBuilder: (_, _, _) =>
                        const Icon(Icons.broken_image, size: 42),
                  ),
                  (null, true) => const Icon(Icons.broken_image, size: 42),
                  (null, false) => const SizedBox.shrink(),
                },
              ),
            ),
          ),
          const SizedBox(height: 10),
          Row(
            mainAxisAlignment: .center,
            children: [
              OutlinedButton(
                onPressed: widget.isCommitting
                    ? null
                    : () {
                        fireHaptic(ref, haptics.select);
                        widget.onCancel();
                      },
                child: const Text('Cancel'),
              ),
              const SizedBox(width: 12),
              FilledButton.icon(
                onPressed: widget.isCommitting ? null : widget.onConfirmSend,
                icon: const Icon(Icons.send),
                label: Text(widget.isCommitting ? 'Sending…' : 'Send sticker'),
              ),
            ],
          ),
        ],
      ),
    );
  }
}
