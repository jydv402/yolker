import 'dart:io';

import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/core/sticker.dart';
import 'package:yolker/core/webp_metadata_parser.dart';
import 'package:yolker/theme/haptic_theme.dart';

Future<WebpMetadata> _readAndParseWebp(String path) async {
  final bytes = await File(path).readAsBytes();
  return WebpMetadataParser.parse(bytes);
}

class StickerPreviewSheet extends ConsumerStatefulWidget {
  const new({required this.sticker, super.key});

  final Sticker sticker;

  @override
  ConsumerState<StickerPreviewSheet> createState() =>
      _StickerPreviewSheetState();
}

class _StickerPreviewSheetState extends ConsumerState<StickerPreviewSheet> {
  String? _filePath;
  WebpMetadata? _metadata;
  bool _hasFailed = false;

  @override
  void initState() {
    super.initState();
    _load().ignore();
  }

  Future<void> _load() async {
    final result = await ref
        .read(nativeGatewayProvider)
        .stageSticker(widget.sticker.uri);
    if (!mounted) return;
    switch (result) {
      case Ok(:final value):
        setState(() => _filePath = value);
        final parsed = await compute(_readAndParseWebp, value);
        if (!mounted) return;
        setState(() => _metadata = parsed);
      case Err():
        setState(() => _hasFailed = true);
    }
  }

  @override
  Widget build(BuildContext context) {
    final haptics = HapticTheme.of(context);
    final metadata = _metadata;
    final textTheme = Theme.of(context).textTheme;
    final colorScheme = Theme.of(context).colorScheme;

    return DraggableScrollableSheet(
      expand: false,
      initialChildSize: 0.62,
      minChildSize: 0.4,
      maxChildSize: 0.94,
      builder: (_, scrollController) => ListView(
        controller: scrollController,
        padding: const .fromLTRB(20, 0, 20, 24),
        children: [
          SizedBox(
            height: 240,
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
            textAlign: .center,
            style: textTheme.titleSmall,
          ),
          const SizedBox(height: 16),
          DecoratedBox(
            decoration: BoxDecoration(
              color: colorScheme.surfaceContainer,
              borderRadius: const .all(.circular(12)),
            ),
            child: Padding(
              padding: const .all(14),
              child: metadata == null
                  ? const Center(child: Text('Reading metadata…'))
                  : Column(
                      crossAxisAlignment: .stretch,
                      children: [
                        _MetadataRow(
                          label: 'Dimensions',
                          value: metadata.dimensionsLabel,
                        ),
                        _MetadataRow(
                          label: 'File size',
                          value: metadata.sizeLabel,
                        ),
                        _MetadataRow(
                          label: 'Type',
                          value: metadata.isAnimated ? 'Animated' : 'Static',
                        ),
                        if (metadata.isAnimated) ...[
                          _MetadataRow(
                            label: 'Frames',
                            value: '${metadata.frameCount}',
                          ),
                          _MetadataRow(
                            label: 'Total duration',
                            value: '${metadata.totalDurationMs} ms',
                          ),
                          _MetadataRow(
                            label: 'Min frame',
                            value: metadata.minFrameDurationMs != null
                                ? '${metadata.minFrameDurationMs} ms'
                                : 'Unknown',
                          ),
                        ],
                        _MetadataRow(
                          label: 'Valid RIFF/WEBP',
                          value: metadata.isValidRiffWebp ? 'Yes' : 'No',
                        ),
                        _MetadataRow(
                          label: 'RIFF length match',
                          value: metadata.riffMatchesFileLength ? 'Yes' : 'No',
                        ),
                        _MetadataRow(
                          label: 'Trailing bytes',
                          value: metadata.hasTrailingBytes ? 'Yes' : 'No',
                        ),
                        _MetadataRow(
                          label: 'Extra chunks',
                          value: _formatExtraChunks(metadata),
                        ),
                        _MetadataRow(
                          label: 'All chunks',
                          value: metadata.chunks.isEmpty
                              ? 'None'
                              : metadata.chunks.join(', '),
                          isLast: true,
                        ),
                      ],
                    ),
            ),
          ),
          const SizedBox(height: 16),
          OutlinedButton(
            onPressed: () {
              fireHaptic(ref, haptics.select);
              Navigator.of(context).pop();
            },
            child: const Text('Close'),
          ),
        ],
      ),
    );
  }

  String _formatExtraChunks(WebpMetadata m) {
    final extras = <String>[
      if (m.hasExif) 'EXIF',
      if (m.hasXmp) 'XMP',
      if (m.hasIccp) 'ICCP',
    ];
    return extras.isEmpty ? 'None' : extras.join(', ');
  }
}

class _MetadataRow extends StatelessWidget {
  const new({required this.label, required this.value, this.isLast = false});

  final String label;
  final String value;
  final bool isLast;

  @override
  Widget build(BuildContext context) {
    final textTheme = Theme.of(context).textTheme;
    final colorScheme = Theme.of(context).colorScheme;
    return Padding(
      padding: .only(bottom: isLast ? 0 : 8),
      child: Row(
        crossAxisAlignment: .start,
        children: [
          SizedBox(
            width: 132,
            child: Text(
              label,
              style: textTheme.bodySmall?.copyWith(
                color: colorScheme.onSurfaceVariant,
              ),
            ),
          ),
          Expanded(child: SelectableText(value, style: textTheme.bodySmall)),
        ],
      ),
    );
  }
}
