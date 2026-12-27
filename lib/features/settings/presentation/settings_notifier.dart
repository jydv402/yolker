import 'package:flutter/foundation.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/core/keyboard_height.dart';
import 'package:yolker/core/result.dart';

part 'settings_notifier.g.dart';

@immutable
class SettingsState {
  const new({required this.keyboardHeightDp, required this.isImeEnabled});

  final int keyboardHeightDp;
  final bool isImeEnabled;

  SettingsState copyWith({int? keyboardHeightDp, bool? isImeEnabled}) =>
      SettingsState(
        keyboardHeightDp: keyboardHeightDp ?? this.keyboardHeightDp,
        isImeEnabled: isImeEnabled ?? this.isImeEnabled,
      );

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is SettingsState &&
          other.keyboardHeightDp == keyboardHeightDp &&
          other.isImeEnabled == isImeEnabled;

  @override
  int get hashCode => Object.hash(keyboardHeightDp, isImeEnabled);
}

@riverpod
class SettingsNotifier extends _$SettingsNotifier {
  @override
  Future<SettingsState> build() async {
    final prefs = ref.watch(prefsRepositoryProvider);
    final result = await ref.watch(nativeGatewayProvider).checkImeEnabled();
    final enabled = switch (result) {
      Ok(:final value) => value,
      Err() => false,
    };
    return SettingsState(
      keyboardHeightDp: prefs.keyboardHeightDp,
      isImeEnabled: enabled,
    );
  }

  Future<bool> setKeyboardHeight(int rawDp) async {
    final snapped = snapKeyboardHeightDp(rawDp);
    final current = state.value;
    if (current != null && current.keyboardHeightDp == snapped) return false;
    await ref.read(prefsRepositoryProvider).saveKeyboardHeightDp(snapped);
    if (!ref.mounted) return false;
    if (current != null) {
      state = AsyncData(current.copyWith(keyboardHeightDp: snapped));
    }
    return true;
  }

  Future<void> refreshImeStatus() async {
    final result = await ref.read(nativeGatewayProvider).checkImeEnabled();
    if (!ref.mounted) return;
    final current = state.value;
    if (current == null) return;
    final enabled = switch (result) {
      Ok(:final value) => value,
      Err() => false,
    };
    state = AsyncData(current.copyWith(isImeEnabled: enabled));
  }

  Future<void> openImeSettings() =>
      ref.read(nativeGatewayProvider).openImeSettings();

  Future<void> showImePicker() =>
      ref.read(nativeGatewayProvider).showImePicker();
}
