import 'dart:io';

import 'package:fc_native_video_thumbnail/fc_native_video_thumbnail.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:liquid_glass_easy/liquid_glass_easy.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/core/media_file.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/services/media_caches.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/theme/ios_glass_style.dart';
import 'package:yolker/theme/motion_widgets.dart';

/// Shared rounded thumbnail tile for image and video media items backed by
/// `flutter_cache_manager` and a bounded `pool`.
class MediaThumbnailTile extends ConsumerStatefulWidget {
  const new({
    required this.media,
    required this.onTap,
    super.key,
    this.borderRadius = 24,
    this.cacheWidth = 260,
  });

  final MediaFile media;
  final VoidCallback onTap;
  final double borderRadius;
  final int cacheWidth;

  @override
  ConsumerState<MediaThumbnailTile> createState() => _MediaThumbnailTileState();
}

class _MediaThumbnailTileState extends ConsumerState<MediaThumbnailTile> {
  static final FcNativeVideoThumbnail _thumbnailPlugin =
      FcNativeVideoThumbnail();
  static const int _thumbnailMaxDimension = 320;
  static const int _thumbnailQuality = 82;

  String? _filePath;
  bool _hasFailed = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void didUpdateWidget(covariant MediaThumbnailTile oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.media.uri != widget.media.uri ||
        oldWidget.media.lastModifiedMs != widget.media.lastModifiedMs) {
      _filePath = null;
      _hasFailed = false;
      _load();
    }
  }

  void _load() {
    final media = widget.media;
    final future = media.kind == .video
        ? _loadVideoThumbnailPath(media)
        : _loadImagePath(media);
    future.then((path) {
      if (!mounted || widget.media.uri != media.uri) return;
      setState(() {
        _filePath = path;
        _hasFailed = path == null;
      });
    }).ignore();
  }

  Future<String?> _loadImagePath(MediaFile media) async {
    final result = await ref
        .read(mediaCacheServiceProvider)
        .stageMedia(media.uri, media.extension);
    return switch (result) {
      Ok(:final value) => value,
      Err() => null,
    };
  }

  Future<String?> _loadVideoThumbnailPath(MediaFile media) async {
    final cache = ref.read(videoThumbCacheManagerProvider);
    final pool = ref.read(videoThumbPoolProvider);
    final mediaCache = ref.read(mediaCacheServiceProvider);
    final key = 'thumb:${media.uri}|${media.lastModifiedMs}';

    final cached = await cache.getFileFromCache(key);
    if (cached != null &&
        cached.file.existsSync() &&
        cached.file.lengthSync() > 0) {
      return cached.file.path;
    }

    return await pool.withResource(() async {
      final rechecked = await cache.getFileFromCache(key);
      if (rechecked != null &&
          rechecked.file.existsSync() &&
          rechecked.file.lengthSync() > 0) {
        return rechecked.file.path;
      }

      var bytes = await _tryExtractBytes(srcFile: media.uri, srcFileUri: true);
      if (bytes == null) {
        final staged = await mediaCache.stageMedia(media.uri, media.extension);
        if (staged case Ok(:final value)) {
          bytes = await _tryExtractBytes(srcFile: value, srcFileUri: false);
        }
      }
      if (bytes == null || bytes.isEmpty) return null;

      final stored = await cache.putFile(key, bytes, fileExtension: 'jpg');
      return stored.path;
    });
  }

  Future<Uint8List?> _tryExtractBytes({
    required String srcFile,
    required bool srcFileUri,
  }) async {
    try {
      return await _thumbnailPlugin.saveThumbnailToBytes(
        srcFile: srcFile,
        srcFileUri: srcFileUri,
        width: _thumbnailMaxDimension,
        height: _thumbnailMaxDimension,
        quality: _thumbnailQuality,
      );
    } on PlatformException {
      return null;
    } on MissingPluginException {
      return null;
    }
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final haptics = HapticTheme.of(context);
    final isVideo = widget.media.kind == .video;
    final path = _filePath;

    return Semantics(
      button: true,
      label: isVideo
          ? 'Play video ${widget.media.displayName}'
          : 'Open ${widget.media.displayName}',
      child: PressableScale(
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
          child: ClipRRect(
            borderRadius: .all(.circular(widget.borderRadius)),
            child: Stack(
              fit: .expand,
              children: [
                if (path != null)
                  Image.file(
                    File(path),
                    fit: .cover,
                    cacheWidth: widget.cacheWidth,
                    gaplessPlayback: true,
                    errorBuilder: (_, _, _) => isVideo
                        ? const SizedBox.shrink()
                        : const Icon(Icons.broken_image_rounded),
                  )
                else if (!isVideo && _hasFailed)
                  const Center(child: Icon(Icons.broken_image_rounded)),
                if (isVideo)
                  const Center(
                    child: IgnorePointer(
                      child: ExcludeSemantics(child: _LiquidGlassPlayBadge()),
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

class _LiquidGlassPlayBadge extends StatelessWidget {
  const new();

  static final LiquidGlassStyle _style = buildIosGlassStyle(
    isDark: true,
    blurOverride: 6,
  );

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: 44,
      height: 44,
      child: LiquidGlassLens(
        style: _style,
        child: const Center(
          child: Icon(Icons.play_arrow_rounded, size: 26, color: Colors.white),
        ),
      ),
    );
  }
}
