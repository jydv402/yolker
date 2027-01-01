import 'dart:io';

import 'package:flutter/foundation.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/core/keyboard_height.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/core/sticker.dart';
import 'package:yolker/core/webp_metadata_parser.dart';

part 'keyboard_notifier.g.dart';

enum CommitOutcome { idle, committed, rejected }

enum CommittingMode { none, sticker, gif }

@immutable
sealed class KeyboardFilter {
  const new();
}

final class NewestFilter extends KeyboardFilter {
  const new();
}

final class OldestFilter extends KeyboardFilter {
  const new();
}

final class FavoritesFilter extends KeyboardFilter {
  const new();
}

final class RecentsFilter extends KeyboardFilter {
  const new();
}

final class PackFilter extends KeyboardFilter {
  const new(this.packId);
  final String packId;

  @override
  bool operator ==(Object other) =>
      identical(this, other) || other is PackFilter && other.packId == packId;

  @override
  int get hashCode => packId.hashCode;
}

Future<bool> _readIsAnimatedWebp(String path) async {
  final bytes = await File(path).readAsBytes();
  return WebpMetadataParser.parse(bytes).isAnimated;
}

@immutable
class KeyboardState {
  const new({
    required this.hasFolderAccess,
    required this.stickers,
    required this.keyboardHeightDp,
    this.selectedFilter = const NewestFilter(),
    this.sortOldest = false,
    this.isScanning = false,
    this.selectedSticker,
    this.isSelectedAnimated = false,
    this.hostSupportsGif = false,
    this.committingMode = .none,
    this.errorMessage,
    this.rejectCount = 0,
    this.lastCommitOutcome = .idle,
  });

  final bool hasFolderAccess;
  final List<Sticker> stickers;
  final int keyboardHeightDp;
  final KeyboardFilter selectedFilter;
  final bool sortOldest;
  final bool isScanning;
  final Sticker? selectedSticker;
  final bool isSelectedAnimated;
  final bool hostSupportsGif;
  final CommittingMode committingMode;
  final String? errorMessage;
  final int rejectCount;
  final CommitOutcome lastCommitOutcome;

  bool get isCommitting => committingMode != .none;

  KeyboardState copyWith({
    bool? hasFolderAccess,
    List<Sticker>? stickers,
    int? keyboardHeightDp,
    KeyboardFilter? selectedFilter,
    bool? sortOldest,
    bool? isScanning,
    Sticker? selectedSticker,
    bool clearSelectedSticker = false,
    bool? isSelectedAnimated,
    bool? hostSupportsGif,
    CommittingMode? committingMode,
    String? errorMessage,
    bool clearErrorMessage = false,
    int? rejectCount,
    CommitOutcome? lastCommitOutcome,
  }) => KeyboardState(
    hasFolderAccess: hasFolderAccess ?? this.hasFolderAccess,
    stickers: stickers ?? this.stickers,
    keyboardHeightDp: keyboardHeightDp ?? this.keyboardHeightDp,
    selectedFilter: selectedFilter ?? this.selectedFilter,
    sortOldest: sortOldest ?? this.sortOldest,
    isScanning: isScanning ?? this.isScanning,
    selectedSticker: clearSelectedSticker
        ? null
        : (selectedSticker ?? this.selectedSticker),
    isSelectedAnimated:
        !clearSelectedSticker &&
        (isSelectedAnimated ?? this.isSelectedAnimated),
    hostSupportsGif: hostSupportsGif ?? this.hostSupportsGif,
    committingMode: committingMode ?? this.committingMode,
    errorMessage: clearErrorMessage
        ? null
        : (errorMessage ?? this.errorMessage),
    rejectCount: rejectCount ?? this.rejectCount,
    lastCommitOutcome: lastCommitOutcome ?? this.lastCommitOutcome,
  );

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is KeyboardState &&
          other.hasFolderAccess == hasFolderAccess &&
          other.keyboardHeightDp == keyboardHeightDp &&
          other.selectedFilter == selectedFilter &&
          other.sortOldest == sortOldest &&
          other.isScanning == isScanning &&
          other.selectedSticker == selectedSticker &&
          other.isSelectedAnimated == isSelectedAnimated &&
          other.hostSupportsGif == hostSupportsGif &&
          other.committingMode == committingMode &&
          other.errorMessage == errorMessage &&
          other.rejectCount == rejectCount &&
          other.lastCommitOutcome == lastCommitOutcome &&
          other.stickers.length == stickers.length &&
          (stickers.isEmpty || other.stickers.first == stickers.first);

  @override
  int get hashCode => Object.hash(
    hasFolderAccess,
    keyboardHeightDp,
    selectedFilter,
    sortOldest,
    isScanning,
    selectedSticker,
    isSelectedAnimated,
    hostSupportsGif,
    committingMode,
    errorMessage,
    rejectCount,
    lastCommitOutcome,
    stickers.length,
  );
}

@riverpod
class KeyboardNotifier extends _$KeyboardNotifier {
  @override
  KeyboardState build() {
    final gateway = ref.watch(nativeGatewayProvider);
    final prefs = ref.watch(prefsRepositoryProvider);
    gateway.setOnShowHandler(
      ({required supportsGif}) =>
          onKeyboardShown(supportsGif: supportsGif).ignore(),
    );
    ref.onDispose(() => gateway.setOnShowHandler(null));

    Future.microtask(refresh).ignore();
    return KeyboardState(
      hasFolderAccess: (prefs.mediaTreeUri ?? '').isNotEmpty,
      stickers: const [],
      keyboardHeightDp: prefs.keyboardHeightDp,
      isScanning: true,
    );
  }

  Future<void> onKeyboardShown({required bool supportsGif}) async {
    await ref.read(prefsRepositoryProvider).reload();
    if (!ref.mounted) return;
    // Re-query Drift streams on every IME open so likes/packs edited in the
    // main app engine are reflected immediately.
    ref
      ..invalidate(isHapticsEnabledProvider)
      ..invalidate(likedStickerKeysOrderedProvider)
      ..invalidate(likedStickerKeysProvider)
      ..invalidate(recentStickerKeysProvider)
      ..invalidate(stickerPacksProvider);
    if (state.selectedFilter case PackFilter(:final packId)) {
      ref.invalidate(packStickerKeysProvider(packId));
    }
    state = state.copyWith(
      keyboardHeightDp: ref.read(prefsRepositoryProvider).keyboardHeightDp,
      hostSupportsGif: supportsGif,
      clearSelectedSticker: true,
      clearErrorMessage: true,
      committingMode: .none,
      lastCommitOutcome: .idle,
    );
    await refresh();
  }

  void setFilter(KeyboardFilter filter) {
    if (state.selectedFilter == filter) return;
    final nextSortOldest = switch (filter) {
      NewestFilter() => false,
      OldestFilter() => true,
      _ => state.sortOldest,
    };
    state = state.copyWith(
      selectedFilter: filter,
      sortOldest: nextSortOldest,
      clearSelectedSticker: true,
    );
  }

  void toggleLike(String stickerKey) {
    ref.read(stickerLibraryRepositoryProvider).toggleLike(stickerKey).ignore();
  }

  Future<void> refresh() async {
    final prefs = ref.read(prefsRepositoryProvider);
    final gateway = ref.read(nativeGatewayProvider);
    await prefs.reload();
    if (!ref.mounted) return;

    final supportsGif = await gateway.checkSupportsGif();
    if (!ref.mounted) return;

    final heightDp = prefs.keyboardHeightDp;
    final treeUri = prefs.mediaTreeUri;
    if (treeUri == null || treeUri.isEmpty) {
      state = state.copyWith(
        hasFolderAccess: false,
        stickers: const [],
        keyboardHeightDp: heightDp,
        hostSupportsGif: supportsGif,
        isScanning: false,
      );
      return;
    }

    state = state.copyWith(
      keyboardHeightDp: heightDp,
      hostSupportsGif: supportsGif,
      isScanning: true,
    );
    final accessResult = await gateway.hasFolderAccess(treeUri);
    if (!ref.mounted) return;
    final hasAccess = switch (accessResult) {
      Ok(:final value) => value,
      Err() => false,
    };
    if (!hasAccess) {
      state = state.copyWith(
        hasFolderAccess: false,
        stickers: const [],
        isScanning: false,
      );
      return;
    }

    final listResult = await gateway.listStickers(treeUri);
    if (!ref.mounted) return;
    state = switch (listResult) {
      Ok(:final value) => state.copyWith(
        hasFolderAccess: true,
        stickers: value,
        isScanning: false,
        clearErrorMessage: true,
      ),
      Err(:final failure) => state.copyWith(
        hasFolderAccess: true,
        isScanning: false,
        errorMessage: failure.userMessage,
        rejectCount: state.rejectCount + 1,
      ),
    };
  }

  void selectSticker(Sticker sticker) {
    state = state.copyWith(
      selectedSticker: sticker,
      isSelectedAnimated: false,
      clearErrorMessage: true,
      lastCommitOutcome: .idle,
    );
    final gateway = ref.read(nativeGatewayProvider);
    // Start normalizing while the user looks at the preview pane.
    gateway.prewarmSticker(sticker.uri).ignore();
    _inspectAnimated(sticker.uri).ignore();
  }

  Future<void> _inspectAnimated(String uri) async {
    final staged = await ref.read(nativeGatewayProvider).stageSticker(uri);
    if (!ref.mounted || state.selectedSticker?.uri != uri) return;
    switch (staged) {
      case Ok(:final value):
        final isAnimated = await compute(_readIsAnimatedWebp, value);
        if (!ref.mounted || state.selectedSticker?.uri != uri) return;
        state = state.copyWith(isSelectedAnimated: isAnimated);
      case Err():
        break;
    }
  }

  void cancelPreview() {
    state = state.copyWith(
      clearSelectedSticker: true,
      clearErrorMessage: true,
      committingMode: .none,
      lastCommitOutcome: .idle,
    );
  }

  void dismissError() {
    state = state.copyWith(clearErrorMessage: true);
  }

  Future<CommitOutcome> commitSelected() => _runCommit(asGif: false);

  Future<CommitOutcome> commitSelectedAsGif() => _runCommit(asGif: true);

  Future<CommitOutcome> _runCommit({required bool asGif}) async {
    final sticker = state.selectedSticker;
    if (sticker == null || state.isCommitting) return .idle;

    // Immediate same-frame committing acknowledgment.
    state = state.copyWith(
      committingMode: asGif ? .gif : .sticker,
      clearErrorMessage: true,
      lastCommitOutcome: .idle,
    );

    final gateway = ref.read(nativeGatewayProvider);
    final result = asGif
        ? await gateway.commitStickerAsGif(sticker.uri)
        : await gateway.commitSticker(sticker.uri);
    if (!ref.mounted) return .idle;

    switch (result) {
      case Ok():
        ref
            .read(stickerLibraryRepositoryProvider)
            .recordRecent(sticker.displayName)
            .ignore();
        state = state.copyWith(
          committingMode: .none,
          clearSelectedSticker: true,
          lastCommitOutcome: .committed,
        );
        return .committed;
      case Err(:final failure):
        state = state.copyWith(
          committingMode: .none,
          errorMessage: failure.userMessage,
          rejectCount: state.rejectCount + 1,
          lastCommitOutcome: .rejected,
        );
        return .rejected;
    }
  }

  Future<void> switchKeyboard() =>
      ref.read(nativeGatewayProvider).switchKeyboard();

  Future<void> openApp() => ref.read(nativeGatewayProvider).openApp();

  int get effectiveHeightFallback => defaultKeyboardHeightDp;
}
