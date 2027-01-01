# Yolker

Minimal offline-first Android sticker utility and WhatsApp sticker keyboard (`InputMethodService`) built with **Flutter / Dart** and a minimal **Kotlin** IME & SAF bridge.

## Layout

- `lib/` — Flutter/Dart app (`main.dart`), Flutter-rendered keyboard UI (`keyboard_main.dart`), Riverpod 3.x + `build_runner` codegen, `shared_preferences`, and motion/haptics theme.
- `android/app/src/main/kotlin/com/jdmakes/yolker/` — Irreducible Kotlin layer only (4 files):
  - `YolkerApplication.kt` — Shared `FlutterEngineGroup` and `FlutterLoader` bootstrap.
  - `MainActivity.kt` — `FlutterActivity` host and `ACTION_OPEN_DOCUMENT_TREE` bridge.
  - `YolkerImeService.kt` — `InputMethodService` hosting `FlutterTextureView` (`keyboardMain`), `onComputeInsets()`, and `commitContent` (`image/webp.wasticker` / `image/webp`).
  - `PlatformBridge.kt` — SAF `.webp` cursor query, cache staging, and `InputMethodManager` helpers.

## Commands

```powershell
flutter pub get
dart run build_runner build
dart format --set-exit-if-changed .
dart analyze --fatal-infos --fatal-warnings
flutter build apk --release --target-platform android-arm64
```

## License

[MIT](LICENSE)
