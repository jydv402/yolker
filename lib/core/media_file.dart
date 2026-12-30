import 'package:meta/meta.dart';

enum MediaFolder {
  statuses('statuses'),
  videoNotes('video_notes'),
  voiceNotes('voice_notes');

  new(this.channelName);

  final String channelName;
}

enum MediaKind { image, video, audio }

@immutable
class MediaFile {
  const new({
    required this.uri,
    required this.displayName,
    required this.kind,
    required this.sizeBytes,
    required this.lastModifiedMs,
    this.groupLabel = '',
  });

  final String uri;
  final String displayName;
  final MediaKind kind;
  final int sizeBytes;
  final int lastModifiedMs;
  final String groupLabel;

  String get extension {
    final dot = displayName.lastIndexOf('.');
    return dot >= 0 && dot + 1 < displayName.length
        ? displayName.substring(dot + 1).toLowerCase()
        : switch (kind) {
            .image => 'jpg',
            .video => 'mp4',
            .audio => 'opus',
          };
  }

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is MediaFile &&
          other.uri == uri &&
          other.displayName == displayName &&
          other.kind == kind &&
          other.sizeBytes == sizeBytes &&
          other.lastModifiedMs == lastModifiedMs &&
          other.groupLabel == groupLabel;

  @override
  int get hashCode => Object.hash(
    uri,
    displayName,
    kind,
    sizeBytes,
    lastModifiedMs,
    groupLabel,
  );
}
