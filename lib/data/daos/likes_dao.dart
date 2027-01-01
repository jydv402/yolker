import 'package:drift/drift.dart';

import 'package:yolker/data/db/app_database.dart';
import 'package:yolker/data/db/tables/sticker_tables.dart';

part 'likes_dao.g.dart';

@DriftAccessor(tables: [LikedStickers])
class LikesDao extends DatabaseAccessor<AppDatabase> with _$LikesDaoMixin {
  new(super.attachedDatabase);

  Stream<List<String>> watchLikedKeys() =>
      (select(likedStickers)..orderBy([(row) => .desc(row.likedAtUtcMs)]))
          .watch()
          .map((rows) => [for (final row in rows) row.stickerKey]);

  Future<bool> isLiked(String stickerKey) async {
    final row = await (select(
      likedStickers,
    )..where((row) => row.stickerKey.equals(stickerKey))).getSingleOrNull();
    return row != null;
  }

  Future<void> addLike(String stickerKey, int nowUtcMs) => into(likedStickers)
      .insertOnConflictUpdate(
        LikedStickersCompanion.insert(
          stickerKey: stickerKey,
          likedAtUtcMs: nowUtcMs,
        ),
      );

  Future<void> removeLike(String stickerKey) => (delete(
    likedStickers,
  )..where((row) => row.stickerKey.equals(stickerKey))).go();
}
