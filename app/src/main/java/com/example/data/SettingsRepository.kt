package com.example.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.domain.model.AppSettings
import com.example.domain.model.GridMode
import com.example.domain.model.LandscapePreset
import com.example.domain.model.PortraitPreset
import com.example.domain.model.SaveBehavior
import com.example.domain.model.VideoFps
import com.example.domain.model.VideoResolution
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val DEFAULT_L_PRESET = stringPreferencesKey("default_l_preset")
        val DEFAULT_P_PRESET = stringPreferencesKey("default_p_preset")
        val SAVE_BEHAVIOR = stringPreferencesKey("save_behavior")
        val MASK_OPACITY = floatPreferencesKey("mask_opacity")
        val SNAP_GUIDES = booleanPreferencesKey("snap_guides")
        val LOCK_WHILE_RECORDING = booleanPreferencesKey("lock_while_recording")
        val MIRROR_FRONT = booleanPreferencesKey("mirror_front")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val DEFAULT_GRID = stringPreferencesKey("default_grid")
        val DEFAULT_RESOLUTION = stringPreferencesKey("default_resolution")
        val DEFAULT_FPS = stringPreferencesKey("default_fps")
    }

    val settingsFlow: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            defaultLandscapePreset = prefs[Keys.DEFAULT_L_PRESET]
                ?.let { name -> LandscapePreset.entries.find { it.name == name } }
                ?: LandscapePreset.RATIO_16_9,
            defaultPortraitPreset = prefs[Keys.DEFAULT_P_PRESET]
                ?.let { name -> PortraitPreset.entries.find { it.name == name } }
                ?: PortraitPreset.RATIO_9_16,
            saveBehavior = prefs[Keys.SAVE_BEHAVIOR]
                ?.let { name -> SaveBehavior.entries.find { it.name == name } }
                ?: SaveBehavior.ASK,
            maskOpacity = (prefs[Keys.MASK_OPACITY] ?: 0.62f).coerceIn(0.2f, 0.9f),
            snapGuidesEnabled = prefs[Keys.SNAP_GUIDES] ?: true,
            lockWhileRecording = prefs[Keys.LOCK_WHILE_RECORDING] ?: true,
            mirrorFrontCamera = prefs[Keys.MIRROR_FRONT] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            defaultGridMode = prefs[Keys.DEFAULT_GRID]
                ?.let { name -> GridMode.entries.find { it.name == name } }
                ?: GridMode.THIRDS,
            defaultResolution = prefs[Keys.DEFAULT_RESOLUTION]
                ?.let { name -> VideoResolution.entries.find { it.name == name } }
                ?: VideoResolution.FHD_1080P,
            defaultFps = prefs[Keys.DEFAULT_FPS]
                ?.let { name -> VideoFps.entries.find { it.name == name } }
                ?: VideoFps.FPS_30
        )
    }

    suspend fun setDefaultLandscapePreset(preset: LandscapePreset) {
        dataStore.edit { it[Keys.DEFAULT_L_PRESET] = preset.name }
    }

    suspend fun setDefaultPortraitPreset(preset: PortraitPreset) {
        dataStore.edit { it[Keys.DEFAULT_P_PRESET] = preset.name }
    }

    suspend fun setSaveBehavior(behavior: SaveBehavior) {
        dataStore.edit { it[Keys.SAVE_BEHAVIOR] = behavior.name }
    }

    suspend fun setMaskOpacity(opacity: Float) {
        dataStore.edit { it[Keys.MASK_OPACITY] = opacity.coerceIn(0.2f, 0.9f) }
    }

    suspend fun setSnapGuidesEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SNAP_GUIDES] = enabled }
    }

    suspend fun setLockWhileRecording(enabled: Boolean) {
        dataStore.edit { it[Keys.LOCK_WHILE_RECORDING] = enabled }
    }

    suspend fun setMirrorFrontCamera(enabled: Boolean) {
        dataStore.edit { it[Keys.MIRROR_FRONT] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setDefaultGridMode(mode: GridMode) {
        dataStore.edit { it[Keys.DEFAULT_GRID] = mode.name }
    }

    suspend fun setDefaultResolution(resolution: VideoResolution) {
        dataStore.edit { it[Keys.DEFAULT_RESOLUTION] = resolution.name }
    }

    suspend fun setDefaultFps(fps: VideoFps) {
        dataStore.edit { it[Keys.DEFAULT_FPS] = fps.name }
    }
}
