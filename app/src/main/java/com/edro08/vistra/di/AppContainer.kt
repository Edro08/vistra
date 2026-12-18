package com.edro08.vistra.di

import android.content.Context
import coil3.ImageLoader
import com.edro08.vistra.data.cbz.ZipFileCbzReader
import com.edro08.vistra.data.db.SettingsDataStore
import com.edro08.vistra.data.db.VistraDatabase
import com.edro08.vistra.data.filesystem.IncrementalScanner
import com.edro08.vistra.data.filesystem.VideoDurationCache
import com.edro08.vistra.data.image.VistraImageLoaderFactory
import com.edro08.vistra.data.repository.AndroidShareHelper
import com.edro08.vistra.data.repository.LibraryRepositoryImpl
import com.edro08.vistra.data.repository.SettingsRepositoryImpl
import com.edro08.vistra.domain.repository.CbzReader
import com.edro08.vistra.domain.repository.LibraryRepository
import com.edro08.vistra.domain.repository.SettingsRepository
import com.edro08.vistra.domain.repository.ShareHelper
import com.edro08.vistra.domain.repository.VideoMetadataProvider

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: VistraDatabase by lazy { VistraDatabase.create(appContext) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(appContext) }

    val cbzReader: CbzReader by lazy {
        ZipFileCbzReader(cacheDir = appContext.cacheDir)
    }

    val videoMetadataProvider: VideoMetadataProvider by lazy {
        VideoDurationCache(dao = database.videoMetadataCacheDao())
    }

    val imageLoader: ImageLoader by lazy {
        VistraImageLoaderFactory.create(
            context = appContext,
            cbzReader = cbzReader,
            videoMetadataProvider = videoMetadataProvider,
        )
    }

    private val scanner: IncrementalScanner by lazy {
        IncrementalScanner(cbzReader = cbzReader)
    }

    val libraryRepository: LibraryRepository by lazy {
        LibraryRepositoryImpl(
            rootFolderDao = database.rootFolderDao(),
            mediaCollectionDao = database.mediaCollectionDao(),
            cbzProgressDao = database.cbzProgressDao(),
            viewerPreferencesDao = database.viewerPreferencesDao(),
            settingsDataStore = settingsDataStore,
            cbzReader = cbzReader,
            scanner = scanner,
        )
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepositoryImpl(
            context = appContext,
            settingsDataStore = settingsDataStore,
            imageLoader = imageLoader,
            cbzReader = cbzReader,
            videoMetadataProvider = videoMetadataProvider,
            videoMetadataCacheDao = database.videoMetadataCacheDao(),
        )
    }

    val shareHelper: ShareHelper by lazy {
        AndroidShareHelper(
            context = appContext,
            cbzReader = cbzReader,
        )
    }
}
