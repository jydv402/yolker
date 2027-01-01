import 'package:drift/drift.dart';

@DataClassName('LikedStickerRow')
class LikedStickers extends Table {
  TextColumn get stickerKey => text()();
  IntColumn get likedAtUtcMs => integer()();

  @override
  Set<Column<Object>> get primaryKey => {stickerKey};

  @override
  List<String> get customConstraints => const [
    'CHECK (length(trim(sticker_key)) > 0)',
    'CHECK (liked_at_utc_ms >= 0)',
  ];

  @override
  bool get isStrict => true;
}

@DataClassName('RecentStickerRow')
class RecentStickers extends Table {
  TextColumn get stickerKey => text()();
  IntColumn get lastUsedAtUtcMs => integer()();

  @override
  Set<Column<Object>> get primaryKey => {stickerKey};

  @override
  List<String> get customConstraints => const [
    'CHECK (length(trim(sticker_key)) > 0)',
    'CHECK (last_used_at_utc_ms >= 0)',
  ];

  @override
  bool get isStrict => true;
}

@DataClassName('StickerPackRow')
class StickerPacks extends Table {
  TextColumn get id => text()();
  TextColumn get name => text()();
  IntColumn get createdAtUtcMs => integer()();
  IntColumn get updatedAtUtcMs => integer()();

  @override
  Set<Column<Object>> get primaryKey => {id};

  @override
  List<String> get customConstraints => const [
    'CHECK (length(trim(name)) > 0 AND length(name) <= 48)',
    'CHECK (created_at_utc_ms >= 0)',
    'CHECK (updated_at_utc_ms >= 0)',
  ];

  @override
  bool get isStrict => true;
}

@DataClassName('PackStickerRow')
class PackStickers extends Table {
  TextColumn get packId =>
      text().references(StickerPacks, #id, onDelete: .cascade)();
  TextColumn get stickerKey => text()();
  IntColumn get addedAtUtcMs => integer()();

  @override
  Set<Column<Object>> get primaryKey => {packId, stickerKey};

  @override
  List<String> get customConstraints => const [
    'CHECK (length(trim(sticker_key)) > 0)',
    'CHECK (added_at_utc_ms >= 0)',
  ];

  @override
  bool get isStrict => true;
}
