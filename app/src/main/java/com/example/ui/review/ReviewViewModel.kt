package com.example.ui.review

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MediaProcessingRepository
import com.example.domain.model.DualCaptureResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PendingReviewStore @Inject constructor() {
    private val _currentCapture = MutableStateFlow<DualCaptureResult?>(null)
    val currentCapture: StateFlow<DualCaptureResult?> = _currentCapture.asStateFlow()

    fun setCapture(result: DualCaptureResult) {
        _currentCapture.value = result
    }

    fun clear() {
        _currentCapture.value = null
    }
}

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val mediaProcessor: MediaProcessingRepository,
    private val reviewStore: PendingReviewStore
) : ViewModel() {

    val captureResult: StateFlow<DualCaptureResult?> = reviewStore.currentCapture

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun saveSelection(saveL: Boolean, saveP: Boolean, onSaved: () -> Unit) {
        val current = captureResult.value ?: return
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                val committed = mediaProcessor.commitCaptureToGallery(
                    result = current,
                    saveLandscape = saveL,
                    savePortrait = saveP
                )
                reviewStore.setCapture(committed)
                _statusMessage.value = when {
                    saveL && saveP -> "Saved both L & P to DualFrame gallery"
                    saveL -> "Saved Landscape (_L) to DualFrame gallery"
                    else -> "Saved Portrait (_P) to DualFrame gallery"
                }
                onSaved()
            } catch (e: Throwable) {
                _statusMessage.value = "Save failed: ${e.localizedMessage ?: "Error"}"
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun buildShareIntent(): Intent? {
        val current = captureResult.value ?: return null
        val uris = listOfNotNull(current.landscapeUri, current.portraitUri)
        return mediaProcessor.buildShareIntent(uris, current.isVideo)
    }

    fun clearReview() {
        reviewStore.clear()
    }
}
