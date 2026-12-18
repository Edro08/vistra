# Code & Architecture Review — Vistra (Fase 8 / v2.4 · Soporte de Video)

- **Date**: 2026-12-16
- **Active Branch**: `feat/video-support`
- **Autonomous Review Cycle**: `Retry #1`
- **Scope Reviewed**: `docs/specs/architecture.md`, `docs/specs/design.md`, `docs/specs/prd.md`, `agents/context/fases.md`, `git diff main` + new Fase 8 files + `dev` remediation fixes (`[CR-01]`–`[CR-03]`)

## 1. Tech Lead Autonomous Review (`Step 5.1`)
- [x] **Architecture & Boundaries**: `androidx.media3.*` strictly isolated inside `ui/viewer/video/`; pure domain models & `DoublePageSpreadBuilder`; `VistraDatabase` v3 → v4 migration is non-destructive (`CREATE TABLE IF NOT EXISTS video_metadata_cache`).
- [x] **Code Standards**: All `Initial` findings (`[CR-01]`, `[CR-02]`, `[CR-03]`) resolved cleanly; `29/29` JVM unit tests pass; Debug build passes `--offline` and Release R8 APK (`Vistra-release.apk`) builds cleanly.
- [x] **Portability**: Zero hardcoded host paths across `app/src/`, `docs/`, and `agents/`.
- [x] **Manifest & Privacy Invariants**: Merged manifest confirms zero `android.permission.INTERNET`, zero FFmpeg/network Media3 modules, `MANAGE_EXTERNAL_STORAGE` retained, and `ACTION_VIEW` `video/*` present.
- [x] **Spec Sync**: Gate 1 locked decisions (`VideoControlsDock` 5 icons hiding reading-mode switcher, Cascade Option B static card jumping to Pager, Double-Page solo video spread, Settings Video defaults `ON/OFF/OFF`) match `prd.md` and `design.md`.

### Autonomous Review Findings
1. **[CR-01] Race condition pausing incoming video when swiping directly between consecutive videos**
   - **Location**: `app/src/main/java/com/edro08/vistra/ui/viewer/video/VideoPlayerPage.kt`, `app/src/main/java/com/edro08/vistra/ui/viewer/video/VideoPlayerController.kt`
   - **Required Fix**: Check live `controller.state.value.activePath == video.path` (via `pauseIfActive(video.path)`) instead of composition-captured `playbackState.activePath`.
   - **Resolution**: Fixed by `dev` — added `VideoPlayerController.pauseIfActive(filePath)` checking live `_state.value.activePath == filePath`, used in both `LaunchedEffect` and `onDispose`. Verified in `Retry #1`.

2. **[CR-02] Stale `ExplorerScreen` loose video thumbnails after disabling "Mostrar videos" in Settings**
   - **Location**: `app/src/main/java/com/edro08/vistra/ui/explorer/ExplorerViewModel.kt`, `app/src/main/java/com/edro08/vistra/MainActivity.kt`
   - **Required Fix**: Reload `looseMedia` reactively when `showVideos` / `showHiddenFiles` changes in `SettingsRepository` while `ExplorerViewModel` is cached across `Explorer -> Settings -> Back`.
   - **Resolution**: Fixed by `dev` — `ExplorerViewModel` now observes `settingsRepository.observeSettings().map { it.showVideos to it.showHiddenFiles }.distinctUntilChanged().drop(1)` to refresh `looseMedia`, wired from `MainActivity.kt` and covered by `explorerViewModelReloadsLooseMediaWhenShowVideosToggles`. Verified in `Retry #1`.

3. **[CR-03] `FileProvider` missing `external_view/` cache path for sharing staged `content://` `ACTION_VIEW` media** *(Low)*
   - **Location**: `app/src/main/res/xml/file_paths.xml`
   - **Required Fix**: Add `<cache-path name="external_view" path="external_view/" />`.
   - **Resolution**: Fixed by `dev` — added `external_view/` entry to `file_paths.xml`. Verified in `Retry #1`.

---

## 2. Gate 3 — Tech Lead Consultant Iterations (`Step 5.2`, `N` rounds)
> Approved on first presentation with zero additional changes requested (`2026-12-16`).

---

## 3. Consolidation & Final Sign-off
- **Approved at `Gate 3`**: Yes (`2026-12-16`)
- **Consolidated into `architecture.md` & `fases.md`**: Done
- **Verdict**:
`STATUS: PASS`
