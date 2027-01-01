import 'dart:io';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:video_player/video_player.dart';
import 'package:yolker/core/date_grouping.dart';
import 'package:yolker/core/media_file.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/services/media_caches.dart';
import 'package:yolker/theme/haptic_theme.dart';

class MediaViewerSheet extends ConsumerStatefulWidget {
  const new({required this.media, super.key});

  final MediaFile media;

  @override
  ConsumerState<MediaViewerSheet> createState() => _MediaViewerSheetState();
}

class _MediaViewerSheetState extends ConsumerState<MediaViewerSheet> {
  String? _filePath;
  bool _hasFailed = false;
  VideoPlayerController? _videoController;

  @override
  void initState() {
    super.initState();
    _load().ignore();
  }

  Future<void> _load() async {
    final result = await ref
        .read(mediaCacheServiceProvider)
        .stageMedia(widget.media.uri, widget.media.extension);
    if (!mounted) return;
    switch (result) {
      case Ok(:final value):
        setState(() => _filePath = value);
        if (widget.media.kind == .video) {
          final controller = VideoPlayerController.file(File(value));
          try {
            await controller.initialize();
            await controller.setLooping(true);
            await controller.play();
            if (!mounted) {
              await controller.dispose();
              return;
            }
            setState(() => _videoController = controller);
          } on Exception {
            await controller.dispose();
            if (mounted) setState(() => _hasFailed = true);
          }
        }
      case Err():
        setState(() => _hasFailed = true);
    }
  }

  @override
  void dispose() {
    _videoController?.dispose().ignore();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;
    final haptics = HapticTheme.of(context);
    final controller = _videoController;

    return DraggableScrollableSheet(
      expand: false,
      initialChildSize: 0.72,
      minChildSize: 0.45,
      maxChildSize: 0.96,
      builder: (_, scrollController) => ListView(
        controller: scrollController,
        padding: const .fromLTRB(20, 0, 20, 24),
        children: [
          DecoratedBox(
            decoration: BoxDecoration(
              color: colorScheme.surfaceContainer,
              borderRadius: const .all(.circular(24)),
              border: .all(color: colorScheme.outlineVariant),
            ),
            child: ClipRRect(
              borderRadius: const .all(.circular(24)),
              child: ConstrainedBox(
                constraints: const BoxConstraints(
                  minHeight: 240,
                  maxHeight: 420,
                ),
                child: Center(
                  child: switch ((
                    widget.media.kind,
                    _filePath,
                    controller,
                    _hasFailed,
                  )) {
                    (_, _, _, true) => const Icon(
                      Icons.broken_image_rounded,
                      size: 48,
                    ),
                    (.image, final path?, _, false) => Image.file(
                      File(path),
                      fit: .contain,
                      errorBuilder: (_, _, _) =>
                          const Icon(Icons.broken_image_rounded, size: 48),
                    ),
                    (.video, _, final vc?, false) => AspectRatio(
                      aspectRatio: vc.value.aspectRatio,
                      child: VideoPlayer(vc),
                    ),
                    _ => const CircularProgressIndicator(),
                  },
                ),
              ),
            ),
          ),
          if (controller != null) ...[
            const SizedBox(height: 12),
            ValueListenableBuilder<VideoPlayerValue>(
              valueListenable: controller,
              builder: (_, value, _) {
                final totalMs = value.duration.inMilliseconds;
                final posMs = value.position.inMilliseconds.clamp(
                  0,
                  totalMs > 0 ? totalMs : 1,
                );
                return Row(
                  children: [
                    IconButton.filledTonal(
                      onPressed: () {
                        fireHaptic(ref, haptics.select);
                        if (value.isPlaying) {
                          controller.pause().ignore();
                        } else {
                          controller.play().ignore();
                        }
                      },
                      icon: Icon(
                        value.isPlaying
                            ? Icons.pause_rounded
                            : Icons.play_arrow_rounded,
                      ),
                    ),
                    Expanded(
                      child: Slider(
                        value: posMs.toDouble(),
                        max: (totalMs > 0 ? totalMs : 1).toDouble(),
                        onChanged: totalMs > 0
                            ? (v) => controller
                                  .seekTo(Duration(milliseconds: v.round()))
                                  .ignore()
                            : null,
                      ),
                    ),
                    Text(
                      _formatDuration(value.position),
                      style: textTheme.labelSmall?.copyWith(
                        fontFeatures: const [.tabularFigures()],
                      ),
                    ),
                  ],
                );
              },
            ),
          ],
          const SizedBox(height: 14),
          Text(
            widget.media.displayName,
            textAlign: .center,
            style: textTheme.titleSmall,
          ),
          const SizedBox(height: 4),
          Text(
            _buildSubtitle(widget.media),
            textAlign: .center,
            style: textTheme.bodySmall?.copyWith(
              color: colorScheme.onSurfaceVariant,
            ),
          ),
          const SizedBox(height: 16),
          OutlinedButton(
            onPressed: () {
              fireHaptic(ref, haptics.select);
              Navigator.of(context).pop();
            },
            style: OutlinedButton.styleFrom(
              minimumSize: const .fromHeight(48),
              shape: const StadiumBorder(),
            ),
            child: const Text('Close'),
          ),
        ],
      ),
    );
  }

  static String _buildSubtitle(MediaFile item) {
    final kb = (item.sizeBytes / 1024).toStringAsFixed(1);
    return '$kb KB • ${formatDayHeader(item.lastModifiedMs)}';
  }

  static String _formatDuration(Duration d) {
    final m = d.inMinutes;
    final s = d.inSeconds.remainder(60).toString().padLeft(2, '0');
    return '$m:$s';
  }
}
