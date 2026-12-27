import 'package:shared_preferences/shared_preferences.dart';

import 'package:yolker/core/keyboard_height.dart';

final class PrefsRepository {
  new(this._prefs);

  static const _keyMediaTreeUri = 'media_tree_uri';
  static const _keyKeyboardHeightDp = 'keyboard_height_dp';
  static const _keyHapticsEnabled = 'haptics_enabled';

  final SharedPreferences _prefs;

  String? get mediaTreeUri => _prefs.getString(_keyMediaTreeUri);

  int get keyboardHeightDp => snapKeyboardHeightDp(
    _prefs.getInt(_keyKeyboardHeightDp) ?? defaultKeyboardHeightDp,
  );

  bool get isHapticsEnabled => _prefs.getBool(_keyHapticsEnabled) ?? true;

  Future<void> reload() => _prefs.reload();

  Future<void> saveMediaTreeUri(String uri) =>
      _prefs.setString(_keyMediaTreeUri, uri);

  Future<void> saveKeyboardHeightDp(int rawDp) =>
      _prefs.setInt(_keyKeyboardHeightDp, snapKeyboardHeightDp(rawDp));

  Future<void> saveHapticsEnabled(bool enabled) =>
      _prefs.setBool(_keyHapticsEnabled, enabled);
}
