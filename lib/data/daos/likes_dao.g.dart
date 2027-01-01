// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'likes_dao.dart';

// ignore_for_file: type=lint
mixin _$LikesDaoMixin on DatabaseAccessor<AppDatabase> {
  $LikedStickersTable get likedStickers => attachedDatabase.likedStickers;
  LikesDaoManager get managers => LikesDaoManager(this);
}

class LikesDaoManager {
  final _$LikesDaoMixin _db;
  LikesDaoManager(this._db);
  $$LikedStickersTableTableManager get likedStickers =>
      $$LikedStickersTableTableManager(_db.attachedDatabase, _db.likedStickers);
}
