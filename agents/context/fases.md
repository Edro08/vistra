# Fases de desarrollo de Vistra

## 🟢 Fases completadas
- **Fase 0 — Inicialización**:
  - [x] Configuración de `AGENTS.md` y estructura `agents/`.
- **Fase 1 — Definición de Producto, Diseño y Arquitectura (v1)**:
  - **1.1 Product (PRD)**:
    - [x] Definir alcance y criterios de aceptación en `docs/specs/prd.md`.
  - **1.2 Design & Mockups**:
    - [x] Diseñar pantallas y mockups interactivos en `docs/specs/design.md` y `docs/mockups/`.
  - **1.3 Architecture & Planning**:
    - [x] Definir arquitectura técnica y desglose de implementación en `docs/specs/architecture.md`.
- **Fase 2 — Implementación MVP (v1)**:
  - **2.1 Scaffold Android/Gradle, Tema OLED y Permisos**:
    - [x] Proyecto Gradle (`agp 9.5.3`, `kotlin 2.4.21`, `composeBom 2026.11.01`, `minSdk = 35`, `targetSdk = 35`, `compileSdk = 37.2`).
    - [x] `AndroidManifest.xml` con `MANAGE_EXTERNAL_STORAGE`, `FileProvider` y **sin** `android.permission.INTERNET`.
    - [x] `VistraTheme` OLED `#000000` y tokens en `ui/theme/`, `strings.xml` en español y `AppContainer` DI.
  - **2.2 Motor de Archivos, `.cbz`, Orden Natural e Índice Local**:
    - [x] `domain/model`, `NaturalSortComparator` y `JunkFilter` (inclusión de `.Extras/` y `.nomedia`; exclusión de basura OS).
    - [x] `ZipFileCbzReader` (acceso aleatorio `ZipFile`, indexado perezoso, caché LRU de entradas, streaming por página y staging para compartir).
    - [x] Escáner incremental con `java.io.File`, persistencia SQLite (`VistraDatabase` con `SQLiteOpenHelper` + DAOs reactivos para `root_folders`, `media_collections`, `cbz_progress`) y `SettingsDataStore`.
    - [x] Coil 3 configurado con `CbzPageFetcher`, `AnimatedImageDecoder` (`.avif`/`.gif`/`.webp`) y caché en disco acotada (`min(cap, 10% espacio libre)`).
  - **2.3 UI de Biblioteca y Explorador**:
    - [x] Componentes compartidos (`VistraTopBar`, `SegmentedModePill`, `AlbumCard`, `DensePhotoGrid`, `FloatingSearchFab`, `SearchPill`, `SortOrderSheet`).
    - [x] `LibraryScreen` (permiso requerido, estado vacío, cuadrícula 3 columnas, búsqueda y ordenamiento).
    - [x] `ExplorerScreen` (cambio instantáneo `[ Carpetas | Portadas ]` recordado por raíz, cuadrícula densa 3 columnas y páginas de `.cbz` con marcador de reanudación).
  - **2.4 Visor Inmersivo, Compartir y Ajustes**:
    - [x] `ViewerScreen` (`#000000` inmersivo, toque simple para controles flotantes, `HorizontalPager` con pinch/double-tap zoom, `LazyColumn` Cascada preservando índice, precarga adyacente y memoria silenciosa de página en `.cbz`).
    - [x] Hoja de Detalles (sin `ComicInfo.xml`) y Compartir nativo vía `FileProvider`.
    - [x] `SettingsScreen` (selector de carpetas raíz directo sobre `File` incluyendo `.Extras/`, modos por defecto, estado y limpieza de caché, reindexación manual y `Acerca de`).
  - **2.5 Pruebas Unitarias y Verificación**:
    - [x] Pruebas JVM (`NaturalSortComparatorTest`, `JunkFilterTest`, `ZipFileCbzReaderTest`, `IncrementalScannerTest`, `ViewModelTests`): 14/14 pasando.
    - [x] `./gradlew testDebugUnitTest assembleDebug --no-daemon --offline` exitoso y `audit-paths.ps1` con código de salida `0`.

- **Fase 3 — Revisión, QA y Auditoría**:
  - [x] Revisión técnica (`code-review.md`: `STATUS: PASS`), QA en emulador (`qa-report.md`: `STATUS: PASS` en `Retry #1` tras corregir `[DEF-01]`, 15/15 unit tests) y Auditoría de Seguridad (`security-report.md`: `STATUS: PASS`).
- **Fase 4 — Pulido Visual, Carruseles y Release R8**:
  - [x] Biblioteca reorganizada en secciones con carrusel horizontal (`Ver más ›`), alineación de cuadrículas y eliminación de `.statusBarsPadding()` duplicado.
  - [x] Integración de `GeistPixel-Square` + `GeistMono`, rutas limpias (`formatDisplayPath`), controles **Estilo 4 (`6dp`/`8dp`)**, ícono `Tune`, barra compacta en Visor y Adaptive Icon en `mipmap-anydpi-v26`.
  - [x] Configuración de R8 (`isMinifyEnabled = true`, `isShrinkResources = true`, `proguard-rules.pro`) y generación de `app-release.apk`.

- **Fase 5 — Lectura Avanzada (v2.1)**:
  - [x] Franja **"Recientes"** en Biblioteca con botón `Limpiar` y descarte individual `×` (usando `cbz_progress`).
  - [x] Preferencias de visor recordadas por obra (`Paginado` / `Cascada` / `Doble página` / `Manga RTL`) y modo **doble página** con zoom y RTL.
- **Fase 6 — Rendimiento y Escala 75k+ (v2.2)**:
  - [x] Caché de miniaturas en disco (`LooseThumbnailFetcher`) para fotos sueltas pesadas.
  - [x] Progreso detallado de indexación (`ScanProgress`: carpeta activa y conteo de archivos en curso).
- **Fase 7 — Comodidad y Privacidad (v2.3)**:
  - [x] Fijar favoritos arriba en Biblioteca.
  - [x] Bloqueo biométrico opcional (acceso a la app con `BiometricPrompt` nativo).
  - [x] Apertura directa desde gestores externos (`ACTION_VIEW` para imágenes y `.cbz`).

## ⚪ Fases planificadas (v2)
