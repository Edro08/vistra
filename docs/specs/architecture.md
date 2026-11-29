# Architecture Specification — Vistra

## 1. Overview

**Vistra** is an offline-only, strictly read-only Android 15+ (`minSdk = 35`) image and `.cbz` viewer organized around real filesystem directories—including dot-prefixed folders (e.g., `.Extras/`) and `.nomedia` directories—rendered in a pure OLED black (`#000000`) Honor Gallery-inspired interface with Spanish-only UI (`v1`).

### Runtime & Toolchain Targets
- **Application ID & Namespace**: `com.edro08.vistra`.
- **Android SDK**: `minSdk = 35` (Android 15+), `targetSdk = 35`, `compileSdk = 36`.
- **Build & Language**: AGP `9.5.3`, Kotlin `2.4.21`, Jetpack Compose BOM `2026.11.01` (Material 3), Kotlin Coroutines `1.11.0`.
- **Image Pipeline**: Coil 3 (`coil-compose`, `coil-gif` / Android 15 native `ImageDecoder` for `.avif`, `.gif`, `.webp`, `.png`, `.jpg`).
- **Local Persistence**: Direct `SQLiteOpenHelper` (`VistraDatabase` + parameterized DAOs for indexed media tree, per-root exploration mode, and `.cbz` silent resume state) + Jetpack DataStore Preferences (app settings).
- **Storage & Privacy Contract**:
  - Declares `android.permission.MANAGE_EXTERNAL_STORAGE` for direct `java.io.File` traversal and random-access `java.util.zip.ZipFile` reads.
  - **Zero `android.permission.INTERNET` permission** in `AndroidManifest.xml`.
  - **Strictly read-only** on user media files (no move, rename, delete, or edit operations).

---

## 2. Directory & Package Boundaries

Single-module Android application (`:app`) organized under `com.edro08.vistra` with strict layered + feature package boundaries:

| Package / Path | Responsibility | Allowed Dependencies |
| :--- | :--- | :--- |
| `com.edro08.vistra.domain.model` | Pure Kotlin domain models (`RootFolder`, `MediaCollection`, `MediaItem`, `CbzPageEntry`, `MediaMetadata`, `ExplorationMode`, `SortOrder`, `ViewerMode`). | Kotlin stdlib only |
| `com.edro08.vistra.domain.sort` | `NaturalSortComparator` (numeric-aware ordering) and `JunkFilter` (OS/system junk rules & supported media extensions). | Kotlin stdlib, `domain.model` |
| `com.edro08.vistra.domain.repository` | Repository and engine interfaces (`LibraryRepository`, `SettingsRepository`, `CbzReader`, `ShareHelper`). | `domain.model`, `kotlinx.coroutines` |
| `com.edro08.vistra.data.filesystem` | Direct `java.io.File` incremental scanner (dot-folder & `.nomedia` inclusive), diff engine, and file metadata reader. | `domain.*` |
| `com.edro08.vistra.data.cbz` | `ZipFileCbzReader`: random-access `.cbz` reader via `java.util.zip.ZipFile`, lazy Central Directory indexing, LRU entry cache, single-page streaming, and single-page share staging. | `domain.*`, Android `Context` (`cacheDir` only) |
| `com.edro08.vistra.data.db` | Direct `SQLiteOpenHelper` database (`VistraDatabase`, entities, parameterized DAOs for indexed collections, `.cbz` last-page progress) and `SettingsDataStore`. | `domain.*`, Android SQLite, DataStore |
| `com.edro08.vistra.data.image` | Coil 3 `ImageLoader` factory, `CbzPageKey` + `CbzPageFetcher`, and bounded `DiskCache` manager. | `domain.*`, `data.cbz`, Coil 3 |
| `com.edro08.vistra.data.repository` | Concrete `LibraryRepositoryImpl` and `SettingsRepositoryImpl` coordinating scanner, CBZ reader, SQLite DAOs, and DataStore. | `domain.*`, `data.*` |
| `com.edro08.vistra.di` | Lightweight manual `AppContainer` wired in `VistraApplication` for constructor injection without annotation-processor overhead. | `domain.*`, `data.*` |
| `com.edro08.vistra.ui.theme` | Pure OLED `#000000` `VistraTheme`, color/typography/spacing tokens aligned with [`docs/mockups/tokens.css`](../mockups/tokens.css). | Compose UI, Material 3 |
| `com.edro08.vistra.ui.components` | Shared components (`VistraTopBar`, `SegmentedModePill`, `AlbumCard`, `DensePhotoGrid`, `FloatingSearchFab`, `VistraBottomSheet`). | `ui.theme`, `domain.model`, Coil 3 |
| `com.edro08.vistra.ui.library` | `LibraryScreen` & `LibraryViewModel` (permission rationale, empty state, 3-column album grid, search, sort sheet). | `domain.*`, `ui.theme`, `ui.components` |
| `com.edro08.vistra.ui.explorer` | `ExplorerScreen` & `ExplorerViewModel` (Structured vs. Flattened-by-covers toggle remembered per root, dense 3-column grid, `.cbz` page grid with resume highlight). | `domain.*`, `ui.theme`, `ui.components` |
| `com.edro08.vistra.ui.viewer` | `ViewerScreen` & `ViewerViewModel` (immersive `#000000` canvas, tap-to-toggle pills, Pager with pinch/double-tap zoom vs. Vertical Cascade, Details sheet, Share). | `domain.*`, `ui.theme`, `ui.components` |
| `com.edro08.vistra.ui.settings` | `SettingsScreen` & `SettingsViewModel` (root folder picker, default modes, bounded cache status & clear action, manual reindex, app version). | `domain.*`, `ui.theme`, `ui.components` |

---

## 3. Dependency Direction & Composition Rules

```
ui/*  ──▶  domain/*  ◀──  data/*
 │                         ▲
 └──── (DI via di/AppContainer only) ────┘
```

1. **Unidirectional Dependency**: `ui/*` depends only on `domain/*`, `ui.theme`, and `ui.components`. `ui/*` must never import `data/*` classes directly.
2. **Pure Domain**: `domain/*` contains zero `android.*` or `androidx.*` imports so sorting, junk filtering, and diff logic run on the JVM without Robolectric.
3. **Read-Only Media Guarantee**: `data.filesystem` and `data.cbz` only open read-only handles (`File.listFiles()`, `ZipFile(file, ZipFile.OPEN_READ)`). No component may invoke `File.delete()`, `File.renameTo()`, or write inside user-configured root folders.
4. **No Network Access**: `AndroidManifest.xml` must omit `android.permission.INTERNET` and any network client libraries.

---

## 4. Key Technical Decisions

### 4.1 Storage Access & Manifest Contracts
- **Permission Flow**: Check `Environment.isExternalStorageManager()` on resume. When missing, `LibraryScreen` renders the Spanish rationale state (`01 · Permiso requerido` in [`docs/specs/design.md`](design.md)) and launches `Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION` targeting `package:<applicationId>`.
- **Folder Selection**: `Settings` / empty-state folder picker uses `Intent.ACTION_OPEN_DOCUMENT_TREE` (resolving the real filesystem path for primary/external storage volumes) or a built-in directory browser powered by `File` API so dot-prefixed folders (`.Extras/`) are always selectable even if the system picker hides them.
- **FileProvider**: Configured in `AndroidManifest.xml` (`res/xml/file_paths.xml`) with `<external-path>` for loose images and `<cache-path path="share_staging/">` for single-page `.cbz` sharing.

### 4.2 Junk Filtering & Natural Numeric Sorting
- **Supported Extensions** (case-insensitive):
  - Images: `jpg`, `jpeg`, `png`, `webp`, `gif`, `avif`.
  - Archives: `cbz`.
- **OS Junk Exclusion (`JunkFilter`)**: Applied uniformly to both filesystem traversal and `.cbz` entry paths:
  - Path segments: `.thumbnails`, `__MACOSX`.
  - Filename prefixes: `._`, `.trashed-`, `.pending-`.
  - Exact filenames (case-insensitive): `.DS_Store`, `Thumbs.db`, `desktop.ini`.
  - **Dot-folders & `.nomedia`**: User directories starting with `.` (e.g., `.Extras/`) and directories containing `.nomedia` are **traversed and displayed** normally; the `.nomedia` marker file itself is ignored because it is not a supported image extension.
- **Natural Numeric Sort (`NaturalSortComparator`)**:
  - Tokenizes strings into alternating non-digit and digit runs.
  - Compares digit runs numerically (stripping leading zeros, comparing length then digits to avoid `Long` overflow) and text runs case-insensitively, ensuring `1.jpg` -> `2.jpg` -> `10.jpg`.

### 4.3 Incremental Filesystem Scanner & Local Index
- **Immediate Cache + Background Diff**: On launch, `LibraryRepository` immediately emits cached `MediaCollection` rows from SQLite (`Flow`) and runs an incremental `Dispatchers.IO` scan per configured root folder.
- **Diff Strategy**: Each indexed directory/archive stores `(path, lastModified, childCount)`. Unchanged subtrees skip deep `.cbz` inspection; removed paths are pruned from SQLite in a transaction.
- **Dual Exploration Modes**:
  - **Structured (`STRUCTURED`)**: Queries direct child folders, `.cbz` archives, and loose images at the active `currentPath`.
  - **Flattened-by-covers (`FLATTENED_COVERS`)**: Queries all indexed `MediaCollection` nodes under the root folder that have `directImageCount > 0` (either folders with loose images or `.cbz` archives) directly from SQLite, enabling instant toggle from the Explorador segmented pill.
  - Mode preference is persisted per `rootFolder` path in SQLite (`root_folders`).

### 4.4 Random-Access `.cbz` Engine & Silent Page Memory
- **Random Access (`ZipFile`)**: Uses `java.util.zip.ZipFile` (Central Directory lookup) rather than `ZipInputStream` so jumping to page 150 or reading a cover does not scan preceding entries.
- **Lazy Indexing**: During scan, only the Central Directory is read to count valid image entries (after `JunkFilter`) and pick the first natural-sorted entry as the cover. Nothing is extracted to disk.
- **In-Memory Entry Cache**: Sorted `List<CbzPageEntry>` per `(cbzPath, lastModified)` is cached in an `LruCache` for instant grid and viewer navigation.
- **Silent Resume (`CbzProgressEntity`)**: Persists `(cbzPath, lastPageIndex, totalPages, updatedAt)` in SQLite when navigating pages in the viewer. Reopening a `.cbz` jumps directly to `lastPageIndex` (and highlights that thumbnail in the `.cbz` page grid) with no "Continue reading" home strip.

### 4.5 Coil 3 Image Pipeline & Bounded Cache
- **Custom Fetcher**: `CbzPageFetcher` handles `CbzPageKey(cbzPath, entryName, lastModified)` by opening `ZipFile(cbzPath)` and streaming the single entry's `InputStream` into Coil 3's `ImageSource`.
- **Formats**: Uses Android 15's native `ImageDecoder` via Coil 3 for `.avif`, `.gif`, `.webp`, `.png`, and `.jpg` (including animated GIF/WebP/AVIF).
- **Bounded Disk Cache**: Configured in `cacheDir/image_cache` with `maxSizeBytes = min(configuredCapBytes, (StatFs(cacheDir).availableBytes * 0.10).toLong())` (default cap `512 MiB`, 10% free-space ceiling).
- **Adjacent Preloading**: While viewing page `i`, `ViewerViewModel` enqueues Coil `ImageRequest` prefetches for `i - 1`, `i + 1`, and `i + 2`.

### 4.6 Immersive Viewer & Native Share
- **Immersive Chrome**: Pure `#000000` canvas; `WindowInsetsControllerCompat` hides system bars when UI controls are toggled off (`BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`).
- **Pager vs. Vertical Cascade**:
  - **Pager**: `HorizontalPager` with pinch-to-zoom and double-tap zoom (`1f` <-> `2.5f`), yielding horizontal drag to `HorizontalPager` when unzoomed (`scale <= 1.01f`).
  - **Cascade**: `LazyColumn` vertical continuous scroll, syncing `firstVisibleItemIndex` to `currentPageIndex` so toggling between Pager and Cascade preserves the exact page.
- **Share**: Loose images share via `FileProvider.getUriForFile`; `.cbz` pages stream the single active entry to `cacheDir/share_staging/<entryFileName>` and share via `FileProvider` with `FLAG_GRANT_READ_URI_PERMISSION`.

---

## 5. Portability & Environment Contracts

- **Dynamic Path Resolution**: All internal storage/cache paths must be resolved from Android `Context` (`context.cacheDir`, `context.filesDir`) and `Environment.getExternalStorageDirectory()`—never hardcode `/sdcard/` or host machine paths.
- **Documentation & Configs**: All links and references in `docs/` and `agents/` must use repository-relative paths only.

---

## 6. Testing Strategy

### 6.1 JVM Unit Tests (`app/src/test/`)
- `NaturalSortComparatorTest`: `1.jpg`, `2.jpg`, `10.jpg`, leading zeros, mixed case, large numbers, nested `.cbz` paths (`vol1/2.jpg` vs `vol1/10.jpg`).
- `JunkFilterTest`: `.DS_Store`, `Thumbs.db`, `desktop.ini`, `._*`, `__MACOSX/`, `.thumbnails/`, `.trashed-*`, `.pending-*` excluded; `.Extras/` and `.nomedia` sibling images included.
- `ZipFileCbzReaderTest`: temporary ZIP/CBZ archives with junk entries and unsorted pages; verifies lazy cover selection, natural page order, single-entry streaming, and zero full extraction.
- `IncrementalScannerTest`: directory diffing (added/removed/modified folders and `.cbz` files, `.Extras/` and `.nomedia` visibility).
- `ViewModel` tests (`kotlinx-coroutines-test`): `LibraryViewModel` (search, sort), `ExplorerViewModel` (Structured vs. Flattened-by-covers toggle persistence), `ViewerViewModel` (Pager <-> Cascade index preservation, `.cbz` silent resume state).

### 6.2 Android Instrumentation & UI Tests (`app/src/androidTest/`)
- `ManifestContractTest`: verifies `minSdk >= 35`, `MANAGE_EXTERNAL_STORAGE` present, and `android.permission.INTERNET` absent.
- `VistraDatabaseTest`: SQLite DAO tests for `MediaCollectionDao`, `RootFolderDao` (per-root mode persistence), and `CbzProgressDao` (silent resume).
- `ComposeSmokeTest`: `LibraryScreen` (3-column grid, empty/permission states), `ExplorerScreen` (segmented mode pill), `ViewerScreen` (tap-to-toggle floating controls, absence of delete/edit actions).
