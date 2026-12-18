# Architecture Specification — Vistra

## 1. Overview

**Vistra** is an offline-only, strictly read-only Android 15+ (`minSdk = 35`) image, `.cbz`, and lightweight local video viewer organized around real filesystem directories—including dot-prefixed folders (e.g., `.Extras/`) and `.nomedia` directories—rendered in a pure OLED black (`#000000`) Honor Gallery-inspired interface with Geist OLED styling and Spanish-only UI.

### Runtime & Toolchain Targets
- **Application ID & Namespace**: `com.edro08.vistra`.
- **Android SDK**: `minSdk = 35` (Android 15+), `targetSdk = 35`, `compileSdk = 37.2`.
- **Build & Language**: AGP `9.5.3`, Kotlin `2.4.21`, Jetpack Compose BOM `2026.11.01` (Material 3), Kotlin Coroutines `1.11.0`.
- **Image Pipeline**: Coil 3 (`coil-compose`, `coil-gif` / Android 15 native `ImageDecoder` for `.avif`, `.gif`, `.webp`, `.png`, `.jpg`), `CbzPageFetcher`, `LooseThumbnailFetcher`, and `VideoThumbnailFetcher` (v2.4).
- **Video Engine (Fase 8 / v2.4)**: Official Jetpack Media3 (`androidx.media3:media3-exoplayer:1.11.1` + `androidx.media3:media3-ui-compose:1.11.1`) backed exclusively by Android 15's native `MediaCodec` hardware decoders.
  - Explicitly omits network/streaming modules (`media3-exoplayer-dash`, `media3-exoplayer-hls`, `media3-datasource-okhttp`) and software decoders (FFmpeg / libmpv).
  - **Gradle Offline Cache Note**: `androidx.media3:1.11.1` is not pre-cached locally; a one-time online Gradle build (`./gradlew testDebugUnitTest assembleDebug --no-daemon`) is required to populate the local Gradle cache, after which offline builds (`--offline`) resume normally.
- **Local Persistence**: Direct `SQLiteOpenHelper` (`VistraDatabase` v4 + parameterized DAOs for indexed media tree, per-root exploration mode, `.cbz` silent resume state, per-work viewer preferences, and lazy video metadata cache) + Jetpack DataStore Preferences (`SettingsDataStore`).
- **Storage & Privacy Contract**:
  - Declares `android.permission.MANAGE_EXTERNAL_STORAGE` for direct `java.io.File` traversal and random-access `java.util.zip.ZipFile` reads, plus `android.permission.USE_BIOMETRIC` for optional app lock.
  - **Zero `android.permission.INTERNET` permission** in `AndroidManifest.xml` (and verified absent in the merged APK manifest).
  - **Strictly read-only** on user media files (no move, rename, delete, or edit operations).

---

## 2. Directory & Package Boundaries

Single-module Android application (`:app`) organized under `com.edro08.vistra` with strict layered + feature package boundaries:

| Package / Path | Responsibility | Allowed Dependencies |
| :--- | :--- | :--- |
| `com.edro08.vistra.domain.model` | Pure Kotlin domain models (`RootFolder`, `MediaCollection`, `MediaItem` (`ImageFile`, `VideoFile`, `CbzPage`), `MediaKind`, `CoverSource` (`FileCover`, `VideoCover`, `CbzCover`), `CbzPageKey`, `LooseThumbnailKey`, `VideoThumbnailKey`, `CbzPageEntry`, `MediaMetadata`, `ExplorationMode`, `SortOrder`, `ViewerMode`, `AppSettings`). | Kotlin stdlib only |
| `com.edro08.vistra.domain.sort` | `NaturalSortComparator` (numeric-aware ordering) and `JunkFilter` (OS/system junk rules, supported image/video extensions, `.cbz` strictly image-only guard). | Kotlin stdlib, `domain.model` |
| `com.edro08.vistra.domain.repository` | Repository and engine interfaces (`LibraryRepository`, `SettingsRepository`, `CbzReader`, `ShareHelper`, `VideoMetadataProvider`). | `domain.model`, `kotlinx.coroutines` |
| `com.edro08.vistra.data.filesystem` | Direct `java.io.File` incremental scanner (`IncrementalScanner`), `FileMetadataReader` (images, `.cbz` pages, and videos via `MediaMetadataRetriever`), and lazy `VideoDurationCache`. | `domain.*`, `data.db` (metadata cache DAO) |
| `com.edro08.vistra.data.cbz` | `ZipFileCbzReader`: random-access `.cbz` reader via `java.util.zip.ZipFile`, lazy Central Directory indexing (image-only), LRU entry cache, single-page streaming, and single-page share staging. | `domain.*`, Android `Context` (`cacheDir` only) |
| `com.edro08.vistra.data.db` | Direct `SQLiteOpenHelper` database (`VistraDatabase` v4, entities, parameterized DAOs: `RootFolderDao`, `MediaCollectionDao`, `CbzProgressDao`, `ViewerPreferencesDao`, `VideoMetadataCacheDao`) and `SettingsDataStore`. | `domain.*`, Android SQLite, DataStore |
| `com.edro08.vistra.data.image` | Coil 3 `ImageLoader` factory, `CbzPageFetcher`, `LooseThumbnailFetcher`, `VideoThumbnailFetcher` (v2.4), and bounded `DiskCache` manager. | `domain.*`, `data.cbz`, `data.filesystem`, Coil 3 |
| `com.edro08.vistra.data.repository` | Concrete `LibraryRepositoryImpl`, `SettingsRepositoryImpl`, and `AndroidShareHelper` (image + `video/*` `FileProvider` sharing). | `domain.*`, `data.*` |
| `com.edro08.vistra.di` | Lightweight manual `AppContainer` wired in `VistraApplication` for constructor injection without annotation-processor overhead. | `domain.*`, `data.*` |
| `com.edro08.vistra.ui.theme` | Pure OLED `#000000` `VistraTheme`, Geist Pixel / Geist Mono typography, pixel gradient tokens aligned with [`docs/mockups/tokens.css`](../mockups/tokens.css). | Compose UI, Material 3 |
| `com.edro08.vistra.ui.components` | Shared components (`VistraTopBar`, `SegmentedModePill`, `AlbumCard`, `DensePhotoGrid`, `VideoDurationBadge`, `FloatingSearchFab`, `VistraBottomSheet`, `toImageModel` / `toThumbnailModel`). | `ui.theme`, `domain.model`, Coil 3 |
| `com.edro08.vistra.ui.library` | `LibraryScreen` & `LibraryViewModel` (permission rationale, empty state, Recientes strip, pinned favorites, carousel sections, video frame covers, search, sort sheet). | `domain.*`, `ui.theme`, `ui.components` |
| `com.edro08.vistra.ui.explorer` | `ExplorerScreen` & `ExplorerViewModel` (Structured vs. Flattened-by-covers toggle remembered per root, dense 3-column mixed photo + video grid with duration badges, `.cbz` page grid with resume highlight). | `domain.*`, `ui.theme`, `ui.components` |
| `com.edro08.vistra.ui.viewer` | Unified `ViewerScreen`, `ViewerViewModel`, `DoublePageSpreadBuilder`, `ViewerIcons` (immersive `#000000` canvas, tap-to-toggle bars, Pager, Cascade, Double-page, Details sheet, Share). | `domain.*`, `ui.theme`, `ui.components`, `ui.viewer.video` |
| `com.edro08.vistra.ui.viewer.video` | **Dedicated internal video component (v2.4)**: `VideoPlayerController` (lifecycle-safe Media3 `ExoPlayer` wrapper), `VideoPlayerPage` (`PlayerSurface` + ±10s double-tap seek + error card), `VideoControlsDock` (5-icon Geist OLED dock + scrubber), `CascadeVideoCard` (static thumbnail + `▶` + duration). | `domain.model`, `ui.theme`, `ui.components`, Media3 (`media3-exoplayer`, `media3-ui-compose`) |
| `com.edro08.vistra.ui.settings` | `SettingsScreen` & `SettingsViewModel` (root folder picker, default modes, **Video** section, hidden files, biometric lock, bounded cache status & clear action, manual reindex, app version). | `domain.*`, `ui.theme`, `ui.components` |

---

## 3. Dependency Direction & Composition Rules

```
ui/*  ──▶  domain/*  ◀──  data/*
 │                         ▲
 └──── (DI via di/AppContainer only) ────┘
```

1. **Unidirectional Dependency**: `ui/*` depends only on `domain/*`, `ui.theme`, and `ui.components`. `ui/*` must never import `data/*` classes directly.
2. **Isolated Media3 Boundary**: All `androidx.media3.*` imports are strictly confined to `com.edro08.vistra.ui.viewer.video`. Neither `domain/*`, `data/*`, nor other UI screens may depend on ExoPlayer.
3. **Pure Domain**: `domain/*` contains zero `android.*` or `androidx.*` imports so sorting, junk filtering, double-page spread pairing, and diff logic run on the JVM without Robolectric.
4. **Read-Only Media Guarantee**: `data.filesystem` and `data.cbz` only open read-only handles (`File.listFiles()`, `ZipFile(file, ZipFile.OPEN_READ)`, `MediaMetadataRetriever.setDataSource(...)`). No component may invoke `File.delete()`, `File.renameTo()`, or write inside user-configured root folders.
5. **No Network Access**: `AndroidManifest.xml` must omit `android.permission.INTERNET` and any network client or streaming Media3 modules.

---

## 4. Key Technical Decisions

### 4.1 Storage Access, External Intents & Manifest Contracts
- **Permission Flow**: Check `Environment.isExternalStorageManager()` on resume. When missing, `LibraryScreen` renders the Spanish rationale state (`01 · Permiso requerido` in [`docs/specs/design.md`](design.md)) and launches `Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION` targeting `package:<applicationId>`.
- **Folder Selection**: `Settings` / empty-state folder picker uses a built-in directory browser powered by `File` API so dot-prefixed folders (`.Extras/`) are always selectable even if the system picker hides them.
- **FileProvider**: Configured in `AndroidManifest.xml` (`res/xml/file_paths.xml`) with `<external-path>` for loose images/videos, `<cache-path path="share_staging/">` for single-page `.cbz` sharing, and `<cache-path path="external_view/">` so media opened via `content://` `ACTION_VIEW` can also be shared cleanly.
- **External `ACTION_VIEW` Intents (v2.3 + v2.4)**:
  - `MainActivity` declares `ACTION_VIEW` intent filters (`content://` and `file://`) for `image/*`, `video/*` (v2.4), `application/vnd.comicbook+zip`, and `application/x-cbz`.
  - `MainActivity.stageOrResolveExternalUri(uri)` resolves `file://` directly and stages `content://` into `cacheDir/external_view/` (clearing previous staged files) while preserving or inferring the file extension from MIME (`video/mp4 -> .mp4`, `video/webm -> .webm`, `video/quicktime -> .mov`, `video/x-matroska -> .mkv`) so `JunkFilter` recognizes the media type reliably.
  - When `ViewerViewModel` opens a single loose video target via `ACTION_VIEW`, it resolves siblings in the parent directory if readable (or falls back to a 1-item `MediaItem.VideoFile` list) and starts in `ViewerMode.PAGER`.

### 4.2 Junk Filtering & Natural Numeric Sorting
- **Supported Extensions** (case-insensitive):
  - Images: `jpg`, `jpeg`, `png`, `webp`, `gif`, `avif`.
  - Videos (v2.4, filesystem only): `mp4`, `webm`, `mov`, `mkv`.
  - Archives: `cbz` (strictly image-only inside archives).
- **OS Junk Exclusion (`JunkFilter`)**: Applied uniformly to filesystem images, filesystem videos, and `.cbz` entry paths:
  - Path segments: `.thumbnails`, `__MACOSX`.
  - Filename prefixes: `._`, `.trashed-`, `.pending-`.
  - Exact filenames (case-insensitive): `.DS_Store`, `Thumbs.db`, `desktop.ini`.
  - **Dot-folders & `.nomedia`**: User directories starting with `.` (e.g., `.Extras/`) and directories containing `.nomedia` are **traversed and displayed** normally when `showHiddenFiles = true`; the `.nomedia` marker file itself is ignored.
  - **API Surface**:
    - `isSupportedVideoExtension(fileNameOrPath: String): Boolean`
    - `isValidVideoFileName(fileName: String): Boolean`
    - `isValidMediaFileName(fileName: String, includeVideos: Boolean): Boolean`
    - `isValidCbzImageEntry(entryName: String): Boolean` — remains **strictly image-only** (`AC-09`).
- **Natural Numeric Sort (`NaturalSortComparator`)**:
  - Tokenizes strings into alternating non-digit and digit runs, comparing digit runs numerically (stripping leading zeros, comparing length then digits) and text runs case-insensitively.
  - Applies uniformly across mixed images and videos (`1.jpg` -> `2.mp4` -> `10.jpg` -> `11.webm`, `AC-11`).

### 4.3 Incremental Filesystem Scanner, Settings & SQLite Schema (v4)
- **Immediate Cache + Background Diff**: On launch, `LibraryRepository` immediately emits cached `MediaCollection` rows from SQLite (`Flow`) and runs an incremental `Dispatchers.IO` scan per configured root folder with live `ScanProgress`.
- **`showVideos` Integration**:
  - `SettingsDataStore` persists `show_videos` (default `true`), `video_loop_default` (default `false`), and `video_mute_default` (default `false`), matching locked Gate 1 defaults (`AC-17`).
  - `IncrementalScanner.scanRoot(..., includeHidden, includeVideos)` classifies filenames by extension before calling `stat()` (`isDirectory`/`isFile`) to preserve FUSE performance on 75k+ libraries.
  - Loose media files (`ImageFile` + `VideoFile` when `includeVideos = true`) are sorted together via `NaturalSortComparator`; the first valid media file becomes the folder cover (`CoverSource.VideoCover` if video, `CoverSource.FileCover` if image).
  - Toggling **"Mostrar videos"** in `SettingsViewModel` updates `SettingsDataStore` and triggers `libraryRepository.refreshAll(forceFullScan = true)` (same proven pattern as `showHiddenFiles`), cleanly rebuilding `media_collections` so counts, covers, and video-only folders stay 100% consistent without stale cache corruption. Both `LibraryViewModel` and `ExplorerViewModel` observe `SettingsRepository.observeSettings()` (`showVideos` / `showHiddenFiles`) to refresh loose media reactively even when cached across `Explorer -> Settings -> Back`.
  - `LibraryRepository.getLooseMedia(folderPath, sortOrder)` checks `showVideos` and `showHiddenFiles` from `SettingsDataStore` and returns mixed `List<MediaItem>` (`ImageFile` and `VideoFile`) sorted uniformly by name or date.
- **Dual Exploration Modes**:
  - **Structured (`STRUCTURED`)**: Queries direct child folders, `.cbz` archives, and loose media at `currentPath`.
  - **Flattened-by-covers (`FLATTENED_COVERS`)**: Queries all indexed `MediaCollection` nodes under `rootPath` with `directImageCount > 0` (stores direct loose media count—images + videos when enabled) directly from SQLite.
- **SQLite Schema Migration (`VistraDatabase` v3 -> v4)**:
  - `media_collections.coverKind` accepts `"FILE"`, `"CBZ"`, and `"VIDEO"` (no destructive alter on `media_collections`).
  - `onUpgrade(oldVersion < 4)` creates a lightweight lazy cache table:
    ```sql
    CREATE TABLE IF NOT EXISTS video_metadata_cache (
        path TEXT PRIMARY KEY NOT NULL,
        lastModified INTEGER NOT NULL,
        durationMs INTEGER NOT NULL,
        widthPx INTEGER,
        heightPx INTEGER
    )
    ```
  - `IncrementalScanner` never invokes `MediaMetadataRetriever` during directory traversal, keeping large-library scans fast.

### 4.4 Random-Access `.cbz` Engine & Silent Page Memory
- **Random Access (`ZipFile`)**: Uses `java.util.zip.ZipFile` (Central Directory lookup) rather than `ZipInputStream`.
- **Lazy Indexing**: Reads only the Central Directory to count valid **image** entries (`JunkFilter.isValidCbzImageEntry`) and pick the first natural-sorted cover. Video entries inside `.cbz` are always ignored.
- **In-Memory Entry Cache**: Sorted `List<CbzPageEntry>` per `(cbzPath, lastModified)` cached in an `LruCache`.
- **Silent Resume (`CbzProgressEntity`)**: Persists `(cbzPath, lastPageIndex, totalPages, updatedAt)` in SQLite; also powers the Library **"Recientes"** strip (with `Limpiar` and per-card `×` dismiss).

### 4.5 Coil 3 Media Thumbnail Pipeline & Video Duration Cache
- **Custom Fetchers** (registered in `VistraImageLoaderFactory`):
  1. `CbzPageFetcher`: streams single `.cbz` image entries via `ZipFile`.
  2. `LooseThumbnailFetcher`: generates and caches `<= 512px` JPEG thumbnails in Coil's `DiskCache` for heavy loose images (`>= 256 KB`).
  3. **`VideoThumbnailFetcher` (v2.4)**: handles `VideoThumbnailKey(filePath, lastModified)`:
     - Checks Coil's shared bounded `DiskCache` (`cacheDir/image_cache`, `maxSizeBytes = min(configuredCapBytes, 10% free space)`).
     - On cache miss, opens `MediaMetadataRetriever` once on `Dispatchers.IO` (bounded by `fetcherCoroutineContext(Dispatchers.IO.limitedParallelism(4))`), reads `METADATA_KEY_DURATION` / width / height (populating `VideoDurationCache` + `video_metadata_cache` in the same pass), extracts a scaled frame via `getScaledFrameAtTime(frameTimeUs, OPTION_CLOSEST_SYNC, 512, 512)` (fallback `getFrameAtTime(0L)`), compresses to JPEG (quality 85), commits to `DiskCache`, and recycles the `Bitmap`.
     - Clearing cache in Settings clears both image and video frame thumbnails in one action.
- **Non-Blocking Duration Resolution (`VideoDurationCache`)**:
  - Layered `LruCache<String, Long>` (RAM) -> `VideoMetadataCacheDao` (SQLite) -> `MediaMetadataRetriever` on `Dispatchers.IO.limitedParallelism(2)`.
  - Grid tiles (`DensePhotoGrid`, `AlbumCard` with `VideoCover`, `CascadeVideoCard`) observe/request duration asynchronously via `LaunchedEffect(path, lastModified)` so scrolling large mixed folders never blocks the main thread.
- **Adjacent Preloading**: While viewing index `i`, `ViewerScreen` enqueues Coil prefetches for `i - 1`, `i + 1`, `i + 2` using `toImageModel()` for images and `toThumbnailModel()` for videos.

### 4.6 Immersive Viewer, Dedicated Video Component & Native Share
- **Unified UX + Isolated Internal Video Component (`ui/viewer/video/`)**:
  - `ViewerScreen` remains the single entry point for images, `.cbz`, and videos on `#000000` with `WindowInsetsControllerCompat` hiding system bars when `controlsVisible = false`.
  - **Pager Mode (`HorizontalPager`)**:
    - Renders `ZoomableImagePage` for `ImageFile` / `CbzPage` and `VideoPlayerPage` for `VideoFile`.
    - `VideoPlayerController` manages a single `ExoPlayer` instance bound to the active video page (`isActivePage = (page == pagerState.currentPage)`), configured with `AudioAttributes` (`USAGE_MEDIA`, `CONTENT_TYPE_MOVIE`, `handleAudioFocus = true`) and initialized with `AppSettings.videoLoopDefault` / `AppSettings.videoMuteDefault`.
    - Renders video via Media3 Compose `PlayerSurface(..., surfaceType = SURFACE_TYPE_TEXTURE_VIEW)` to avoid `SurfaceView` black-flash/z-order artifacts inside `HorizontalPager`.
    - **Strict Lifecycle Safety (`AC-12`)**: Swiping away (`isActivePage == false`, guarded via `VideoPlayerController.pauseIfActive(filePath)` against live `activePath` so consecutive video swipes never pause an incoming video), `Lifecycle.Event.ON_PAUSE` / `ON_STOP`, or `DisposableEffect.onDispose` immediately pauses/releases `ExoPlayer` so audio never leaks and hardware decoders are reclaimed.
    - **Controls & Gestures (`AC-13`, Locked Gate 1)**:
      - Single tap toggles both top bar and bottom `VideoControlsDock`.
      - When active item is `MediaItem.VideoFile`, `ViewerScreen` swaps the bottom pill for `VideoControlsDock` (scrubber + `GeistMono` timecode + 5 icons: `Play/Pausa`, `Silenciar/Sonido`, `Bucle`, `Detalles`, `Compartir`) and **hides** the reading-mode switcher (`Paginado / Cascada / Doble página`).
      - Double-tap left 40% / right 40% seeks `-10s` / `+10s` with transient Geist OLED feedback pill (`↺ -10s` / `+10s ↻`) using `detectTapGestures` (which does not intercept horizontal drag events from `HorizontalPager`).
    - **Error Fallback (`REQ-08`)**: On `Player.Listener.onPlayerError`, displays a non-crashing Geist OLED error card (`"No se pudo reproducir el video"`) with direct `"Ver detalles"` action.
  - **Cascade Mode (Option B — Locked Gate 1, `AC-14`)**:
    - `LazyColumn` renders `CascadeVideoCard` for `MediaItem.VideoFile`: compact static cached thumbnail (`VideoThumbnailKey`) + centered Estilo 4 `▶` button + duration badge, zero `ExoPlayer` instances.
    - Tapping a `CascadeVideoCard` switches directly into `ViewerMode.PAGER` at that exact item index and starts playback.
  - **Double-Page Mode (`AC-15`)**:
    - Pure helper `buildDoublePageSpreads(items: List<MediaItem>): List<DoublePageSpread>` guarantees every `MediaItem.VideoFile` occupies a solo full-width page (`SoloVideo`) while adjacent images pair 2-by-2 (`ImagePair`) respecting RTL (`⇄`).
    - Top-bar page counter and `currentIndex <-> spreadIndex` synchronization derive directly from the spread list.
- **Details Sheet & Native Share (`AC-16`)**:
  - `FileMetadataReader.readMetadata` extracts video resolution (accounting for `METADATA_KEY_VIDEO_ROTATION` 90°/270°), duration, file size, and container format via `MediaMetadataRetriever`.
  - `DetailsBottomSheet` renders the `"Duración"` row when `metadata.durationMs != null`.
  - `AndroidShareHelper.shareLooseMedia(filePath)` resolves `video/*` MIME types (`video/mp4`, `video/webm`, `video/quicktime`, `video/x-matroska`) and invokes `Intent.ACTION_SEND` via read-only `FileProvider`.

### 4.7 R8 / ProGuard
- Release builds run with `isMinifyEnabled = true` and `isShrinkResources = true`.
- Jetpack Media3 `1.11.1` bundles consumer ProGuard rules in its AARs (`media3-exoplayer`, `media3-common`). Release verification (`assembleRelease`) validates that R8 strips cleanly without runtime reflection regressions on ExoPlayer extractors or `PlayerSurface`.

---

## 5. Portability & Environment Contracts

- **Dynamic Path Resolution**: All internal storage/cache paths must be resolved from Android `Context` (`context.cacheDir`, `context.filesDir`) and `Environment.getExternalStorageDirectory()`—never hardcode `/sdcard/` or host machine paths.
- **Documentation & Configs**: All links and references in `docs/` and `agents/` must use repository-relative paths only.

---

## 6. Testing Strategy

### 6.1 JVM Unit Tests (`app/src/test/`)
- `NaturalSortComparatorTest`: `1.jpg`, `2.jpg`, `10.jpg`, mixed images + videos (`1.jpg`, `2.mp4`, `10.jpg`, `11.webm`), leading zeros, mixed case, large numbers, nested `.cbz` paths.
- `JunkFilterTest`: OS junk excluded for both images and videos (`.trashed-1.mp4`, `.pending-2.mkv`, `._3.mov`); `.mp4`/`.webm`/`.mov`/`.mkv` accepted on filesystem when `includeVideos = true`, rejected when `false`; `isValidCbzImageEntry` rejects video extensions inside `.cbz` (`AC-09`).
- `ZipFileCbzReaderTest`: temporary ZIP/CBZ archives with junk entries and `.mp4` entries; verifies lazy cover selection, natural page order, image-only filtering, and zero full extraction.
- `IncrementalScannerTest`: directory diffing with mixed images + videos, video-only folders, `includeVideos = true` vs `false`, `.Extras/` and `.nomedia` visibility, and `CoverSource.VideoCover` selection (`AC-09`, `AC-10`, `AC-17`).
- `DoublePageSpreadBuilderTest`: verifies videos always become solo full-width spreads while surrounding images pair 2-by-2 (`AC-15`).
- `VideoDurationFormatterTest`: formats `0:04`, `0:18`, `1:24`, `1:05:22` cleanly.
- `ViewModel` tests (`kotlinx-coroutines-test`): `LibraryViewModel` (search, sort), `ExplorerViewModel` (Structured vs. Flattened-by-covers, mixed media sorting), `ViewerViewModel` (Pager <-> Cascade index preservation, `openVideoInPager`, `.cbz` silent resume, video details & share dispatch), `SettingsViewModel` (`showVideos`, `videoLoopDefault`, `videoMuteDefault` defaults & toggles).

### 6.2 Android Instrumentation & Verification (`app/src/androidTest/` & Build Checks)
- `ManifestContractTest` / merged manifest check: verifies `minSdk >= 35`, `MANAGE_EXTERNAL_STORAGE` present, `ACTION_VIEW` for `video/*` present, and `android.permission.INTERNET` absent (`AC-07`, `AC-18`).
- `VistraDatabaseTest`: SQLite DAO tests including v3 -> v4 migration (`video_metadata_cache`), `MediaCollectionDao` (`VIDEO` cover round-trip), `RootFolderDao`, and `CbzProgressDao`.
- Build & R8 verification: `./gradlew testDebugUnitTest assembleDebug assembleRelease --no-daemon` + `audit-paths.ps1` exit code `0`.
