package com.edro08.vistra.data.repository

import android.content.Context
import coil3.ImageLoader
import com.edro08.vistra.data.cbz.ZipFileCbzReader
import com.edro08.vistra.data.db.SettingsDataStore
import com.edro08.vistra.data.image.VistraImageLoaderFactory
import com.edro08.vistra.domain.model.AppSettings
import com.edro08.vistra.domain.model.ExplorationMode
import com.edro08.vistra.domain.model.PixelGradientTheme
import com.edro08.vistra.domain.model.ViewerMode
import com.edro08.vistra.domain.repository.CbzReader
import com.edro08.vistra.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class SettingsRepositoryImpl(
    private val context: Context,
    private val settingsDataStore: SettingsDataStore,
    private val imageLoader: ImageLoader,
    private val cbzReader: CbzReader,
) : SettingsRepository {

    override fun observeSettings(): Flow<AppSettings> = settingsDataStore.settingsFlow

    override suspend fun setDefaultExplorationMode(mode: ExplorationMode) {
        settingsDataStore.setDefaultExplorationMode(mode)
    }

    override suspend fun setDefaultViewerMode(mode: ViewerMode) {
        settingsDataStore.setDefaultViewerMode(mode)
    }

    override suspend fun setCacheCapBytes(capBytes: Long) {
        settingsDataStore.setCacheCapBytes(capBytes)
    }

    override suspend fun setShowHiddenFiles(show: Boolean) {
        settingsDataStore.setShowHiddenFiles(show)
    }

    override suspend fun setBiometricLockEnabled(enabled: Boolean) {
        settingsDataStore.setBiometricLockEnabled(enabled)
    }

    override suspend fun setGradientTheme(theme: PixelGradientTheme) {
        settingsDataStore.setGradientTheme(theme)
    }

    override suspend fun getCacheUsageBytes(): Long = withContext(Dispatchers.IO) {
        val imageCacheDir = File(context.cacheDir, VistraImageLoaderFactory.IMAGE_CACHE_DIR)
        val shareStagingDir = File(context.cacheDir, ZipFileCbzReader.SHARE_STAGING_DIR)
        dirSize(imageCacheDir) + dirSize(shareStagingDir)
    }

    override suspend fun clearImageCache() {
        withContext(Dispatchers.IO) {
            imageLoader.memoryCache?.clear()
            imageLoader.diskCache?.clear()
            cbzReader.clearMemoryCache()
            val stagingDir = File(context.cacheDir, ZipFileCbzReader.SHARE_STAGING_DIR)
            stagingDir.listFiles()?.forEach { runCatching { it.delete() } }
        }
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }
}
