import 'package:flutter/foundation.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/core/app_failure.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/core/sticker.dart';

part 'stickers_notifier.g.dart';

@immutable
class StickersState {
  const new({
    required this.hasFolderAccess,
    required this.stickers,
    this.errorMessage,
    this.rejectCount = 0,
  });

  final bool hasFolderAccess;
  final List<Sticker> stickers;
  final String? errorMessage;
  final int rejectCount;

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is StickersState &&
          other.hasFolderAccess == hasFolderAccess &&
          other.errorMessage == errorMessage &&
          other.rejectCount == rejectCount &&
          other.stickers.length == stickers.length &&
          (stickers.isEmpty || other.stickers.first == stickers.first);

  @override
  int get hashCode =>
      Object.hash(hasFolderAccess, errorMessage, rejectCount, stickers.length);
}

@riverpod
class StickersNotifier extends _$StickersNotifier {
  @override
  Future<StickersState> build() => _loadFromSavedUri();

  Future<StickersState> _loadFromSavedUri() async {
    final prefs = ref.read(prefsRepositoryProvider);
    final gateway = ref.read(nativeGatewayProvider);
    final treeUri = prefs.mediaTreeUri;
    if (treeUri == null || treeUri.isEmpty) {
      return const StickersState(hasFolderAccess: false, stickers: []);
    }
    final accessResult = await gateway.hasFolderAccess(treeUri);
    final hasAccess = switch (accessResult) {
      Ok(:final value) => value,
      Err() => false,
    };
    if (!hasAccess) {
      return const StickersState(hasFolderAccess: false, stickers: []);
    }
    final listResult = await gateway.listStickers(treeUri);
    return switch (listResult) {
      Ok(:final value) => StickersState(hasFolderAccess: true, stickers: value),
      Err(:final failure) => StickersState(
        hasFolderAccess: true,
        stickers: const [],
        errorMessage: failure.userMessage,
        rejectCount: 1,
      ),
    };
  }

  Future<void> refresh() async {
    state = const AsyncLoading();
    final next = await _loadFromSavedUri();
    if (!ref.mounted) return;
    state = AsyncData(next);
  }

  Future<bool> pickFolder() async {
    final gateway = ref.read(nativeGatewayProvider);
    final prefs = ref.read(prefsRepositoryProvider);
    final result = await gateway.pickMediaFolder();
    if (!ref.mounted) return false;
    final current =
        state.value ??
        const StickersState(hasFolderAccess: false, stickers: []);
    switch (result) {
      case Ok(:final value):
        await prefs.saveMediaTreeUri(value);
        if (!ref.mounted) return true;
        final listResult = await gateway.listStickers(value);
        if (!ref.mounted) return true;
        state = AsyncData(switch (listResult) {
          Ok(:final value) => StickersState(
            hasFolderAccess: true,
            stickers: value,
          ),
          Err(:final failure) => StickersState(
            hasFolderAccess: true,
            stickers: const [],
            errorMessage: failure.userMessage,
            rejectCount: current.rejectCount + 1,
          ),
        });
        return true;
      case Err(:final failure):
        if (failure is FolderCancelledFailure) return false;
        state = AsyncData(
          StickersState(
            hasFolderAccess: current.hasFolderAccess,
            stickers: current.stickers,
            errorMessage: failure.userMessage,
            rejectCount: current.rejectCount + 1,
          ),
        );
        return false;
    }
  }
}
