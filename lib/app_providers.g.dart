// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'app_providers.dart';

// **************************************************************************
// RiverpodGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// ignore_for_file: type=lint, type=warning

@ProviderFor(sharedPreferences)
final sharedPreferencesProvider = SharedPreferencesProvider._();

final class SharedPreferencesProvider
    extends
        $FunctionalProvider<
          SharedPreferences,
          SharedPreferences,
          SharedPreferences
        >
    with $Provider<SharedPreferences> {
  SharedPreferencesProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'sharedPreferencesProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$sharedPreferencesHash();

  @$internal
  @override
  $ProviderElement<SharedPreferences> $createElement(
    $ProviderPointer pointer,
  ) => $ProviderElement(pointer);

  @override
  SharedPreferences create(Ref ref) {
    return sharedPreferences(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(SharedPreferences value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<SharedPreferences>(value),
    );
  }
}

String _$sharedPreferencesHash() => r'64c4fc454e7111f05a8d04275de4dfaf7f4df3ba';

@ProviderFor(nativeGateway)
final nativeGatewayProvider = NativeGatewayProvider._();

final class NativeGatewayProvider
    extends $FunctionalProvider<NativeGateway, NativeGateway, NativeGateway>
    with $Provider<NativeGateway> {
  NativeGatewayProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'nativeGatewayProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$nativeGatewayHash();

  @$internal
  @override
  $ProviderElement<NativeGateway> $createElement($ProviderPointer pointer) =>
      $ProviderElement(pointer);

  @override
  NativeGateway create(Ref ref) {
    return nativeGateway(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(NativeGateway value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<NativeGateway>(value),
    );
  }
}

String _$nativeGatewayHash() => r'b380581953d12e3fa4871f58e2f0fd9cd0d47c96';

@ProviderFor(appDatabase)
final appDatabaseProvider = AppDatabaseProvider._();

final class AppDatabaseProvider
    extends $FunctionalProvider<AppDatabase, AppDatabase, AppDatabase>
    with $Provider<AppDatabase> {
  AppDatabaseProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'appDatabaseProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$appDatabaseHash();

  @$internal
  @override
  $ProviderElement<AppDatabase> $createElement($ProviderPointer pointer) =>
      $ProviderElement(pointer);

  @override
  AppDatabase create(Ref ref) {
    return appDatabase(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(AppDatabase value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<AppDatabase>(value),
    );
  }
}

String _$appDatabaseHash() => r'559b7dc509cd053d5cd3c2b65d0f90e1f8b3affc';

@ProviderFor(prefsRepository)
final prefsRepositoryProvider = PrefsRepositoryProvider._();

final class PrefsRepositoryProvider
    extends
        $FunctionalProvider<PrefsRepository, PrefsRepository, PrefsRepository>
    with $Provider<PrefsRepository> {
  PrefsRepositoryProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'prefsRepositoryProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$prefsRepositoryHash();

  @$internal
  @override
  $ProviderElement<PrefsRepository> $createElement($ProviderPointer pointer) =>
      $ProviderElement(pointer);

  @override
  PrefsRepository create(Ref ref) {
    return prefsRepository(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(PrefsRepository value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<PrefsRepository>(value),
    );
  }
}

String _$prefsRepositoryHash() => r'2f4f175f2527779ee2c634d6bc94b71a6a6db1eb';

@ProviderFor(stickerLibraryRepository)
final stickerLibraryRepositoryProvider = StickerLibraryRepositoryProvider._();

final class StickerLibraryRepositoryProvider
    extends
        $FunctionalProvider<
          StickerLibraryRepository,
          StickerLibraryRepository,
          StickerLibraryRepository
        >
    with $Provider<StickerLibraryRepository> {
  StickerLibraryRepositoryProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'stickerLibraryRepositoryProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$stickerLibraryRepositoryHash();

  @$internal
  @override
  $ProviderElement<StickerLibraryRepository> $createElement(
    $ProviderPointer pointer,
  ) => $ProviderElement(pointer);

  @override
  StickerLibraryRepository create(Ref ref) {
    return stickerLibraryRepository(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(StickerLibraryRepository value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<StickerLibraryRepository>(value),
    );
  }
}

String _$stickerLibraryRepositoryHash() =>
    r'cdcdd8cd2d32576b8f21921aadbec052673a6466';

@ProviderFor(likedStickerKeysOrdered)
final likedStickerKeysOrderedProvider = LikedStickerKeysOrderedProvider._();

final class LikedStickerKeysOrderedProvider
    extends
        $FunctionalProvider<
          AsyncValue<List<String>>,
          List<String>,
          Stream<List<String>>
        >
    with $FutureModifier<List<String>>, $StreamProvider<List<String>> {
  LikedStickerKeysOrderedProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'likedStickerKeysOrderedProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$likedStickerKeysOrderedHash();

  @$internal
  @override
  $StreamProviderElement<List<String>> $createElement(
    $ProviderPointer pointer,
  ) => $StreamProviderElement(pointer);

  @override
  Stream<List<String>> create(Ref ref) {
    return likedStickerKeysOrdered(ref);
  }
}

String _$likedStickerKeysOrderedHash() =>
    r'7ab53ac90812478f2da0cf7f3be27259932c0a48';

@ProviderFor(likedStickerKeys)
final likedStickerKeysProvider = LikedStickerKeysProvider._();

final class LikedStickerKeysProvider
    extends
        $FunctionalProvider<
          AsyncValue<Set<String>>,
          Set<String>,
          Stream<Set<String>>
        >
    with $FutureModifier<Set<String>>, $StreamProvider<Set<String>> {
  LikedStickerKeysProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'likedStickerKeysProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$likedStickerKeysHash();

  @$internal
  @override
  $StreamProviderElement<Set<String>> $createElement(
    $ProviderPointer pointer,
  ) => $StreamProviderElement(pointer);

  @override
  Stream<Set<String>> create(Ref ref) {
    return likedStickerKeys(ref);
  }
}

String _$likedStickerKeysHash() => r'ae4b247a4d852d0dab94abdd98e4117f78733f9a';

@ProviderFor(recentStickerKeys)
final recentStickerKeysProvider = RecentStickerKeysProvider._();

final class RecentStickerKeysProvider
    extends
        $FunctionalProvider<
          AsyncValue<List<String>>,
          List<String>,
          Stream<List<String>>
        >
    with $FutureModifier<List<String>>, $StreamProvider<List<String>> {
  RecentStickerKeysProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'recentStickerKeysProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$recentStickerKeysHash();

  @$internal
  @override
  $StreamProviderElement<List<String>> $createElement(
    $ProviderPointer pointer,
  ) => $StreamProviderElement(pointer);

  @override
  Stream<List<String>> create(Ref ref) {
    return recentStickerKeys(ref);
  }
}

String _$recentStickerKeysHash() => r'9ecfc79e6ec70587fb3add7df90c0a7fbf807012';

@ProviderFor(stickerPacks)
final stickerPacksProvider = StickerPacksProvider._();

final class StickerPacksProvider
    extends
        $FunctionalProvider<
          AsyncValue<List<StickerPack>>,
          List<StickerPack>,
          Stream<List<StickerPack>>
        >
    with
        $FutureModifier<List<StickerPack>>,
        $StreamProvider<List<StickerPack>> {
  StickerPacksProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'stickerPacksProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$stickerPacksHash();

  @$internal
  @override
  $StreamProviderElement<List<StickerPack>> $createElement(
    $ProviderPointer pointer,
  ) => $StreamProviderElement(pointer);

  @override
  Stream<List<StickerPack>> create(Ref ref) {
    return stickerPacks(ref);
  }
}

String _$stickerPacksHash() => r'7cd6013d9bc270c945d6bcfebdc80e0418e405dd';

@ProviderFor(packStickerKeys)
final packStickerKeysProvider = PackStickerKeysFamily._();

final class PackStickerKeysProvider
    extends
        $FunctionalProvider<
          AsyncValue<List<String>>,
          List<String>,
          Stream<List<String>>
        >
    with $FutureModifier<List<String>>, $StreamProvider<List<String>> {
  PackStickerKeysProvider._({
    required PackStickerKeysFamily super.from,
    required String super.argument,
  }) : super(
         retry: null,
         name: r'packStickerKeysProvider',
         isAutoDispose: true,
         dependencies: null,
         $allTransitiveDependencies: null,
       );

  @override
  String debugGetCreateSourceHash() => _$packStickerKeysHash();

  @override
  String toString() {
    return r'packStickerKeysProvider'
        ''
        '($argument)';
  }

  @$internal
  @override
  $StreamProviderElement<List<String>> $createElement(
    $ProviderPointer pointer,
  ) => $StreamProviderElement(pointer);

  @override
  Stream<List<String>> create(Ref ref) {
    final argument = this.argument as String;
    return packStickerKeys(ref, argument);
  }

  @override
  bool operator ==(Object other) {
    return other is PackStickerKeysProvider && other.argument == argument;
  }

  @override
  int get hashCode {
    return argument.hashCode;
  }
}

String _$packStickerKeysHash() => r'b8efad7012b9240459d305c7bae2e42857efa1bb';

final class PackStickerKeysFamily extends $Family
    with $FunctionalFamilyOverride<Stream<List<String>>, String> {
  PackStickerKeysFamily._()
    : super(
        retry: null,
        name: r'packStickerKeysProvider',
        dependencies: null,
        $allTransitiveDependencies: null,
        isAutoDispose: true,
      );

  PackStickerKeysProvider call(String packId) =>
      PackStickerKeysProvider._(argument: packId, from: this);

  @override
  String toString() => r'packStickerKeysProvider';
}

@ProviderFor(stickerPackIds)
final stickerPackIdsProvider = StickerPackIdsFamily._();

final class StickerPackIdsProvider
    extends
        $FunctionalProvider<
          AsyncValue<Set<String>>,
          Set<String>,
          Stream<Set<String>>
        >
    with $FutureModifier<Set<String>>, $StreamProvider<Set<String>> {
  StickerPackIdsProvider._({
    required StickerPackIdsFamily super.from,
    required String super.argument,
  }) : super(
         retry: null,
         name: r'stickerPackIdsProvider',
         isAutoDispose: true,
         dependencies: null,
         $allTransitiveDependencies: null,
       );

  @override
  String debugGetCreateSourceHash() => _$stickerPackIdsHash();

  @override
  String toString() {
    return r'stickerPackIdsProvider'
        ''
        '($argument)';
  }

  @$internal
  @override
  $StreamProviderElement<Set<String>> $createElement(
    $ProviderPointer pointer,
  ) => $StreamProviderElement(pointer);

  @override
  Stream<Set<String>> create(Ref ref) {
    final argument = this.argument as String;
    return stickerPackIds(ref, argument);
  }

  @override
  bool operator ==(Object other) {
    return other is StickerPackIdsProvider && other.argument == argument;
  }

  @override
  int get hashCode {
    return argument.hashCode;
  }
}

String _$stickerPackIdsHash() => r'396da41347ebe6ace10f7a732b7ae58a6333221f';

final class StickerPackIdsFamily extends $Family
    with $FunctionalFamilyOverride<Stream<Set<String>>, String> {
  StickerPackIdsFamily._()
    : super(
        retry: null,
        name: r'stickerPackIdsProvider',
        dependencies: null,
        $allTransitiveDependencies: null,
        isAutoDispose: true,
      );

  StickerPackIdsProvider call(String stickerKey) =>
      StickerPackIdsProvider._(argument: stickerKey, from: this);

  @override
  String toString() => r'stickerPackIdsProvider';
}

@ProviderFor(IsHapticsEnabled)
final isHapticsEnabledProvider = IsHapticsEnabledProvider._();

final class IsHapticsEnabledProvider
    extends $NotifierProvider<IsHapticsEnabled, bool> {
  IsHapticsEnabledProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'isHapticsEnabledProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$isHapticsEnabledHash();

  @$internal
  @override
  IsHapticsEnabled create() => IsHapticsEnabled();

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(bool value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<bool>(value),
    );
  }
}

String _$isHapticsEnabledHash() => r'aad9cb740c80cc08d5d91a3d634ee78155b3c790';

abstract class _$IsHapticsEnabled extends $Notifier<bool> {
  bool build();
  @$mustCallSuper
  @override
  WhenComplete runBuild() {
    final ref = this.ref as $Ref<bool, bool>;
    final element =
        ref.element
            as $ClassProviderElement<
              AnyNotifier<bool, bool>,
              bool,
              Object?,
              Object?
            >;
    return element.handleCreate(ref, build);
  }
}
