import 'package:flutter/foundation.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/core/keyboard_height.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/core/sticker.dart';

part 'keyboard_notifier.g.dart';

enum CommitOutcome { idle, committed, rejected }

@immutable
class KeyboardState {
  const new({
    required this.hasFolderAccess,
    required this.stickers,
    required this.keyboardHeightDp,
    this.isScanning = false,
    this.selectedSticker,
    this.isCommitting = false,
    this.errorMessage,
    this.rejectCount = 0,
    this.lastCommitOutcome = .idle,
  });

  final bool hasFolderAccess;
  final List<Sticker> stickers;
  final int keyboardHeightDp;
  final bool isScanning;
  final Sticker? selectedSticker;
  final bool isCommitting;
  final String? errorMessage;
  final int rejectCount;
  final CommitOutcome lastCommitOutcome;

  KeyboardState copyWith({
    bool? hasFolderAccess,
    List<Sticker>? stickers,
    int? keyboardHeightDp,
    bool? isScanning,
    Sticker? selectedSticker,
    bool clearSelectedSticker = false,
    bool? isCommitting,
    String? errorMessage,
    bool clearErrorMessage = false,
    int? rejectCount,
    CommitOutcome? lastCommitOutcome,
  }) => KeyboardState(
    hasFolderAccess: hasFolderAccess ?? this.hasFolderAccess,
    stickers: stickers ?? this.stickers,
    keyboardHeightDp: keyboardHeightDp ?? this.keyboardHeightDp,
    isScanning: isScanning ?? this.isScanning,
    selectedSticker: clearSelectedSticker
        ? null
        : (selectedSticker ?? this.selectedSticker),
    isCommitting: isCommitting ?? this.isCommitting,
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
          other.isScanning == isScanning &&
          other.selectedSticker == selectedSticker &&
          other.isCommitting == isCommitting &&
          other.errorMessage == errorMessage &&
          other.rejectCount == rejectCount &&
          other.lastCommitOutcome == lastCommitOutcome &&
          other.stickers.length == stickers.length &&
          (stickers.isEmpty || other.stickers.first == stickers.first);

  @override
  int get hashCode => Object.hash(
    hasFolderAccess,
    keyboardHeightDp,
    isScanning,
    selectedSticker,
    isCommitting,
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
    gateway.setOnShowHandler(onKeyboardShown);
    ref.onDispose(() => gateway.setOnShowHandler(null));

    Future.microtask(refresh).ignore();
    return KeyboardState(
      hasFolderAccess: (prefs.mediaTreeUri ?? '').isNotEmpty,
      stickers: const [],
      keyboardHeightDp: prefs.keyboardHeightDp,
      isScanning: true,
    );
  }

  Future<void> onKeyboardShown() async {
    await ref.read(prefsRepositoryProvider).reload();
    if (!ref.mounted) return;
    ref.invalidate(isHapticsEnabledProvider);
    state = state.copyWith(
      keyboardHeightDp: ref.read(prefsRepositoryProvider).keyboardHeightDp,
      clearSelectedSticker: true,
      clearErrorMessage: true,
      isCommitting: false,
      lastCommitOutcome: .idle,
    );
    await refresh();
  }

  Future<void> refresh() async {
    final prefs = ref.read(prefsRepositoryProvider);
    final gateway = ref.read(nativeGatewayProvider);
    await prefs.reload();
    if (!ref.mounted) return;

    final heightDp = prefs.keyboardHeightDp;
    final treeUri = prefs.mediaTreeUri;
    if (treeUri == null || treeUri.isEmpty) {
      state = state.copyWith(
        hasFolderAccess: false,
        stickers: const [],
        keyboardHeightDp: heightDp,
        isScanning: false,
      );
      return;
    }

    state = state.copyWith(keyboardHeightDp: heightDp, isScanning: true);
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
      clearErrorMessage: true,
      lastCommitOutcome: .idle,
    );
    // Start normalizing while the user looks at the preview pane.
    ref.read(nativeGatewayProvider).prewarmSticker(sticker.uri).ignore();
  }

  void cancelPreview() {
    state = state.copyWith(
      clearSelectedSticker: true,
      clearErrorMessage: true,
      isCommitting: false,
      lastCommitOutcome: .idle,
    );
  }

  void dismissError() {
    state = state.copyWith(clearErrorMessage: true);
  }

  Future<CommitOutcome> commitSelected() async {
    final sticker = state.selectedSticker;
    if (sticker == null || state.isCommitting) return .idle;

    // Immediate same-frame committing acknowledgment.
    state = state.copyWith(
      isCommitting: true,
      clearErrorMessage: true,
      lastCommitOutcome: .idle,
    );

    final result = await ref
        .read(nativeGatewayProvider)
        .commitSticker(sticker.uri);
    if (!ref.mounted) return .idle;

    switch (result) {
      case Ok():
        state = state.copyWith(
          isCommitting: false,
          clearSelectedSticker: true,
          lastCommitOutcome: .committed,
        );
        return .committed;
      case Err(:final failure):
        state = state.copyWith(
          isCommitting: false,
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
