# Vistra

Visor local de imágenes y archivos `.cbz` para Android, diseñado para explorar carpetas reales con control de archivos ocultos, lectura fluida y estética OLED minimalista.

---

### 🖼️ Exploración y biblioteca

* **Biblioteca por secciones**: Cada carpeta raíz se muestra con su carrusel horizontal, conteo compacto de elementos y acceso directo completo.
* **Vista dual por carpeta**: Alternancia inmediata entre vista **Carpetas** (subcarpetas, `.cbz` e imágenes sueltas) y vista **Portadas** (todas las colecciones reunidas).
* **Búsqueda y ordenamiento**: Filtrado rápido por nombre y ordenamiento natural numérico (`2.jpg` antes que `10.jpg`) o por fecha.
* **Actualización ágil**: Desliza hacia abajo (*pull-to-refresh*) en Biblioteca o Explorador para refrescar cambios sin bloqueos.

### 📖 Visor y lectura

* **Modo Paginado**: Deslizamiento horizontal con zoom focal (`1x–5x`) mediante pellizco o doble toque, paso de página en bordes y dirección opcional de derecha a izquierda (Manga RTL).
* **Modo Cascada**: Desplazamiento vertical continuo con soporte para zoom (`1x–4x`).
* **Salto rápido y detalles**: Acceso directo a cualquier página desde la barra superior, hoja de detalles del archivo y opción para compartir.
* **Lectura `.cbz` directa**: Apertura página por página sin descomprimir archivos completos, con caché en disco para portadas y memoria silenciosa de la última página vista.

### 📁 Archivos y privacidad

* **Acceso directo**: Lectura sobre rutas reales del almacenamiento mediante `MANAGE_EXTERNAL_STORAGE`.
* **Control de archivos ocultos**: Interruptor en Ajustes para incluir u omitir carpetas y archivos ocultos (`.Oculto` y `.nomedia`), filtrando siempre basura del sistema (`.thumbnails/`, `__MACOSX/`, `.DS_Store`, `Thumbs.db`, `.trashed-*`, `.pending-*`).
* **100 % offline**: Sin conexión a internet ni telemetría; funcionamiento de solo lectura sobre tus archivos.

---

### ⚙️ Entorno

* **Sistema**: Android 15 (API 35) o superior.
* **Formatos**: Imágenes (`.jpg`, `.jpeg`, `.png`, `.webp`, `.gif`, `.avif`) y archivos `.cbz`.
* **Interfaz**: Jetpack Compose con tema oscuro Pure OLED (`#000000`) y tipografía Geist Pixel / Geist Mono.
