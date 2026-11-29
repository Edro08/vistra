# Product Requirements — Vistra

## 1. Objective & Problem Statement

**Vistra** is a fast, clean, local-only Android image and `.cbz` viewer organized around real filesystem folders—including hidden `.` folders (such as `.Extras/`) and `.nomedia` directories that system galleries intentionally ignore.

Traditional Android galleries rely on `MediaStore`, which excludes dot-prefixed folders/files and `.nomedia` directories by design. As a result, users must fall back to generic file managers to browse those images, and no lightweight gallery unifies real image folders and `.cbz` archives under a fast, distraction-free, OLED-friendly interface. Vistra solves this by treating both real folders and `.cbz` files as browsable image collections in a single, Honor Gallery-inspired interface with zero network permissions and zero file-mutation risk.

---

## 2. Scope

### In Scope (v1)
- **Platform & Language**: Android 15+ (`minSdk 35`); Spanish-only UI.
- **Storage Access Model**: `MANAGE_EXTERNAL_STORAGE` (All Files Access) for fast direct `File` API traversal, frictionless access to dot-prefixed folders (`.Extras/`) and `.nomedia` directories, and fast random-access `.cbz` reading (targeting personal/GitHub distribution). Users still configure selective root folders to display in their Library.
- **Privacy & Local-Only Operation**: No `INTERNET` permission, no cloud sync, no telemetry, and no file editing, moving, renaming, or deleting.
- **Supported Formats**:
  - Images: `.jpg`, `.jpeg`, `.png`, `.webp`, `.gif`, `.avif`.
  - Archives: `.cbz` (ZIP-based comic/image archives), read directly page-by-page without full extraction to disk.
- **Folder-First Organization**:
  - Includes hidden `.` folders (e.g., `.Extras/`) and `.nomedia` folders.
  - Excludes OS/system junk in both folders and `.cbz` archives: `.thumbnails/`, `__MACOSX/`, `._*`, `.DS_Store`, `Thumbs.db`, `desktop.ini`, `.trashed-*`, `.pending-*`.
  - Natural numeric sorting (`2.jpg` before `10.jpg`) for folders, `.cbz` files, and pages.
- **Dual Exploration Modes**:
  - **Structured view**: level-by-level directory navigation (subfolders, `.cbz` files, and loose images at the current level).
  - **Flattened-by-covers view**: single grid showing all image-containing folders and `.cbz` files across depths as individual albums with cover + item count.
  - Instant switching between views from the top bar using the local index, remembering the preference per root folder.
- **Silent `.cbz` Resume**:
  - Silently remember the last-viewed page index per `.cbz` archive locally and reopen at that page (without a "Continue reading" home strip in v1).
- **Visual & Ergonomic Reference (Honor Gallery)**:
  - Pure OLED black (`#000000`) theme with translucent dark circular/pill floating controls.
  - **Album / Folder Grid**: 3 columns, 1:1 rounded square cover, folder/archive name + subtle item count below, top bar (back/title, sort, overflow menu) + floating search button.
  - **Inside-Folder Grid**: dense 3-column edge-to-edge thumbnails.
  - **Immersive Viewer**: full-screen image display; tap to toggle floating top/bottom pill controls (pager vs. vertical cascade toggle, image/CBZ details sheet, native Android share; no AI edit or delete actions).
  - **Viewer Gestures & Performance**: pinch-to-zoom and double-tap zoom in pager mode, preloading adjacent pages, and bounded local thumbnail cache.
- **Incremental Refresh**: Immediate display from local index on launch, with background diffing and manual refresh trigger.

### Out of Scope (v2+)
- `ComicInfo.xml` metadata parsing.
- Double-page spread mode.
- "Continue reading" home strip.
- File move, rename, delete, or image editing.
- PIN or biometric privacy lock.
- Cloud storage or network access.
- Multi-language localization beyond Spanish.

---

## 3. User Flows & Functional Requirements

1. **REQ-01 — Permissions, Root Folder Selection & Indexing**:
   - The app opens directly into the **Library** (no separate splash/onboarding wizard or persistent bottom navigation bar).
   - If `MANAGE_EXTERNAL_STORAGE` is not yet granted, prompt the user with a clean Spanish rationale and direct link to the system All Files Access settings screen.
   - Once granted, if no root folders are configured, display an empty state with a primary action to pick one or more root folders (including dot-prefixed folders like `.Extras/`).
   - Configured root folders are persisted across sessions and indexed locally via direct `File` API traversal. On subsequent launches, the cached index renders immediately while changes are synced incrementally.
2. **REQ-02 — Hidden Folders & OS Junk Filtering**:
   - Dot-prefixed user folders (e.g., `.Extras/`) and `.nomedia` directories are scanned and displayed normally.
   - System junk entries (`.thumbnails/`, `__MACOSX/`, `._*`, `.DS_Store`, `Thumbs.db`, `desktop.ini`, `.trashed-*`, `.pending-*`) are excluded from folder counts, covers, and viewer sequences, both in filesystem folders and inside `.cbz` archives.
3. **REQ-03 — Album / Folder Grid & Dual Exploration**:
   - Displays a 3-column grid of 1:1 rounded-square covers with the folder/archive name and subtle item count below each card.
   - Top bar provides navigation (back/title), view-mode toggle (Structured vs. Flattened-by-covers, remembered per root folder), sort selector (name with natural numeric ordering, date, etc.), and overflow menu (manual refresh, cache/settings).
   - Floating search button filters albums/folders by name.
4. **REQ-04 — Inside-Folder Dense Thumbnail Grid**:
   - Opening a folder containing loose images (or a `.cbz` archive) displays a dense 3-column edge-to-edge thumbnail grid in natural numeric order.
   - Tapping any thumbnail opens the **Immersive Viewer** at that exact index.
5. **REQ-05 — Immersive Viewer**:
   - Full-screen OLED black canvas with system bars hidden during viewing.
   - Single tap toggles translucent dark floating pill/circular controls (top bar: back, title/position, details button; bottom bar: pager/cascade mode toggle, share).
   - **Pager mode**: horizontal swiping with pinch-to-zoom and double-tap zoom.
   - **Cascade mode**: continuous vertical scrolling.
   - **Details sheet**: shows file/archive metadata (name, path, resolution, size, format, page count for `.cbz`) without `ComicInfo.xml` parsing.
   - **Share**: invokes Android's native share sheet for the current image.
6. **REQ-06 — Lazy `.cbz` Handling, Silent Page Memory & Thumbnail Cache**:
   - `.cbz` archives are not bulk-extracted; covers, page counts, and pages are read on demand via random access and cached locally.
   - The last-viewed page index for each `.cbz` is persisted locally so reopening the `.cbz` resumes at that page.
   - Thumbnail cache size is bounded automatically with manual clear option in settings.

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

---

## 5. Technical & Product Constraints (Locked)

- **Minimum SDK**: Android 15 (`minSdk 35`).
- **UI Language**: Spanish only for v1.
- **Storage Permission**: `MANAGE_EXTERNAL_STORAGE` (All Files Access) paired with selective user-configured Library root folders. Distribution targets personal/GitHub sideloading rather than Google Play.
- **Network & File Safety**: Offline-only (zero `INTERNET` permission) and strictly read-only on user media files.
