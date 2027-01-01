import 'dart:async';
import 'dart:ffi';
import 'dart:io';
import 'dart:isolate';

import 'package:ffi/ffi.dart';
import 'package:path/path.dart' as p;
import 'package:path_provider/path_provider.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/services/saf_media_service.dart';

typedef _CancelNative = Void Function(Int64 generation);
typedef _CancelDart = void Function(int generation);

typedef _NormalizeNative = Int32 Function(
  Pointer<Utf8> inputPath,
  Pointer<Utf8> outputPath,
  Int64 cancelToken,
);
typedef _NormalizeDart = int Function(
  Pointer<Utf8> inputPath,
  Pointer<Utf8> outputPath,
  int cancelToken,
);

typedef _ConvertGifNative = Int32 Function(
  Pointer<Utf8> inputPath,
  Pointer<Utf8> outputPath,
);
typedef _ConvertGifDart = int Function(
  Pointer<Utf8> inputPath,
  Pointer<Utf8> outputPath,
);

/// Pure-Dart replacement for `StickerNormalizer.kt`, calling
/// `libyolker_webp.so` directly over `dart:ffi` inside background isolates.
final class StickerNormalizerService {
  new(this._safMediaService);

  static const String _libName = 'libyolker_webp.so';
  static const String _normCacheDir = 'ime_norm';
  static const int _maxCacheBytes = 50 * 1024 * 1024;

  static const int _statusNormalized = 1;
  static const int _statusOverBudget = 2;

  final SafMediaService _safMediaService;
  final Map<String, Future<String?>> _inFlight = {};
  int _genCounter = 0;

  static _CancelDart? _cancelFn;
  static bool _attemptedCancelLoad = false;

  /// Starts normalizing [uri] in the background while the user views the
  /// preview pane, cancelling older unawaited prewarms.
  Future<void> prewarm(String uri) async {
    final token = ++_genCounter;
    _cancelOlderThan(token);

    final staged = await _safMediaService.stageSticker(uri);
    final stagedPath = switch (staged) {
      Ok(:final value) => value,
      Err() => null,
    };
    if (stagedPath == null) return;

    final stagedFile = File(stagedPath);
    if (!stagedFile.existsSync()) return;
    final sizeBytes = stagedFile.lengthSync();
    final cacheKey = _buildCacheKey(uri, sizeBytes);
    final dir = await _normCacheDirFile();
    final cachedFile = File(p.join(dir.path, '$cacheKey.webp'));
    if (cachedFile.existsSync() && cachedFile.lengthSync() > 0) {
      await cachedFile.setLastModified(DateTime.now());
      return;
    }
    if (_inFlight.containsKey(cacheKey)) return;

    final future = _runNormalize(
      inputPath: stagedPath,
      inputLength: sizeBytes,
      cacheKey: cacheKey,
      cancelToken: token,
    );
    _inFlight[cacheKey] = future;
    future.whenComplete(() => _inFlight.remove(cacheKey)).ignore();
    await future;
  }

  /// Returns a cached/normalized 512x512 WebP path for commit, reusing any
  /// active prewarm for the same sticker. Falls back to [commitStagedPath].
  Future<String> getOrNormalizeForCommit(
    String uri,
    String commitStagedPath,
  ) async {
    final commitFile = File(commitStagedPath);
    if (!commitFile.existsSync()) return commitStagedPath;
    final sizeBytes = commitFile.lengthSync();
    final cacheKey = _buildCacheKey(uri, sizeBytes);
    final dir = await _normCacheDirFile();
    final cachedFile = File(p.join(dir.path, '$cacheKey.webp'));
    if (cachedFile.existsSync() && cachedFile.lengthSync() > 0) {
      await cachedFile.setLastModified(DateTime.now());
      return await _copyToCommitSlot(cachedFile.path, commitStagedPath);
    }

    final existing = _inFlight[cacheKey];
    if (existing != null) {
      final result = await existing;
      if (result != null &&
          File(result).existsSync() &&
          File(result).lengthSync() > 0) {
        return await _copyToCommitSlot(result, commitStagedPath);
      }
    }

    // cancelToken = 0 means non-cancellable user-confirmed send.
    final normalized = await _runNormalize(
      inputPath: commitStagedPath,
      inputLength: sizeBytes,
      cacheKey: cacheKey,
      cancelToken: 0,
    );
    if (normalized != null &&
        File(normalized).existsSync() &&
        File(normalized).lengthSync() > 0) {
      return await _copyToCommitSlot(normalized, commitStagedPath);
    }
    return commitStagedPath;
  }

  /// Converts a staged WebP to an animated GIF (cached in `ime_norm/` and
  /// copied into a unique per-commit file under `ime_commit/`).
  Future<String?> convertToGifForCommit(
    String uri,
    String sourceWebpPath,
  ) async {
    final sourceFile = File(sourceWebpPath);
    if (!sourceFile.existsSync()) return null;
    final dir = await _normCacheDirFile();
    final hash = SafMediaService.fnv1aHex(uri);
    final cacheKey = 'gif_${hash}_${sourceFile.lengthSync()}';
    final cachedGif = File(p.join(dir.path, '$cacheKey.gif'));
    final commitSlot = p.join(
      sourceFile.parent.path,
      'send_${DateTime.now().microsecondsSinceEpoch}.gif',
    );
    if (cachedGif.existsSync() && cachedGif.lengthSync() > 0) {
      await cachedGif.setLastModified(DateTime.now());
      return await _copyToCommitSlot(cachedGif.path, commitSlot);
    }

    final tmpOut = File(
      p.join(dir.path, 'tmp_${DateTime.now().microsecondsSinceEpoch}.gif'),
    );
    final code = await Isolate.run(
      () => _ffiConvertWebpToGif(sourceWebpPath, tmpOut.path),
    );
    if (code == _statusNormalized &&
        tmpOut.existsSync() &&
        tmpOut.lengthSync() > 0) {
      final saved = await _moveIntoCache(tmpOut, cachedGif);
      await _evictIfNeeded(dir);
      return await _copyToCommitSlot(saved.path, commitSlot);
    }
    if (tmpOut.existsSync()) await tmpOut.delete();
    return null;
  }

  Future<String?> _runNormalize({
    required String inputPath,
    required int inputLength,
    required String cacheKey,
    required int cancelToken,
  }) async {
    final dir = await _normCacheDirFile();
    final tmpOut = File(
      p.join(dir.path, 'tmp_${DateTime.now().microsecondsSinceEpoch}.webp'),
    );
    final targetOut = File(p.join(dir.path, '$cacheKey.webp'));
    final code = await Isolate.run(
      () => _ffiNormalizeForWhatsApp(inputPath, tmpOut.path, cancelToken),
    );

    switch (code) {
      case _statusNormalized:
        final saved = await _moveIntoCache(tmpOut, targetOut);
        await _evictIfNeeded(dir);
        return saved.path;
      case _statusOverBudget:
        if (tmpOut.existsSync() &&
            tmpOut.lengthSync() > 0 &&
            tmpOut.lengthSync() < inputLength) {
          final saved = await _moveIntoCache(tmpOut, targetOut);
          await _evictIfNeeded(dir);
          return saved.path;
        }
        if (tmpOut.existsSync()) await tmpOut.delete();
        return null;
      default:
        if (tmpOut.existsSync()) await tmpOut.delete();
        return null;
    }
  }

  static Future<File> _moveIntoCache(File tmp, File target) async {
    try {
      return await tmp.rename(target.path);
    } on FileSystemException {
      final copied = await tmp.copy(target.path);
      if (tmp.existsSync()) await tmp.delete();
      return copied;
    }
  }

  static Future<String> _copyToCommitSlot(
    String sourcePath,
    String commitStagedPath,
  ) async {
    try {
      await File(sourcePath).copy(commitStagedPath);
      return commitStagedPath;
    } on FileSystemException {
      return sourcePath;
    }
  }

  static Future<Directory> _normCacheDirFile() async {
    final temp = await getTemporaryDirectory();
    final dir = Directory(p.join(temp.path, _normCacheDir));
    if (!dir.existsSync()) {
      await dir.create(recursive: true);
    }
    return dir;
  }

  static Future<void> _evictIfNeeded(Directory dir) async {
    final entries = <({File file, int size, DateTime modified})>[];
    var total = 0;
    await for (final entity in dir.list()) {
      if (entity is! File) continue;
      if (p.basename(entity.path).startsWith('tmp_')) continue;
      final stat = entity.statSync();
      total += stat.size;
      entries.add((file: entity, size: stat.size, modified: stat.modified));
    }
    if (total <= _maxCacheBytes) return;
    entries.sort((a, b) => a.modified.compareTo(b.modified));
    for (final entry in entries) {
      if (total <= _maxCacheBytes) break;
      try {
        await entry.file.delete();
        total -= entry.size;
      } on FileSystemException {
        // Ignore transient eviction failures.
      }
    }
  }

  static String _buildCacheKey(String uri, int sizeBytes) =>
      'n_${SafMediaService.fnv1aHex(uri)}_$sizeBytes';

  static void _cancelOlderThan(int generation) {
    if (!Platform.isAndroid) return;
    if (!_attemptedCancelLoad) {
      _attemptedCancelLoad = true;
      _cancelFn = DynamicLibrary.open(
        _libName,
      ).lookupFunction<_CancelNative, _CancelDart>('yolker_cancel_older_than');
    }
    _cancelFn?.call(generation);
  }

  static int _ffiNormalizeForWhatsApp(
    String inputPath,
    String outputPath,
    int cancelToken,
  ) {
    if (!Platform.isAndroid) return -1;
    Pointer<Utf8>? inputPtr;
    Pointer<Utf8>? outputPtr;
    try {
      final fn = DynamicLibrary.open(_libName)
          .lookupFunction<_NormalizeNative, _NormalizeDart>(
            'yolker_normalize_for_whatsapp',
          );
      inputPtr = inputPath.toNativeUtf8();
      outputPtr = outputPath.toNativeUtf8();
      return fn(inputPtr, outputPtr, cancelToken);
    } finally {
      if (inputPtr != null) calloc.free(inputPtr);
      if (outputPtr != null) calloc.free(outputPtr);
    }
  }

  static int _ffiConvertWebpToGif(String inputPath, String outputPath) {
    if (!Platform.isAndroid) return -1;
    Pointer<Utf8>? inputPtr;
    Pointer<Utf8>? outputPtr;
    try {
      final fn = DynamicLibrary.open(_libName)
          .lookupFunction<_ConvertGifNative, _ConvertGifDart>(
            'yolker_convert_webp_to_gif',
          );
      inputPtr = inputPath.toNativeUtf8();
      outputPtr = outputPath.toNativeUtf8();
      return fn(inputPtr, outputPtr);
    } finally {
      if (inputPtr != null) calloc.free(inputPtr);
      if (outputPtr != null) calloc.free(outputPtr);
    }
  }
}
