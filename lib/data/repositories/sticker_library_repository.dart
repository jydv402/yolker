import 'dart:math';

import 'package:drift/native.dart';
import 'package:yolker/core/app_failure.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/core/sticker_pack.dart';
import 'package:yolker/data/db/app_database.dart';

const int maxRecentStickers = 60;
const int maxPackNameLength = 48;

/// Single source of truth and single write path for sticker likes, recents,
/// and custom packs.
class StickerLibraryRepository {
  new(this._db, {int Function()? nowUtcMs})
    : _nowUtcMs = nowUtcMs ?? _defaultNowUtcMs;

  final AppDatabase _db;
  final int Function() _nowUtcMs;
  final Random _random = Random.secure();

  static int _defaultNowUtcMs() =>
      DateTime.now().toUtc().millisecondsSinceEpoch;

  Stream<List<String>> watchLikedKeysOrdered() => _db.likesDao.watchLikedKeys();

  Stream<Set<String>> watchLikedKeys() =>
      _db.likesDao.watchLikedKeys().map((keys) => keys.toSet());

  Stream<List<String>> watchRecentKeys() =>
      _db.recentsDao.watchRecentKeys(maxRecentStickers);

  Stream<List<StickerPack>> watchPacks() => _db.packsDao.watchPacks();

  Stream<List<String>> watchPackStickerKeys(String packId) =>
      _db.packsDao.watchStickerKeysForPack(packId);

  Stream<Set<String>> watchPackIdsForSticker(String stickerKey) =>
      _db.packsDao.watchPackIdsForSticker(stickerKey);

  Future<Result<bool, AppFailure>> toggleLike(String stickerKey) async {
    try {
      final isNowLiked = await _db.transaction(() async {
        final liked = await _db.likesDao.isLiked(stickerKey);
        if (liked) {
          await _db.likesDao.removeLike(stickerKey);
          return false;
        }
        await _db.likesDao.addLike(stickerKey, _nowUtcMs());
        return true;
      });
      return Ok(isNowLiked);
    } on Object catch (error) {
      return Err(_mapError(error));
    }
  }

  Future<Result<void, AppFailure>> setLikes(
    Iterable<String> stickerKeys, {
    required bool isLiked,
  }) async {
    try {
      final nowMs = _nowUtcMs();
      await _db.transaction(() async {
        for (final key in stickerKeys) {
          if (isLiked) {
            await _db.likesDao.addLike(key, nowMs);
          } else {
            await _db.likesDao.removeLike(key);
          }
        }
      });
      return const Ok(null);
    } on Object catch (error) {
      return Err(_mapError(error));
    }
  }

  Future<Result<void, AppFailure>> recordRecent(String stickerKey) async {
    try {
      final nowMs = _nowUtcMs();
      await _db.transaction(() async {
        await _db.recentsDao.upsertRecent(stickerKey, nowMs);
        await _db.recentsDao.pruneToLimit(maxRecentStickers);
      });
      return const Ok(null);
    } on Object catch (error) {
      return Err(_mapError(error));
    }
  }

  Future<Result<String, AppFailure>> createPack(String rawName) async {
    final name = rawName.trim();
    if (name.isEmpty || name.length > maxPackNameLength) {
      return const Err(StorageFailure('Pack name must be 1–48 characters.'));
    }
    try {
      final nowMs = _nowUtcMs();
      final id = _generatePackId(nowMs);
      await _db.transaction(() async {
        await _db.packsDao.insertPack(id: id, name: name, nowUtcMs: nowMs);
      });
      return Ok(id);
    } on Object catch (error) {
      return Err(_mapError(error));
    }
  }

  Future<Result<void, AppFailure>> renamePack(
    String packId,
    String rawName,
  ) async {
    final name = rawName.trim();
    if (name.isEmpty || name.length > maxPackNameLength) {
      return const Err(StorageFailure('Pack name must be 1–48 characters.'));
    }
    try {
      final nowMs = _nowUtcMs();
      await _db.transaction(() async {
        await _db.packsDao.renamePack(
          packId: packId,
          name: name,
          nowUtcMs: nowMs,
        );
      });
      return const Ok(null);
    } on Object catch (error) {
      return Err(_mapError(error));
    }
  }

  Future<Result<void, AppFailure>> deletePack(String packId) async {
    try {
      await _db.transaction(() async {
        await _db.packsDao.deletePack(packId);
      });
      return const Ok(null);
    } on Object catch (error) {
      return Err(_mapError(error));
    }
  }

  Future<Result<void, AppFailure>> setStickerPacks(
    String stickerKey,
    Set<String> targetPackIds,
  ) async {
    try {
      final nowMs = _nowUtcMs();
      await _db.transaction(() async {
        final existing = await _db.packsDao.readPackIdsForSticker(stickerKey);
        for (final packId in targetPackIds.difference(existing)) {
          await _db.packsDao.addStickerToPack(
            packId: packId,
            stickerKey: stickerKey,
            nowUtcMs: nowMs,
          );
          await _db.packsDao.touchPack(packId, nowMs);
        }
        for (final packId in existing.difference(targetPackIds)) {
          await _db.packsDao.removeStickerFromPack(
            packId: packId,
            stickerKey: stickerKey,
          );
          await _db.packsDao.touchPack(packId, nowMs);
        }
      });
      return const Ok(null);
    } on Object catch (error) {
      return Err(_mapError(error));
    }
  }

  Future<Result<void, AppFailure>> addStickersToPack(
    String packId,
    Iterable<String> stickerKeys,
  ) async {
    try {
      final nowMs = _nowUtcMs();
      await _db.transaction(() async {
        for (final key in stickerKeys) {
          await _db.packsDao.addStickerToPack(
            packId: packId,
            stickerKey: key,
            nowUtcMs: nowMs,
          );
        }
        await _db.packsDao.touchPack(packId, nowMs);
      });
      return const Ok(null);
    } on Object catch (error) {
      return Err(_mapError(error));
    }
  }

  Future<Result<void, AppFailure>> removeStickerFromPack(
    String packId,
    String stickerKey,
  ) async {
    try {
      final nowMs = _nowUtcMs();
      await _db.transaction(() async {
        await _db.packsDao.removeStickerFromPack(
          packId: packId,
          stickerKey: stickerKey,
        );
        await _db.packsDao.touchPack(packId, nowMs);
      });
      return const Ok(null);
    } on Object catch (error) {
      return Err(_mapError(error));
    }
  }

  String _generatePackId(int nowMs) {
    final suffix = _random
        .nextInt(0xFFFFFFFF)
        .toRadixString(16)
        .padLeft(8, '0');
    return 'pack_${nowMs}_$suffix';
  }

  AppFailure _mapError(Object error) {
    if (error is SqliteException) {
      final isUnique =
          error.extendedResultCode == 2067 ||
          error.message.contains('UNIQUE constraint failed');
      if (isUnique) return DuplicatePackNameFailure(error.message);
      return StorageFailure(error.message);
    }
    return StorageFailure(error.toString());
  }
}
