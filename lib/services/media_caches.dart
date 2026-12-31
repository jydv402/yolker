import 'dart:io';

import 'package:flutter/services.dart';
import 'package:flutter_cache_manager/flutter_cache_manager.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:path/path.dart' as p;
import 'package:path_provider/path_provider.dart';
import 'package:pool/pool.dart';
import 'package:saf_stream/saf_stream.dart';
import 'package:yolker/core/app_failure.dart';
import 'package:yolker/core/result.dart';

/// Disk cache for staged SAF media files (images, videos, voice notes).
final mediaCacheManagerProvider = Provider<CacheManager>(
  (ref) => CacheManager(
    Config(
      'yolkerMediaCache',
      stalePeriod: const Duration(days: 7),
      maxNrOfCacheObjects: 80,
    ),
  ),
);

/// Separate disk cache for small video thumbnail JPEGs so large videos never
/// evict thumbnails.
final videoThumbCacheManagerProvider = Provider<CacheManager>(
  (ref) => CacheManager(
    Config(
      'yolkerThumbCache',
      stalePeriod: const Duration(days: 30),
      maxNrOfCacheObjects: 300,
    ),
  ),
);

/// Concurrency limiter shared across background thumbnail extractions.
final videoThumbPoolProvider = Provider<Pool>((ref) {
  final pool = Pool(3);
  ref.onDispose(() => pool.close().ignore());
  return pool;
});

/// Concurrency limiter shared across voice note duration reads.
final voiceDurationPoolProvider = Provider<Pool>((ref) {
  final pool = Pool(3);
  ref.onDispose(() => pool.close().ignore());
  return pool;
});

/// In-memory cache of parsed voice note durations across tab switches.
final voiceNoteDurationsProvider =
    NotifierProvider<VoiceNoteDurationsNotifier, Map<String, Duration>>(
      VoiceNoteDurationsNotifier.new,
    );

class VoiceNoteDurationsNotifier extends Notifier<Map<String, Duration>> {
  @override
  Map<String, Duration> build() => const {};

  void setDuration(String uri, Duration duration) {
    if (duration <= .zero || state[uri] == duration) return;
    state = {...state, uri: duration};
  }
}

final mediaCacheServiceProvider = Provider<MediaCacheService>(
  (ref) =>
      MediaCacheService(cacheManager: ref.watch(mediaCacheManagerProvider)),
);

/// Stages Android SAF `content://` URIs into [mediaCacheManagerProvider] via a
/// temporary file and [CacheManager.putFileStream] so large videos never load
/// into memory.
final class MediaCacheService {
  new({required this._cacheManager, SafStream? safStream})
    : _safStream = safStream ?? SafStream();

  static const Duration _maxAge = Duration(days: 7);

  final CacheManager _cacheManager;
  final SafStream _safStream;
  final Map<String, Future<Result<String, AppFailure>>> _inFlight = {};
  int _tempSeq = 0;

  Future<Result<String, AppFailure>> stageMedia(String uri, String ext) {
    final safeExt = ext.toLowerCase().replaceAll(RegExp('[^a-z0-9]'), '');
    final fileExt = safeExt.isEmpty ? 'bin' : safeExt;
    final key = 'media:$uri';

    final existing = _inFlight[key];
    if (existing != null) return existing;

    final future = _stageUncached(uri, key, fileExt);
    _inFlight[key] = future;
    future.whenComplete(() => _inFlight.remove(key)).ignore();
    return future;
  }

  Future<Result<String, AppFailure>> _stageUncached(
    String uri,
    String key,
    String fileExt,
  ) async {
    final cached = await _cacheManager.getFileFromCache(key);
    if (cached != null &&
        cached.file.existsSync() &&
        cached.file.lengthSync() > 0) {
      return Ok(cached.file.path);
    }

    final tempDir = await getTemporaryDirectory();
    final stamp = DateTime.now().microsecondsSinceEpoch;
    final tempFile = File(
      p.join(tempDir.path, 'yolker_stage_${stamp}_${_tempSeq++}.$fileExt'),
    );
    try {
      await _safStream.copyToLocalFile(uri, tempFile.path);
      if (!tempFile.existsSync() || tempFile.lengthSync() <= 0) {
        return const Err(FileUnavailableFailure());
      }
      final stored = await _cacheManager.putFileStream(
        key,
        tempFile.openRead(),
        fileExtension: fileExt,
        maxAge: _maxAge,
      );
      return Ok(stored.path);
    } on PlatformException catch (e) {
      return Err(PlatformIoFailure(e.message));
    } on FileSystemException catch (e) {
      return Err(PlatformIoFailure(e.message));
    } finally {
      if (tempFile.existsSync()) {
        await tempFile.delete();
      }
    }
  }
}
