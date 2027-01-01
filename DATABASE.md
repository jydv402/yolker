# Yolker Database Definition (`yolker.sqlite`)

> A beginner-friendly guide to Yolker's on-device **Drift (SQLite)** database: every table, column, constraint, index, relationship, workflow, Drift concept, and how to inspect the live database file on Android.

- **Database file:** `yolker.sqlite` (stored inside the app's private support directory via `getApplicationSupportDirectory()` — typically `files/yolker.sqlite` on Android)
- **Engine:** SQLite via **Drift** (`NativeDatabase.createInBackground` in WAL mode)
- **Schema version:** `1`
- **Source boundary:** All `package:drift` imports are strictly confined to `lib/data/`. No other layer sees Drift classes or SQL.

---

## 1. The Big Picture

Yolker splits its storage cleanly across **three places** so each tool does what it is best at:

| What is stored | Where it lives | Why |
| --- | --- | --- |
| Sticker image/animation files (`.webp`) | WhatsApp's folder on disk (read via Android SAF) | Images are large binary files; storing bytes (BLOBs) in SQLite bloats the database and slows every query. |
| Simple app settings (folder URI, keyboard height, haptics toggle) | `shared_preferences` (`FlutterSharedPreferences`) | Tiny key/value pairs that the Kotlin IME also reads before Flutter finishes starting. |
| Likes, Recents, and Custom Packs | **`yolker.sqlite` (Drift / SQLite)** | Structured, relational data that needs uniqueness rules, cascading deletes, sorting, counts, and live UI updates. |

> **Key idea — How stickers link to the database:**
> Yolker does **not** copy stickers into SQLite and does **not** store fragile `content://` URIs in the database. Instead, it stores each sticker's filename as **`sticker_key`** (for example, `STK-20261217-WA0032.webp`). When the app or keyboard scans the live WhatsApp folder, it matches each `sticker_key` to its current `uri`. If you ever disconnect and re-connect the WhatsApp folder, all your likes, recents, and packs stay intact.

---

## 2. Diagrams

### 2.1 Entity-Relationship Diagram (Tables & Connections)

```mermaid
erDiagram
    STICKER_PACKS ||--o{ PACK_STICKERS : "contains (ON DELETE CASCADE)"

    LIKED_STICKERS {
        TEXT sticker_key PK "Filename e.g. STK-20261217-WA0032.webp"
        INTEGER liked_at_utc_ms "UTC epoch milliseconds (>= 0)"
    }

    RECENT_STICKERS {
        TEXT sticker_key PK "Filename (capped at latest 60 rows)"
        INTEGER last_used_at_utc_ms "UTC epoch milliseconds (>= 0)"
    }

    STICKER_PACKS {
        TEXT id PK "Time-ordered ID e.g. pack_1798643000123_a1b2c3d4"
        TEXT name UK "Case-insensitive unique, 1..48 chars"
        INTEGER created_at_utc_ms "UTC epoch milliseconds (>= 0)"
        INTEGER updated_at_utc_ms "UTC epoch milliseconds (>= 0)"
    }

    PACK_STICKERS {
        TEXT pack_id PK, FK "References sticker_packs.id"
        TEXT sticker_key PK "Filename (composite PK prevents duplicates)"
        INTEGER added_at_utc_ms "UTC epoch milliseconds (>= 0)"
    }
```

**Why are `liked_stickers` and `recent_stickers` not connected with a foreign key arrow?**
Because there is no `stickers` master table inside SQLite — WhatsApp's folder on disk *is* the master list.
- `liked_stickers.sticker_key`, `recent_stickers.sticker_key`, and `pack_stickers.sticker_key` all **logically** reference the filename of a `.webp` file returned by the live SAF scan.
- Only `pack_stickers.pack_id` has a real SQLite **Foreign Key** pointing to `sticker_packs.id`, because both tables live inside `yolker.sqlite`.

If a sticker file is later deleted from WhatsApp Media, its row safely stays in the database and is simply skipped when rendering the UI — no crashes and no broken foreign keys.

---

### 2.2 Architecture & Dual-Engine Flow

Yolker actually runs **two separate Flutter engines** inside the same Android process:
1. The **Main App engine** (`main()`)
2. The **IME Keyboard engine** (`keyboardMain()`)

Both open the same `yolker.sqlite` file. SQLite **WAL (Write-Ahead Logging)** makes concurrent reads and writes safe, while provider invalidation keeps both UIs fresh when you switch between them.

```mermaid
flowchart TD
    subgraph MainEngine["Main App Engine (main.dart)"]
        UI1["StickersScreen / StickerPreviewSheet\nPacksScreen / PackDetailScreen"]
        P1["Riverpod Providers\n(ref.invalidate on app resume)"]
        R1["StickerLibraryRepository"]
        DB1["AppDatabase connection #1"]
    end

    subgraph ImeEngine["IME Keyboard Engine (keyboardMain)"]
        UI2["KeyboardScreen / KeyboardPreviewPane"]
        P2["Riverpod Providers\n(ref.invalidate on keyboard open)"]
        R2["StickerLibraryRepository"]
        DB2["AppDatabase connection #2"]
    end

    subgraph Disk["Device Storage"]
        SQLite[("yolker.sqlite\n+ -wal / -shm sidecars")]
        SAF["WhatsApp Media/WhatsApp Stickers\n(live .webp files via SAF)"]
    end

    UI1 --> P1 --> R1 --> DB1 --> SQLite
    UI2 --> P2 --> R2 --> DB2 --> SQLite
    UI1 -. "matches sticker_key to live uri" .-> SAF
    UI2 -. "matches sticker_key to live uri" .-> SAF
```

> **Why is invalidation needed across engines?**
> Drift's `.watch()` streams notify widgets **inside the same Dart isolate/engine** that ran the write. If you like a sticker in the Main App and then open the Keyboard in WhatsApp, the Keyboard's separate `AppDatabase` instance didn't know about the write. Calling `ref.invalidate(...)` in `KeyboardNotifier.onKeyboardShown()` (and on `AppLifecycleListener.onResume` in `YolkerShellScreen`) re-queries SQLite cleanly with **zero extra Kotlin code**.

---

## 3. Table Definitions

All 4 tables are defined in [sticker_tables.dart](file:///d:/Projects/yolker/lib/data/db/tables/sticker_tables.dart).
Every table uses **`isStrict => true`** (SQLite `STRICT` mode), which forces SQLite to reject wrong data types instead of silently converting them (for example, it refuses to save `'hello'` into an `INTEGER` column).

> **Naming convention note:** In Dart code, columns use `lowerCamelCase` (e.g., `stickerKey`). Drift automatically converts them to `snake_case` in SQLite (e.g., `sticker_key`).

---

### 3.1 `liked_stickers`

Stores the stickers the user has favorited (hearted). Also powers the **Liked** tab in `StickersScreen`, the **Favorites** system pack in `PacksScreen`, and the **Favorites** chip in the IME keyboard.

- **Dart table class:** `LikedStickers`
- **Generated row class (internal to `lib/data/`):** `LikedStickerRow`
- **Primary key:** `sticker_key` (each sticker can only be liked once)

| SQLite column | Dart getter | SQLite type | Nullable | Role | Constraint / Rule |
| --- | --- | --- | --- | --- | --- |
| `sticker_key` | `stickerKey` | `TEXT` | No | **PK** | `CHECK (length(trim(sticker_key)) > 0)` |
| `liked_at_utc_ms` | `likedAtUtcMs` | `INTEGER` | No | Sort timestamp | `CHECK (liked_at_utc_ms >= 0)` |

**Design notes:**
- `liked_at_utc_ms` is stored as **UTC epoch milliseconds** (a plain integer, never a local clock string) so ordering stays immune to timezone and daylight-saving changes.
- Unliking deletes the row directly; liking again re-inserts it with the new timestamp so it jumps to the top of Favorites.

**Example rows:**

| `sticker_key` | `liked_at_utc_ms` | Meaning |
| --- | --- | --- |
| `STK-20261217-WA0032.webp` | `1798643000123` | Liked most recently (appears first) |
| `STK-20261210-WA0004.webp` | `1798501200450` | Liked earlier |

---

### 3.2 `recent_stickers`

Tracks stickers successfully sent from the **Yolker IME keyboard** (both WebP sticker sends and GIF sends). Powers the **Recents** system pack and the **Recents** chip in the keyboard.

- **Dart table class:** `RecentStickers`
- **Generated row class (internal to `lib/data/`):** `RecentStickerRow`
- **Primary key:** `sticker_key` (resending updates the existing row instead of creating duplicates)

| SQLite column | Dart getter | SQLite type | Nullable | Role | Constraint / Rule |
| --- | --- | --- | --- | --- | --- |
| `sticker_key` | `stickerKey` | `TEXT` | No | **PK** | `CHECK (length(trim(sticker_key)) > 0)` |
| `last_used_at_utc_ms` | `lastUsedAtUtcMs` | `INTEGER` | No | Sort & prune key | `CHECK (last_used_at_utc_ms >= 0)` |

**Design notes:**
- Every time a sticker is sent, the repository runs **two awaited steps inside one transaction**:
  1. `upsertRecent(stickerKey, nowUtcMs)` (`insertOnConflictUpdate`)
  2. `pruneToLimit(60)` (`maxRecentStickers = 60` in [sticker_library_repository.dart](file:///d:/Projects/yolker/lib/data/repositories/sticker_library_repository.dart))
- That keeps the table permanently bounded to the 60 most recently used stickers.

**Example rows:**

| `sticker_key` | `last_used_at_utc_ms` | Meaning |
| --- | --- | --- |
| `STK-20261228-WA0019.webp` | `1798644100000` | Last sticker sent |
| `STK-20261217-WA0032.webp` | `1798643900000` | Sent right before that |

---

### 3.3 `sticker_packs`

Stores user-created custom packs. Note that **Favorites** and **Recents** are *not* rows in this table — they are virtual/system packs backed directly by `liked_stickers` and `recent_stickers`.

- **Dart table class:** `StickerPacks`
- **Generated row class (internal to `lib/data/`):** `StickerPackRow`
- **Primary key:** `id`

| SQLite column | Dart getter | SQLite type | Nullable | Role | Constraint / Rule |
| --- | --- | --- | --- | --- | --- |
| `id` | `id` | `TEXT` | No | **PK** | Time-ordered random ID (`pack_<utcMs>_<8hex>`) |
| `name` | `name` | `TEXT` | No | Display name | `CHECK (length(trim(name)) > 0 AND length(name) <= 48)` + unique index on `LOWER(name)` |
| `created_at_utc_ms` | `createdAtUtcMs` | `INTEGER` | No | Audit timestamp | `CHECK (created_at_utc_ms >= 0)` |
| `updated_at_utc_ms` | `updatedAtUtcMs` | `INTEGER` | No | Sort order | `CHECK (updated_at_utc_ms >= 0)` |

**Why is there NO `sticker_count` or `cover_sticker_key` column?**
Because storing derived data creates a **second source of truth** that can drift out of sync! Instead, `PacksDao.watchPacks()` computes both `stickerCount` and `coverStickerKey` live from `pack_stickers` every time the query runs, and returns the pure Dart [`StickerPack`](file:///d:/Projects/yolker/lib/core/sticker_pack.dart) object.

**Why a text ID instead of `autoIncrement()`?**
Text IDs (`pack_1798643000123_a1b2c3d4`) are collision-free, never reuse deleted numbers, and stay safe if Yolker adds backup/restore or sync in the future.

**Example rows:**

| `id` | `name` | `created_at_utc_ms` | `updated_at_utc_ms` |
| --- | --- | --- | --- |
| `pack_1798643000123_a1b2c3d4` | `Cats` | `1798643000123` | `1798644200000` |
| `pack_1798643500891_9f0e1d2c` | `Reaction Memes` | `1798643500891` | `1798643500891` |

---

### 3.4 `pack_stickers`

A **many-to-many join table** linking `sticker_packs` and sticker filenames. One pack can hold many stickers, **and** the same sticker can live in multiple packs at the same time.

- **Dart table class:** `PackStickers`
- **Generated row class (internal to `lib/data/`):** `PackStickerRow`
- **Primary key:** Composite PK `(pack_id, sticker_key)`

| SQLite column | Dart getter | SQLite type | Nullable | Role | Constraint / Rule |
| --- | --- | --- | --- | --- | --- |
| `pack_id` | `packId` | `TEXT` | No | **PK + FK** | References `sticker_packs(id)` with `ON DELETE CASCADE` |
| `sticker_key` | `stickerKey` | `TEXT` | No | **PK** | `CHECK (length(trim(sticker_key)) > 0)` |
| `added_at_utc_ms` | `addedAtUtcMs` | `INTEGER` | No | Sort & cover key | `CHECK (added_at_utc_ms >= 0)` |

**Design notes:**
- The **composite primary key `(pack_id, sticker_key)`** makes it structurally impossible to add the same sticker to the same pack twice.
- **`ON DELETE CASCADE`** means deleting a row from `sticker_packs` automatically deletes all matching rows in `pack_stickers` — zero orphaned rows. (Requires `PRAGMA foreign_keys = ON` on every connection, which Yolker sets in both `connection.dart` and `beforeOpen`.)
- `added_at_utc_ms` orders stickers newest-first inside `PackDetailScreen` and picks the pack's cover thumbnail (`LIMIT 1`).

**Example rows:**

| `pack_id` | `sticker_key` | `added_at_utc_ms` | Meaning |
| --- | --- | --- | --- |
| `pack_1798643000123_a1b2c3d4` | `STK-20261217-WA0032.webp` | `1798644200000` | In **Cats** (newest = cover thumbnail) |
| `pack_1798643500891_9f0e1d2c` | `STK-20261217-WA0032.webp` | `1798644150000` | Same sticker also in **Reaction Memes** |

---

## 4. Indexes

Indexes are created idempotently inside `AppDatabase.migration.beforeOpen` ([app_database.dart](file:///d:/Projects/yolker/lib/data/db/app_database.dart)) using `CREATE ... IF NOT EXISTS`.

| Index name | Table & columns | Type | What it enforces or speeds up |
| --- | --- | --- | --- |
| `ux_sticker_packs_name` | `sticker_packs (LOWER(name))` | **UNIQUE** | Blocks duplicate pack names regardless of capitalization (e.g., `"Cats"` and `"cats"` cannot both exist). |
| `idx_recent_stickers_time` | `recent_stickers (last_used_at_utc_ms DESC)` | Non-unique | Serves the newest-first Recents query and the 60-item prune query without scanning/sorting every row. |
| `idx_pack_stickers_sticker` | `pack_stickers (sticker_key)` | Non-unique | Fast lookup for *"which packs contain this sticker?"* when opening `StickerPreviewSheet` / `PackPickerSheet`. |
| `idx_pack_stickers_pack_added` | `pack_stickers (pack_id, added_at_utc_ms DESC)` | Non-unique | Fast newest-first listing inside `PackDetailScreen` and instant cover-thumbnail lookup (`LIMIT 1`). |

---

## 5. How Common Operations Work (Step by Step)

### Liking / Unliking a sticker
1. User taps **Like** in `StickerPreviewSheet`, `KeyboardPreviewPane`, or bulk-likes in `StickersScreen`.
2. Repository opens `db.transaction(...)`:
   - Single toggle: checks `likesDao.isLiked(key)`. Deletes if present, inserts with `nowUtcMs` if absent.
   - Bulk multi-select: loops through selected keys with `await` inside one all-or-nothing transaction.
3. Once SQLite commits, Drift's `.watch()` stream automatically emits the updated list/set. Heart badges, the **Liked** tab, **Favorites**, and the preview button all update automatically (no manual `state = ...` hacks).

### Sending a sticker from the IME keyboard
1. `KeyboardNotifier._runCommit()` commits the WebP (or converted GIF) to WhatsApp.
2. Only when `result` is `Ok`, it calls `stickerLibraryRepository.recordRecent(sticker.displayName)`.
3. Inside one transaction: `recentsDao.upsertRecent(...)` updates the timestamp, and `recentsDao.pruneToLimit(60)` deletes anything beyond the 60 newest rows.
4. When you later return to the main app, `YolkerShellScreen`'s `onResume` hook invalidates `recentStickerKeysProvider`, showing your newly sent sticker in **Packs → Recents**.

### Creating or renaming a pack
1. `PackNameDialog` checks locally that `name.trim()` is `1..48` characters.
2. `StickerLibraryRepository.createPack()` / `renamePack()` writes to `sticker_packs`.
3. If another pack already uses that name (ignoring case), SQLite rejects the write via `ux_sticker_packs_name` and throws `SqliteException` (extended error code `2067`).
4. The repository catches that and returns `Err(DuplicatePackNameFailure(...))`, so the dialog stays open and shows `'A pack with that name already exists.'` right under the text field.

### Assigning a sticker to packs (`PackPickerSheet`)
- **Single-sticker mode:** `setStickerPacks(stickerKey, targetPackIds)` reads current memberships, computes the **diff** (`target.difference(existing)` to add, `existing.difference(target)` to remove), updates `pack_stickers`, and bumps `updated_at_utc_ms` on every modified pack — all inside **one transaction**.
- **Bulk multi-select mode:** `addStickersToPack(packId, keys)` inserts with `mode: .insertOrIgnore` so stickers already in that pack are skipped cleanly without errors.

### Deleting a pack
1. User taps Delete in `PackDetailScreen` and confirms in the dialog.
2. `packsDao.deletePack(packId)` deletes **only** the row in `sticker_packs`.
3. SQLite's `ON DELETE CASCADE` automatically wipes matching rows in `pack_stickers`.
4. The actual `.webp` files in WhatsApp Media, your likes, and your recents are completely untouched.

---

## 6. Drift & SQLite Concepts Used in Yolker

If you are new to Drift, here is every concept this project uses and why:

### `Table` & `@DataClassName`
Each table is a Dart class extending `Table` ([sticker_tables.dart](file:///d:/Projects/yolker/lib/data/db/tables/sticker_tables.dart)). Methods like `text()` and `integer()` define SQL columns. `@DataClassName('StickerPackRow')` names the generated row class so it doesn't collide with Yolker's pure domain class `StickerPack`.

### `STRICT` tables (`bool get isStrict => true`)
By default, SQLite uses flexible typing (it allows storing text in an integer column). Enabling `STRICT` enforces real column types at the database level, catching bugs immediately.

### `Companion` classes
When inserting or updating rows, Drift generates `*Companion` classes (like `StickerPacksCompanion`).
- `StickerPacksCompanion.insert(...)` requires every non-default column (great for inserts).
- `StickerPacksCompanion(name: Value(name), updatedAtUtcMs: Value(nowMs))` uses `Value(...)` so you can update **only specific columns** without overwriting others (`createdAtUtcMs` stays untouched).

### `insertOnConflictUpdate` vs `insertOrIgnore`
- `insertOnConflictUpdate` ("upsert"): used for `likes_dao` and `recents_dao`. If the `sticker_key` already exists, SQLite updates its timestamp instead of throwing a PK error.
- `insertOrIgnore`: used when bulk-adding stickers to a pack. If a sticker is already inside that pack, SQLite quietly skips it.

### `@DriftDatabase` & `MigrationStrategy`
[`AppDatabase`](file:///d:/Projects/yolker/lib/data/db/app_database.dart) ties together all tables, DAOs, `schemaVersion`, and `migration`:
- `onCreate`: runs once when `yolker.sqlite` does not exist yet (`m.createAll()`).
- `beforeOpen`: runs **every time** a connection opens — ideal for per-connection `PRAGMA`s and `CREATE INDEX IF NOT EXISTS`.

### `@DriftAccessor` (DAOs) vs Repository
- **DAOs** (`LikesDao`, `RecentsDao`, `PacksDao` under `lib/data/daos/`) contain focused SQL queries for their tables.
- **Repository** (`StickerLibraryRepository` under `lib/data/repositories/`) coordinates **multi-step transactions**, enforces validation, catches `SqliteException`, and returns typed `Result<T, AppFailure>` values so UI code never has to `try/catch` SQL errors.

### `LazyDatabase` & `NativeDatabase.createInBackground`
In [connection.dart](file:///d:/Projects/yolker/lib/data/db/connection.dart):
- `LazyDatabase` defers calling the async `getApplicationSupportDirectory()` until the first query runs.
- `NativeDatabase.createInBackground` runs SQLite on a **background isolate** so database I/O never freezes animations on the UI thread.

### SQLite `PRAGMA`s (Database settings)
Every connection runs four `PRAGMA` commands inside `setup`:
- `PRAGMA journal_mode = WAL;` — Write-Ahead Logging lets readers and writers work concurrently without blocking each other (crucial for our dual-engine setup). Persists in the DB file header.
- `PRAGMA synchronous = FULL;` — Ensures committed writes survive sudden crashes or power loss. Must be set per connection.
- `PRAGMA foreign_keys = ON;` — **Critical!** SQLite leaves foreign keys **OFF** by default; without this, `ON DELETE CASCADE` silently does nothing. Must be set per connection.
- `PRAGMA busy_timeout = 5000;` — If the Main App and IME write at the exact same millisecond, the second writer waits up to 5 seconds instead of immediately failing with `SQLITE_BUSY`.

### `db.transaction(() async { ... })`
Groups multiple writes into one **all-or-nothing** commit. If the app crashes halfway through, SQLite rolls back so the database is never left half-updated.
> **Watch out:** Every query inside `transaction(() async { ... })` **must** be `await`ed. Forgetting `await` lets a query run after the transaction closes and can cause data loss.

### Reactive `.watch()` streams & `customSelect(..., readsFrom: ...)`
- Standard Drift queries have `.watch()`, which returns a `Stream` that re-emits automatically whenever any watched table changes.
- In `PacksDao.watchPacks()`, we use a raw `customSelect(...)` SQL query to compute derived `sticker_count` and `cover_sticker_key` subqueries. Passing `readsFrom: {stickerPacks, packStickers}` tells Drift which tables trigger a fresh emission.

### Code Generation (`build_runner` + `drift_dev`)
Drift turns your Dart table and DAO definitions into type-safe SQL code (`*.g.dart`).
- Builder scopes live in [build.yaml](file:///d:/Projects/yolker/build.yaml) (`lib/data/db/**` and `lib/data/daos/**`).
- Regenerate anytime you edit tables or DAOs:
  ```powershell
  dart run build_runner build --delete-conflicting-outputs
  ```
- **Never edit `*.g.dart` files by hand** — the next codegen run overwrites them.

### Riverpod Wiring
In [app_providers.dart](file:///d:/Projects/yolker/lib/app_providers.dart):
- `appDatabaseProvider` throws `UnimplementedError` until [bootstrap.dart](file:///d:/Projects/yolker/lib/bootstrap.dart) overrides it with the live `AppDatabase` instance (`keepAlive: true`).
- Global streams (`likedStickerKeysProvider`, `likedStickerKeysOrderedProvider`, `recentStickerKeysProvider`, `stickerPacksProvider`) stay `keepAlive: true`.
- Per-entity streams (`packStickerKeysProvider(packId)`, `stickerPackIdsProvider(stickerKey)`) use `autoDispose` families so watches clean up when a sheet or screen closes.

---

## 7. Inspecting `yolker.sqlite` on an Android Device

> Works on **debug builds** (Android blocks `run-as` on non-debuggable release APKs).

### Option A: Pull the database safely to your PC and open in DB Browser for SQLite
Because `yolker.sqlite` uses **WAL mode**, recent committed writes may still live inside the `yolker.sqlite-wal` sidecar file. **Always copy all three files together** (main DB + `-wal` + `-shm`) into an empty folder before opening:

```powershell
mkdir .\db_inspect
adb exec-out run-as com.jdmakes.yolker cat files/yolker.sqlite > .\db_inspect\yolker.sqlite
adb exec-out run-as com.jdmakes.yolker cat files/yolker.sqlite-wal > .\db_inspect\yolker.sqlite-wal
adb exec-out run-as com.jdmakes.yolker cat files/yolker.sqlite-shm > .\db_inspect\yolker.sqlite-shm
```

*(Note: in PowerShell 5.1, `>` can corrupt binary output. Use `cmd /c` or `adb pull` from a writable temp path, e.g. `adb shell "run-as com.jdmakes.yolker cp files/yolker.sqlite* /data/local/tmp/"` if permitted, or run those `exec-out` redirects inside Git Bash / PowerShell 7+ which preserves raw bytes.)*

Then open `.\db_inspect\yolker.sqlite` in **DB Browser for SQLite** (https://sqlitebrowser.org/). SQLite automatically replays `-wal` when all three files sit side by side. Delete `.\db_inspect\` when finished.

### Option B: Run quick SQL queries with `sqlite3` on PC
```bash
sqlite3 ./db_inspect/yolker.sqlite
```
Useful queries:
```sql
-- List all tables and indexes
.tables
.indexes

-- Count rows in every table
SELECT 'liked' AS tbl, COUNT(*) FROM liked_stickers
UNION ALL SELECT 'recent', COUNT(*) FROM recent_stickers
UNION ALL SELECT 'packs', COUNT(*) FROM sticker_packs
UNION ALL SELECT 'pack_stickers', COUNT(*) FROM pack_stickers;

-- Inspect custom packs with derived counts (same logic as PacksDao)
SELECT p.name,
       (SELECT COUNT(*) FROM pack_stickers ps WHERE ps.pack_id = p.id) AS count
FROM sticker_packs p
ORDER BY p.updated_at_utc_ms DESC;

-- Verify foreign keys and check integrity
PRAGMA integrity_check;
PRAGMA foreign_key_check;

-- Confirm an index is actually used (look for SEARCH ... USING INDEX)
EXPLAIN QUERY PLAN
SELECT sticker_key FROM pack_stickers
WHERE pack_id = 'replace_me'
ORDER BY added_at_utc_ms DESC;
```

### Option C: Live inspection inside VS Code / Android Studio
- When running in debug mode with DevTools, Drift also works nicely with the **Drift Inspector** extension (available via `drift_db_viewer` if you ever want an in-app screen — not installed right now to keep Yolker minimal).

---

## 8. How to Change the Schema Later (Future Migrations)

Whenever you add a column, table, or constraint **after** real user data exists on a phone:
1. Edit the table class in [sticker_tables.dart](file:///d:/Projects/yolker/lib/data/db/tables/sticker_tables.dart).
2. **Bump `schemaVersion`** in [app_database.dart](file:///d:/Projects/yolker/lib/data/db/app_database.dart) (e.g., `1 → 2`).
3. Add an `onUpgrade` step (do **not** delete the database or edit previously shipped `onCreate` steps).
4. Re-run `dart run build_runner build --delete-conflicting-outputs`.
5. Run `dart format .` and `dart analyze --fatal-infos --fatal-warnings`.
6. Check foreign keys with `PRAGMA foreign_key_check;` after running the upgrade.

> Never ship `fallbackToDestructiveMigration` or delete `yolker.sqlite` on schema changes — that wipes every user's likes, recents, and packs.

---

## 9. Quick Glossary

| Term | Plain-English Meaning |
| --- | --- |
| **PK (Primary Key)** | The column (or pair of columns) that uniquely identifies every row in a table. |
| **Composite PK** | A primary key made from two or more columns together — `(pack_id, sticker_key)` prevents duplicate stickers in the same pack. |
| **FK (Foreign Key)** | A link from a column in one table to a unique column in another table (`pack_stickers.pack_id → sticker_packs.id`). |
| **`ON DELETE CASCADE`** | Automatic cleanup: deleting a parent pack deletes all its rows in `pack_stickers`. |
| **`CHECK` constraint** | A rule SQLite enforces on every insert/update (like `length(trim(name)) > 0`). Bad data cannot be saved even if app code has a bug. |
| **`STRICT` table** | Tells SQLite to reject mismatched column types instead of silently converting them. |
| **Index** | A sorted lookup structure (like a book's back index) that makes searches/sorts fast or enforces uniqueness. |
| **WAL mode** | Write-Ahead Logging: SQLite appends changes to a `-wal` file so reads stay fast and concurrent across the main app and keyboard. |
| **Transaction** | Grouping multiple database statements so either *all* succeed or *none* take effect. |
| **Upsert** | "Insert or update": insert a new row if missing, or update the existing row if the key already exists. |
| **DAO** | Data Access Object: a small class holding queries for a specific table or aggregate. |
| **Derived data** | Values computed from other rows when reading (like a pack's sticker count) instead of stored separately. |

---

## 10. Official Documentation Links

### Drift
- Drift Overview & Guides: https://drift.simonbinder.eu/
- Defining Tables & Columns: https://drift.simonbinder.eu/dart_api/tables/
- DAOs (`@DriftAccessor`): https://drift.simonbinder.eu/dart_api/daos/
- Writing Queries (`insert`, `update`, `delete`, `upsert`): https://drift.simonbinder.eu/dart_api/writes/
- Watch Streams (`.watch()`): https://drift.simonbinder.eu/dart_api/select/#watching-for-changes
- Custom SQL Queries (`customSelect`, `readsFrom`): https://drift.simonbinder.eu/dart_api/select/#custom-select
- Transactions: https://drift.simonbinder.eu/dart_api/transactions/
- Migrations & Schema Versioning: https://drift.simonbinder.eu/migrations/
- Builder Options (`build.yaml`): https://drift.simonbinder.eu/setup/builder_options/
- Background Isolates (`NativeDatabase.createInBackground`): https://drift.simonbinder.eu/platforms/vm/#background-isolates

### SQLite
- `STRICT` Tables: https://sqlite.org/stricttables.html
- Foreign Key Support (`PRAGMA foreign_keys`): https://sqlite.org/foreignkeys.html
- Write-Ahead Logging (`WAL`): https://sqlite.org/wal.html
- `PRAGMA` Reference (`synchronous`, `busy_timeout`, `integrity_check`): https://sqlite.org/pragma.html
- Indexes & Expression Indexes (`LOWER(name)`): https://sqlite.org/expridx.html
- `EXPLAIN QUERY PLAN`: https://sqlite.org/eqp.html
- Result & Error Codes (e.g. `SQLITE_CONSTRAINT_UNIQUE = 2067`): https://sqlite.org/rescode.html

### Ecosystem & Tools
- Riverpod 3 Documentation: https://riverpod.dev/
- `path_provider` Package: https://pub.dev/packages/path_provider
- DB Browser for SQLite: https://sqlitebrowser.org/
