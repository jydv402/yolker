# Yolker

Offline-first Android companion for browsing, organizing, playing, and sending WhatsApp stickers and media.

---

## About

Yolker gives you direct, local access to your on-device WhatsApp media without cloud uploads, ads, or broad storage permissions. Built natively in Kotlin and Jetpack Compose, it uses Android's **Storage Access Framework (`ACTION_OPEN_DOCUMENT_TREE`)** so you grant read access once to WhatsApp's parent **`Media`** folder, through which Yolker accesses `WhatsApp Stickers`, `.Statuses`, `WhatsApp Video Notes`, and `WhatsApp Voice Notes`.

Your stickers and custom sticker packs are indexed locally in Room for fast browsing and power a dedicated **Yolker Stickers** input-method keyboard (`InputMethodService`) that inserts static and animated `.webp` stickers directly into chats without flattening animated frames.

---

## Features

- **Stickers Library**
  - Browse `.webp` stickers in an adaptive grid with pull-to-refresh rescanning.
  - Scrollable single-select `FilterChip` bar for **All**, **Favorites**, and every user-created sticker pack.
  - Bottom-sheet preview with animated playback, Favorite toggle, single-sticker Share, and SAF **Save copy** (`ACTION_CREATE_DOCUMENT`).
  - Long-press multi-selection to batch-share stickers or add them to a new or existing pack.
- **Sticker Packs**
  - Dedicated packs screen with auto-derived cover thumbnails and sticker counts.
  - Create, rename (case-insensitive uniqueness), delete, and share packs, plus reorder or remove stickers inside each pack.
- **Yolker Stickers Keyboard (IME)**
  - Filter by **Recent**, **All**, or any custom pack directly from the keyboard strip.
  - Confirmation preview before sending via `commitContent` (`image/webp.wasticker` / `image/webp`) with an inline Share fallback if a target field rejects stickers.
  - Adjustable keyboard height (`240–420 dp` in `10 dp` steps) and seamless opaque navigation-bar inset styling.
- **Statuses**
  - Google Photos–style edge-to-edge adaptive grid for `.Statuses` photos (`.jpg`, `.jpeg`, `.png`) and videos (`.mp4`).
  - Connected **All / Photos / Videos** filter toggle, full-screen photo & Media3 `ExoPlayer` video viewer, **Share**, and **Save copy**.
- **Video Notes**
  - Recursively scans weekly `YYYYWW` folders inside `WhatsApp Video Notes` for `.mp4` clips.
  - Groups clips by local arrival calendar date (**Today**, **Yesterday**, or formatted date) in a Google Photos–style grid with in-app playback, Share, and Save copy.
- **Voice Notes**
  - Recursively scans weekly `YYYYWW` folders inside `WhatsApp Voice Notes` for `.opus` voice notes grouped by arrival date.
  - Plays notes inline via a single shared `ExoPlayer` with a unified Material 3 Expressive wavy seek slider, live duration readout, background/tab-switch auto-pause, Share (`audio/ogg`), and Save copy.
- **Adaptive Material 3 Expressive UI**
  - M3E **FAB Menu** navigation on compact screens (`<600dp`) across **Stickers**, **Sticker Packs**, **Statuses**, **Video Notes**, **Voice Notes**, and **Settings**, plus docked `WideNavigationRail` on medium/expanded screens (`>=600dp`).
  - Supports **System / Light / Dark** themes, Android 12+ **Material You** dynamic colors (with a Yolker yellow fallback on Android 7–11), and segmented Settings rows.

---

## Use Cases

- **Curate & Reuse Stickers:** Collect scattered received stickers into themed packs (`Favorites`, work, memes) and send them cleanly inside WhatsApp chats via the Yolker Stickers keyboard.
- **Keep Animated Stickers Intact:** Send animated `.webp` stickers via `commitContent` without converting them into static PNGs.
- **Save & Share WhatsApp Statuses:** Quickly filter status photos/videos, preview them full-screen, share to another app, or export copies to your preferred folder.
- **Browse Weekly Video & Voice Notes Chronologically:** Navigate hundreds of `YYYYWW`-bucketed `.mp4` video notes and `.opus` voice messages grouped cleanly by exact arrival date without digging through raw file managers.

---

## Installation

### Requirements
- **Device:** Android 7.0+ (`minSdk 24`, targets `compileSdk` / `targetSdk 37`)
- **Build Tools:** Android Studio or JDK 17+ with Android SDK platform 37 and ADB (uses the included Gradle Wrapper)

### Build and Install from Source

```bash
git clone https://github.com/jydv402/yolker.git
cd yolker
```

Install the debug build onto a connected Android device over USB:

```powershell
# Windows (PowerShell)
.\gradlew.bat installDebug
```

```bash
# macOS / Linux
./gradlew installDebug
```

To build a release APK (configured for R8 shrinking when release signing properties are provided in `keystore.properties`):

```powershell
.\gradlew.bat assembleRelease
```

### First-Time Setup on Device
1. Open **Yolker** and select your WhatsApp **`Media`** folder when prompted (or update it anytime under **Settings -> WhatsApp Media -> WhatsApp Media folder**). This single grant unlocks Stickers, Statuses, Video Notes, and Voice Notes together.
2. To send stickers directly inside chats, go to **Settings -> Sticker Keyboard -> Keyboard settings**, enable **Yolker Stickers**, then use **Switch keyboard** (or the system keyboard switcher) inside a chat input field.

---

## Built With

- **Language & Core:** [Kotlin](https://kotlinlang.org/) (`2.4.21`), Android Gradle Plugin (`9.1.1`), KSP (`2.3.13`)
- **UI & Design System:** [Jetpack Compose](https://developer.android.com/compose) (`compose-bom:2026.11.01`), [Material 3 Expressive](https://m3.material.io/) (`androidx.compose.material3`), `androidx.compose.material3.adaptive` (`1.3.0`), `androidx.navigation:navigation-compose` (`2.10.2`)
- **Local Persistence:** [Room](https://developer.android.com/training/data-storage/room) (`2.8.5`) & `SharedPreferences`
- **Media Loading & Playback:** [Coil 3](https://coil-kt.github.io/coil/) (`3.6.3`: `coil-compose`, `coil-gif`, `coil-video`) and [AndroidX Media3 ExoPlayer](https://developer.android.com/media/media3) (`1.11.1`)
- **Testing:** JUnit 4 (`4.13.2`), `kotlinx-coroutines-test` (`1.10.2`)

---

## License

This project is licensed under the **MIT License** - see the [LICENSE](LICENSE) file for details.

---

## Support and Feedback

- **Bug reports & feature requests:** Open an issue at [github.com/jydv402/yolker/issues](https://github.com/jydv402/yolker/issues)
- When reporting a bug, please include your Android version, device model, WhatsApp version, and steps to reproduce.
