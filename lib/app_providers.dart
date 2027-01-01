import 'package:riverpod_annotation/riverpod_annotation.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'package:yolker/core/sticker_pack.dart';
import 'package:yolker/data/db/app_database.dart';
import 'package:yolker/data/prefs_repository.dart';
import 'package:yolker/data/repositories/sticker_library_repository.dart';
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
AppDatabase appDatabase(Ref ref) =>
    throw UnimplementedError('Override appDatabaseProvider in bootstrap.');

@Riverpod(keepAlive: true)
PrefsRepository prefsRepository(Ref ref) =>
    PrefsRepository(ref.watch(sharedPreferencesProvider));

@Riverpod(keepAlive: true)
StickerLibraryRepository stickerLibraryRepository(Ref ref) =>
    StickerLibraryRepository(ref.watch(appDatabaseProvider));

@Riverpod(keepAlive: true)
Stream<List<String>> likedStickerKeysOrdered(Ref ref) =>
    ref.watch(stickerLibraryRepositoryProvider).watchLikedKeysOrdered();

@Riverpod(keepAlive: true)
Stream<Set<String>> likedStickerKeys(Ref ref) =>
    ref.watch(stickerLibraryRepositoryProvider).watchLikedKeys();

@Riverpod(keepAlive: true)
Stream<List<String>> recentStickerKeys(Ref ref) =>
    ref.watch(stickerLibraryRepositoryProvider).watchRecentKeys();

@Riverpod(keepAlive: true)
Stream<List<StickerPack>> stickerPacks(Ref ref) =>
    ref.watch(stickerLibraryRepositoryProvider).watchPacks();

@riverpod
Stream<List<String>> packStickerKeys(Ref ref, String packId) =>
    ref.watch(stickerLibraryRepositoryProvider).watchPackStickerKeys(packId);

@riverpod
Stream<Set<String>> stickerPackIds(Ref ref, String stickerKey) => ref
    .watch(stickerLibraryRepositoryProvider)
    .watchPackIdsForSticker(stickerKey);

@Riverpod(keepAlive: true)
class IsHapticsEnabled extends _$IsHapticsEnabled {
  @override
  bool build() => ref.watch(prefsRepositoryProvider).isHapticsEnabled;

  Future<void> setEnabled(bool enabled) async {
    await ref.read(prefsRepositoryProvider).saveHapticsEnabled(enabled);
    state = enabled;
  }
}
