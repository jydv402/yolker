import 'package:drift/drift.dart';

import 'package:yolker/data/daos/likes_dao.dart';
import 'package:yolker/data/daos/packs_dao.dart';
import 'package:yolker/data/daos/recents_dao.dart';
import 'package:yolker/data/db/tables/sticker_tables.dart';

part 'app_database.g.dart';

@DriftDatabase(
  tables: [LikedStickers, RecentStickers, StickerPacks, PackStickers],
  daos: [LikesDao, RecentsDao, PacksDao],
)
class AppDatabase extends _$AppDatabase {
  new(super.e);

  @override
  int get schemaVersion => 1;

  @override
  MigrationStrategy get migration => MigrationStrategy(
    onCreate: (m) => m.createAll(),
    beforeOpen: (_) async {
      await customStatement('PRAGMA foreign_keys = ON;');
      await customStatement(
        'CREATE UNIQUE INDEX IF NOT EXISTS ux_sticker_packs_name '
        'ON sticker_packs (LOWER(name));',
      );
      await customStatement(
        'CREATE INDEX IF NOT EXISTS idx_recent_stickers_time '
        'ON recent_stickers (last_used_at_utc_ms DESC);',
      );
      await customStatement(
        'CREATE INDEX IF NOT EXISTS idx_pack_stickers_sticker '
        'ON pack_stickers (sticker_key);',
      );
      await customStatement(
        'CREATE INDEX IF NOT EXISTS idx_pack_stickers_pack_added '
        'ON pack_stickers (pack_id, added_at_utc_ms DESC);',
      );
    },
  );
}
