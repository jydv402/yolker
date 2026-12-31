import 'package:meta/meta.dart';

/// Immutable domain model for a user-created sticker pack with derived stats.
@immutable
class StickerPack {
  const new({
    required this.id,
    required this.name,
    required this.createdAtUtcMs,
    required this.updatedAtUtcMs,
    required this.stickerCount,
    this.coverStickerKey,
  });

  final String id;
  final String name;
  final int createdAtUtcMs;
  final int updatedAtUtcMs;
  final int stickerCount;
  final String? coverStickerKey;

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is StickerPack &&
          other.id == id &&
          other.name == name &&
          other.createdAtUtcMs == createdAtUtcMs &&
          other.updatedAtUtcMs == updatedAtUtcMs &&
          other.stickerCount == stickerCount &&
          other.coverStickerKey == coverStickerKey;

  @override
  int get hashCode => Object.hash(
    id,
    name,
    createdAtUtcMs,
    updatedAtUtcMs,
    stickerCount,
    coverStickerKey,
  );
}
