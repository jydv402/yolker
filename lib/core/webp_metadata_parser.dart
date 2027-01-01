import 'dart:typed_data';

import 'package:meta/meta.dart';

@immutable
class WebpMetadata {
  const new({
    required this.sizeBytes,
    required this.isValidRiffWebp,
    required this.width,
    required this.height,
    required this.isAnimated,
    required this.frameCount,
    required this.totalDurationMs,
    required this.minFrameDurationMs,
    required this.chunks,
    required this.riffMatchesFileLength,
    required this.hasTrailingBytes,
  });

  final int sizeBytes;
  final bool isValidRiffWebp;
  final int? width;
  final int? height;
  final bool isAnimated;
  final int frameCount;
  final int totalDurationMs;
  final int? minFrameDurationMs;
  final List<String> chunks;
  final bool riffMatchesFileLength;
  final bool hasTrailingBytes;

  bool get hasExif => chunks.contains('EXIF');
  bool get hasXmp => chunks.contains('XMP ');
  bool get hasIccp => chunks.contains('ICCP');

  String get sizeLabel {
    final kb = sizeBytes / 1024;
    return '${kb.toStringAsFixed(1)} KB ($sizeBytes B)';
  }

  String get dimensionsLabel =>
      width != null && height != null ? '$width × $height px' : 'Unknown';
}

abstract final class WebpMetadataParser {
  static WebpMetadata parse(Uint8List bytes) {
    final sizeBytes = bytes.length;
    if (sizeBytes < 12 ||
        !_matchesAscii(bytes, 0, 'RIFF') ||
        !_matchesAscii(bytes, 8, 'WEBP')) {
      return WebpMetadata(
        sizeBytes: sizeBytes,
        isValidRiffWebp: false,
        width: null,
        height: null,
        isAnimated: false,
        frameCount: 0,
        totalDurationMs: 0,
        minFrameDurationMs: null,
        chunks: const [],
        riffMatchesFileLength: false,
        hasTrailingBytes: false,
      );
    }

    final riffSize = _readUint32Le(bytes, 4);
    final riffMatchesFileLength = riffSize + 8 == sizeBytes;
    var offset = 12;
    var hasAnim = false;
    int? width;
    int? height;
    var frameCount = 0;
    var totalDurationMs = 0;
    int? minFrameDurationMs;
    final seenChunks = <String>{};

    while (offset + 8 <= sizeBytes) {
      final fourCc = String.fromCharCodes(bytes.sublist(offset, offset + 4));
      final chunkSize = _readUint32Le(bytes, offset + 4);
      final payloadStart = offset + 8;
      final payloadEnd = payloadStart + chunkSize;
      if (payloadEnd > sizeBytes) break;

      seenChunks.add(fourCc);

      switch (fourCc) {
        case 'VP8X' when chunkSize >= 10:
          if ((bytes[payloadStart] & 0x02) != 0) hasAnim = true;
          width = 1 + _readUint24Le(bytes, payloadStart + 4);
          height = 1 + _readUint24Le(bytes, payloadStart + 7);
        case 'VP8 ' when chunkSize >= 10 && width == null && height == null:
          if (bytes[payloadStart + 3] == 0x9D &&
              bytes[payloadStart + 4] == 0x01 &&
              bytes[payloadStart + 5] == 0x2A) {
            width = _readUint16Le(bytes, payloadStart + 6) & 0x3FFF;
            height = _readUint16Le(bytes, payloadStart + 8) & 0x3FFF;
          }
        case 'VP8L' when chunkSize >= 5 && width == null && height == null:
          if (bytes[payloadStart] == 0x2F) {
            final bits = _readUint32Le(bytes, payloadStart + 1);
            width = 1 + (bits & 0x3FFF);
            height = 1 + ((bits >> 14) & 0x3FFF);
          }
        case 'ANIM':
          hasAnim = true;
        case 'ANMF' when chunkSize >= 16:
          hasAnim = true;
          frameCount++;
          final duration = _readUint24Le(bytes, payloadStart + 12);
          totalDurationMs += duration;
          if (minFrameDurationMs == null || duration < minFrameDurationMs) {
            minFrameDurationMs = duration;
          }
      }

      offset = payloadEnd + (chunkSize & 1);
    }

    return WebpMetadata(
      sizeBytes: sizeBytes,
      isValidRiffWebp: true,
      width: width,
      height: height,
      isAnimated: hasAnim,
      frameCount: frameCount,
      totalDurationMs: totalDurationMs,
      minFrameDurationMs: minFrameDurationMs,
      chunks: seenChunks.toList(),
      riffMatchesFileLength: riffMatchesFileLength,
      hasTrailingBytes: offset < sizeBytes,
    );
  }

  static bool _matchesAscii(Uint8List bytes, int offset, String value) {
    for (var i = 0; i < value.length; i++) {
      if (bytes[offset + i] != value.codeUnitAt(i)) return false;
    }
    return true;
  }

  static int _readUint16Le(Uint8List b, int i) => b[i] | (b[i + 1] << 8);

  static int _readUint24Le(Uint8List b, int i) =>
      b[i] | (b[i + 1] << 8) | (b[i + 2] << 16);

  static int _readUint32Le(Uint8List b, int i) =>
      b[i] | (b[i + 1] << 8) | (b[i + 2] << 16) | (b[i + 3] << 24);
}
