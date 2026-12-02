package com.example.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SettingsRepository
import com.example.domain.model.AppSettings
import com.example.domain.model.LandscapePreset
import com.example.domain.model.PortraitPreset
import com.example.domain.model.SaveBehavior
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppSettings())

    fun setDefaultLandscapePreset(preset: LandscapePreset) {
        viewModelScope.launch { settingsRepository.setDefaultLandscapePreset(preset) }
    }

    fun setDefaultPortraitPreset(preset: PortraitPreset) {
        viewModelScope.launch { settingsRepository.setDefaultPortraitPreset(preset) }
    }

    fun setSaveBehavior(behavior: SaveBehavior) {
        viewModelScope.launch { settingsRepository.setSaveBehavior(behavior) }
    }

    fun setMaskOpacity(opacity: Float) {
        viewModelScope.launch { settingsRepository.setMaskOpacity(opacity) }
    }

    fun setSnapGuidesEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSnapGuidesEnabled(enabled) }
    }

    fun setLockWhileRecording(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setLockWhileRecording(enabled) }
    }

    fun setMirrorFrontCamera(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setMirrorFrontCamera(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHapticsEnabled(enabled) }
    }
}
