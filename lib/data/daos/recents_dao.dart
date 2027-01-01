import 'package:drift/drift.dart';

import 'package:yolker/data/db/app_database.dart';
import 'package:yolker/data/db/tables/sticker_tables.dart';

part 'recents_dao.g.dart';

@DriftAccessor(tables: [RecentStickers])
class RecentsDao extends DatabaseAccessor<AppDatabase> with _$RecentsDaoMixin {
  new(super.attachedDatabase);

  Stream<List<String>> watchRecentKeys(int limit) =>
      (select(recentStickers)
            ..orderBy([(row) => .desc(row.lastUsedAtUtcMs)])
            ..limit(limit))
          .watch()
          .map((rows) => [for (final row in rows) row.stickerKey]);

  Future<void> upsertRecent(String stickerKey, int nowUtcMs) =>
      into(recentStickers).insertOnConflictUpdate(
        RecentStickersCompanion.insert(
          stickerKey: stickerKey,
          lastUsedAtUtcMs: nowUtcMs,
        ),
      );

  Future<void> pruneToLimit(int limit) => customStatement(
    'DELETE FROM recent_stickers '
    'WHERE sticker_key NOT IN ('
    '  SELECT sticker_key FROM recent_stickers '
    '  ORDER BY last_used_at_utc_ms DESC '
    '  LIMIT ? '
    ')',
    [limit],
  );
}
