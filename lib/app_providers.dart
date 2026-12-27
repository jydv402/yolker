import 'package:riverpod_annotation/riverpod_annotation.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'package:yolker/data/prefs_repository.dart';
import 'package:yolker/services/native_gateway.dart';

part 'app_providers.g.dart';

@Riverpod(keepAlive: true)
SharedPreferences sharedPreferences(Ref ref) => throw UnimplementedError(
  'Override sharedPreferencesProvider in bootstrap.',
);

@Riverpod(keepAlive: true)
NativeGateway nativeGateway(Ref ref) =>
    throw UnimplementedError('Override nativeGatewayProvider in bootstrap.');

@Riverpod(keepAlive: true)
PrefsRepository prefsRepository(Ref ref) =>
    PrefsRepository(ref.watch(sharedPreferencesProvider));

@Riverpod(keepAlive: true)
class IsHapticsEnabled extends _$IsHapticsEnabled {
  @override
  bool build() => ref.watch(prefsRepositoryProvider).isHapticsEnabled;

  Future<void> setEnabled(bool enabled) async {
    await ref.read(prefsRepositoryProvider).saveHapticsEnabled(enabled);
    state = enabled;
  }
}
