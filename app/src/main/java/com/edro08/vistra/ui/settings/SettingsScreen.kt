package com.edro08.vistra.ui.settings

import android.os.Environment
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edro08.vistra.R
import com.edro08.vistra.domain.model.ExplorationMode
import com.edro08.vistra.domain.model.PixelGradientTheme
import com.edro08.vistra.domain.model.ViewerMode
import com.edro08.vistra.domain.sort.JunkFilter
import com.edro08.vistra.domain.sort.NaturalSortComparator
import com.edro08.vistra.ui.components.SegmentedModePill
import com.edro08.vistra.ui.components.VistraTopBar
import com.edro08.vistra.ui.components.formatDisplayPath
import com.edro08.vistra.ui.theme.LocalVistraGradient
import com.edro08.vistra.ui.theme.VistraColors
import com.edro08.vistra.ui.theme.VistraDimens
import com.edro08.vistra.ui.theme.toSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showFolderPicker by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = VistraColors.CanvasBlack,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            VistraTopBar(
                title = stringResource(R.string.settings_title),
                onBack = onBack,
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Root folders card
                SettingsSectionCard(title = "Carpetas raíz de la biblioteca") {
                    if (state.rootFolders.isEmpty()) {
                        Text(
                            text = "No hay carpetas raíz configuradas todavía.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VistraColors.TextMuted,
                        )
                    } else {
                        state.rootFolders.forEachIndexed { idx, root ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    color = VistraColors.BorderSubtle,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = VistraColors.AccentPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = root.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = formatDisplayPath(root.path),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VistraColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { viewModel.removeRootFolder(root.path) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Quitar de la biblioteca",
                                        tint = VistraColors.TextSecondary,
                                    )
                                }
                            }
                        }
                    }

                    if (state.isScanning) {
                        Spacer(modifier = Modifier.height(10.dp))
                        androidx.compose.material3.LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                            color = VistraColors.AccentPrimary,
                            trackColor = VistraColors.SurfaceMuted,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val folder = state.scanProgress.currentFolderName
                        val count = state.scanProgress.scannedItems
                        val label = when {
                            folder.isNotBlank() && count > 0 ->
                                "Indexando $folder · ${com.edro08.vistra.ui.components.formatElementCount(count)}"
                            folder.isNotBlank() ->
                                "Indexando $folder..."
                            else ->
                                "Indexando carpetas en segundo plano..."
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = VistraColors.TextSecondary,
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { showFolderPicker = true },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VistraColors.AccentPrimary,
                                contentColor = VistraColors.TextOnAccent,
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Añadir carpeta")
                        }
                        OutlinedButton(
                            onClick = viewModel::reindexAll,
                            enabled = !state.isScanning && state.rootFolders.isNotEmpty(),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, VistraColors.GlassBorder),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = VistraColors.TextPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reindexar", color = VistraColors.TextPrimary)
                        }
                    }
                }

                // Default modes card
                SettingsSectionCard(title = "Modos por defecto") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Exploración",
                                style = MaterialTheme.typography.bodyLarge,
                                color = VistraColors.TextPrimary,
                            )
                            Text(
                                text = "Vista inicial de carpetas",
                                style = MaterialTheme.typography.bodySmall,
                                color = VistraColors.TextMuted,
                            )
                        }
                        SegmentedModePill(
                            options = listOf(
                                ExplorationMode.STRUCTURED to stringResource(R.string.mode_folders),
                                ExplorationMode.FLATTENED_COVERS to stringResource(R.string.mode_covers),
                            ),
                            selected = state.settings.defaultExplorationMode,
                            onSelect = viewModel::setDefaultExplorationMode,
                        )
                    }

                    androidx.compose.material3.HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = VistraColors.GlassBorder.copy(alpha = 0.5f),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Modo del visor",
                                style = MaterialTheme.typography.bodyLarge,
                                color = VistraColors.TextPrimary,
                            )
                            Text(
                                text = "Para imágenes y .cbz",
                                style = MaterialTheme.typography.bodySmall,
                                color = VistraColors.TextMuted,
                            )
                        }
                        SegmentedModePill(
                            options = listOf(
                                ViewerMode.PAGER to stringResource(R.string.viewer_mode_pager),
                                ViewerMode.CASCADE to stringResource(R.string.viewer_mode_cascade),
                            ),
                            selected = state.settings.defaultViewerMode,
                            onSelect = viewModel::setDefaultViewerMode,
                        )
                    }

                    androidx.compose.material3.HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = VistraColors.GlassBorder.copy(alpha = 0.5f),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Archivos ocultos",
                                style = MaterialTheme.typography.bodyLarge,
                                color = VistraColors.TextPrimary,
                            )
                            Text(
                                text = "Incluir carpetas y archivos .Oculto",
                                style = MaterialTheme.typography.bodySmall,
                                color = VistraColors.TextMuted,
                            )
                        }
                        Switch(
                            checked = state.settings.showHiddenFiles,
                            onCheckedChange = viewModel::setShowHiddenFiles,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VistraColors.TextOnAccent,
                                checkedTrackColor = VistraColors.AccentPrimary,
                                uncheckedThumbColor = VistraColors.TextSecondary,
                                uncheckedTrackColor = VistraColors.SurfaceMuted,
                                uncheckedBorderColor = VistraColors.GlassBorder,
                            ),
                        )
                    }
                }

                // Video section card (Fase 8 / v2.4)
                SettingsSectionCard(title = "Video") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Mostrar videos",
                                style = MaterialTheme.typography.bodyLarge,
                                color = VistraColors.TextPrimary,
                            )
                            Text(
                                text = "Incluir .mp4, .webm, .mov y .mkv en la galería",
                                style = MaterialTheme.typography.bodySmall,
                                color = VistraColors.TextMuted,
                            )
                        }
                        Switch(
                            checked = state.settings.showVideos,
                            onCheckedChange = viewModel::setShowVideos,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VistraColors.TextOnAccent,
                                checkedTrackColor = VistraColors.AccentPrimary,
                                uncheckedThumbColor = VistraColors.TextSecondary,
                                uncheckedTrackColor = VistraColors.SurfaceMuted,
                                uncheckedBorderColor = VistraColors.GlassBorder,
                            ),
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = VistraColors.GlassBorder.copy(alpha = 0.5f),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Reproducir en bucle por defecto",
                                style = MaterialTheme.typography.bodyLarge,
                                color = VistraColors.TextPrimary,
                            )
                            Text(
                                text = "Repetir clips automáticamente al finalizar",
                                style = MaterialTheme.typography.bodySmall,
                                color = VistraColors.TextMuted,
                            )
                        }
                        Switch(
                            checked = state.settings.videoLoopDefault,
                            onCheckedChange = viewModel::setVideoLoopDefault,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VistraColors.TextOnAccent,
                                checkedTrackColor = VistraColors.AccentPrimary,
                                uncheckedThumbColor = VistraColors.TextSecondary,
                                uncheckedTrackColor = VistraColors.SurfaceMuted,
                                uncheckedBorderColor = VistraColors.GlassBorder,
                            ),
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = VistraColors.GlassBorder.copy(alpha = 0.5f),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Iniciar silenciado",
                                style = MaterialTheme.typography.bodyLarge,
                                color = VistraColors.TextPrimary,
                            )
                            Text(
                                text = "Comenzar la reproducción sin sonido",
                                style = MaterialTheme.typography.bodySmall,
                                color = VistraColors.TextMuted,
                            )
                        }
                        Switch(
                            checked = state.settings.videoMuteDefault,
                            onCheckedChange = viewModel::setVideoMuteDefault,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VistraColors.TextOnAccent,
                                checkedTrackColor = VistraColors.AccentPrimary,
                                uncheckedThumbColor = VistraColors.TextSecondary,
                                uncheckedTrackColor = VistraColors.SurfaceMuted,
                                uncheckedBorderColor = VistraColors.GlassBorder,
                            ),
                        )
                    }
                }

                // Thumbnail cache card
                SettingsSectionCard(title = "Caché de miniaturas") {
                    val mbUsed = state.cacheUsageBytes / (1024.0 * 1024.0)
                    val mbCap = state.settings.cacheCapBytes / (1024L * 1024L)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = String.format("En uso: %.1f MB", mbUsed),
                                style = MaterialTheme.typography.bodyLarge,
                                color = VistraColors.TextPrimary,
                            )
                            Text(
                                text = "Límite: $mbCap MB",
                                style = MaterialTheme.typography.bodySmall,
                                color = VistraColors.TextMuted,
                            )
                        }
                        OutlinedButton(
                            onClick = viewModel::clearCache,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, VistraColors.GlassBorder),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = VistraColors.TextPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Limpiar", color = VistraColors.TextPrimary)
                        }
                    }

                    if (state.cacheClearedBanner) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Caché limpiada",
                            style = MaterialTheme.typography.bodySmall,
                            color = VistraColors.StatusSuccess,
                        )
                    }

                    androidx.compose.material3.HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = VistraColors.GlassBorder.copy(alpha = 0.5f),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Tope",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VistraColors.TextSecondary,
                        )
                        val caps = listOf(
                            256L * 1024L * 1024L to "256 MB",
                            512L * 1024L * 1024L to "512 MB",
                            1024L * 1024L * 1024L to "1 GB",
                        )
                        SegmentedModePill(
                            options = caps,
                            selected = state.settings.cacheCapBytes,
                            onSelect = viewModel::setCacheCapBytes,
                        )
                    }
                }

                // Pixel Gradient Theme card
                SettingsSectionCard(title = "Gradiente Pixel") {
                    Text(
                        text = "Colores calibrados para fondo OLED #000000",
                        style = MaterialTheme.typography.bodySmall,
                        color = VistraColors.TextMuted,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val presets = PixelGradientTheme.entries
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.chunked(2).forEach { rowPresets ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowPresets.forEach { preset ->
                                    val spec = preset.toSpec()
                                    val isSelected = state.settings.gradientTheme == preset
                                    val shape = RoundedCornerShape(VistraDimens.PixelCornerRadius)
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(shape)
                                            .background(VistraColors.SurfaceMuted)
                                            .border(
                                                width = if (isSelected) 1.5.dp else 1.dp,
                                                brush = if (isSelected) spec.horizontalBrush else spec.subtleBorderBrush,
                                                shape = shape,
                                            )
                                            .clickable { viewModel.setGradientTheme(preset) }
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(14.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(spec.horizontalBrush),
                                        )
                                        Text(
                                            text = preset.displayName,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                brush = if (isSelected) spec.horizontalBrush else null,
                                            ),
                                            color = if (isSelected) VistraColors.TextPrimary else VistraColors.TextSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Privacy card (Biometric Lock)
                SettingsSectionCard(title = "Privacidad") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bloqueo biométrico",
                                style = MaterialTheme.typography.bodyLarge,
                                color = VistraColors.TextPrimary,
                            )
                            Text(
                                text = "Pedir huella o PIN al abrir la app",
                                style = MaterialTheme.typography.bodySmall,
                                color = VistraColors.TextMuted,
                            )
                        }
                        Switch(
                            checked = state.settings.biometricLockEnabled,
                            onCheckedChange = viewModel::setBiometricLockEnabled,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VistraColors.TextOnAccent,
                                checkedTrackColor = LocalVistraGradient.current.primary,
                                uncheckedThumbColor = VistraColors.TextSecondary,
                                uncheckedTrackColor = VistraColors.SurfaceMuted,
                                uncheckedBorderColor = VistraColors.GlassBorder,
                            ),
                        )
                    }
                }

                // About card
                SettingsSectionCard(title = "Acerca de") {
                    Text(
                        text = stringResource(R.string.app_version_label),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showFolderPicker) {
        DirectoryBrowserSheet(
            onSelectDirectory = { dir ->
                viewModel.addRootFolder(dir.absolutePath)
                showFolderPicker = false
            },
            onDismiss = { showFolderPicker = false },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val gradient = LocalVistraGradient.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(VistraDimens.PixelCornerRadius),
        color = VistraColors.SurfaceDark,
        border = BorderStroke(1.dp, gradient.subtleBorderBrush),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    brush = gradient.horizontalBrush,
                ),
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

/**
 * Direct `java.io.File` directory browser so dot-prefixed folders (e.g., `.Extras/`)
 * and `.nomedia` folders are always visible and selectable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DirectoryBrowserSheet(
    onSelectDirectory: (File) -> Unit,
    onDismiss: () -> Unit,
) {
    val rootStorage = remember { Environment.getExternalStorageDirectory() }
    var currentDir by remember { mutableStateOf(rootStorage) }
    val subDirs by produceState<List<File>>(initialValue = emptyList(), key1 = currentDir) {
        value = withContext(Dispatchers.IO) {
            currentDir.listFiles()
                ?.filter { it.isDirectory && !JunkFilter.isJunkDirectoryName(it.name) }
                ?.sortedWith { a, b -> NaturalSortComparator.compare(a.name, b.name) }
                .orEmpty()
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VistraColors.SheetSurface,
        shape = RoundedCornerShape(
            topStart = VistraDimens.SheetCornerRadius,
            topEnd = VistraDimens.SheetCornerRadius,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (currentDir.absolutePath != rootStorage.absolutePath && currentDir.parentFile != null) {
                    IconButton(onClick = { currentDir.parentFile?.let { currentDir = it } }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Subir",
                            tint = VistraColors.TextPrimary,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Seleccionar carpeta raíz",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = formatDisplayPath(currentDir.absolutePath),
                        style = MaterialTheme.typography.bodySmall,
                        color = VistraColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 340.dp),
            ) {
                if (subDirs.isEmpty()) {
                    item {
                        Text(
                            text = "No hay subcarpetas aquí.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VistraColors.TextMuted,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    }
                } else {
                    items(subDirs, key = { it.absolutePath }) { dir ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { currentDir = dir }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = if (dir.name.startsWith('.')) {
                                    VistraColors.AccentPrimary
                                } else {
                                    VistraColors.TextSecondary
                                },
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = dir.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = { onSelectDirectory(currentDir) },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VistraColors.AccentPrimary,
                    contentColor = VistraColors.TextOnAccent,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Usar esta carpeta (${currentDir.name})")
            }
        }
    }
}
