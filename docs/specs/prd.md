# Product Requirements — Vistra

## 1. Objective & Problem Statement

**Vistra** is a fast, clean, local-only Android image, `.cbz`, and lightweight local video viewer organized around real filesystem folders—including hidden `.` folders (such as `.Extras/`) and `.nomedia` directories that system galleries intentionally ignore.

Traditional Android galleries rely on `MediaStore`, which excludes dot-prefixed folders/files and `.nomedia` directories by design. As a result, users must fall back to generic file managers to browse those folders, and no lightweight gallery unifies real media folders (images and short local videos) and `.cbz` archives under a fast, distraction-free, OLED-friendly interface. Vistra solves this by treating real folders and `.cbz` files as browsable collections in a single, Honor Gallery-inspired interface with zero network permissions and zero file-mutation risk.

With **Fase 8 / v2.4**, Vistra extends its gallery-first experience into a lightweight **"semi reproductor de video"** powered by Jetpack **Media3 ExoPlayer** and Android 15's native hardware codecs, enabling seamless playback of local video clips stored alongside images without turning the app into a bloated full-featured media player.

---

## 2. Scope

### In Scope (v1 — Shipped)
- **Platform & Language**: Android 15+ (`minSdk 35`); Spanish-only UI.
- **Storage Access Model**: `MANAGE_EXTERNAL_STORAGE` (All Files Access) for fast direct `File` API traversal, frictionless access to dot-prefixed folders (`.Extras/`) and `.nomedia` directories, and fast random-access `.cbz` reading (targeting personal/GitHub distribution). Users still configure selective root folders to display in their Library.
- **Privacy & Local-Only Operation**: No `INTERNET` permission, no cloud sync, no telemetry, and no file editing, moving, renaming, or deleting.
- **Supported Formats (v1)**:
  - Images: `.jpg`, `.jpeg`, `.png`, `.webp`, `.gif`, `.avif`.
  - Archives: `.cbz` (ZIP-based comic/image archives), read directly page-by-page without full extraction to disk.
- **Folder-First Organization**:
  - Includes hidden `.` folders (e.g., `.Extras/`) and `.nomedia` folders (controlled via Settings toggle).
  - Excludes OS/system junk in both folders and `.cbz` archives: `.thumbnails/`, `__MACOSX/`, `._*`, `.DS_Store`, `Thumbs.db`, `desktop.ini`, `.trashed-*`, `.pending-*`.
  - Natural numeric sorting (`2.jpg` before `10.jpg`) and date sorting for folders, `.cbz` files, and pages.
- **Dual Exploration Modes**:
  - **Structured view**: level-by-level directory navigation (subfolders, `.cbz` files, and loose media at the current level).
  - **Flattened-by-covers view**: single grid showing all media-containing folders and `.cbz` files across depths as individual albums with cover + item count.
  - Instant switching between views from the top bar using the local index, remembering the preference per root folder.
- **Silent `.cbz` Resume**:
  - Remember the last-viewed page index per `.cbz` archive locally and reopen at that page.
- **Visual & Ergonomic Reference (Honor Gallery + Geist OLED)**:
  - Pure OLED black (`#000000`) theme with Geist Pixel / Geist Mono typography and translucent dark floating controls.
  - **Album / Folder Grid**: 3 columns, 1:1 rounded square cover, folder/archive name + subtle item count below, top bar (back/title, sort, overflow menu) + floating search button.
  - **Inside-Folder Grid**: dense 3-column edge-to-edge thumbnails.
  - **Immersive Viewer**: full-screen display; tap to toggle floating top/bottom controls (viewer mode toggle, details sheet, native Android share; no AI edit or delete actions).
  - **Viewer Gestures & Performance**: pinch-to-zoom and double-tap zoom in pager mode, preloading adjacent pages, and bounded local thumbnail cache.
- **Incremental Refresh**: Immediate display from local index on launch, with background diffing and manual refresh trigger.

### Shipped Enhancements (v2.1–v2.3 Baseline)
- **v2.1 (Lectura Avanzada)**: "Recientes" strip in Library, per-collection viewer mode memory (`Paginado` / `Cascada` / `Doble página` / `Manga RTL`), and double-page spread mode with zoom and RTL support.
- **v2.2 (Rendimiento y Escala 75k+)**: Disk thumbnail cache for loose images (`LooseThumbnailFetcher`) and detailed indexing progress (`ScanProgress`).
- **v2.3 (Comodidad y Privacidad)**: Pinned favorites in Library, optional biometric app lock (`BiometricPrompt`), and direct external opening (`ACTION_VIEW`) for images and `.cbz` files.

### In Scope (Fase 8 / v2.4 — Soporte de Video "Semi Reproductor")
- **Playback Engine**: Official Jetpack **Media3 ExoPlayer** (`androidx.media3:media3-exoplayer`) backed exclusively by Android 15's native hardware codecs (100% offline, zero `INTERNET` permission, strictly read-only).
- **Supported Video Formats**: `.mp4`, `.webm`, `.mov`, `.mkv` located in filesystem folders only (including `.Extras/` and `.nomedia` directories when hidden files are enabled). `.cbz` archives remain strictly image-only.
- **Grid / Explorer / Library Integration**:
  - Videos appear inline alongside images inside folders and contribute to folder item counts.
  - Folders containing videos (including video-only folders) can use a cached video frame thumbnail as their album cover.
  - Video thumbnails display a subtle duration badge (`mm:ss` or `h:mm:ss`) and a small play indicator.
  - Natural numeric sorting and date sorting apply uniformly across mixed images and videos.
- **Immersive Viewer — Video Playback (Unified Viewer UX + Dedicated Video Component)**:
  - **Pager mode**: swiping seamlessly between images and videos plays active videos cleanly via Media3 ExoPlayer; swiping away to another item or backgrounding the app automatically pauses/releases playback. When the active item is a video, the reading-mode switcher (`Paginado / Cascada / Doble página`) is hidden.
  - **Geist OLED Minimal Controls** (toggled by single tap, consistent with images): play/pause button, interactive scrubber with current/total time (`0:04 / 0:18`), mute/unmute toggle, and loop toggle (ideal for short animated clips).
  - **Quick Seek Gesture**: non-conflicting double-tap left/right (±10s) seek on videos without interfering with horizontal pager swipes or image zoom gestures.
  - **Cascade mode (Option B — Locked)**: in mixed folders, video items render as a compact static thumbnail card with a centered play overlay (`▶`) and duration badge (preserving the folder's exact item count and avoiding simultaneous multi-video autoplay); tapping the card switches directly into **Pager mode** at that video's index.
  - **Double-page mode**: video items always render as a single full-width page and are never paired side-by-side with another image or video.
  - **Details Sheet & Native Share**: Details sheet displays video metadata (name, path, resolution, duration, file size, format); Share invokes Android's native share sheet via `FileProvider`.
- **Settings & System Integration**:
  - **"Mostrar videos"** toggle in Settings (default **ON**; when disabled, videos are excluded from Library, Explorer, counts, covers, and Viewer for pure image mode).
  - Default video playback preferences in Settings: **"Reproducir en bucle por defecto"** (default **OFF**) and **"Iniciar silenciado"** (default **OFF**), persisted across sessions.
  - External `ACTION_VIEW` intent support for `video/*` URIs (matching existing image and `.cbz` `ACTION_VIEW` support).

### Out of Scope
- **Video-specific exclusions (to keep Vistra a lightweight "semi" player)**:
  - External subtitle tracks (`.srt`, `.ass`, `.vtt`) and subtitle rendering.
  - Multi-audio track selection.
  - Software decoders (FFmpeg / libmpv).
  - Background audio playback or Picture-in-Picture (PiP).
  - Video trimming, transcoding, or editing.
  - Video entries inside `.cbz` archives (`.cbz` remains strictly image-only).
- **General exclusions**:
  - `ComicInfo.xml` metadata parsing.
  - File move, rename, delete, or media editing.
  - Cloud storage, network streaming, or `INTERNET` permission.
  - Multi-language localization beyond Spanish.

---

## 3. User Flows & Functional Requirements

1. **REQ-01 — Permissions, Root Folder Selection & Indexing**:
   - The app opens directly into the **Library** (no separate splash/onboarding wizard or persistent bottom navigation bar).
   - If `MANAGE_EXTERNAL_STORAGE` is not yet granted, prompt the user with a clean Spanish rationale and direct link to the system All Files Access settings screen.
   - Once granted, if no root folders are configured, display an empty state with a primary action to pick one or more root folders (including dot-prefixed folders like `.Extras/`).
   - Configured root folders are persisted across sessions and indexed locally via direct `File` API traversal. On subsequent launches, the cached index renders immediately while changes are synced incrementally.
2. **REQ-02 — Hidden Folders & OS Junk Filtering**:
   - Dot-prefixed user folders (e.g., `.Extras/`) and `.nomedia` directories are scanned and displayed when hidden files are enabled.
   - System junk entries (`.thumbnails/`, `__MACOSX/`, `._*`, `.DS_Store`, `Thumbs.db`, `desktop.ini`, `.trashed-*`, `.pending-*`) are excluded from folder counts, covers, and viewer sequences, both in filesystem folders and inside `.cbz` archives.
3. **REQ-03 — Album / Folder Grid & Dual Exploration**:
   - Displays a 3-column grid of 1:1 rounded-square covers with the folder/archive name and subtle item count below each card.
   - Top bar provides navigation (back/title), view-mode toggle (Structured vs. Flattened-by-covers, remembered per root folder), sort selector (name with natural numeric ordering, date, etc.), and overflow menu (manual refresh, cache/settings).
   - Floating search button filters albums/folders by name.
4. **REQ-04 — Inside-Folder Dense Thumbnail Grid**:
   - Opening a folder containing loose media (or a `.cbz` archive) displays a dense 3-column edge-to-edge thumbnail grid in natural numeric or date order.
   - Tapping any thumbnail opens the **Immersive Viewer** at that exact index.
5. **REQ-05 — Immersive Viewer (Images & `.cbz`)**:
   - Full-screen OLED black canvas with system bars hidden during viewing.
   - Single tap toggles translucent dark floating controls (top bar: back, title/position, details button; bottom bar: viewer mode toggle, share).
   - **Pager mode**: horizontal swiping with pinch-to-zoom and double-tap zoom.
   - **Cascade mode**: continuous vertical scrolling.
   - **Details sheet**: shows file/archive metadata (name, path, resolution, size, format, page count for `.cbz`) without `ComicInfo.xml` parsing.
   - **Share**: invokes Android's native share sheet for the current item.
6. **REQ-06 — Lazy `.cbz` Handling, Silent Page Memory & Thumbnail Cache**:
   - `.cbz` archives are not bulk-extracted; covers, page counts, and pages are read on demand via random access and cached locally.
   - The last-viewed page index for each `.cbz` is persisted locally so reopening the `.cbz` resumes at that page.
   - Thumbnail cache size is bounded automatically with manual clear option in settings.
7. **REQ-07 — Video Indexing, Cached Frame Thumbnails & Grid Display (v2.4)**:
   - Local video files with extensions `.mp4`, `.webm`, `.mov`, `.mkv` inside configured filesystem folders (including `.Extras/` and `.nomedia` when hidden files are enabled) are indexed alongside images when **"Mostrar videos"** is active.
   - Video files inside `.cbz` archives are ignored and excluded from page counts and playback.
   - OS junk rules (`REQ-02`) apply equally to video files (e.g., `.trashed-*.mp4`, `.pending-*.mp4`, `._*.mp4` are excluded).
   - Video thumbnails are extracted as cached frames within Vistra's bounded disk thumbnail cache, and can serve as folder album covers when a folder contains videos (including video-only folders).
   - In the Inside-Folder Dense Thumbnail Grid (and structured loose-media grids), video thumbnails display a subtle duration badge (`mm:ss` or `h:mm:ss`) and a small play indicator without cluttering the thumbnail.
   - Natural numeric sorting (`clip2.mp4` before `clip10.mp4`, interleaved naturally with `clip3.jpg`) and date sorting apply uniformly to mixed images and videos.
8. **REQ-08 — Immersive Video Playback in Pager Mode (v2.4)**:
   - The viewer provides a unified UX with a dedicated internal video component: swiping seamlessly between images and videos in **Pager mode** initializes and plays active videos cleanly via Jetpack **Media3 ExoPlayer** using Android 15 hardware decoders on the `#000000` OLED canvas.
   - When the active item in the viewer is a video, the reading-mode switcher (`Paginado / Cascada / Doble página`) is hidden (since Cascade and Double-page reading modes do not apply to video playback).
   - Swiping away to another page, navigating back, or moving the app to the background immediately pauses/releases active video playback so audio never leaks and hardware decoder resources are reclaimed.
   - Single tap toggles the Geist OLED minimal floating overlay (consistent with image viewing), exposing video controls:
     - Play / Pause toggle.
     - Interactive scrubber with elapsed and total duration (`0:04 / 0:18`).
     - Mute / Unmute toggle.
     - Loop toggle (repeat single clip seamlessly).
   - Double-tap on the left or right zone of an active video seeks backward or forward by 10 seconds (`-10s` / `+10s`) without conflicting with horizontal pager swiping or image zoom gestures on adjacent image pages.
   - If a video codec or file is unsupported/corrupted on the device, display a clean Spanish fallback state inside the viewer without crashing.
9. **REQ-09 — Cascade & Double-Page Viewer Behavior for Videos (v2.4)**:
   - **Cascade mode**: in mixed folders, video items render in the vertical feed as a compact static cached thumbnail card with a clear play overlay (`▶`) and duration badge, preserving the folder's exact item count and preventing simultaneous multi-video autoplay while scrolling vertically. Tapping the video card switches directly into **Pager mode** at that exact video's index.
   - **Double-page mode**: video items always occupy a single full-width page and are never paired side-by-side with another image or video; adjacent image pages continue pairing normally around video items.
10. **REQ-10 — Video Metadata Details & Native Share (v2.4)**:
    - Opening the **Details sheet** on a video displays: file name, formatted display path, resolution (e.g., `1920 × 1080`), duration (`mm:ss` / `h:mm:ss`), file size, and format/container (e.g., `MP4`, `WEBM`, `MOV`, `MKV`).
    - Tapping **Share** invokes Android's native share sheet via `FileProvider` using the appropriate `video/*` MIME type without copying or modifying the original file.
11. **REQ-11 — Video Settings & External `ACTION_VIEW` Support (v2.4)**:
    - **Settings** includes a **Video** section with locked defaults for fresh installs:
      - **"Mostrar videos"**: default **ON**. When disabled, videos are excluded from Library sections, Explorer grids, folder item counts, covers, search results, and Viewer sequences (restoring pure image mode).
      - **"Reproducir en bucle por defecto"**: default **OFF**.
      - **"Iniciar silenciado"**: default **OFF**.
    - All video preference changes persist cleanly across app restarts.
    - `AndroidManifest.xml` declares `ACTION_VIEW` intent filters for `video/*` URIs (matching existing image and `.cbz` `ACTION_VIEW` behavior) so external file managers can open local videos directly in Vistra's immersive viewer.

---

## 4. Acceptance Criteria (Testable)

- [ ] **AC-01 (Hidden & `.nomedia` visibility)**: Given `MANAGE_EXTERNAL_STORAGE` is granted and a configured root folder contains `.Extras/` and a subfolder with a `.nomedia` file, when Vistra indexes the folder, then both `.Extras/` and the `.nomedia` subfolder appear in the grid with their valid images counted and viewable.
- [ ] **AC-02 (OS junk exclusion)**: Given a folder or `.cbz` containing `.DS_Store`, `Thumbs.db`, `__MACOSX/`, `.thumbnails/`, and `.trashed-123.jpg` alongside `1.jpg`, `2.jpg`, and `10.jpg`, when Vistra lists its contents, then only `1.jpg`, `2.jpg`, and `10.jpg` are counted and displayed.
- [ ] **AC-03 (Natural numeric sorting)**: Given images or `.cbz` pages named `1.jpg`, `2.jpg`, `10.jpg`, when Vistra sorts by name, then the order is `1.jpg` -> `2.jpg` -> `10.jpg`.
- [ ] **AC-04 (Dual exploration toggle)**: Given a root folder with nested subfolders and `.cbz` files, when the user toggles between Structured view and Flattened-by-covers view, then the grid updates immediately from the local index and remembers the chosen mode for that root folder across app restarts.
- [ ] **AC-05 (Honor Gallery visual structure)**: Given an indexed library, when viewing the Album grid, then items render on `#000000` background in 3 columns with 1:1 rounded-square covers and name + count below; when inside an album/folder, thumbnails render in a dense 3-column edge-to-edge grid.
- [ ] **AC-06 (Immersive viewer & controls)**: Given an open image or `.cbz` page in the viewer, when the user taps the screen, then translucent dark floating pill controls toggle visibility cleanly; switching between Pager and Vertical Cascade preserves the current page index; Share opens the Android share sheet; and no delete or AI-edit actions exist.
- [ ] **AC-07 (No internet / no file mutation)**: Given the built APK manifest, when inspected, then `android.permission.INTERNET` is absent, `MANAGE_EXTERNAL_STORAGE` is declared, `minSdk` is `35`, and no UI action modifies, renames, moves, or deletes user files.
- [ ] **AC-08 (Silent `.cbz` page memory)**: Given a `.cbz` archive opened to page 15 and then closed, when the user reopens the same `.cbz` archive (including after an app restart), then the viewer opens at page 15 without displaying a "Continue reading" home strip.
- [ ] **AC-09 (Video format support & `.cbz` exclusion)**: Given a folder containing `.mp4`, `.webm`, `.mov`, `.mkv` clips (including inside `.Extras/` and `.nomedia` folders) and a `.cbz` archive containing an `.mp4` entry alongside images, when Vistra indexes the root folder with "Mostrar videos" enabled, then all four filesystem video formats appear in the folder grid and viewer, while the `.mp4` entry inside the `.cbz` archive is ignored.
- [ ] **AC-10 (Video thumbnails, badges & folder covers)**: Given a folder containing videos (including a video-only folder), when viewed in Library/Explorer, then the folder displays a cached video frame as its cover, and video thumbnails in the dense grid display a subtle duration badge (`mm:ss` or `h:mm:ss`) and small play indicator.
- [ ] **AC-11 (Mixed media sorting)**: Given a folder containing `1.jpg`, `2.mp4`, `10.jpg`, and `11.webm`, when sorted by name, then the order is `1.jpg` -> `2.mp4` -> `10.jpg` -> `11.webm`; when sorted by date, images and videos sort uniformly by modification timestamp.
- [ ] **AC-12 (Pager video playback & lifecycle safety)**: Given a mixed folder open in Pager mode, when the user swipes to a video, then Media3 ExoPlayer begins playback cleanly; when the user swipes away to another item or sends the app to the background, then playback immediately pauses/releases with no lingering audio.
- [ ] **AC-13 (Video controls, hidden mode switcher & quick seek)**: Given an active video in Pager mode, when the user single-taps the screen, then Geist OLED controls toggle visibility showing play/pause, interactive scrubber with `current / total` time, mute/unmute, and loop toggle while hiding the reading-mode switcher (`Paginado / Cascada / Doble página`); scrubbing updates playback position, loop repeats playback when enabled, mute silences audio, and double-tapping left/right seeks `-10s`/`+10s` without breaking horizontal pager swipes.
- [ ] **AC-14 (Cascade mode video handling)**: Given a mixed folder open in Cascade mode containing multiple videos, when the user scrolls vertically, then videos render as compact static thumbnail cards with a play overlay (`▶`) and duration badge (preserving folder item count) and never autoplay simultaneously; when the user taps a video card, then the viewer switches directly into Pager mode at that video's index and begins playback cleanly.
- [ ] **AC-15 (Double-page mode video handling)**: Given a mixed folder open in Double-page mode, when navigating to a video item, then the video renders as a single full-width page and is never paired side-by-side with another image or video.
- [ ] **AC-16 (Video details & native Share)**: Given a video open in the viewer, when the user opens the Details sheet, then name, display path, resolution, duration, file size, and format are shown; when the user taps Share, then Android's native share sheet opens via `FileProvider` with a `video/*` MIME type.
- [ ] **AC-17 ("Mostrar videos" toggle & locked playback defaults)**: Given a fresh install, Settings defaults to `Mostrar videos = ON`, `Reproducir en bucle por defecto = OFF`, and `Iniciar silenciado = OFF`; when the user disables **"Mostrar videos"**, then all videos are hidden from Library, Explorer, folder counts, covers, and Viewer (and video-only folders disappear until re-enabled); toggled preferences persist across app restarts.
- [ ] **AC-18 (External `ACTION_VIEW` for `video/*` & offline invariant)**: Given an external file manager invoking `ACTION_VIEW` on a local `video/*` URI (`file://` or `content://`), when Vistra handles the intent, then the video opens directly in Vistra's immersive viewer; inspecting the built APK confirms `android.permission.INTERNET` remains absent and no FFmpeg/software decoder libraries are bundled.

---

## 5. Technical & Product Constraints (Locked)

- **Minimum SDK**: Android 15 (`minSdk 35`).
- **UI Language**: Spanish only.
- **Storage Permission**: `MANAGE_EXTERNAL_STORAGE` (All Files Access) paired with selective user-configured Library root folders. Distribution targets personal/GitHub sideloading rather than Google Play.
- **Network & File Safety**: Offline-only (zero `INTERNET` permission) and strictly read-only on user media files.
- **Video Engine Constraint (v2.4)**: Official Jetpack Media3 ExoPlayer (`androidx.media3:media3-exoplayer`) with Android 15 hardware codecs only; zero FFmpeg/libmpv dependencies; no subtitles, multi-audio switching, PiP, background audio, or editing.
- **Gate 1 Locked UX Decisions (v2.4)**:
  - **Unified Viewer**: Seamless Pager swiping between images and videos via a dedicated internal video component; the reading-mode switcher (`Paginado / Cascada / Doble página`) is hidden whenever the active item is a video.
  - **Cascade Mode (Option B)**: Videos render as compact static thumbnail cards with a play overlay (`▶`) and duration badge; tapping switches directly to Pager mode at that video's index.
  - **Settings → Video Defaults**: `Mostrar videos = ON`, `Reproducir en bucle por defecto = OFF`, `Iniciar silenciado = OFF`.
