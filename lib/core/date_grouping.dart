import 'package:yolker/core/media_file.dart';

const List<String> _shortMonths = [
  'Jan',
  'Feb',
  'Mar',
  'Apr',
  'May',
  'Jun',
  'Jul',
  'Aug',
  'Sep',
  'Oct',
  'Nov',
  'Dec',
];

/// Local civil `YYYYMM` key derived from epoch milliseconds.
int monthKeyFromMs(int timestampMs) {
  final dt = DateTime.fromMillisecondsSinceEpoch(timestampMs);
  return dt.year * 100 + dt.month;
}

/// Human-readable month label such as `Dec 2026`.
String formatMonthLabel(int timestampMs) {
  final dt = DateTime.fromMillisecondsSinceEpoch(timestampMs);
  return '${_shortMonths[dt.month - 1]} ${dt.year}';
}

/// Human-readable day label (`Today`, `Yesterday`, `Dec 29`, or
/// `Dec 29, 2025` for prior years).
String formatDayHeader(int timestampMs, {DateTime? now}) {
  final dt = DateTime.fromMillisecondsSinceEpoch(timestampMs);
  final ref = now ?? DateTime.now();
  final today = DateTime(ref.year, ref.month, ref.day);
  final day = DateTime(dt.year, dt.month, dt.day);
  final diffDays = today.difference(day).inDays;
  if (diffDays == 0) return 'Today';
  if (diffDays == 1) return 'Yesterday';
  final monthDay = '${_shortMonths[dt.month - 1]} ${dt.day}';
  return dt.year == ref.year ? monthDay : '$monthDay, ${dt.year}';
}

/// Derives `(monthKey, label, count)` tuples sorted newest month first.
List<(int, String, int)> deriveMonthGroups(List<MediaFile> items) {
  final counts = <int, int>{};
  final labels = <int, String>{};
  for (final item in items) {
    final key = monthKeyFromMs(item.lastModifiedMs);
    counts[key] = (counts[key] ?? 0) + 1;
    labels.putIfAbsent(key, () => formatMonthLabel(item.lastModifiedMs));
  }
  final sortedKeys = counts.keys.toList()..sort((a, b) => b.compareTo(a));
  return [for (final k in sortedKeys) (k, labels[k]!, counts[k]!)];
}

/// Groups already-sorted [items] into consecutive local-day sections,
/// preserving item order inside and across sections.
List<(String, List<MediaFile>)> groupMediaByDay(
  List<MediaFile> items, {
  DateTime? now,
}) {
  final ref = now ?? DateTime.now();
  final groups = <(String, List<MediaFile>)>[];
  int? currentKey;
  List<MediaFile>? currentBucket;

  for (final item in items) {
    final dt = DateTime.fromMillisecondsSinceEpoch(item.lastModifiedMs);
    final key = dt.year * 10000 + dt.month * 100 + dt.day;
    if (key != currentKey) {
      currentKey = key;
      currentBucket = <MediaFile>[item];
      groups.add((
        formatDayHeader(item.lastModifiedMs, now: ref),
        currentBucket,
      ));
    } else {
      currentBucket!.add(item);
    }
  }
  return groups;
}
