# Vistra

Visor local de imágenes y archivos `.cbz` para Android, organizado por carpetas reales con control de archivos ocultos y diseño OLED minimalista.

## Características

- **Carpetas reales sin fricción:** acceso directo al almacenamiento (`MANAGE_EXTERNAL_STORAGE`) para explorar tus carpetas tal como están en el dispositivo, sin depender de índices externos.
- **Control de archivos ocultos:** interruptor en **Ajustes** para incluir u omitir carpetas y archivos ocultos (`.Oculto`, `.nomedia`), manteniendo siempre filtrada la basura del sistema (`.thumbnails/`, `__MACOSX/`, `.DS_Store`, `Thumbs.db`, `.trashed-*`, `.pending-*`).
- **Biblioteca por secciones:** cada carpeta raíz se muestra con su carrusel horizontal, conteo compacto de elementos, búsqueda rápida y ordenamiento natural (`2.jpg` antes que `10.jpg`).
- **Explorador dual:** alterna con un toque entre vista **Carpetas** (subcarpetas, `.cbz` e imágenes sueltas) y vista **Portadas** (todas las colecciones reunidas).
- **Lectura `.cbz` ligera:** lectura página por página mediante acceso aleatorio (`ZipFile`) sin descomprimir el archivo completo, caché en disco acotada y memoria silenciosa de la última página vista.
- **Visor inmersivo OLED (`#000000`):**
  - Modo **Paginado** con zoom focal (`1x–5x` por pellizco o doble toque), paso de página en bordes y lectura opcional derecha-a-izquierda (Manga RTL).
  - Modo **Cascada** vertical con zoom (`1x–4x`).
  - Salto rápido a cualquier página (*Ir a página*), hoja de detalles y compartir vía `FileProvider`.
- **100 % offline:** sin permiso `INTERNET` en `AndroidManifest.xml`.

## Requisitos y stack

- **Android:** 15 o superior (`minSdk = 35`, `targetSdk = 35`)
- **Lenguaje y UI:** Kotlin, Jetpack Compose, Material 3 (tema OLED oscuro + tipografía Geist Pixel / Geist Mono)
- **Imágenes y persistencia:** Coil 3 (`ImageDecoder` nativo + `DiskCache`), SQLite y DataStore Preferences

## Compilación y pruebas

```powershell
# Pruebas unitarias
.\gradlew.bat testDebugUnitTest

# APK Debug
.\gradlew.bat assembleDebug

# APK Release con R8 (genera app/build/outputs/apk/release/Vistra-release.apk)
.\gradlew.bat assembleRelease -x produceReleaseComposeMapping -x mergeReleaseComposeMapping
```
