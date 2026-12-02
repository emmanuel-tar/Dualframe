package com.example.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Effect
import com.example.data.MediaProcessingRepository
import com.example.domain.model.DualCaptureResult
import com.example.domain.model.EditCropRatio
import com.example.domain.model.EditFilterPreset
import com.example.domain.model.EditParams
import com.example.domain.model.EditSessionInput
import com.example.domain.model.EditTarget
import com.example.domain.model.EditToolTab
import com.example.domain.model.FrameKind
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min

@Singleton
class PendingEditStore @Inject constructor() {
    private val _session = MutableStateFlow<EditSessionInput?>(null)
    val session: StateFlow<EditSessionInput?> = _session.asStateFlow()

    fun setSession(input: EditSessionInput) {
        _session.value = input
    }

    fun clear() {
        _session.value = null
    }
}

@HiltViewModel
class EditViewModel @Inject constructor(
    private val mediaProcessor: MediaProcessingRepository,
    private val editStore: PendingEditStore
) : ViewModel() {

    val session: StateFlow<EditSessionInput?> = editStore.session

    private val _activeTarget = MutableStateFlow(EditTarget.BOTH)
    val activeTarget: StateFlow<EditTarget> = _activeTarget.asStateFlow()

    private val _previewKind = MutableStateFlow(FrameKind.LANDSCAPE)
    val previewKind: StateFlow<FrameKind> = _previewKind.asStateFlow()

    private val _activeTab = MutableStateFlow(EditToolTab.LOOKS)
    val activeTab: StateFlow<EditToolTab> = _activeTab.asStateFlow()

    private val _lParams = MutableStateFlow(EditParams())
    val lParams: StateFlow<EditParams> = _lParams.asStateFlow()

    private val _pParams = MutableStateFlow(EditParams())
    val pParams: StateFlow<EditParams> = _pParams.asStateFlow()

    private val _isComparingOriginal = MutableStateFlow(false)
    val isComparingOriginal: StateFlow<Boolean> = _isComparingOriginal.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _exportStage = MutableStateFlow("")
    val exportStage: StateFlow<String> = _exportStage.asStateFlow()

    private val _exportProgress = MutableStateFlow(0f)
    val exportProgress: StateFlow<Float> = _exportProgress.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _lMediaAspect = MutableStateFlow(16f / 9f)
    val lMediaAspect: StateFlow<Float> = _lMediaAspect.asStateFlow()

    private val _pMediaAspect = MutableStateFlow(9f / 16f)
    val pMediaAspect: StateFlow<Float> = _pMediaAspect.asStateFlow()

    init {
        val current = editStore.session.value
        if (current != null) {
            initializeSession(current)
        }
    }

    fun initializeSession(input: EditSessionInput) {
        val hasL = input.landscapeUri != null
        val hasP = input.portraitUri != null
        _activeTarget.value = when {
            hasL && hasP -> EditTarget.BOTH
            hasL -> EditTarget.LANDSCAPE
            else -> EditTarget.PORTRAIT
        }
        _previewKind.value = if (hasL) FrameKind.LANDSCAPE else FrameKind.PORTRAIT

        if (input.isImportedMedia && hasL && hasP) {
            // Pre-populate crisp 16:9 L and 9:16 P crop boxes when importing single media
            _lParams.value = EditParams(cropRatio = EditCropRatio.R_16_9)
            _pParams.value = EditParams(cropRatio = EditCropRatio.R_9_16)
        } else {
            _lParams.value = EditParams()
            _pParams.value = EditParams()
        }

        if (input.isVideo) {
            viewModelScope.launch {
                input.landscapeUri?.let { uri ->
                    val (dur, w, h) = mediaProcessor.readVideoMetadata(uri)
                    val aspect = (w.toFloat() / h.toFloat().coerceAtLeast(1f)).coerceIn(0.3f, 3f)
                    _lMediaAspect.value = aspect
                    _lParams.value = _lParams.value.copy(
                        durationMs = dur,
                        trimStartMs = 0L,
                        trimEndMs = dur
                    )
                    if (input.isImportedMedia) {
                        _lParams.value = applyCropRatioToParams(_lParams.value, EditCropRatio.R_16_9, aspect)
                    }
                }
                input.portraitUri?.let { uri ->
                    val (dur, w, h) = mediaProcessor.readVideoMetadata(uri)
                    val aspect = (w.toFloat() / h.toFloat().coerceAtLeast(1f)).coerceIn(0.3f, 3f)
                    _pMediaAspect.value = aspect
                    _pParams.value = _pParams.value.copy(
                        durationMs = dur,
                        trimStartMs = 0L,
                        trimEndMs = dur
                    )
                    if (input.isImportedMedia) {
                        _pParams.value = applyCropRatioToParams(_pParams.value, EditCropRatio.R_9_16, aspect)
                    }
                }
            }
        }
    }

    fun onPhotoIntrinsicAspectResolved(kind: FrameKind, rawAspect: Float) {
        val safe = rawAspect.coerceIn(0.3f, 3f)
        if (kind == FrameKind.LANDSCAPE) {
            _lMediaAspect.value = safe
            val cur = _lParams.value
            if (session.value?.isImportedMedia == true && cur.cropRatio == EditCropRatio.R_16_9 && !cur.hasCrop) {
                _lParams.value = applyCropRatioToParams(cur, EditCropRatio.R_16_9, effectiveAspectFor(safe, cur.rotationDegrees))
            }
        } else {
            _pMediaAspect.value = safe
            val cur = _pParams.value
            if (session.value?.isImportedMedia == true && cur.cropRatio == EditCropRatio.R_9_16 && !cur.hasCrop) {
                _pParams.value = applyCropRatioToParams(cur, EditCropRatio.R_9_16, effectiveAspectFor(safe, cur.rotationDegrees))
            }
        }
    }

    private fun effectiveAspectFor(naturalAspect: Float, rotationDegrees: Int): Float {
        return if (rotationDegrees == 90 || rotationDegrees == 270) {
            (1f / naturalAspect).coerceIn(0.3f, 3f)
        } else {
            naturalAspect.coerceIn(0.3f, 3f)
        }
    }

    fun setTarget(target: EditTarget) {
        _activeTarget.value = target
        when (target) {
            EditTarget.LANDSCAPE -> _previewKind.value = FrameKind.LANDSCAPE
            EditTarget.PORTRAIT -> _previewKind.value = FrameKind.PORTRAIT
            EditTarget.BOTH -> Unit
        }
    }

    fun setPreviewKind(kind: FrameKind) {
        _previewKind.value = kind
    }

    fun setActiveTab(tab: EditToolTab) {
        _activeTab.value = tab
    }

    fun setComparingOriginal(comparing: Boolean) {
        _isComparingOriginal.value = comparing
    }

    fun applyFilterPreset(preset: EditFilterPreset) {
        updateTargetParams { p ->
            p.copy(
                preset = preset,
                brightness = preset.brightness,
                contrast = preset.contrast,
                saturation = preset.saturation,
                warmth = preset.warmth
            )
        }
    }

    fun setBrightness(value: Float) = updateTargetParams { it.copy(brightness = value) }
    fun setContrast(value: Float) = updateTargetParams { it.copy(contrast = value) }
    fun setSaturation(value: Float) = updateTargetParams {
        val nextPreset = if (it.preset.grayscale && value > -95f) EditFilterPreset.ORIGINAL else it.preset
        it.copy(saturation = value, preset = nextPreset)
    }
    fun setWarmth(value: Float) = updateTargetParams { it.copy(warmth = value) }

    fun rotate90() {
        updateTargetParams { p ->
            p.copy(rotationDegrees = (p.rotationDegrees + 90) % 360)
        }
    }

    fun toggleFlipHorizontal() {
        updateTargetParams { p ->
            p.copy(flipHorizontal = !p.flipHorizontal)
        }
    }

    fun selectCropRatio(ratio: EditCropRatio) {
        val baseAspect = if (_previewKind.value == FrameKind.LANDSCAPE) _lMediaAspect.value else _pMediaAspect.value
        updatePreviewOnlyParams { p ->
            applyCropRatioToParams(p, ratio, effectiveAspectFor(baseAspect, p.rotationDegrees))
        }
    }

    fun moveCropBox(dxNorm: Float, dyNorm: Float) {
        updatePreviewOnlyParams { p ->
            val w = p.cropRight - p.cropLeft
            val h = p.cropBottom - p.cropTop
            val newL = (p.cropLeft + dxNorm).coerceIn(0f, (1f - w).coerceAtLeast(0f))
            val newT = (p.cropTop + dyNorm).coerceIn(0f, (1f - h).coerceAtLeast(0f))
            p.copy(cropLeft = newL, cropTop = newT, cropRight = newL + w, cropBottom = newT + h)
        }
    }

    fun scaleCropBox(scale: Float) {
        updatePreviewOnlyParams { p ->
            val minSpan = 0.20f
            val curW = p.cropRight - p.cropLeft
            val curH = p.cropBottom - p.cropTop
            val cx = (p.cropLeft + p.cropRight) / 2f
            val cy = (p.cropTop + p.cropBottom) / 2f
            val aspect = curW / curH.coerceAtLeast(0.01f)
            var newW = (curW * scale).coerceIn(minSpan, 1f)
            var newH = newW / aspect
            if (newH > 1f) {
                newH = 1f
                newW = newH * aspect
            }
            if (newH < minSpan) {
                newH = minSpan
                newW = (newH * aspect).coerceAtMost(1f)
            }
            val l = (cx - newW / 2f).coerceIn(0f, (1f - newW).coerceAtLeast(0f))
            val t = (cy - newH / 2f).coerceIn(0f, (1f - newH).coerceAtLeast(0f))
            p.copy(cropLeft = l, cropTop = t, cropRight = l + newW, cropBottom = t + newH)
        }
    }

    fun resetCrop() {
        updatePreviewOnlyParams { p ->
            p.copy(
                cropLeft = 0f,
                cropTop = 0f,
                cropRight = 1f,
                cropBottom = 1f,
                cropRatio = EditCropRatio.ORIGINAL
            )
        }
    }

    fun updateTrimRange(startMs: Long, endMs: Long) {
        updateTargetParams { p ->
            val dur = p.durationMs.coerceAtLeast(1000L)
            val safeStart = startMs.coerceIn(0L, (dur - 500L).coerceAtLeast(0L))
            val safeEnd = endMs.coerceIn(safeStart + 500L, dur)
            p.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
        }
    }

    fun resetAllEdits() {
        _lParams.value = EditParams(
            durationMs = _lParams.value.durationMs,
            trimStartMs = 0L,
            trimEndMs = _lParams.value.durationMs
        )
        _pParams.value = EditParams(
            durationMs = _pParams.value.durationMs,
            trimStartMs = 0L,
            trimEndMs = _pParams.value.durationMs
        )
    }

    fun buildPreviewVideoEffects(params: EditParams): List<Effect> {
        // Preview excludes Crop so the interactive crop box can be adjusted visually on top
        return mediaProcessor.buildMedia3VideoEffects(
            params.copy(cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f)
        )
    }

    fun exportEdits(onExported: (DualCaptureResult) -> Unit) {
        val currentSession = session.value ?: return
        if (_isExporting.value) return
        _isExporting.value = true
        _exportProgress.value = 0.05f
        _exportStage.value = if (currentSession.isVideo) "Preparing video export…" else "Rendering edited photos…"

        val exportL = if (_activeTarget.value != EditTarget.PORTRAIT && currentSession.landscapeUri != null) {
            _lParams.value
        } else null
        val exportP = if (_activeTarget.value != EditTarget.LANDSCAPE && currentSession.portraitUri != null) {
            _pParams.value
        } else null

        viewModelScope.launch {
            try {
                val result = if (currentSession.isVideo) {
                    mediaProcessor.exportEditedVideos(
                        session = currentSession,
                        lParams = exportL,
                        pParams = exportP,
                        onProgress = { stage, pct ->
                            _exportStage.value = stage
                            _exportProgress.value = pct
                        }
                    )
                } else {
                    mediaProcessor.exportEditedPhotos(
                        session = currentSession,
                        lParams = exportL,
                        pParams = exportP
                    )
                }
                _isExporting.value = false
                editStore.clear()
                onExported(result)
            } catch (e: Throwable) {
                _isExporting.value = false
                _errorMessage.value = "Export failed: ${e.localizedMessage ?: "Error"}"
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun closeSession() {
        editStore.clear()
    }

    private fun updateTargetParams(transform: (EditParams) -> EditParams) {
        when (_activeTarget.value) {
            EditTarget.LANDSCAPE -> _lParams.value = transform(_lParams.value)
            EditTarget.PORTRAIT -> _pParams.value = transform(_pParams.value)
            EditTarget.BOTH -> {
                _lParams.value = transform(_lParams.value)
                _pParams.value = transform(_pParams.value)
            }
        }
    }

    private fun updatePreviewOnlyParams(transform: (EditParams) -> EditParams) {
        if (_previewKind.value == FrameKind.LANDSCAPE) {
            _lParams.value = transform(_lParams.value)
        } else {
            _pParams.value = transform(_pParams.value)
        }
    }

    private fun applyCropRatioToParams(
        params: EditParams,
        ratio: EditCropRatio,
        mediaAspect: Float
    ): EditParams {
        val targetAspect = ratio.ratio
            ?: return if (ratio == EditCropRatio.ORIGINAL) {
                params.copy(cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f, cropRatio = ratio)
            } else {
                params.copy(cropRatio = ratio)
            }
        val safeMediaAspect = mediaAspect.coerceAtLeast(0.25f)
        val normAspect = (targetAspect / safeMediaAspect).coerceIn(0.2f, 5f)
        var w: Float
        var h: Float
        if (normAspect >= 1f) {
            w = 0.88f
            h = w / normAspect
            if (h > 0.90f) {
                h = 0.90f
                w = h * normAspect
            }
        } else {
            h = 0.88f
            w = h * normAspect
            if (w > 0.90f) {
                w = 0.90f
                h = w / normAspect
            }
        }
        w = max(0.2f, min(1f, w))
        h = max(0.2f, min(1f, h))
        val l = (1f - w) / 2f
        val t = (1f - h) / 2f
        return params.copy(
            cropLeft = l,
            cropTop = t,
            cropRight = l + w,
            cropBottom = t + h,
            cropRatio = ratio
        )
    }
}
