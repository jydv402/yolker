import 'dart:io';

import 'package:drift/drift.dart';
import 'package:drift/native.dart';
import 'package:path/path.dart' as p;
import 'package:path_provider/path_provider.dart';

/// Opens the shared on-device SQLite database (WAL, FULL sync, FK ON).
QueryExecutor openAppDatabaseConnection() => LazyDatabase(() async {
  final dir = await getApplicationSupportDirectory();
  final file = File(p.join(dir.path, 'yolker.sqlite'));
  return NativeDatabase.createInBackground(
    file,
    setup: (raw) {
      // foreign_keys & synchronous are per-connection and must be set on open.
      raw
        ..execute('PRAGMA journal_mode = WAL;')
        ..execute('PRAGMA synchronous = FULL;')
        ..execute('PRAGMA foreign_keys = ON;')
        ..execute('PRAGMA busy_timeout = 5000;');
    },
  );
});
