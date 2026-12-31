import 'package:drift/drift.dart';

import 'package:yolker/core/sticker_pack.dart';
import 'package:yolker/data/db/app_database.dart';
import 'package:yolker/data/db/tables/sticker_tables.dart';

part 'packs_dao.g.dart';

@DriftAccessor(tables: [StickerPacks, PackStickers])
class PacksDao extends DatabaseAccessor<AppDatabase> with _$PacksDaoMixin {
  new(super.attachedDatabase);

  Stream<List<StickerPack>> watchPacks() {
    final query = customSelect(
      'SELECT p.id, p.name, p.created_at_utc_ms, p.updated_at_utc_ms, '
      '  (SELECT COUNT(*) FROM pack_stickers ps WHERE ps.pack_id = p.id) '
      '    AS sticker_count, '
      '  (SELECT ps.sticker_key FROM pack_stickers ps '
      '    WHERE ps.pack_id = p.id '
      '    ORDER BY ps.added_at_utc_ms DESC LIMIT 1) AS cover_sticker_key '
      'FROM sticker_packs p '
      'ORDER BY p.updated_at_utc_ms DESC',
      readsFrom: {stickerPacks, packStickers},
    );
    return query.watch().map(
      (rows) => [
        for (final row in rows)
          StickerPack(
            id: row.read<String>('id'),
            name: row.read<String>('name'),
            createdAtUtcMs: row.read<int>('created_at_utc_ms'),
            updatedAtUtcMs: row.read<int>('updated_at_utc_ms'),
            stickerCount: row.read<int>('sticker_count'),
            coverStickerKey: row.readNullable<String>('cover_sticker_key'),
          ),
      ],
    );
  }

  Stream<List<String>> watchStickerKeysForPack(String packId) =>
      (select(packStickers)
            ..where((row) => row.packId.equals(packId))
            ..orderBy([(row) => .desc(row.addedAtUtcMs)]))
          .watch()
          .map((rows) => [for (final row in rows) row.stickerKey]);

  Stream<Set<String>> watchPackIdsForSticker(String stickerKey) =>
      (select(packStickers)..where((row) => row.stickerKey.equals(stickerKey)))
          .watch()
          .map((rows) => {for (final row in rows) row.packId});

  Future<Set<String>> readPackIdsForSticker(String stickerKey) async {
    final rows = await (select(
      packStickers,
    )..where((row) => row.stickerKey.equals(stickerKey))).get();
    return {for (final row in rows) row.packId};
  }

  Future<void> insertPack({
    required String id,
    required String name,
    required int nowUtcMs,
  }) => into(stickerPacks).insert(
    StickerPacksCompanion.insert(
      id: id,
      name: name,
      createdAtUtcMs: nowUtcMs,
      updatedAtUtcMs: nowUtcMs,
    ),
  );

  Future<void> renamePack({
    required String packId,
    required String name,
    required int nowUtcMs,
  }) => (update(stickerPacks)..where((row) => row.id.equals(packId))).write(
    StickerPacksCompanion(name: Value(name), updatedAtUtcMs: Value(nowUtcMs)),
  );

  Future<void> touchPack(String packId, int nowUtcMs) =>
      (update(stickerPacks)..where((row) => row.id.equals(packId))).write(
        StickerPacksCompanion(updatedAtUtcMs: Value(nowUtcMs)),
      );

  Future<void> deletePack(String packId) =>
      (delete(stickerPacks)..where((row) => row.id.equals(packId))).go();

  Future<void> addStickerToPack({
    required String packId,
    required String stickerKey,
    required int nowUtcMs,
  }) => into(packStickers).insert(
    PackStickersCompanion.insert(
      packId: packId,
      stickerKey: stickerKey,
      addedAtUtcMs: nowUtcMs,
    ),
    mode: .insertOrIgnore,
  );

  Future<void> removeStickerFromPack({
    required String packId,
    required String stickerKey,
  }) =>
      (delete(packStickers)..where(
            (row) =>
                row.packId.equals(packId) & row.stickerKey.equals(stickerKey),
          ))
          .go();
}
