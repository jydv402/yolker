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
