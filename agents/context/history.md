# Historial de Vistra

> Entradas ordenadas cronológicamente de más reciente a más antigua (orden cronológico descendente).

## 2026-12-15 — Fase 8: Soporte de Video ("Semi Reproductor" con Media3 ExoPlayer · v2.4)
- **Detalle de cambios ([`prd.md`](../../docs/specs/prd.md), [`design.md`](../../docs/specs/design.md), [`architecture.md`](../../docs/specs/architecture.md), [`VideoPlayerController.kt`](../../app/src/main/java/com/edro08/vistra/ui/viewer/video/VideoPlayerController.kt), [`VideoPlayerPage.kt`](../../app/src/main/java/com/edro08/vistra/ui/viewer/video/VideoPlayerPage.kt), [`VideoControlsDock.kt`](../../app/src/main/java/com/edro08/vistra/ui/viewer/video/VideoControlsDock.kt), [`VideoThumbnailFetcher.kt`](../../app/src/main/java/com/edro08/vistra/data/image/VideoThumbnailFetcher.kt), [`VistraDatabase.kt`](../../app/src/main/java/com/edro08/vistra/data/db/VistraDatabase.kt), [`ViewerScreen.kt`](../../app/src/main/java/com/edro08/vistra/ui/viewer/ViewerScreen.kt), [`SettingsScreen.kt`](../../app/src/main/java/com/edro08/vistra/ui/settings/SettingsScreen.kt))**:
  - **Motor de video aislado (`Media3 1.11.1`)**: Integrados `androidx.media3:media3-exoplayer` y `media3-ui-compose` (`PlayerSurface` con `SURFACE_TYPE_TEXTURE_VIEW`) confinados exclusivamente en `ui/viewer/video/`, usando codecs nativos de Android 15 sin FFmpeg, sin módulos de red y sin permiso `INTERNET`.
  - **Indexación, filtros y SQLite `v3 -> v4`**: Soporte de `.mp4`, `.webm`, `.mov`, `.mkv` en carpetas reales (incluyendo `.Extras/` y `.nomedia`; `.cbz` estrictamente solo imágenes), tabla `video_metadata_cache`, caché de miniaturas y duración (`VideoThumbnailFetcher` + `VideoDurationCache`) y badges Geist OLED (`▶ 0:14`) en Biblioteca y Explorador.
  - **Visor unificado, Ajustes y `ACTION_VIEW`**: Reproducción fluida en Paginado (dock OLED de 5 iconos ocultando selector de modo en videos, scrubber, mute, bucle, doble toque `±10s`, respaldo de error en español, pausa segura `pauseIfActive` y liberación por ciclo de vida), Cascada Opción B (tarjeta estática con `▶` que salta a Paginado), Doble página en solitario, Hoja de Detalles con duración, Compartir `video/*` vía `FileProvider` (incluyendo `external_view/`), sección **Video** en Ajustes (`Mostrar videos = ON`, `Bucle = OFF`, `Silenciado = OFF`) con recarga reactiva en `ExplorerViewModel`, y soporte `ACTION_VIEW` para `video/*`.
- **Verificación**:
  - `.\gradlew.bat :app:testDebugUnitTest --rerun --no-daemon --offline` (`29/29` pruebas JVM pasando).
  - `.\gradlew.bat assembleDebug --no-daemon --offline` y `Vistra-release.apk` (`4.08 MB`, R8, sin `INTERNET` ni binarios FFmpeg).
  - Revisión técnica ([`code-review.md`](code-review.md): `STATUS: PASS` en `Retry #1` tras `[CR-01]`–`[CR-03]`) y QA independiente ([`qa-report.md`](qa-report.md): `STATUS: PASS`).
  - `audit-paths.ps1` ejecutado con salida `0`.

## 2026-11-28 — Fase 4: Biblioteca en carruseles, identidad Geist, Adaptive Icon y Release R8
- **Detalle de cambios ([`LibraryScreen.kt`](../../app/src/main/java/com/edro08/vistra/ui/library/LibraryScreen.kt), [`ExplorerScreen.kt`](../../app/src/main/java/com/edro08/vistra/ui/explorer/ExplorerScreen.kt), [`ViewerScreen.kt`](../../app/src/main/java/com/edro08/vistra/ui/viewer/ViewerScreen.kt), [`SettingsScreen.kt`](../../app/src/main/java/com/edro08/vistra/ui/settings/SettingsScreen.kt), [`Type.kt`](../../app/src/main/java/com/edro08/vistra/ui/theme/Type.kt), [`app/build.gradle.kts`](../../app/build.gradle.kts))**:
  - **Biblioteca en carruseles:** Cada carpeta raíz se presenta como sección vertical (`Nombre · N elementos` + `Ver más ›`) con carrusel horizontal (`LazyRow`) de sus subcarpetas, `.cbz` o miniaturas directas.
  - **UI y layout:** Eliminado `.statusBarsPadding()` duplicado en `Scaffold`; igualado el ancho de tarjetas entre *Carpetas* y *Portadas* en `ExplorerScreen`; alternancia *Carpetas ↔ Portadas* movida a la barra superior; barra inferior del Visor compactada a solo íconos (`Modo · Detalles · Compartir`) y barra superior de título extendida al borde derecho; `SettingsScreen` reorganizado en filas horizontales equilibradas.
  - **Identidad Geist y Adaptive Icon:** Integradas `GeistPixel-Square` (títulos) y `GeistMono` (cuerpo, conteos, botones), rutas limpias (`formatDisplayPath`: `Download › Vistra`), botones **Estilo 4 Técnico Geist** (`6dp`/`8dp`, `#0D0D0F`, borde `0.25f`), ícono `Tune` para Ajustes y nuevo Adaptive Icon (`mipmap-anydpi-v26/ic_launcher.xml` con **V** escultural y esquinas de visor sobre `#000000`).
  - **Build Release con R8:** Habilitados `isMinifyEnabled = true`, `isShrinkResources = true` y `proguard-rules.pro` (`app-release.apk` generada).
  - **Limpieza:** Eliminado el borrador obsoleto `mirilla_propuesta_de_producto_v2.md` fuera del repo.
- **Verificación**:
  - `.\gradlew.bat testDebugUnitTest --offline --no-daemon` (`15/15` pruebas JVM pasando).
  - `.\gradlew.bat assembleRelease -x produceReleaseComposeMapping -x mergeReleaseComposeMapping --offline --no-daemon` (`BUILD SUCCESSFUL`, `app-release.apk` ~3.0 MB).
  - `audit-paths.ps1` ejecutado con salida `0`.

## 2026-11-28 — Fases 1–3: Especificación, MVP v1 (`com.edro08.vistra`), QA y Seguridad
- **Detalle de cambios ([`prd.md`](../../docs/specs/prd.md), [`design.md`](../../docs/specs/design.md), [`architecture.md`](../../docs/specs/architecture.md))**:
  - Definición completa de producto, diseño OLED `#000000` tipo Honor con mockups interactivos en `docs/mockups/`, y arquitectura Kotlin/Jetpack Compose (`minSdk = 35`, `MANAGE_EXTERNAL_STORAGE`, sin permiso `INTERNET`).
  - Implementación del motor de archivos (`NaturalSortComparator`, `JunkFilter`, `IncrementalScanner`), lector aleatorio `.cbz` (`ZipFileCbzReader`), persistencia SQLite (`VistraDatabase`) + `SettingsDataStore`, Coil 3 con `CbzPageFetcher` y pantallas (`LibraryScreen`, `ExplorerScreen`, `ViewerScreen`, `SettingsScreen`).
  - Corrección de `[DEF-01]` en `ViewerViewModel` / `ViewerScreen` para apertura segura con `initialIndex > 0` y reanudación silenciosa de `.cbz`.
- **Verificación**:
  - `.\gradlew.bat testDebugUnitTest --offline --no-daemon` (`15/15` pruebas JVM pasando) e `installDebug` verificado en `Pixel_9_Pro(AVD) - 15` (`emulator-5554`).
  - Revisión técnica, QA (`Retry #1`) y auditoría de seguridad completadas con `STATUS: PASS` (0 Critical/High).
  - `audit-paths.ps1` ejecutado con salida `0`.

## 2026-11-28 — Fase 0: Inicialización de contexto
- **Detalle de cambios ([`AGENTS.md`](../../AGENTS.md))**:
  - Inicialización de repositorio Git en rama `feat/vistra-v1` y estructura base de contexto en `AGENTS.md` y `agents/context/`.
- **Verificación**:
  - Estructura validada sin rutas absolutas de host.
