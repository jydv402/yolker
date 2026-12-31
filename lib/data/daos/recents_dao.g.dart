// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'recents_dao.dart';

// ignore_for_file: type=lint
mixin _$RecentsDaoMixin on DatabaseAccessor<AppDatabase> {
  $RecentStickersTable get recentStickers => attachedDatabase.recentStickers;
  RecentsDaoManager get managers => RecentsDaoManager(this);
}

class RecentsDaoManager {
  final _$RecentsDaoMixin _db;
  RecentsDaoManager(this._db);
  $$RecentStickersTableTableManager get recentStickers =>
      $$RecentStickersTableTableManager(
        _db.attachedDatabase,
        _db.recentStickers,
      );
}
