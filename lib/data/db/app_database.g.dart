// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'app_database.dart';

// ignore_for_file: type=lint
class $LikedStickersTable extends LikedStickers
    with TableInfo<$LikedStickersTable, LikedStickerRow> {
  @override
  final GeneratedDatabase attachedDatabase;
  final String? _alias;
  $LikedStickersTable(this.attachedDatabase, [this._alias]);
  static const VerificationMeta _stickerKeyMeta = const VerificationMeta(
    'stickerKey',
  );
  @override
  late final GeneratedColumn<String> stickerKey = GeneratedColumn<String>(
    'sticker_key',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _likedAtUtcMsMeta = const VerificationMeta(
    'likedAtUtcMs',
  );
  @override
  late final GeneratedColumn<int> likedAtUtcMs = GeneratedColumn<int>(
    'liked_at_utc_ms',
    aliasedName,
    false,
    type: DriftSqlType.int,
    requiredDuringInsert: true,
  );
  @override
  List<GeneratedColumn> get $columns => [stickerKey, likedAtUtcMs];
  @override
  String get aliasedName => _alias ?? actualTableName;
  @override
  String get actualTableName => $name;
  static const String $name = 'liked_stickers';
  @override
  VerificationContext validateIntegrity(
    Insertable<LikedStickerRow> instance, {
    bool isInserting = false,
  }) {
    final context = VerificationContext();
    final data = instance.toColumns(true);
    if (data.containsKey('sticker_key')) {
      context.handle(
        _stickerKeyMeta,
        stickerKey.isAcceptableOrUnknown(data['sticker_key']!, _stickerKeyMeta),
      );
    } else if (isInserting) {
      context.missing(_stickerKeyMeta);
    }
    if (data.containsKey('liked_at_utc_ms')) {
      context.handle(
        _likedAtUtcMsMeta,
        likedAtUtcMs.isAcceptableOrUnknown(
          data['liked_at_utc_ms']!,
          _likedAtUtcMsMeta,
        ),
      );
    } else if (isInserting) {
      context.missing(_likedAtUtcMsMeta);
    }
    return context;
  }

  @override
  Set<GeneratedColumn> get $primaryKey => {stickerKey};
  @override
  LikedStickerRow map(Map<String, dynamic> data, {String? tablePrefix}) {
    final effectivePrefix = tablePrefix != null ? '$tablePrefix.' : '';
    return LikedStickerRow(
      stickerKey: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}sticker_key'],
      )!,
      likedAtUtcMs: attachedDatabase.typeMapping.read(
        DriftSqlType.int,
        data['${effectivePrefix}liked_at_utc_ms'],
      )!,
    );
  }

  @override
  $LikedStickersTable createAlias(String alias) {
    return $LikedStickersTable(attachedDatabase, alias);
  }

  @override
  bool get isStrict => true;
}

class LikedStickerRow extends DataClass implements Insertable<LikedStickerRow> {
  final String stickerKey;
  final int likedAtUtcMs;
  const LikedStickerRow({required this.stickerKey, required this.likedAtUtcMs});
  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    map['sticker_key'] = Variable<String>(stickerKey);
    map['liked_at_utc_ms'] = Variable<int>(likedAtUtcMs);
    return map;
  }

  LikedStickersCompanion toCompanion(bool nullToAbsent) {
    return LikedStickersCompanion(
      stickerKey: Value(stickerKey),
      likedAtUtcMs: Value(likedAtUtcMs),
    );
  }

  factory LikedStickerRow.fromJson(
    Map<String, dynamic> json, {
    ValueSerializer? serializer,
  }) {
    serializer ??= driftRuntimeOptions.defaultSerializer;
    return LikedStickerRow(
      stickerKey: serializer.fromJson<String>(json['stickerKey']),
      likedAtUtcMs: serializer.fromJson<int>(json['likedAtUtcMs']),
    );
  }
  @override
  Map<String, dynamic> toJson({ValueSerializer? serializer}) {
    serializer ??= driftRuntimeOptions.defaultSerializer;
    return <String, dynamic>{
      'stickerKey': serializer.toJson<String>(stickerKey),
      'likedAtUtcMs': serializer.toJson<int>(likedAtUtcMs),
    };
  }

  LikedStickerRow copyWith({String? stickerKey, int? likedAtUtcMs}) =>
      LikedStickerRow(
        stickerKey: stickerKey ?? this.stickerKey,
        likedAtUtcMs: likedAtUtcMs ?? this.likedAtUtcMs,
      );
  LikedStickerRow copyWithCompanion(LikedStickersCompanion data) {
    return LikedStickerRow(
      stickerKey: data.stickerKey.present
          ? data.stickerKey.value
          : this.stickerKey,
      likedAtUtcMs: data.likedAtUtcMs.present
          ? data.likedAtUtcMs.value
          : this.likedAtUtcMs,
    );
  }

  @override
  String toString() {
    return (StringBuffer('LikedStickerRow(')
          ..write('stickerKey: $stickerKey, ')
          ..write('likedAtUtcMs: $likedAtUtcMs')
          ..write(')'))
        .toString();
  }

  @override
  int get hashCode => Object.hash(stickerKey, likedAtUtcMs);
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      (other is LikedStickerRow &&
          other.stickerKey == this.stickerKey &&
          other.likedAtUtcMs == this.likedAtUtcMs);
}

class LikedStickersCompanion extends UpdateCompanion<LikedStickerRow> {
  final Value<String> stickerKey;
  final Value<int> likedAtUtcMs;
  final Value<int> rowid;
  const LikedStickersCompanion({
    this.stickerKey = const Value.absent(),
    this.likedAtUtcMs = const Value.absent(),
    this.rowid = const Value.absent(),
  });
  LikedStickersCompanion.insert({
    required String stickerKey,
    required int likedAtUtcMs,
    this.rowid = const Value.absent(),
  }) : stickerKey = Value(stickerKey),
       likedAtUtcMs = Value(likedAtUtcMs);
  static Insertable<LikedStickerRow> custom({
    Expression<String>? stickerKey,
    Expression<int>? likedAtUtcMs,
    Expression<int>? rowid,
  }) {
    return RawValuesInsertable({
      if (stickerKey != null) 'sticker_key': stickerKey,
      if (likedAtUtcMs != null) 'liked_at_utc_ms': likedAtUtcMs,
      if (rowid != null) 'rowid': rowid,
    });
  }

  LikedStickersCompanion copyWith({
    Value<String>? stickerKey,
    Value<int>? likedAtUtcMs,
    Value<int>? rowid,
  }) {
    return LikedStickersCompanion(
      stickerKey: stickerKey ?? this.stickerKey,
      likedAtUtcMs: likedAtUtcMs ?? this.likedAtUtcMs,
      rowid: rowid ?? this.rowid,
    );
  }

  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    if (stickerKey.present) {
      map['sticker_key'] = Variable<String>(stickerKey.value);
    }
    if (likedAtUtcMs.present) {
      map['liked_at_utc_ms'] = Variable<int>(likedAtUtcMs.value);
    }
    if (rowid.present) {
      map['rowid'] = Variable<int>(rowid.value);
    }
    return map;
  }

  @override
  String toString() {
    return (StringBuffer('LikedStickersCompanion(')
          ..write('stickerKey: $stickerKey, ')
          ..write('likedAtUtcMs: $likedAtUtcMs, ')
          ..write('rowid: $rowid')
          ..write(')'))
        .toString();
  }
}

class $RecentStickersTable extends RecentStickers
    with TableInfo<$RecentStickersTable, RecentStickerRow> {
  @override
  final GeneratedDatabase attachedDatabase;
  final String? _alias;
  $RecentStickersTable(this.attachedDatabase, [this._alias]);
  static const VerificationMeta _stickerKeyMeta = const VerificationMeta(
    'stickerKey',
  );
  @override
  late final GeneratedColumn<String> stickerKey = GeneratedColumn<String>(
    'sticker_key',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _lastUsedAtUtcMsMeta = const VerificationMeta(
    'lastUsedAtUtcMs',
  );
  @override
  late final GeneratedColumn<int> lastUsedAtUtcMs = GeneratedColumn<int>(
    'last_used_at_utc_ms',
    aliasedName,
    false,
    type: DriftSqlType.int,
    requiredDuringInsert: true,
  );
  @override
  List<GeneratedColumn> get $columns => [stickerKey, lastUsedAtUtcMs];
  @override
  String get aliasedName => _alias ?? actualTableName;
  @override
  String get actualTableName => $name;
  static const String $name = 'recent_stickers';
  @override
  VerificationContext validateIntegrity(
    Insertable<RecentStickerRow> instance, {
    bool isInserting = false,
  }) {
    final context = VerificationContext();
    final data = instance.toColumns(true);
    if (data.containsKey('sticker_key')) {
      context.handle(
        _stickerKeyMeta,
        stickerKey.isAcceptableOrUnknown(data['sticker_key']!, _stickerKeyMeta),
      );
    } else if (isInserting) {
      context.missing(_stickerKeyMeta);
    }
    if (data.containsKey('last_used_at_utc_ms')) {
      context.handle(
        _lastUsedAtUtcMsMeta,
        lastUsedAtUtcMs.isAcceptableOrUnknown(
          data['last_used_at_utc_ms']!,
          _lastUsedAtUtcMsMeta,
        ),
      );
    } else if (isInserting) {
      context.missing(_lastUsedAtUtcMsMeta);
    }
    return context;
  }

  @override
  Set<GeneratedColumn> get $primaryKey => {stickerKey};
  @override
  RecentStickerRow map(Map<String, dynamic> data, {String? tablePrefix}) {
    final effectivePrefix = tablePrefix != null ? '$tablePrefix.' : '';
    return RecentStickerRow(
      stickerKey: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}sticker_key'],
      )!,
      lastUsedAtUtcMs: attachedDatabase.typeMapping.read(
        DriftSqlType.int,
        data['${effectivePrefix}last_used_at_utc_ms'],
      )!,
    );
  }

  @override
  $RecentStickersTable createAlias(String alias) {
    return $RecentStickersTable(attachedDatabase, alias);
  }

  @override
  bool get isStrict => true;
}

class RecentStickerRow extends DataClass
    implements Insertable<RecentStickerRow> {
  final String stickerKey;
  final int lastUsedAtUtcMs;
  const RecentStickerRow({
    required this.stickerKey,
    required this.lastUsedAtUtcMs,
  });
  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    map['sticker_key'] = Variable<String>(stickerKey);
    map['last_used_at_utc_ms'] = Variable<int>(lastUsedAtUtcMs);
    return map;
  }

  RecentStickersCompanion toCompanion(bool nullToAbsent) {
    return RecentStickersCompanion(
      stickerKey: Value(stickerKey),
      lastUsedAtUtcMs: Value(lastUsedAtUtcMs),
    );
  }

  factory RecentStickerRow.fromJson(
    Map<String, dynamic> json, {
    ValueSerializer? serializer,
  }) {
    serializer ??= driftRuntimeOptions.defaultSerializer;
    return RecentStickerRow(
      stickerKey: serializer.fromJson<String>(json['stickerKey']),
      lastUsedAtUtcMs: serializer.fromJson<int>(json['lastUsedAtUtcMs']),
    );
  }
  @override
  Map<String, dynamic> toJson({ValueSerializer? serializer}) {
    serializer ??= driftRuntimeOptions.defaultSerializer;
    return <String, dynamic>{
      'stickerKey': serializer.toJson<String>(stickerKey),
      'lastUsedAtUtcMs': serializer.toJson<int>(lastUsedAtUtcMs),
    };
  }

  RecentStickerRow copyWith({String? stickerKey, int? lastUsedAtUtcMs}) =>
      RecentStickerRow(
        stickerKey: stickerKey ?? this.stickerKey,
        lastUsedAtUtcMs: lastUsedAtUtcMs ?? this.lastUsedAtUtcMs,
      );
  RecentStickerRow copyWithCompanion(RecentStickersCompanion data) {
    return RecentStickerRow(
      stickerKey: data.stickerKey.present
          ? data.stickerKey.value
          : this.stickerKey,
      lastUsedAtUtcMs: data.lastUsedAtUtcMs.present
          ? data.lastUsedAtUtcMs.value
          : this.lastUsedAtUtcMs,
    );
  }

  @override
  String toString() {
    return (StringBuffer('RecentStickerRow(')
          ..write('stickerKey: $stickerKey, ')
          ..write('lastUsedAtUtcMs: $lastUsedAtUtcMs')
          ..write(')'))
        .toString();
  }

  @override
  int get hashCode => Object.hash(stickerKey, lastUsedAtUtcMs);
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      (other is RecentStickerRow &&
          other.stickerKey == this.stickerKey &&
          other.lastUsedAtUtcMs == this.lastUsedAtUtcMs);
}

class RecentStickersCompanion extends UpdateCompanion<RecentStickerRow> {
  final Value<String> stickerKey;
  final Value<int> lastUsedAtUtcMs;
  final Value<int> rowid;
  const RecentStickersCompanion({
    this.stickerKey = const Value.absent(),
    this.lastUsedAtUtcMs = const Value.absent(),
    this.rowid = const Value.absent(),
  });
  RecentStickersCompanion.insert({
    required String stickerKey,
    required int lastUsedAtUtcMs,
    this.rowid = const Value.absent(),
  }) : stickerKey = Value(stickerKey),
       lastUsedAtUtcMs = Value(lastUsedAtUtcMs);
  static Insertable<RecentStickerRow> custom({
    Expression<String>? stickerKey,
    Expression<int>? lastUsedAtUtcMs,
    Expression<int>? rowid,
  }) {
    return RawValuesInsertable({
      if (stickerKey != null) 'sticker_key': stickerKey,
      if (lastUsedAtUtcMs != null) 'last_used_at_utc_ms': lastUsedAtUtcMs,
      if (rowid != null) 'rowid': rowid,
    });
  }

  RecentStickersCompanion copyWith({
    Value<String>? stickerKey,
    Value<int>? lastUsedAtUtcMs,
    Value<int>? rowid,
  }) {
    return RecentStickersCompanion(
      stickerKey: stickerKey ?? this.stickerKey,
      lastUsedAtUtcMs: lastUsedAtUtcMs ?? this.lastUsedAtUtcMs,
      rowid: rowid ?? this.rowid,
    );
  }

  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    if (stickerKey.present) {
      map['sticker_key'] = Variable<String>(stickerKey.value);
    }
    if (lastUsedAtUtcMs.present) {
      map['last_used_at_utc_ms'] = Variable<int>(lastUsedAtUtcMs.value);
    }
    if (rowid.present) {
      map['rowid'] = Variable<int>(rowid.value);
    }
    return map;
  }

  @override
  String toString() {
    return (StringBuffer('RecentStickersCompanion(')
          ..write('stickerKey: $stickerKey, ')
          ..write('lastUsedAtUtcMs: $lastUsedAtUtcMs, ')
          ..write('rowid: $rowid')
          ..write(')'))
        .toString();
  }
}

class $StickerPacksTable extends StickerPacks
    with TableInfo<$StickerPacksTable, StickerPackRow> {
  @override
  final GeneratedDatabase attachedDatabase;
  final String? _alias;
  $StickerPacksTable(this.attachedDatabase, [this._alias]);
  static const VerificationMeta _idMeta = const VerificationMeta('id');
  @override
  late final GeneratedColumn<String> id = GeneratedColumn<String>(
    'id',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _nameMeta = const VerificationMeta('name');
  @override
  late final GeneratedColumn<String> name = GeneratedColumn<String>(
    'name',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _createdAtUtcMsMeta = const VerificationMeta(
    'createdAtUtcMs',
  );
  @override
  late final GeneratedColumn<int> createdAtUtcMs = GeneratedColumn<int>(
    'created_at_utc_ms',
    aliasedName,
    false,
    type: DriftSqlType.int,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _updatedAtUtcMsMeta = const VerificationMeta(
    'updatedAtUtcMs',
  );
  @override
  late final GeneratedColumn<int> updatedAtUtcMs = GeneratedColumn<int>(
    'updated_at_utc_ms',
    aliasedName,
    false,
    type: DriftSqlType.int,
    requiredDuringInsert: true,
  );
  @override
  List<GeneratedColumn> get $columns => [
    id,
    name,
    createdAtUtcMs,
    updatedAtUtcMs,
  ];
  @override
  String get aliasedName => _alias ?? actualTableName;
  @override
  String get actualTableName => $name;
  static const String $name = 'sticker_packs';
  @override
  VerificationContext validateIntegrity(
    Insertable<StickerPackRow> instance, {
    bool isInserting = false,
  }) {
    final context = VerificationContext();
    final data = instance.toColumns(true);
    if (data.containsKey('id')) {
      context.handle(_idMeta, id.isAcceptableOrUnknown(data['id']!, _idMeta));
    } else if (isInserting) {
      context.missing(_idMeta);
    }
    if (data.containsKey('name')) {
      context.handle(
        _nameMeta,
        name.isAcceptableOrUnknown(data['name']!, _nameMeta),
      );
    } else if (isInserting) {
      context.missing(_nameMeta);
    }
    if (data.containsKey('created_at_utc_ms')) {
      context.handle(
        _createdAtUtcMsMeta,
        createdAtUtcMs.isAcceptableOrUnknown(
          data['created_at_utc_ms']!,
          _createdAtUtcMsMeta,
        ),
      );
    } else if (isInserting) {
      context.missing(_createdAtUtcMsMeta);
    }
    if (data.containsKey('updated_at_utc_ms')) {
      context.handle(
        _updatedAtUtcMsMeta,
        updatedAtUtcMs.isAcceptableOrUnknown(
          data['updated_at_utc_ms']!,
          _updatedAtUtcMsMeta,
        ),
      );
    } else if (isInserting) {
      context.missing(_updatedAtUtcMsMeta);
    }
    return context;
  }

  @override
  Set<GeneratedColumn> get $primaryKey => {id};
  @override
  StickerPackRow map(Map<String, dynamic> data, {String? tablePrefix}) {
    final effectivePrefix = tablePrefix != null ? '$tablePrefix.' : '';
    return StickerPackRow(
      id: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}id'],
      )!,
      name: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}name'],
      )!,
      createdAtUtcMs: attachedDatabase.typeMapping.read(
        DriftSqlType.int,
        data['${effectivePrefix}created_at_utc_ms'],
      )!,
      updatedAtUtcMs: attachedDatabase.typeMapping.read(
        DriftSqlType.int,
        data['${effectivePrefix}updated_at_utc_ms'],
      )!,
    );
  }

  @override
  $StickerPacksTable createAlias(String alias) {
    return $StickerPacksTable(attachedDatabase, alias);
  }

  @override
  bool get isStrict => true;
}

class StickerPackRow extends DataClass implements Insertable<StickerPackRow> {
  final String id;
  final String name;
  final int createdAtUtcMs;
  final int updatedAtUtcMs;
  const StickerPackRow({
    required this.id,
    required this.name,
    required this.createdAtUtcMs,
    required this.updatedAtUtcMs,
  });
  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    map['id'] = Variable<String>(id);
    map['name'] = Variable<String>(name);
    map['created_at_utc_ms'] = Variable<int>(createdAtUtcMs);
    map['updated_at_utc_ms'] = Variable<int>(updatedAtUtcMs);
    return map;
  }

  StickerPacksCompanion toCompanion(bool nullToAbsent) {
    return StickerPacksCompanion(
      id: Value(id),
      name: Value(name),
      createdAtUtcMs: Value(createdAtUtcMs),
      updatedAtUtcMs: Value(updatedAtUtcMs),
    );
  }

  factory StickerPackRow.fromJson(
    Map<String, dynamic> json, {
    ValueSerializer? serializer,
  }) {
    serializer ??= driftRuntimeOptions.defaultSerializer;
    return StickerPackRow(
      id: serializer.fromJson<String>(json['id']),
      name: serializer.fromJson<String>(json['name']),
      createdAtUtcMs: serializer.fromJson<int>(json['createdAtUtcMs']),
      updatedAtUtcMs: serializer.fromJson<int>(json['updatedAtUtcMs']),
    );
  }
  @override
  Map<String, dynamic> toJson({ValueSerializer? serializer}) {
    serializer ??= driftRuntimeOptions.defaultSerializer;
    return <String, dynamic>{
      'id': serializer.toJson<String>(id),
      'name': serializer.toJson<String>(name),
      'createdAtUtcMs': serializer.toJson<int>(createdAtUtcMs),
      'updatedAtUtcMs': serializer.toJson<int>(updatedAtUtcMs),
    };
  }

  StickerPackRow copyWith({
    String? id,
    String? name,
    int? createdAtUtcMs,
    int? updatedAtUtcMs,
  }) => StickerPackRow(
    id: id ?? this.id,
    name: name ?? this.name,
    createdAtUtcMs: createdAtUtcMs ?? this.createdAtUtcMs,
    updatedAtUtcMs: updatedAtUtcMs ?? this.updatedAtUtcMs,
  );
  StickerPackRow copyWithCompanion(StickerPacksCompanion data) {
    return StickerPackRow(
      id: data.id.present ? data.id.value : this.id,
      name: data.name.present ? data.name.value : this.name,
      createdAtUtcMs: data.createdAtUtcMs.present
          ? data.createdAtUtcMs.value
          : this.createdAtUtcMs,
      updatedAtUtcMs: data.updatedAtUtcMs.present
          ? data.updatedAtUtcMs.value
          : this.updatedAtUtcMs,
    );
  }

  @override
  String toString() {
    return (StringBuffer('StickerPackRow(')
          ..write('id: $id, ')
          ..write('name: $name, ')
          ..write('createdAtUtcMs: $createdAtUtcMs, ')
          ..write('updatedAtUtcMs: $updatedAtUtcMs')
          ..write(')'))
        .toString();
  }

  @override
  int get hashCode => Object.hash(id, name, createdAtUtcMs, updatedAtUtcMs);
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      (other is StickerPackRow &&
          other.id == this.id &&
          other.name == this.name &&
          other.createdAtUtcMs == this.createdAtUtcMs &&
          other.updatedAtUtcMs == this.updatedAtUtcMs);
}

class StickerPacksCompanion extends UpdateCompanion<StickerPackRow> {
  final Value<String> id;
  final Value<String> name;
  final Value<int> createdAtUtcMs;
  final Value<int> updatedAtUtcMs;
  final Value<int> rowid;
  const StickerPacksCompanion({
    this.id = const Value.absent(),
    this.name = const Value.absent(),
    this.createdAtUtcMs = const Value.absent(),
    this.updatedAtUtcMs = const Value.absent(),
    this.rowid = const Value.absent(),
  });
  StickerPacksCompanion.insert({
    required String id,
    required String name,
    required int createdAtUtcMs,
    required int updatedAtUtcMs,
    this.rowid = const Value.absent(),
  }) : id = Value(id),
       name = Value(name),
       createdAtUtcMs = Value(createdAtUtcMs),
       updatedAtUtcMs = Value(updatedAtUtcMs);
  static Insertable<StickerPackRow> custom({
    Expression<String>? id,
    Expression<String>? name,
    Expression<int>? createdAtUtcMs,
    Expression<int>? updatedAtUtcMs,
    Expression<int>? rowid,
  }) {
    return RawValuesInsertable({
      if (id != null) 'id': id,
      if (name != null) 'name': name,
      if (createdAtUtcMs != null) 'created_at_utc_ms': createdAtUtcMs,
      if (updatedAtUtcMs != null) 'updated_at_utc_ms': updatedAtUtcMs,
      if (rowid != null) 'rowid': rowid,
    });
  }

  StickerPacksCompanion copyWith({
    Value<String>? id,
    Value<String>? name,
    Value<int>? createdAtUtcMs,
    Value<int>? updatedAtUtcMs,
    Value<int>? rowid,
  }) {
    return StickerPacksCompanion(
      id: id ?? this.id,
      name: name ?? this.name,
      createdAtUtcMs: createdAtUtcMs ?? this.createdAtUtcMs,
      updatedAtUtcMs: updatedAtUtcMs ?? this.updatedAtUtcMs,
      rowid: rowid ?? this.rowid,
    );
  }

  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    if (id.present) {
      map['id'] = Variable<String>(id.value);
    }
    if (name.present) {
      map['name'] = Variable<String>(name.value);
    }
    if (createdAtUtcMs.present) {
      map['created_at_utc_ms'] = Variable<int>(createdAtUtcMs.value);
    }
    if (updatedAtUtcMs.present) {
      map['updated_at_utc_ms'] = Variable<int>(updatedAtUtcMs.value);
    }
    if (rowid.present) {
      map['rowid'] = Variable<int>(rowid.value);
    }
    return map;
  }

  @override
  String toString() {
    return (StringBuffer('StickerPacksCompanion(')
          ..write('id: $id, ')
          ..write('name: $name, ')
          ..write('createdAtUtcMs: $createdAtUtcMs, ')
          ..write('updatedAtUtcMs: $updatedAtUtcMs, ')
          ..write('rowid: $rowid')
          ..write(')'))
        .toString();
  }
}

class $PackStickersTable extends PackStickers
    with TableInfo<$PackStickersTable, PackStickerRow> {
  @override
  final GeneratedDatabase attachedDatabase;
  final String? _alias;
  $PackStickersTable(this.attachedDatabase, [this._alias]);
  static const VerificationMeta _packIdMeta = const VerificationMeta('packId');
  @override
  late final GeneratedColumn<String> packId = GeneratedColumn<String>(
    'pack_id',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
    defaultConstraints: GeneratedColumn.constraintIsAlways(
      'REFERENCES sticker_packs (id) ON DELETE CASCADE',
    ),
  );
  static const VerificationMeta _stickerKeyMeta = const VerificationMeta(
    'stickerKey',
  );
  @override
  late final GeneratedColumn<String> stickerKey = GeneratedColumn<String>(
    'sticker_key',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _addedAtUtcMsMeta = const VerificationMeta(
    'addedAtUtcMs',
  );
  @override
  late final GeneratedColumn<int> addedAtUtcMs = GeneratedColumn<int>(
    'added_at_utc_ms',
    aliasedName,
    false,
    type: DriftSqlType.int,
    requiredDuringInsert: true,
  );
  @override
  List<GeneratedColumn> get $columns => [packId, stickerKey, addedAtUtcMs];
  @override
  String get aliasedName => _alias ?? actualTableName;
  @override
  String get actualTableName => $name;
  static const String $name = 'pack_stickers';
  @override
  VerificationContext validateIntegrity(
    Insertable<PackStickerRow> instance, {
    bool isInserting = false,
  }) {
    final context = VerificationContext();
    final data = instance.toColumns(true);
    if (data.containsKey('pack_id')) {
      context.handle(
        _packIdMeta,
        packId.isAcceptableOrUnknown(data['pack_id']!, _packIdMeta),
      );
    } else if (isInserting) {
      context.missing(_packIdMeta);
    }
    if (data.containsKey('sticker_key')) {
      context.handle(
        _stickerKeyMeta,
        stickerKey.isAcceptableOrUnknown(data['sticker_key']!, _stickerKeyMeta),
      );
    } else if (isInserting) {
      context.missing(_stickerKeyMeta);
    }
    if (data.containsKey('added_at_utc_ms')) {
      context.handle(
        _addedAtUtcMsMeta,
        addedAtUtcMs.isAcceptableOrUnknown(
          data['added_at_utc_ms']!,
          _addedAtUtcMsMeta,
        ),
      );
    } else if (isInserting) {
      context.missing(_addedAtUtcMsMeta);
    }
    return context;
  }

  @override
  Set<GeneratedColumn> get $primaryKey => {packId, stickerKey};
  @override
  PackStickerRow map(Map<String, dynamic> data, {String? tablePrefix}) {
    final effectivePrefix = tablePrefix != null ? '$tablePrefix.' : '';
    return PackStickerRow(
      packId: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}pack_id'],
      )!,
      stickerKey: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}sticker_key'],
      )!,
      addedAtUtcMs: attachedDatabase.typeMapping.read(
        DriftSqlType.int,
        data['${effectivePrefix}added_at_utc_ms'],
      )!,
    );
  }

  @override
  $PackStickersTable createAlias(String alias) {
    return $PackStickersTable(attachedDatabase, alias);
  }

  @override
  bool get isStrict => true;
}

class PackStickerRow extends DataClass implements Insertable<PackStickerRow> {
  final String packId;
  final String stickerKey;
  final int addedAtUtcMs;
  const PackStickerRow({
    required this.packId,
    required this.stickerKey,
    required this.addedAtUtcMs,
  });
  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    map['pack_id'] = Variable<String>(packId);
    map['sticker_key'] = Variable<String>(stickerKey);
    map['added_at_utc_ms'] = Variable<int>(addedAtUtcMs);
    return map;
  }

  PackStickersCompanion toCompanion(bool nullToAbsent) {
    return PackStickersCompanion(
      packId: Value(packId),
      stickerKey: Value(stickerKey),
      addedAtUtcMs: Value(addedAtUtcMs),
    );
  }

  factory PackStickerRow.fromJson(
    Map<String, dynamic> json, {
    ValueSerializer? serializer,
  }) {
    serializer ??= driftRuntimeOptions.defaultSerializer;
    return PackStickerRow(
      packId: serializer.fromJson<String>(json['packId']),
      stickerKey: serializer.fromJson<String>(json['stickerKey']),
      addedAtUtcMs: serializer.fromJson<int>(json['addedAtUtcMs']),
    );
  }
  @override
  Map<String, dynamic> toJson({ValueSerializer? serializer}) {
    serializer ??= driftRuntimeOptions.defaultSerializer;
    return <String, dynamic>{
      'packId': serializer.toJson<String>(packId),
      'stickerKey': serializer.toJson<String>(stickerKey),
      'addedAtUtcMs': serializer.toJson<int>(addedAtUtcMs),
    };
  }

  PackStickerRow copyWith({
    String? packId,
    String? stickerKey,
    int? addedAtUtcMs,
  }) => PackStickerRow(
    packId: packId ?? this.packId,
    stickerKey: stickerKey ?? this.stickerKey,
    addedAtUtcMs: addedAtUtcMs ?? this.addedAtUtcMs,
  );
  PackStickerRow copyWithCompanion(PackStickersCompanion data) {
    return PackStickerRow(
      packId: data.packId.present ? data.packId.value : this.packId,
      stickerKey: data.stickerKey.present
          ? data.stickerKey.value
          : this.stickerKey,
      addedAtUtcMs: data.addedAtUtcMs.present
          ? data.addedAtUtcMs.value
          : this.addedAtUtcMs,
    );
  }

  @override
  String toString() {
    return (StringBuffer('PackStickerRow(')
          ..write('packId: $packId, ')
          ..write('stickerKey: $stickerKey, ')
          ..write('addedAtUtcMs: $addedAtUtcMs')
          ..write(')'))
        .toString();
  }

  @override
  int get hashCode => Object.hash(packId, stickerKey, addedAtUtcMs);
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      (other is PackStickerRow &&
          other.packId == this.packId &&
          other.stickerKey == this.stickerKey &&
          other.addedAtUtcMs == this.addedAtUtcMs);
}

class PackStickersCompanion extends UpdateCompanion<PackStickerRow> {
  final Value<String> packId;
  final Value<String> stickerKey;
  final Value<int> addedAtUtcMs;
  final Value<int> rowid;
  const PackStickersCompanion({
    this.packId = const Value.absent(),
    this.stickerKey = const Value.absent(),
    this.addedAtUtcMs = const Value.absent(),
    this.rowid = const Value.absent(),
  });
  PackStickersCompanion.insert({
    required String packId,
    required String stickerKey,
    required int addedAtUtcMs,
    this.rowid = const Value.absent(),
  }) : packId = Value(packId),
       stickerKey = Value(stickerKey),
       addedAtUtcMs = Value(addedAtUtcMs);
  static Insertable<PackStickerRow> custom({
    Expression<String>? packId,
    Expression<String>? stickerKey,
    Expression<int>? addedAtUtcMs,
    Expression<int>? rowid,
  }) {
    return RawValuesInsertable({
      if (packId != null) 'pack_id': packId,
      if (stickerKey != null) 'sticker_key': stickerKey,
      if (addedAtUtcMs != null) 'added_at_utc_ms': addedAtUtcMs,
      if (rowid != null) 'rowid': rowid,
    });
  }

  PackStickersCompanion copyWith({
    Value<String>? packId,
    Value<String>? stickerKey,
    Value<int>? addedAtUtcMs,
    Value<int>? rowid,
  }) {
    return PackStickersCompanion(
      packId: packId ?? this.packId,
      stickerKey: stickerKey ?? this.stickerKey,
      addedAtUtcMs: addedAtUtcMs ?? this.addedAtUtcMs,
      rowid: rowid ?? this.rowid,
    );
  }

  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    if (packId.present) {
      map['pack_id'] = Variable<String>(packId.value);
    }
    if (stickerKey.present) {
      map['sticker_key'] = Variable<String>(stickerKey.value);
    }
    if (addedAtUtcMs.present) {
      map['added_at_utc_ms'] = Variable<int>(addedAtUtcMs.value);
    }
    if (rowid.present) {
      map['rowid'] = Variable<int>(rowid.value);
    }
    return map;
  }

  @override
  String toString() {
    return (StringBuffer('PackStickersCompanion(')
          ..write('packId: $packId, ')
          ..write('stickerKey: $stickerKey, ')
          ..write('addedAtUtcMs: $addedAtUtcMs, ')
          ..write('rowid: $rowid')
          ..write(')'))
        .toString();
  }
}

abstract class _$AppDatabase extends GeneratedDatabase {
  _$AppDatabase(QueryExecutor e) : super(e);
  $AppDatabaseManager get managers => $AppDatabaseManager(this);
  late final $LikedStickersTable likedStickers = $LikedStickersTable(this);
  late final $RecentStickersTable recentStickers = $RecentStickersTable(this);
  late final $StickerPacksTable stickerPacks = $StickerPacksTable(this);
  late final $PackStickersTable packStickers = $PackStickersTable(this);
  late final LikesDao likesDao = LikesDao(this as AppDatabase);
  late final RecentsDao recentsDao = RecentsDao(this as AppDatabase);
  late final PacksDao packsDao = PacksDao(this as AppDatabase);
  @override
  Iterable<TableInfo<Table, Object?>> get allTables =>
      allSchemaEntities.whereType<TableInfo<Table, Object?>>();
  @override
  List<DatabaseSchemaEntity> get allSchemaEntities => [
    likedStickers,
    recentStickers,
    stickerPacks,
    packStickers,
  ];
  @override
  StreamQueryUpdateRules get streamUpdateRules => const StreamQueryUpdateRules([
    WritePropagation(
      on: TableUpdateQuery.onTableName(
        'sticker_packs',
        limitUpdateKind: UpdateKind.delete,
      ),
      result: [TableUpdate('pack_stickers', kind: UpdateKind.delete)],
    ),
  ]);
}

typedef $$LikedStickersTableCreateCompanionBuilder =
    LikedStickersCompanion Function({
      required String stickerKey,
      required int likedAtUtcMs,
      Value<int> rowid,
    });
typedef $$LikedStickersTableUpdateCompanionBuilder =
    LikedStickersCompanion Function({
      Value<String> stickerKey,
      Value<int> likedAtUtcMs,
      Value<int> rowid,
    });

class $$LikedStickersTableFilterComposer
    extends Composer<_$AppDatabase, $LikedStickersTable> {
  $$LikedStickersTableFilterComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnFilters<String> get stickerKey => $composableBuilder(
    column: $table.stickerKey,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<int> get likedAtUtcMs => $composableBuilder(
    column: $table.likedAtUtcMs,
    builder: (column) => ColumnFilters(column),
  );
}

class $$LikedStickersTableOrderingComposer
    extends Composer<_$AppDatabase, $LikedStickersTable> {
  $$LikedStickersTableOrderingComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnOrderings<String> get stickerKey => $composableBuilder(
    column: $table.stickerKey,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get likedAtUtcMs => $composableBuilder(
    column: $table.likedAtUtcMs,
    builder: (column) => ColumnOrderings(column),
  );
}

class $$LikedStickersTableAnnotationComposer
    extends Composer<_$AppDatabase, $LikedStickersTable> {
  $$LikedStickersTableAnnotationComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  GeneratedColumn<String> get stickerKey => $composableBuilder(
    column: $table.stickerKey,
    builder: (column) => column,
  );

  GeneratedColumn<int> get likedAtUtcMs => $composableBuilder(
    column: $table.likedAtUtcMs,
    builder: (column) => column,
  );
}

class $$LikedStickersTableTableManager
    extends
        RootTableManager<
          _$AppDatabase,
          $LikedStickersTable,
          LikedStickerRow,
          $$LikedStickersTableFilterComposer,
          $$LikedStickersTableOrderingComposer,
          $$LikedStickersTableAnnotationComposer,
          $$LikedStickersTableCreateCompanionBuilder,
          $$LikedStickersTableUpdateCompanionBuilder,
          (
            LikedStickerRow,
            BaseReferences<_$AppDatabase, $LikedStickersTable, LikedStickerRow>,
          ),
          LikedStickerRow,
          PrefetchHooks Function()
        > {
  $$LikedStickersTableTableManager(_$AppDatabase db, $LikedStickersTable table)
    : super(
        TableManagerState(
          db: db,
          table: table,
          createFilteringComposer: () =>
              $$LikedStickersTableFilterComposer($db: db, $table: table),
          createOrderingComposer: () =>
              $$LikedStickersTableOrderingComposer($db: db, $table: table),
          createComputedFieldComposer: () =>
              $$LikedStickersTableAnnotationComposer($db: db, $table: table),
          updateCompanionCallback:
              ({
                Value<String> stickerKey = const Value.absent(),
                Value<int> likedAtUtcMs = const Value.absent(),
                Value<int> rowid = const Value.absent(),
              }) => LikedStickersCompanion(
                stickerKey: stickerKey,
                likedAtUtcMs: likedAtUtcMs,
                rowid: rowid,
              ),
          createCompanionCallback:
              ({
                required String stickerKey,
                required int likedAtUtcMs,
                Value<int> rowid = const Value.absent(),
              }) => LikedStickersCompanion.insert(
                stickerKey: stickerKey,
                likedAtUtcMs: likedAtUtcMs,
                rowid: rowid,
              ),
          withReferenceMapper: (p0) => p0
              .map(
                (e) => (
                  e.readTable<$LikedStickersTable, LikedStickerRow>(table),
                  BaseReferences<
                    _$AppDatabase,
                    $LikedStickersTable,
                    LikedStickerRow
                  >(db, table, e),
                ),
              )
              .toList(),
          prefetchHooksCallback: null,
        ),
      );
}

typedef $$LikedStickersTableProcessedTableManager =
    ProcessedTableManager<
      _$AppDatabase,
      $LikedStickersTable,
      LikedStickerRow,
      $$LikedStickersTableFilterComposer,
      $$LikedStickersTableOrderingComposer,
      $$LikedStickersTableAnnotationComposer,
      $$LikedStickersTableCreateCompanionBuilder,
      $$LikedStickersTableUpdateCompanionBuilder,
      (
        LikedStickerRow,
        BaseReferences<_$AppDatabase, $LikedStickersTable, LikedStickerRow>,
      ),
      LikedStickerRow,
      PrefetchHooks Function()
    >;
typedef $$RecentStickersTableCreateCompanionBuilder =
    RecentStickersCompanion Function({
      required String stickerKey,
      required int lastUsedAtUtcMs,
      Value<int> rowid,
    });
typedef $$RecentStickersTableUpdateCompanionBuilder =
    RecentStickersCompanion Function({
      Value<String> stickerKey,
      Value<int> lastUsedAtUtcMs,
      Value<int> rowid,
    });

class $$RecentStickersTableFilterComposer
    extends Composer<_$AppDatabase, $RecentStickersTable> {
  $$RecentStickersTableFilterComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnFilters<String> get stickerKey => $composableBuilder(
    column: $table.stickerKey,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<int> get lastUsedAtUtcMs => $composableBuilder(
    column: $table.lastUsedAtUtcMs,
    builder: (column) => ColumnFilters(column),
  );
}

class $$RecentStickersTableOrderingComposer
    extends Composer<_$AppDatabase, $RecentStickersTable> {
  $$RecentStickersTableOrderingComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnOrderings<String> get stickerKey => $composableBuilder(
    column: $table.stickerKey,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get lastUsedAtUtcMs => $composableBuilder(
    column: $table.lastUsedAtUtcMs,
    builder: (column) => ColumnOrderings(column),
  );
}

class $$RecentStickersTableAnnotationComposer
    extends Composer<_$AppDatabase, $RecentStickersTable> {
  $$RecentStickersTableAnnotationComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  GeneratedColumn<String> get stickerKey => $composableBuilder(
    column: $table.stickerKey,
    builder: (column) => column,
  );

  GeneratedColumn<int> get lastUsedAtUtcMs => $composableBuilder(
    column: $table.lastUsedAtUtcMs,
    builder: (column) => column,
  );
}

class $$RecentStickersTableTableManager
    extends
        RootTableManager<
          _$AppDatabase,
          $RecentStickersTable,
          RecentStickerRow,
          $$RecentStickersTableFilterComposer,
          $$RecentStickersTableOrderingComposer,
          $$RecentStickersTableAnnotationComposer,
          $$RecentStickersTableCreateCompanionBuilder,
          $$RecentStickersTableUpdateCompanionBuilder,
          (
            RecentStickerRow,
            BaseReferences<
              _$AppDatabase,
              $RecentStickersTable,
              RecentStickerRow
            >,
          ),
          RecentStickerRow,
          PrefetchHooks Function()
        > {
  $$RecentStickersTableTableManager(
    _$AppDatabase db,
    $RecentStickersTable table,
  ) : super(
        TableManagerState(
          db: db,
          table: table,
          createFilteringComposer: () =>
              $$RecentStickersTableFilterComposer($db: db, $table: table),
          createOrderingComposer: () =>
              $$RecentStickersTableOrderingComposer($db: db, $table: table),
          createComputedFieldComposer: () =>
              $$RecentStickersTableAnnotationComposer($db: db, $table: table),
          updateCompanionCallback:
              ({
                Value<String> stickerKey = const Value.absent(),
                Value<int> lastUsedAtUtcMs = const Value.absent(),
                Value<int> rowid = const Value.absent(),
              }) => RecentStickersCompanion(
                stickerKey: stickerKey,
                lastUsedAtUtcMs: lastUsedAtUtcMs,
                rowid: rowid,
              ),
          createCompanionCallback:
              ({
                required String stickerKey,
                required int lastUsedAtUtcMs,
                Value<int> rowid = const Value.absent(),
              }) => RecentStickersCompanion.insert(
                stickerKey: stickerKey,
                lastUsedAtUtcMs: lastUsedAtUtcMs,
                rowid: rowid,
              ),
          withReferenceMapper: (p0) => p0
              .map(
                (e) => (
                  e.readTable<$RecentStickersTable, RecentStickerRow>(table),
                  BaseReferences<
                    _$AppDatabase,
                    $RecentStickersTable,
                    RecentStickerRow
                  >(db, table, e),
                ),
              )
              .toList(),
          prefetchHooksCallback: null,
        ),
      );
}

typedef $$RecentStickersTableProcessedTableManager =
    ProcessedTableManager<
      _$AppDatabase,
      $RecentStickersTable,
      RecentStickerRow,
      $$RecentStickersTableFilterComposer,
      $$RecentStickersTableOrderingComposer,
      $$RecentStickersTableAnnotationComposer,
      $$RecentStickersTableCreateCompanionBuilder,
      $$RecentStickersTableUpdateCompanionBuilder,
      (
        RecentStickerRow,
        BaseReferences<_$AppDatabase, $RecentStickersTable, RecentStickerRow>,
      ),
      RecentStickerRow,
      PrefetchHooks Function()
    >;
typedef $$StickerPacksTableCreateCompanionBuilder =
    StickerPacksCompanion Function({
      required String id,
      required String name,
      required int createdAtUtcMs,
      required int updatedAtUtcMs,
      Value<int> rowid,
    });
typedef $$StickerPacksTableUpdateCompanionBuilder =
    StickerPacksCompanion Function({
      Value<String> id,
      Value<String> name,
      Value<int> createdAtUtcMs,
      Value<int> updatedAtUtcMs,
      Value<int> rowid,
    });

final class $$StickerPacksTableReferences
    extends BaseReferences<_$AppDatabase, $StickerPacksTable, StickerPackRow> {
  $$StickerPacksTableReferences(super.$_db, super.$_table, super.$_typedResult);

  static MultiTypedResultKey<$PackStickersTable, List<PackStickerRow>>
  _packStickersRefsTable(_$AppDatabase db) => MultiTypedResultKey.fromTable(
    db.packStickers,
    aliasName: 'sticker_packs__id__pack_stickers__pack_id',
  );

  $$PackStickersTableProcessedTableManager get packStickersRefs {
    final manager = $$PackStickersTableTableManager(
      $_db,
      $_db.packStickers,
    ).filter((f) => f.packId.id.sqlEquals($_itemColumn<String>('id')!));

    final cache = $_typedResult.readTableOrNull(_packStickersRefsTable($_db));
    return ProcessedTableManager(
      manager.$state.copyWith(prefetchedData: cache),
    );
  }
}

class $$StickerPacksTableFilterComposer
    extends Composer<_$AppDatabase, $StickerPacksTable> {
  $$StickerPacksTableFilterComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnFilters<String> get id => $composableBuilder(
    column: $table.id,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<String> get name => $composableBuilder(
    column: $table.name,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<int> get createdAtUtcMs => $composableBuilder(
    column: $table.createdAtUtcMs,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<int> get updatedAtUtcMs => $composableBuilder(
    column: $table.updatedAtUtcMs,
    builder: (column) => ColumnFilters(column),
  );

  Expression<bool> packStickersRefs(
    Expression<bool> Function($$PackStickersTableFilterComposer f) f,
  ) {
    final $$PackStickersTableFilterComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.id,
      referencedTable: $db.packStickers,
      getReferencedColumn: (t) => t.packId,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$PackStickersTableFilterComposer(
            $db: $db,
            $table: $db.packStickers,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return f(composer);
  }
}

class $$StickerPacksTableOrderingComposer
    extends Composer<_$AppDatabase, $StickerPacksTable> {
  $$StickerPacksTableOrderingComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnOrderings<String> get id => $composableBuilder(
    column: $table.id,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<String> get name => $composableBuilder(
    column: $table.name,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get createdAtUtcMs => $composableBuilder(
    column: $table.createdAtUtcMs,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get updatedAtUtcMs => $composableBuilder(
    column: $table.updatedAtUtcMs,
    builder: (column) => ColumnOrderings(column),
  );
}

class $$StickerPacksTableAnnotationComposer
    extends Composer<_$AppDatabase, $StickerPacksTable> {
  $$StickerPacksTableAnnotationComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  GeneratedColumn<String> get id =>
      $composableBuilder(column: $table.id, builder: (column) => column);

  GeneratedColumn<String> get name =>
      $composableBuilder(column: $table.name, builder: (column) => column);

  GeneratedColumn<int> get createdAtUtcMs => $composableBuilder(
    column: $table.createdAtUtcMs,
    builder: (column) => column,
  );

  GeneratedColumn<int> get updatedAtUtcMs => $composableBuilder(
    column: $table.updatedAtUtcMs,
    builder: (column) => column,
  );

  Expression<T> packStickersRefs<T extends Object>(
    Expression<T> Function($$PackStickersTableAnnotationComposer a) f,
  ) {
    final $$PackStickersTableAnnotationComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.id,
      referencedTable: $db.packStickers,
      getReferencedColumn: (t) => t.packId,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$PackStickersTableAnnotationComposer(
            $db: $db,
            $table: $db.packStickers,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return f(composer);
  }
}

class $$StickerPacksTableTableManager
    extends
        RootTableManager<
          _$AppDatabase,
          $StickerPacksTable,
          StickerPackRow,
          $$StickerPacksTableFilterComposer,
          $$StickerPacksTableOrderingComposer,
          $$StickerPacksTableAnnotationComposer,
          $$StickerPacksTableCreateCompanionBuilder,
          $$StickerPacksTableUpdateCompanionBuilder,
          (StickerPackRow, $$StickerPacksTableReferences),
          StickerPackRow,
          PrefetchHooks Function({bool packStickersRefs})
        > {
  $$StickerPacksTableTableManager(_$AppDatabase db, $StickerPacksTable table)
    : super(
        TableManagerState(
          db: db,
          table: table,
          createFilteringComposer: () =>
              $$StickerPacksTableFilterComposer($db: db, $table: table),
          createOrderingComposer: () =>
              $$StickerPacksTableOrderingComposer($db: db, $table: table),
          createComputedFieldComposer: () =>
              $$StickerPacksTableAnnotationComposer($db: db, $table: table),
          updateCompanionCallback:
              ({
                Value<String> id = const Value.absent(),
                Value<String> name = const Value.absent(),
                Value<int> createdAtUtcMs = const Value.absent(),
                Value<int> updatedAtUtcMs = const Value.absent(),
                Value<int> rowid = const Value.absent(),
              }) => StickerPacksCompanion(
                id: id,
                name: name,
                createdAtUtcMs: createdAtUtcMs,
                updatedAtUtcMs: updatedAtUtcMs,
                rowid: rowid,
              ),
          createCompanionCallback:
              ({
                required String id,
                required String name,
                required int createdAtUtcMs,
                required int updatedAtUtcMs,
                Value<int> rowid = const Value.absent(),
              }) => StickerPacksCompanion.insert(
                id: id,
                name: name,
                createdAtUtcMs: createdAtUtcMs,
                updatedAtUtcMs: updatedAtUtcMs,
                rowid: rowid,
              ),
          withReferenceMapper: (p0) => p0
              .map(
                (e) => (
                  e.readTable<$StickerPacksTable, StickerPackRow>(table),
                  $$StickerPacksTableReferences(db, table, e),
                ),
              )
              .toList(),
          prefetchHooksCallback: ({packStickersRefs = false}) {
            return PrefetchHooks(
              db: db,
              explicitlyWatchedTables: [if (packStickersRefs) db.packStickers],
              addJoins: null,
              getPrefetchedDataCallback: (items) async {
                return [
                  if (packStickersRefs)
                    await $_getPrefetchedDataByColumns<
                      StickerPackRow,
                      $StickerPacksTable,
                      PackStickerRow,
                      $PackStickersTable
                    >(
                      currentTable: table,
                      referencedTable: $$StickerPacksTableReferences
                          ._packStickersRefsTable(db),
                      managerFromTypedResult: (p0) =>
                          $$StickerPacksTableReferences(
                            db,
                            table,
                            p0,
                          ).packStickersRefs,
                      currentColumn: 'id',
                      referencedColumn: 'pack_id',
                      typedResults: items,
                    ),
                ];
              },
            );
          },
        ),
      );
}

typedef $$StickerPacksTableProcessedTableManager =
    ProcessedTableManager<
      _$AppDatabase,
      $StickerPacksTable,
      StickerPackRow,
      $$StickerPacksTableFilterComposer,
      $$StickerPacksTableOrderingComposer,
      $$StickerPacksTableAnnotationComposer,
      $$StickerPacksTableCreateCompanionBuilder,
      $$StickerPacksTableUpdateCompanionBuilder,
      (StickerPackRow, $$StickerPacksTableReferences),
      StickerPackRow,
      PrefetchHooks Function({bool packStickersRefs})
    >;
typedef $$PackStickersTableCreateCompanionBuilder =
    PackStickersCompanion Function({
      required String packId,
      required String stickerKey,
      required int addedAtUtcMs,
      Value<int> rowid,
    });
typedef $$PackStickersTableUpdateCompanionBuilder =
    PackStickersCompanion Function({
      Value<String> packId,
      Value<String> stickerKey,
      Value<int> addedAtUtcMs,
      Value<int> rowid,
    });

final class $$PackStickersTableReferences
    extends BaseReferences<_$AppDatabase, $PackStickersTable, PackStickerRow> {
  $$PackStickersTableReferences(super.$_db, super.$_table, super.$_typedResult);

  static $StickerPacksTable _packIdTable(_$AppDatabase db) =>
      db.stickerPacks.createAlias('pack_stickers__pack_id__sticker_packs__id');

  $$StickerPacksTableProcessedTableManager get packId {
    final $_column = $_itemColumn<String>('pack_id')!;

    final manager = $$StickerPacksTableTableManager(
      $_db,
      $_db.stickerPacks,
    ).filter((f) => f.id.sqlEquals($_column));
    final item = $_typedResult.readTableOrNull(_packIdTable($_db));
    if (item == null) return manager;
    return ProcessedTableManager(
      manager.$state.copyWith(prefetchedData: [item]),
    );
  }
}

class $$PackStickersTableFilterComposer
    extends Composer<_$AppDatabase, $PackStickersTable> {
  $$PackStickersTableFilterComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnFilters<String> get stickerKey => $composableBuilder(
    column: $table.stickerKey,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<int> get addedAtUtcMs => $composableBuilder(
    column: $table.addedAtUtcMs,
    builder: (column) => ColumnFilters(column),
  );

  $$StickerPacksTableFilterComposer get packId {
    final $$StickerPacksTableFilterComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.packId,
      referencedTable: $db.stickerPacks,
      getReferencedColumn: (t) => t.id,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$StickerPacksTableFilterComposer(
            $db: $db,
            $table: $db.stickerPacks,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return composer;
  }
}

class $$PackStickersTableOrderingComposer
    extends Composer<_$AppDatabase, $PackStickersTable> {
  $$PackStickersTableOrderingComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnOrderings<String> get stickerKey => $composableBuilder(
    column: $table.stickerKey,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get addedAtUtcMs => $composableBuilder(
    column: $table.addedAtUtcMs,
    builder: (column) => ColumnOrderings(column),
  );

  $$StickerPacksTableOrderingComposer get packId {
    final $$StickerPacksTableOrderingComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.packId,
      referencedTable: $db.stickerPacks,
      getReferencedColumn: (t) => t.id,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$StickerPacksTableOrderingComposer(
            $db: $db,
            $table: $db.stickerPacks,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return composer;
  }
}

class $$PackStickersTableAnnotationComposer
    extends Composer<_$AppDatabase, $PackStickersTable> {
  $$PackStickersTableAnnotationComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  GeneratedColumn<String> get stickerKey => $composableBuilder(
    column: $table.stickerKey,
    builder: (column) => column,
  );

  GeneratedColumn<int> get addedAtUtcMs => $composableBuilder(
    column: $table.addedAtUtcMs,
    builder: (column) => column,
  );

  $$StickerPacksTableAnnotationComposer get packId {
    final $$StickerPacksTableAnnotationComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.packId,
      referencedTable: $db.stickerPacks,
      getReferencedColumn: (t) => t.id,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$StickerPacksTableAnnotationComposer(
            $db: $db,
            $table: $db.stickerPacks,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return composer;
  }
}

class $$PackStickersTableTableManager
    extends
        RootTableManager<
          _$AppDatabase,
          $PackStickersTable,
          PackStickerRow,
          $$PackStickersTableFilterComposer,
          $$PackStickersTableOrderingComposer,
          $$PackStickersTableAnnotationComposer,
          $$PackStickersTableCreateCompanionBuilder,
          $$PackStickersTableUpdateCompanionBuilder,
          (PackStickerRow, $$PackStickersTableReferences),
          PackStickerRow,
          PrefetchHooks Function({bool packId})
        > {
  $$PackStickersTableTableManager(_$AppDatabase db, $PackStickersTable table)
    : super(
        TableManagerState(
          db: db,
          table: table,
          createFilteringComposer: () =>
              $$PackStickersTableFilterComposer($db: db, $table: table),
          createOrderingComposer: () =>
              $$PackStickersTableOrderingComposer($db: db, $table: table),
          createComputedFieldComposer: () =>
              $$PackStickersTableAnnotationComposer($db: db, $table: table),
          updateCompanionCallback:
              ({
                Value<String> packId = const Value.absent(),
                Value<String> stickerKey = const Value.absent(),
                Value<int> addedAtUtcMs = const Value.absent(),
                Value<int> rowid = const Value.absent(),
              }) => PackStickersCompanion(
                packId: packId,
                stickerKey: stickerKey,
                addedAtUtcMs: addedAtUtcMs,
                rowid: rowid,
              ),
          createCompanionCallback:
              ({
                required String packId,
                required String stickerKey,
                required int addedAtUtcMs,
                Value<int> rowid = const Value.absent(),
              }) => PackStickersCompanion.insert(
                packId: packId,
                stickerKey: stickerKey,
                addedAtUtcMs: addedAtUtcMs,
                rowid: rowid,
              ),
          withReferenceMapper: (p0) => p0
              .map(
                (e) => (
                  e.readTable<$PackStickersTable, PackStickerRow>(table),
                  $$PackStickersTableReferences(db, table, e),
                ),
              )
              .toList(),
          prefetchHooksCallback: ({packId = false}) {
            return PrefetchHooks(
              db: db,
              explicitlyWatchedTables: [],
              addJoins:
                  <
                    T extends TableManagerState<
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic
                    >
                  >(state) {
                    if (packId) {
                      state = state.withJoin(
                        currentTable: table,
                        currentColumn: table.packId,
                        referencedTable: $$PackStickersTableReferences
                            ._packIdTable(db),
                        referencedColumn: $$PackStickersTableReferences
                            ._packIdTable(db)
                            .id,
                      ) as T;
                    }

                    return state;
                  },
              getPrefetchedDataCallback: (items) async {
                return [];
              },
            );
          },
        ),
      );
}

typedef $$PackStickersTableProcessedTableManager =
    ProcessedTableManager<
      _$AppDatabase,
      $PackStickersTable,
      PackStickerRow,
      $$PackStickersTableFilterComposer,
      $$PackStickersTableOrderingComposer,
      $$PackStickersTableAnnotationComposer,
      $$PackStickersTableCreateCompanionBuilder,
      $$PackStickersTableUpdateCompanionBuilder,
      (PackStickerRow, $$PackStickersTableReferences),
      PackStickerRow,
      PrefetchHooks Function({bool packId})
    >;

class $AppDatabaseManager {
  final _$AppDatabase _db;
  $AppDatabaseManager(this._db);
  $$LikedStickersTableTableManager get likedStickers =>
      $$LikedStickersTableTableManager(_db, _db.likedStickers);
  $$RecentStickersTableTableManager get recentStickers =>
      $$RecentStickersTableTableManager(_db, _db.recentStickers);
  $$StickerPacksTableTableManager get stickerPacks =>
      $$StickerPacksTableTableManager(_db, _db.stickerPacks);
  $$PackStickersTableTableManager get packStickers =>
      $$PackStickersTableTableManager(_db, _db.packStickers);
}
