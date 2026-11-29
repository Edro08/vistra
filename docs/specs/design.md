# Design Specification — Vistra

## 1. Design Artifacts in `docs/mockups/` & `docs/specs/`

- Interactive Mockup Shell (`docs/mockups/`): [`../mockups/index.html`](../mockups/index.html)
- Design Tokens: [`../mockups/tokens.css`](../mockups/tokens.css)
- Shared Vistra Mockup Styles: [`../mockups/vistra-app.css`](../mockups/vistra-app.css)
- Product Requirements: [`prd.md`](prd.md)

### Screen & Platform Inventory

| Screen | File | Viewports | Contextual Sub-States / Actions |
| :--- | :--- | :--- | :--- |
| `01 · Biblioteca (Inicio)` | [`../mockups/screens/01-biblioteca.html`](../mockups/screens/01-biblioteca.html) | Mobile, Tablet | `1. Biblioteca (Carrusel)`, `2. Búsqueda`, `3. Ordenar (Sheet)`, `4. Permiso requerido`, `5. Sin carpetas`, `6. Indexando` |
| `02 · Explorador de carpeta` | [`../mockups/screens/02-explorador.html`](../mockups/screens/02-explorador.html) | Mobile, Tablet | `1. Vista estructurada`, `2. Vista por portadas`, `3. Páginas de CBZ`, `4. Indexando` |
| `03 · Visor inmersivo` | [`../mockups/screens/03-visor.html`](../mockups/screens/03-visor.html) | Mobile, Tablet | `1. Controles visibles`, `2. Inmersivo (sin UI)`, `3. Modo Cascada`, `4. Doble página`, `5. Ir a página (Sheet)`, `6. Detalles (Sheet)`, `7. Compartir (Android)` |
| `04 · Ajustes` | [`../mockups/screens/04-ajustes.html`](../mockups/screens/04-ajustes.html) | Mobile, Tablet | `1. Ajustes`, `2. Caché limpiada`, `3. Añadir carpeta (Sheet)` |

---

## 2. Experience & Interface Breakdown

### 2.1 Visual & Ergonomic Direction (Honor Gallery Reference)

- **OLED-Only Dark Theme**: Pure `#000000` canvas across all screens (`data-theme-locked="dark"`), eliminating visual chrome and maximizing contrast for photography, illustrations, and manga/comic pages.
- **No Persistent Bottom Navigation Bar**: The app opens directly into **Biblioteca (Inicio)** (`REQ-01`), keeping vertical space unobstructed.
- **Estilo 4 · Técnico Geist Controls**: Top-bar action buttons (`6dp` radius), floating search button (`8dp` radius), and viewer controls use `#0D0D0F` translucent dark surfaces with crisp `rgba(255, 255, 255, 0.25)` `1dp` borders and monochrome SVG icons (including `Tune` 2-slider icon for Ajustes).
- **Spanish-Only v1 Copy**: All labels, rationales, empty states, sort options, metadata rows, and settings are written in natural Spanish.
- **Strictly Read-Only & Offline**: Zero delete, rename, move, or AI-edit actions anywhere in the UI (`AC-07`).

### 2.2 Color, Typography, Spacing & Radius Tokens

Tokens are defined in [`../mockups/tokens.css`](../mockups/tokens.css):

| Category | Token / Value | Usage |
| :--- | :--- | :--- |
| **Canvas** | `--bg-canvas: #000000` | Root background for Biblioteca, Explorador, Visor, and Ajustes |
| **Elevated Surfaces** | `--bg-surface: #0b0b0e`, `--bg-surface-muted: #141418`, `--bg-elevated: #1c1c22` | Settings cards, bottom sheets, search pill |
| **Translucent Glass** | `--vistra-glass: rgba(28, 28, 32, 0.78)`, `--vistra-glass-strong: rgba(22, 22, 26, 0.92)` | Circular icon buttons, floating pill bars, search FAB |
| **Text Hierarchy** | `--text-primary: #f5f5f7`, `--text-secondary: #b8b8c2`, `--text-muted: #7c7c88` | Titles, metadata values, item counts & paths |
| **Accent** | `--accent-primary: #3b82f6`, `--accent-soft: rgba(59, 130, 246, 0.18)` | Active mode pills, primary CTAs, resume page indicator |
| **Album Radius** | `--vistra-album-radius: 12px` | 1:1 album/folder/CBZ cover cards |
| **Dense Grid Gap** | `2px` (`0px` corner radius) | Inside-folder & inside-CBZ edge-to-edge 3-column thumbnail grid |
| **Typography Scale** | `--font-display` (**Geist Pixel Square**), `--font-mono` (**Geist Mono**) | Screen/topbar `headlineSmall` titles (`20px Bold` Geist Pixel Square); body, subtitles, counts, badges, buttons, and clean user-facing paths (`Download › Vistra`) in Geist Mono |

### 2.3 Core Components

1. **Top Bar (`.vistra-topbar`)**:
   - Left: Optional back button (`36×36px`, `6dp` radius) + single-line truncated title (`20px Bold`, Geist Pixel Square).
   - Right: **Estilo 4** action buttons (`6dp` radius, `#0D0D0F`, `rgba(255,255,255,0.25)` border) — in **Biblioteca**, sort pill (`⇅`) + `Tune` Settings icon; in **Explorador**, a compact mode-toggle icon (`Carpetas` folder icon ↔ `Portadas` grid icon) next to `⇅` sort and `Tune` settings, reclaiming full vertical space for content.
2. **Library Sections, Recientes & Pinned Favorites (`.continue-strip`, `.library-section`, `.library-carousel`)**:
   - **Recientes (v2)**: Compact horizontal strip at the top of Biblioteca showing recent `.cbz` archives with cover, thin accent progress bar, `Pág. N / Total` subtitle, a compact `Limpiar` action in the section header to clear the entire strip, and a small `×` dismiss button on the top-right corner of each card to remove a single entry.
   - **Favoritos fijados (v2)**: Pinned root folders (`★ Fijada` badge) appear first in Biblioteca.
   - Each configured root folder renders as a vertical section:
     - **Section Header**: Root folder name (Geist Pixel Square) + unified count (`N elementos`) on the left, and a compact `Ver más ›` action on the right (tapping `Ver más ›` or the title opens that root in **Explorador**).
     - **Horizontal Carousel**: Smooth horizontal scrollable row (~2.6 cards visible across the viewport) of child subfolders / `.cbz` archives (or direct image thumbnails if the root only has loose images). Tapping a card opens that collection or `.cbz` directly.
   - **Detailed Indexing Progress (v2)**: Centered loading state (`6. Indexando`) shows live folder & file progress (e.g., `Indexando .Extras · 24,300 archivos`).
3. **Album / Folder Card (`.album-card`)**:
   - 3-column grid (`gap: 14px 10px`) in Explorador, or `36%`-width card inside Library carousels.
   - `1:1` rounded-square cover (`12px` radius) with optional top-left origin tag (`Oculta`, `.nomedia`) or top-right `CBZ` badge.
   - Single-line folder/archive name (`13px`) and unified item count (`N elementos` / `1 elemento`, `11px`) below.
4. **Dense Edge-to-Edge Thumbnail Grid (`.dense-photo-grid`)**:
   - 3-column grid (`gap: 2px`, full bleed width, `0px` corner radius).
   - Displays loose images or `.cbz` pages in natural numeric order (`1.jpg`, `2.jpg`, ..., `10.jpg`).
   - Inside a `.cbz` archive, the last-viewed page shows a subtle accent outline so the user can see their resume point (`AC-08`).
5. **Floating Search Button (`.fab-search`) & Search Pill (`.search-pill`)**:
   - `48×48px` translucent button (`8dp` radius, `#0D0D0F`, `rgba(255,255,255,0.25)` border) pinned at bottom-right (`bottom: 20px; right: 16px`) of Biblioteca with a monochrome white SVG magnifying-glass icon (`#FFFFFF`).
   - Expands into a top translucent search pill (`.search-pill`, `8dp` radius, `#0D0D0F`, `rgba(255,255,255,0.25)` border) filtering albums/folders/CBZ archives by name.
6. **Immersive Viewer Controls (`.viewer-overlay-top`, `.viewer-overlay-bottom`) & Zoom**:
   - Single tap on the canvas toggles visibility between **Controles visibles** and **Inmersivo (sin UI)**.
   - Top bar: clean `←` button (`6dp` radius) + full-width stretched title/counter pill (`6dp` radius, `#0D0D0F`, `rgba(255,255,255,0.25)` border) extending to the right edge beside `←`. Tapping the title/counter pill opens the **"Ir a página"** slider bottom sheet (v2).
   - Bottom floating bar: compact centered pill (`8dp` radius, `#0D0D0F`, `rgba(255,255,255,0.25)` border) of monochrome SVG icons (`[ Paginado / Doble página / Cascada · Manga RTL (⇄) · Detalles (ⓘ) · Compartir ]`), preserving current page index when toggling modes.
   - **Vistra v2 Reading Modes**:
     - **Doble página**: Two side-by-side pages on `#000000` (respecting RTL order when `⇄` is active).
     - **Manga RTL (`⇄`)**: Available in **Paginado** and **Doble página** to invert horizontal page direction.
   - **Zoom & Gestures**:
     - **Paginado**: focal double-tap & pinch zoom (`1x..5x`) with smart edge page-turn when panned to horizontal bounds.
     - **Cascada**: focal double-tap & pinch zoom (`1x..4x`) across the continuous vertical scroll strip.
7. **Bottom Sheets (`.vistra-sheet`) & Pull-to-Refresh**:
   - Rounded top (`22px`), dark elevated surface (`#141419`) with drag handle.
   - **Sort Sheet (`⇅`)**: strictly for sort order (`Nombre (orden natural)`, `Fecha de modificación`, `Cantidad de elementos`); manual re-indexing uses **Pull-to-refresh** (deslizar hacia abajo) in Biblioteca and Explorador, or the `Reindexar` action in Ajustes.
   - **Details / Share / Picker**: Image/CBZ Details (name, clean user-facing path such as `Download › Vistra › .Extras › Cap_012.cbz`, resolution, size, format, page count—no `ComicInfo.xml`), Native Android Share preview, and Root Folder Picker.
8. **Adaptive Icon (`mipmap-anydpi-v26/ic_launcher.xml`)**:
   - Pure `#000000` background layer paired with the sculpted ribbon-folded **V** foreground alone in a lavender-purple gradient (no outer frame corners).

### 2.4 Navigation Flows

```mermaid
flowchart TD
    Launch["Inicio de Vistra"] --> PermCheck{"Permiso MANAGE_EXTERNAL_STORAGE?"}
    PermCheck -- "No" --> PermView["01 · Permiso requerido"]
    PermView --> SysSettings["Ajustes del sistema Android"]
    SysSettings --> RootCheck
    PermCheck -- "Sí" --> RootCheck{"Carpetas raíz configuradas?"}
    RootCheck -- "No" --> EmptyView["01 · Sin carpetas"]
    EmptyView --> Settings["04 · Ajustes / Añadir carpeta"]
    RootCheck -- "Sí" --> Library["01 · Biblioteca (3 col)"]

    Library --> Search["01 · Búsqueda"]
    Library --> SortSheet["01 · Ordenar (Sheet)"]
    Library --> Settings
    Library -- "Carpeta / .Extras" --> Explorer["02 · Explorador (Estructurada)"]
    Library -- "Archivo .cbz" --> Viewer["03 · Visor inmersivo (Reanuda última pág.)"]

    Explorer <-- "Toggle modo (recordado por raíz)" --> ExplorerCovers["02 · Explorador (Por portadas)"]
    Explorer -- "Abrir .cbz" --> CbzGrid["02 · Páginas de CBZ"]
    Explorer -- "Tocar imagen" --> Viewer
    CbzGrid -- "Tocar página" --> Viewer

    Viewer <-- "Toque simple" --> ViewerPure["03 · Inmersivo (sin UI)"]
    Viewer <-- "Toggle Paginado / Cascada" --> ViewerCascade["03 · Modo Cascada"]
    Viewer --> Details["03 · Detalles (Sheet)"]
    Viewer --> Share["03 · Compartir (Android)"]
```

### 2.5 Screen States & PRD Alignment

- **Biblioteca (`01-biblioteca.html`)**: Covers `REQ-01` (permission rationale, empty state, cached index, centered `"Indexando carpetas..."` loading state, pull-to-refresh), `REQ-02` (visible `.Extras/` and `.nomedia` badges), `REQ-03` (carousel sections, strict sort sheet, Estilo 4 floating search).
- **Explorador (`02-explorador.html`)**: Covers `REQ-03` & `REQ-04` (instant toggle between Structured view and Flattened-by-covers view, dense 3-column edge-to-edge thumbnails, natural numeric order `1.jpg`..`10.jpg`, `.cbz` page grid with silent resume marker).
- **Visor (`03-visor.html`)**: Covers `REQ-05` & `REQ-06` (OLED `#000000` canvas, tap-to-toggle floating pills, Pager vs. Vertical Cascade preserving index, Details sheet without `ComicInfo.xml`, native Android Share, zero edit/delete actions).
- **Ajustes (`04-ajustes.html`)**: Covers `REQ-01` & `REQ-06` plus v2 controls (root folder management including `.Extras/` and `.nomedia`, default exploration & viewer modes, **Archivos ocultos** toggle `Incluir carpetas y archivos .Oculto`, **Privacidad / Bloqueo biométrico** toggle `Pedir huella al abrir o mostrar ocultos`, bounded thumbnail cache status & manual clear, manual reindex, and app version).

---

## 3. User Review & Decisions (`Gate 1`)

- **Date**: 2026-11-29
- **Approved by User**: Pending
- **Agreed Adjustments**:
  - *(Awaiting Gate 1 review)*
