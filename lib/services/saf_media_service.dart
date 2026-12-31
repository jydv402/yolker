import 'dart:io';

import 'package:flutter/services.dart';
import 'package:path/path.dart' as p;
import 'package:path_provider/path_provider.dart';
import 'package:saf_stream/saf_stream.dart';
import 'package:saf_util/saf_util.dart';
import 'package:yolker/core/app_failure.dart';
import 'package:yolker/core/media_file.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/core/sticker.dart';

/// Dart implementation of all Android Storage Access Framework operations
/// previously implemented in `PlatformBridge.kt`.
final class SafMediaService {
  new({SafUtil? safUtil, SafStream? safStream})
    : _safUtil = safUtil ?? SafUtil(),
      _safStream = safStream ?? SafStream();

  static const String _initialMediaUri =
      'content://com.android.externalstorage.documents/document/'
      'primary%3AAndroid%2Fmedia%2Fcom.whatsapp%2FWhatsApp%2FMedia';
  static const String _stickersSubfolder = 'WhatsApp Stickers';
  static const String _statusesSubfolder = '.Statuses';
  static const String _videoNotesSubfolder = 'WhatsApp Video Notes';
  static const String _voiceNotesSubfolder = 'WhatsApp Voice Notes';
  static const String _imeCacheDir = 'ime_commit';
  static const Duration _cacheTtl = Duration(hours: 1);

  static const Set<String> _requiredSubfolders = {
    _stickersSubfolder,
    _statusesSubfolder,
    _videoNotesSubfolder,
    _voiceNotesSubfolder,
  };

  final SafUtil _safUtil;
  final SafStream _safStream;
  final Map<String, String> _stagedPathsByUri = {};
  int _commitSeq = 0;

  Future<Result<String, AppFailure>> pickMediaFolder() async {
    try {
      final picked = await _safUtil.pickDirectory(
        initialUri: _initialMediaUri,
        writePermission: false,
        persistablePermission: true,
      );
      if (picked == null) return const Err(FolderCancelledFailure());

      if (picked.name.toLowerCase() != 'media') {
        await _releaseQuietly(picked.uri);
        return Err(WrongFolderFailure(picked.name));
      }

      final children = await _safUtil.list(picked.uri);
      final hasExpectedSubfolder = children.any(
        (entry) => entry.isDir && _requiredSubfolders.contains(entry.name),
      );
      if (!hasExpectedSubfolder) {
        await _releaseQuietly(picked.uri);
        return Err(MissingSubfoldersFailure(picked.name));
      }
      return Ok(picked.uri);
    } on PlatformException catch (e) {
      if (e.code.toLowerCase().contains('perm') ||
          (e.message?.toLowerCase().contains('permission') ?? false)) {
        return Err(PermissionFailure(e.message));
      }
      return Err(PlatformIoFailure(e.message));
    }
  }

  Future<Result<bool, AppFailure>> hasFolderAccess(String treeUri) async {
    try {
      final hasGrant = await _safUtil.hasPersistedPermission(treeUri);
      if (!hasGrant) return const Ok(false);
      final stat = await _safUtil.stat(treeUri, true);
      return Ok(stat?.name.toLowerCase() == 'media');
    } on PlatformException catch (e) {
      return Err(PlatformIoFailure(e.message));
    }
  }

  Future<Result<List<Sticker>, AppFailure>> listStickers(String treeUri) async {
    try {
      final subdirs = await _listSubdirs(treeUri);
      final stickersDirUri = subdirs[_stickersSubfolder];
      if (stickersDirUri == null) return const Ok([]);

      final entries = await _safUtil.list(stickersDirUri);
      final stickers = <Sticker>[
        for (final entry in entries)
          if (!entry.isDir &&
              entry.length > 0 &&
              entry.name.toLowerCase().endsWith('.webp'))
            Sticker(
              uri: entry.uri,
              displayName: entry.name,
              lastModifiedMs: entry.lastModified,
            ),
      ]..sort((a, b) => b.lastModifiedMs.compareTo(a.lastModifiedMs));
      return Ok(stickers);
    } on PlatformException catch (e) {
      return Err(PlatformIoFailure(e.message));
    }
  }

  Future<Result<List<MediaFile>, AppFailure>> listMedia(
    String treeUri,
    MediaFolder folder,
  ) async {
    try {
      final subdirs = await _listSubdirs(treeUri);
      final rootDirUri = switch (folder) {
        .statuses => subdirs[_statusesSubfolder],
        .videoNotes => subdirs[_videoNotesSubfolder],
        .voiceNotes => subdirs[_voiceNotesSubfolder],
      };
      if (rootDirUri == null) return const Ok([]);

      final items = <MediaFile>[];
      await _collectMediaInFolder(rootDirUri, '', folder, items);
      if (folder != .statuses) {
        final weekDirs = await _listSubdirs(rootDirUri);
        for (final entry in weekDirs.entries) {
          await _collectMediaInFolder(entry.value, entry.key, folder, items);
        }
      }
      items.sort((a, b) => b.lastModifiedMs.compareTo(a.lastModifiedMs));
      return Ok(items);
    } on PlatformException catch (e) {
      return Err(PlatformIoFailure(e.message));
    }
  }

  Future<Result<String, AppFailure>> stageSticker(String uri) =>
      _stageCached(uri, prefix: 'stk', ext: 'webp');

  Future<Result<String, AppFailure>> stageMedia(String uri, String ext) =>
      _stageCached(uri, prefix: 'media', ext: ext);

  /// Copies [uri] into a unique per-commit file under `cacheDir/ime_commit/`
  /// so receiving apps never collide on URI caches or in-flight reads.
  Future<Result<String, AppFailure>> stageForCommit(
    String uri, {
    String ext = 'webp',
  }) async {
    try {
      final dir = await _prepareCacheDir();
      final id = '${DateTime.now().millisecondsSinceEpoch}_${++_commitSeq}';
      final outPath = p.join(dir.path, 'send_$id.$ext');
      final copied = await _copyUriToFile(uri, outPath);
      if (!copied) return const Err(FileUnavailableFailure());
      return Ok(outPath);
    } on PlatformException catch (e) {
      return Err(PlatformIoFailure(e.message));
    } on FileSystemException catch (e) {
      return Err(PlatformIoFailure(e.message));
    }
  }

  Future<Result<String, AppFailure>> _stageCached(
    String uri, {
    required String prefix,
    required String ext,
  }) async {
    final cached = _stagedPathsByUri[uri];
    if (cached != null) {
      final cachedFile = File(cached);
      if (cachedFile.existsSync() && cachedFile.lengthSync() > 0) {
        return Ok(cached);
      }
      _stagedPathsByUri.remove(uri);
    }

    try {
      final dir = await _prepareCacheDir();
      final hash = fnv1aHex(uri);
      final outPath = p.join(dir.path, '${prefix}_$hash.$ext');
      final outFile = File(outPath);
      if (outFile.existsSync() && outFile.lengthSync() > 0) {
        await outFile.setLastModified(DateTime.now());
        _stagedPathsByUri[uri] = outPath;
        return Ok(outPath);
      }
      final copied = await _copyUriToFile(uri, outPath);
      if (!copied) return const Err(FileUnavailableFailure());
      _stagedPathsByUri[uri] = outPath;
      return Ok(outPath);
    } on PlatformException catch (e) {
      return Err(PlatformIoFailure(e.message));
    } on FileSystemException catch (e) {
      return Err(PlatformIoFailure(e.message));
    }
  }

  Future<bool> _copyUriToFile(String uri, String destPath) async {
    final outFile = File(destPath);
    try {
      await _safStream.copyToLocalFile(uri, destPath);
      if (outFile.existsSync() && outFile.lengthSync() > 0) {
        return true;
      }
      if (outFile.existsSync()) await outFile.delete();
      return false;
    } on PlatformException {
      if (outFile.existsSync()) await outFile.delete();
      return false;
    } on FileSystemException {
      if (outFile.existsSync()) await outFile.delete();
      return false;
    }
  }

  Future<Directory> _prepareCacheDir() async {
    final temp = await getTemporaryDirectory();
    final dir = Directory(p.join(temp.path, _imeCacheDir));
    if (!dir.existsSync()) {
      await dir.create(recursive: true);
    }
    final cutoff = DateTime.now().subtract(_cacheTtl);
    await for (final entity in dir.list()) {
      if (entity is! File) continue;
      final stat = entity.statSync();
      if (stat.modified.isBefore(cutoff)) {
        try {
          await entity.delete();
        } on FileSystemException {
          // Ignore transient cleanup failures.
        }
      }
    }
    return dir;
  }

  Future<Map<String, String>> _listSubdirs(String parentUri) async {
    final entries = await _safUtil.list(parentUri);
    return {
      for (final entry in entries)
        if (entry.isDir) entry.name: entry.uri,
    };
  }

  Future<void> _collectMediaInFolder(
    String parentUri,
    String groupLabel,
    MediaFolder folder,
    List<MediaFile> out,
  ) async {
    try {
      final entries = await _safUtil.list(parentUri);
      for (final entry in entries) {
        if (entry.isDir || entry.length <= 0) continue;
        final kind = _classifyMediaKind(entry.name, folder);
        if (kind == null) continue;
        out.add(
          MediaFile(
            uri: entry.uri,
            displayName: entry.name,
            kind: kind,
            sizeBytes: entry.length,
            lastModifiedMs: entry.lastModified,
            groupLabel: groupLabel,
          ),
        );
      }
    } on PlatformException {
      // Skip unreadable subfolders without failing the whole listing.
    }
  }

  Future<void> _releaseQuietly(String uri) async {
    try {
      await _safUtil.releasePersistedPermission(uri);
    } on PlatformException {
      // Best-effort cleanup for rejected folders.
    }
  }

  static MediaKind? _classifyMediaKind(String name, MediaFolder folder) {
    final lower = name.toLowerCase();
    return switch (folder) {
      .statuses =>
        lower.endsWith('.jpg') ||
                lower.endsWith('.jpeg') ||
                lower.endsWith('.png')
            ? .image
            : lower.endsWith('.mp4')
            ? .video
            : null,
      .videoNotes => lower.endsWith('.mp4') ? .video : null,
      .voiceNotes => lower.endsWith('.opus') ? .audio : null,
    };
  }

  /// Deterministic FNV-1a 32-bit hex digest for stable cache filenames.
  static String fnv1aHex(String input) {
    var hash = 0x811c9dc5;
    for (final unit in input.codeUnits) {
      hash ^= unit;
      hash = (hash * 0x01000193) & 0xFFFFFFFF;
    }
    return hash.toRadixString(16).padLeft(8, '0');
  }
}
