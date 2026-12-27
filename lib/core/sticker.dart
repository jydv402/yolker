import 'package:meta/meta.dart';

@immutable
class Sticker {
  const new({
    required this.uri,
    required this.displayName,
    required this.lastModifiedMs,
  });

  final String uri;
  final String displayName;
  final int lastModifiedMs;

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is Sticker &&
          other.uri == uri &&
          other.displayName == displayName &&
          other.lastModifiedMs == lastModifiedMs;

  @override
  int get hashCode => Object.hash(uri, displayName, lastModifiedMs);
}
