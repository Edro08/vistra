package com.edro08.vistra.data.db

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.edro08.vistra.domain.model.AppSettings
import com.edro08.vistra.domain.model.ExplorationMode
import com.edro08.vistra.domain.model.PixelGradientTheme
import com.edro08.vistra.domain.model.ViewerMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.vistraSettingsDataStore by preferencesDataStore(name = "vistra_settings")

class SettingsDataStore(private val context: Context) {

    private val defaultExplorationKey = stringPreferencesKey("default_exploration_mode")
    private val defaultViewerKey = stringPreferencesKey("default_viewer_mode")
    private val cacheCapBytesKey = longPreferencesKey("cache_cap_bytes")
    private val showHiddenFilesKey = booleanPreferencesKey("show_hidden_files")
    private val showVideosKey = booleanPreferencesKey("show_videos")
    private val videoLoopDefaultKey = booleanPreferencesKey("video_loop_default")
    private val videoMuteDefaultKey = booleanPreferencesKey("video_mute_default")
    private val biometricLockKey = booleanPreferencesKey("biometric_lock_enabled")
    private val gradientThemeKey = stringPreferencesKey("gradient_theme")

    val settingsFlow: Flow<AppSettings> = context.vistraSettingsDataStore.data.map { prefs ->
        val exp = prefs[defaultExplorationKey]?.let { raw ->
            runCatching { ExplorationMode.valueOf(raw) }.getOrNull()
        } ?: ExplorationMode.STRUCTURED

        val viewer = prefs[defaultViewerKey]?.let { raw ->
            runCatching { ViewerMode.valueOf(raw) }.getOrNull()
        } ?: ViewerMode.PAGER

        val cap = prefs[cacheCapBytesKey] ?: AppSettings.DEFAULT_CACHE_CAP_BYTES
        val showHidden = prefs[showHiddenFilesKey] ?: true
        val showVideos = prefs[showVideosKey] ?: true
        val videoLoopDefault = prefs[videoLoopDefaultKey] ?: false
        val videoMuteDefault = prefs[videoMuteDefaultKey] ?: false
        val biometricLock = prefs[biometricLockKey] ?: false
        val gradient = prefs[gradientThemeKey]?.let { raw ->
            runCatching { PixelGradientTheme.valueOf(raw) }.getOrNull()
        } ?: PixelGradientTheme.ARGON
        AppSettings(
            defaultExplorationMode = exp,
            defaultViewerMode = viewer,
            cacheCapBytes = cap,
            showHiddenFiles = showHidden,
            showVideos = showVideos,
            videoLoopDefault = videoLoopDefault,
            videoMuteDefault = videoMuteDefault,
            biometricLockEnabled = biometricLock,
            gradientTheme = gradient,
        )
    }

    suspend fun setDefaultExplorationMode(mode: ExplorationMode) {
        context.vistraSettingsDataStore.edit { prefs ->
            prefs[defaultExplorationKey] = mode.name
        }
    }

    suspend fun setDefaultViewerMode(mode: ViewerMode) {
        context.vistraSettingsDataStore.edit { prefs ->
            prefs[defaultViewerKey] = mode.name
        }
    }

    suspend fun setCacheCapBytes(capBytes: Long) {
        context.vistraSettingsDataStore.edit { prefs ->
            prefs[cacheCapBytesKey] = capBytes
        }
    }

    suspend fun setShowHiddenFiles(show: Boolean) {
        context.vistraSettingsDataStore.edit { prefs ->
            prefs[showHiddenFilesKey] = show
        }
    }

    suspend fun setShowVideos(show: Boolean) {
        context.vistraSettingsDataStore.edit { prefs ->
            prefs[showVideosKey] = show
        }
    }

    suspend fun setVideoLoopDefault(loop: Boolean) {
        context.vistraSettingsDataStore.edit { prefs ->
            prefs[videoLoopDefaultKey] = loop
        }
    }

    suspend fun setVideoMuteDefault(mute: Boolean) {
        context.vistraSettingsDataStore.edit { prefs ->
            prefs[videoMuteDefaultKey] = mute
        }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.vistraSettingsDataStore.edit { prefs ->
            prefs[biometricLockKey] = enabled
        }
    }

    suspend fun setGradientTheme(theme: PixelGradientTheme) {
        context.vistraSettingsDataStore.edit { prefs ->
            prefs[gradientThemeKey] = theme.name
        }
    }
}
