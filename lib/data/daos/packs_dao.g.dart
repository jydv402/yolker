// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'packs_dao.dart';

// ignore_for_file: type=lint
mixin _$PacksDaoMixin on DatabaseAccessor<AppDatabase> {
  $StickerPacksTable get stickerPacks => attachedDatabase.stickerPacks;
  $PackStickersTable get packStickers => attachedDatabase.packStickers;
  PacksDaoManager get managers => PacksDaoManager(this);
}

class PacksDaoManager {
  final _$PacksDaoMixin _db;
  PacksDaoManager(this._db);
  $$StickerPacksTableTableManager get stickerPacks =>
      $$StickerPacksTableTableManager(_db.attachedDatabase, _db.stickerPacks);
  $$PackStickersTableTableManager get packStickers =>
      $$PackStickersTableTableManager(_db.attachedDatabase, _db.packStickers);
}
