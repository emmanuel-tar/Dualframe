package com.example.ui.camera

import android.graphics.Bitmap
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camera.CameraControllerManager
import com.example.data.GalleryRepository
import com.example.data.MediaProcessingRepository
import com.example.data.SettingsRepository
import com.example.domain.math.FrameGeometry
import com.example.domain.model.AppSettings
import com.example.domain.model.CaptureMode
import com.example.domain.model.DualCaptureResult
import com.example.domain.model.FlashMode
import com.example.domain.model.FocusReticleState
import com.example.domain.model.FrameHandle
import com.example.domain.model.FrameKind
import com.example.domain.model.GalleryPairItem
import com.example.domain.model.GridMode
import com.example.domain.model.LandscapePreset
import com.example.domain.model.NormalizedFrame
import com.example.domain.model.PortraitPreset
import com.example.domain.model.RecordingState
import com.example.domain.model.SaveBehavior
import com.example.domain.model.SnapGuideState
import com.example.domain.model.TimerOption
import com.example.domain.model.VideoFps
import com.example.domain.model.VideoProcessingState
import com.example.domain.model.VideoResolution
import com.example.domain.model.WhiteBalancePreset
import com.example.sensor.HorizonSensorManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CameraViewModel @Inject constructor(
    private val cameraController: CameraControllerManager,
    private val mediaProcessor: MediaProcessingRepository,
    private val galleryRepository: GalleryRepository,
    private val settingsRepository: SettingsRepository,
    horizonSensorManager: HorizonSensorManager
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val sensorAspect: StateFlow<Float> = cameraController.sensorAspect
    val zoomRatio: StateFlow<Float> = cameraController.zoomRatio
    val zoomRange: StateFlow<ClosedFloatingPointRange<Float>> = cameraController.zoomRange
    val evIndex: StateFlow<Int> = cameraController.evIndex
    val evRange: StateFlow<IntRange> = cameraController.evRange
    val hasFlashUnit: StateFlow<Boolean> = cameraController.hasFlashUnit
    val liveAnalysisBitmap: StateFlow<Bitmap?> = cameraController.liveAnalysisBitmap
    val recordingState: StateFlow<RecordingState> = cameraController.recordingState
    val cameraError: StateFlow<String?> = cameraController.cameraError

    val rollDegrees: StateFlow<Float> = horizonSensorManager.rollAnglesDegrees()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0f)

    private val _landscapeFrame = MutableStateFlow(
        FrameGeometry.createDefaultLandscape(LandscapePreset.RATIO_16_9, 4f / 3f)
    )
    val landscapeFrame: StateFlow<NormalizedFrame> = _landscapeFrame.asStateFlow()

    private val _portraitFrame = MutableStateFlow(
        FrameGeometry.createDefaultPortrait(PortraitPreset.RATIO_9_16, 4f / 3f)
    )
    val portraitFrame: StateFlow<NormalizedFrame> = _portraitFrame.asStateFlow()

    private val _activeFrameKind = MutableStateFlow(FrameKind.LANDSCAPE)
    val activeFrameKind: StateFlow<FrameKind> = _activeFrameKind.asStateFlow()

    private val _snapGuides = MutableStateFlow(SnapGuideState())
    val snapGuides: StateFlow<SnapGuideState> = _snapGuides.asStateFlow()

    private val _captureMode = MutableStateFlow(CaptureMode.PHOTO)
    val captureMode: StateFlow<CaptureMode> = _captureMode.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(false)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    private val _flashMode = MutableStateFlow(FlashMode.OFF)
    val flashMode: StateFlow<FlashMode> = _flashMode.asStateFlow()

    private val _timerOption = MutableStateFlow(TimerOption.OFF)
    val timerOption: StateFlow<TimerOption> = _timerOption.asStateFlow()

    private val _countdownLeft = MutableStateFlow<Int?>(null)
    val countdownLeft: StateFlow<Int?> = _countdownLeft.asStateFlow()

    private val _gridMode = MutableStateFlow(GridMode.THIRDS)
    val gridMode: StateFlow<GridMode> = _gridMode.asStateFlow()

    private val _videoResolution = MutableStateFlow(VideoResolution.FHD_1080P)
    val videoResolution: StateFlow<VideoResolution> = _videoResolution.asStateFlow()

    private val _videoFps = MutableStateFlow(VideoFps.FPS_30)
    val videoFps: StateFlow<VideoFps> = _videoFps.asStateFlow()

    private val _whiteBalance = MutableStateFlow(WhiteBalancePreset.AUTO)
    val whiteBalance: StateFlow<WhiteBalancePreset> = _whiteBalance.asStateFlow()

    private val _focusReticle = MutableStateFlow<FocusReticleState?>(null)
    val focusReticle: StateFlow<FocusReticleState?> = _focusReticle.asStateFlow()

    private val _aeAfLocked = MutableStateFlow(false)
    val aeAfLocked: StateFlow<Boolean> = _aeAfLocked.asStateFlow()

    private val _adjustDrawerOpen = MutableStateFlow(false)
    val adjustDrawerOpen: StateFlow<Boolean> = _adjustDrawerOpen.asStateFlow()

    private val _miniMonitorsVisible = MutableStateFlow(true)
    val miniMonitorsVisible: StateFlow<Boolean> = _miniMonitorsVisible.asStateFlow()

    private val _proControlsOpen = MutableStateFlow(false)
    val proControlsOpen: StateFlow<Boolean> = _proControlsOpen.asStateFlow()

    private val _shutterFlash = MutableStateFlow(false)
    val shutterFlash: StateFlow<Boolean> = _shutterFlash.asStateFlow()

    private val _isCapturingPhoto = MutableStateFlow(false)
    val isCapturingPhoto: StateFlow<Boolean> = _isCapturingPhoto.asStateFlow()

    private val _videoProcessingState = MutableStateFlow(VideoProcessingState())
    val videoProcessingState: StateFlow<VideoProcessingState> = _videoProcessingState.asStateFlow()

    private val _pendingReviewCapture = MutableStateFlow<DualCaptureResult?>(null)
    val pendingReviewCapture: StateFlow<DualCaptureResult?> = _pendingReviewCapture.asStateFlow()

    private val _latestGalleryPair = MutableStateFlow<GalleryPairItem?>(null)
    val latestGalleryPair: StateFlow<GalleryPairItem?> = _latestGalleryPair.asStateFlow()

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private var countdownJob: Job? = null
    private var focusClearJob: Job? = null
    private var framesInitializedFromSettings = false

    init {
        viewModelScope.launch {
            val initial = settingsRepository.settingsFlow.first()
            if (!framesInitializedFromSettings) {
                framesInitializedFromSettings = true
                val aspect = sensorAspect.value
                _landscapeFrame.value = FrameGeometry.createDefaultLandscape(initial.defaultLandscapePreset, aspect)
                _portraitFrame.value = FrameGeometry.createDefaultPortrait(initial.defaultPortraitPreset, aspect)
                _gridMode.value = initial.defaultGridMode
                _videoResolution.value = initial.defaultResolution
                _videoFps.value = initial.defaultFps
            }
            refreshLatestGalleryThumbnail()
        }
    }

    fun bindCamera(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        cameraController.bindCamera(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            isFrontCamera = _isFrontCamera.value,
            captureMode = _captureMode.value,
            flashMode = _flashMode.value,
            resolution = _videoResolution.value,
            fps = _videoFps.value,
            whiteBalance = _whiteBalance.value
        )
    }

    fun selectFrame(kind: FrameKind) {
        _activeFrameKind.value = kind
    }

    fun moveFrame(kind: FrameKind, dxNorm: Float, dyNorm: Float) {
        if (isFrameEditingLocked()) return
        val snapEnabled = settings.value.snapGuidesEnabled
        if (kind == FrameKind.LANDSCAPE) {
            val (updated, guides) = FrameGeometry.moveFrameWithSnap(_landscapeFrame.value, dxNorm, dyNorm, snapEnabled)
            _landscapeFrame.value = updated
            _snapGuides.value = guides
        } else {
            val (updated, guides) = FrameGeometry.moveFrameWithSnap(_portraitFrame.value, dxNorm, dyNorm, snapEnabled)
            _portraitFrame.value = updated
            _snapGuides.value = guides
        }
    }

    fun clearSnapGuides() {
        _snapGuides.value = SnapGuideState()
    }

    fun resizeFrameByHandle(kind: FrameKind, handle: FrameHandle, dxNorm: Float, dyNorm: Float) {
        if (isFrameEditingLocked()) return
        val aspect = sensorAspect.value
        if (kind == FrameKind.LANDSCAPE) {
            _landscapeFrame.value = FrameGeometry.resizeByHandle(_landscapeFrame.value, handle, dxNorm, dyNorm, aspect)
        } else {
            _portraitFrame.value = FrameGeometry.resizeByHandle(_portraitFrame.value, handle, dxNorm, dyNorm, aspect)
        }
    }

    fun resizeActiveFrameByPinch(zoomScale: Float) {
        if (isFrameEditingLocked()) return
        val aspect = sensorAspect.value
        if (_activeFrameKind.value == FrameKind.LANDSCAPE) {
            _landscapeFrame.value = FrameGeometry.resizeByPinch(_landscapeFrame.value, zoomScale, aspect)
        } else {
            _portraitFrame.value = FrameGeometry.resizeByPinch(_portraitFrame.value, zoomScale, aspect)
        }
    }

    fun centerFrame(kind: FrameKind) {
        if (isFrameEditingLocked()) return
        if (kind == FrameKind.LANDSCAPE) {
            _landscapeFrame.value = FrameGeometry.centerFrame(_landscapeFrame.value)
        } else {
            _portraitFrame.value = FrameGeometry.centerFrame(_portraitFrame.value)
        }
    }

    fun applyLandscapePreset(preset: LandscapePreset) {
        if (isFrameEditingLocked()) return
        _activeFrameKind.value = FrameKind.LANDSCAPE
        _landscapeFrame.value = FrameGeometry.applyLandscapePreset(
            current = _landscapeFrame.value,
            preset = preset,
            sensorAspect = sensorAspect.value
        )
    }

    fun applyPortraitPreset(preset: PortraitPreset) {
        if (isFrameEditingLocked()) return
        _activeFrameKind.value = FrameKind.PORTRAIT
        _portraitFrame.value = FrameGeometry.applyPortraitPreset(
            current = _portraitFrame.value,
            preset = preset,
            sensorAspect = sensorAspect.value
        )
    }

    fun toggleAspectLock(kind: FrameKind) {
        if (isFrameEditingLocked()) return
        val aspect = sensorAspect.value
        if (kind == FrameKind.LANDSCAPE) {
            _landscapeFrame.value = FrameGeometry.toggleAspectLock(_landscapeFrame.value, aspect)
        } else {
            _portraitFrame.value = FrameGeometry.toggleAspectLock(_portraitFrame.value, aspect)
        }
    }

    fun togglePositionLock(kind: FrameKind) {
        if (kind == FrameKind.LANDSCAPE) {
            _landscapeFrame.value = _landscapeFrame.value.copy(positionLocked = !_landscapeFrame.value.positionLocked)
        } else {
            _portraitFrame.value = _portraitFrame.value.copy(positionLocked = !_portraitFrame.value.positionLocked)
        }
    }

    fun adjustActiveFrameSize(fraction: Float) {
        if (isFrameEditingLocked()) return
        val aspect = sensorAspect.value
        if (_activeFrameKind.value == FrameKind.LANDSCAPE) {
            _landscapeFrame.value = FrameGeometry.adjustSizeSlider(_landscapeFrame.value, fraction, aspect)
        } else {
            _portraitFrame.value = FrameGeometry.adjustSizeSlider(_portraitFrame.value, fraction, aspect)
        }
    }

    fun adjustActiveFramePosX(fraction: Float) {
        if (isFrameEditingLocked()) return
        if (_activeFrameKind.value == FrameKind.LANDSCAPE) {
            _landscapeFrame.value = FrameGeometry.adjustPosXSlider(_landscapeFrame.value, fraction)
        } else {
            _portraitFrame.value = FrameGeometry.adjustPosXSlider(_portraitFrame.value, fraction)
        }
    }

    fun adjustActiveFramePosY(fraction: Float) {
        if (isFrameEditingLocked()) return
        if (_activeFrameKind.value == FrameKind.LANDSCAPE) {
            _landscapeFrame.value = FrameGeometry.adjustPosYSlider(_landscapeFrame.value, fraction)
        } else {
            _portraitFrame.value = FrameGeometry.adjustPosYSlider(_portraitFrame.value, fraction)
        }
    }

    fun toggleAdjustDrawer() {
        _adjustDrawerOpen.value = !_adjustDrawerOpen.value
    }

    fun toggleMiniMonitors() {
        _miniMonitorsVisible.value = !_miniMonitorsVisible.value
    }

    fun toggleProControls() {
        _proControlsOpen.value = !_proControlsOpen.value
    }

    fun setCaptureMode(mode: CaptureMode) {
        if (recordingState.value.isRecording) return
        _captureMode.value = mode
    }

    fun switchCamera() {
        if (recordingState.value.isRecording) return
        _isFrontCamera.value = !_isFrontCamera.value
        _aeAfLocked.value = false
    }

    fun cycleFlashMode() {
        val modes = FlashMode.entries
        val next = modes[(modes.indexOf(_flashMode.value) + 1) % modes.size]
        _flashMode.value = next
        cameraController.setFlashMode(next)
    }

    fun cycleTimerOption() {
        val options = TimerOption.entries
        val next = options[(options.indexOf(_timerOption.value) + 1) % options.size]
        _timerOption.value = next
    }

    fun cycleGridMode() {
        val modes = GridMode.entries
        val next = modes[(modes.indexOf(_gridMode.value) + 1) % modes.size]
        _gridMode.value = next
        viewModelScope.launch { settingsRepository.setDefaultGridMode(next) }
    }

    fun setVideoResolution(res: VideoResolution) {
        if (recordingState.value.isRecording) return
        _videoResolution.value = res
        viewModelScope.launch { settingsRepository.setDefaultResolution(res) }
    }

    fun setVideoFps(fps: VideoFps) {
        if (recordingState.value.isRecording) return
        _videoFps.value = fps
        viewModelScope.launch { settingsRepository.setDefaultFps(fps) }
    }

    fun setWhiteBalance(wb: WhiteBalancePreset) {
        _whiteBalance.value = wb
    }

    fun setZoomRatio(ratio: Float) {
        cameraController.setZoomRatio(ratio)
    }

    fun adjustZoomByScale(scale: Float) {
        val current = zoomRatio.value
        cameraController.setZoomRatio(current * scale)
    }

    fun setExposureIndex(index: Int) {
        cameraController.setExposureCompensation(index)
    }

    fun onTapToFocus(normX: Float, normY: Float, lockAeAf: Boolean) {
        _aeAfLocked.value = lockAeAf
        _focusReticle.value = FocusReticleState(normX, normY, lockAeAf)
        cameraController.tapToFocus(normX, normY, lockAeAf)
        focusClearJob?.cancel()
        if (!lockAeAf) {
            focusClearJob = viewModelScope.launch {
                delay(2400L)
                _focusReticle.value = null
            }
        }
    }

    fun unlockAeAf() {
        _aeAfLocked.value = false
        _focusReticle.value = null
    }

    fun onShutterPressed(hasAudioPermission: Boolean, onCaptureTriggered: () -> Unit) {
        if (countdownJob?.isActive == true) {
            countdownJob?.cancel()
            _countdownLeft.value = null
            return
        }

        if (_captureMode.value == CaptureMode.VIDEO && recordingState.value.isRecording) {
            cameraController.stopVideoRecording()
            return
        }

        val delaySec = _timerOption.value.seconds
        if (delaySec > 0) {
            countdownJob = viewModelScope.launch {
                for (sec in delaySec downTo 1) {
                    _countdownLeft.value = sec
                    delay(1000L)
                }
                _countdownLeft.value = null
                onCaptureTriggered()
                executeCapture(hasAudioPermission)
            }
        } else {
            onCaptureTriggered()
            executeCapture(hasAudioPermission)
        }
    }

    private fun executeCapture(hasAudioPermission: Boolean) {
        if (_captureMode.value == CaptureMode.PHOTO) {
            captureDualPhoto()
        } else {
            startDualVideoRecording(hasAudioPermission)
        }
    }

    private fun captureDualPhoto() {
        if (_isCapturingPhoto.value) return
        _isCapturingPhoto.value = true
        viewModelScope.launch {
            _shutterFlash.value = true
            delay(110L)
            _shutterFlash.value = false
        }

        val mirror = _isFrontCamera.value && settings.value.mirrorFrontCamera
        val lFrame = _landscapeFrame.value
        val pFrame = _portraitFrame.value
        val saveBehavior = settings.value.saveBehavior

        cameraController.takePhoto(
            onCaptured = { proxy ->
                viewModelScope.launch {
                    try {
                        val result = mediaProcessor.processDualPhoto(
                            imageProxy = proxy,
                            mirrorFront = mirror,
                            landscapeFrame = lFrame,
                            portraitFrame = pFrame,
                            saveBehavior = saveBehavior
                        )
                        if (saveBehavior == SaveBehavior.ASK) {
                            _pendingReviewCapture.value = result
                        } else {
                            refreshLatestGalleryThumbnail()
                            showToast("Saved ${result.baseName} (${saveBehavior.label})")
                        }
                    } catch (e: Throwable) {
                        showToast("Photo crop failed: ${e.localizedMessage ?: "Error"}")
                    } finally {
                        proxy.close()
                        _isCapturingPhoto.value = false
                    }
                }
            },
            onError = { err ->
                _isCapturingPhoto.value = false
                showToast("Capture failed: ${err.localizedMessage ?: "Error"}")
            }
        )
    }

    private fun startDualVideoRecording(hasAudioPermission: Boolean) {
        val masterFile = mediaProcessor.createMasterVideoTempFile()
        val lFrame = _landscapeFrame.value
        val pFrame = _portraitFrame.value
        val saveBehavior = settings.value.saveBehavior

        cameraController.startVideoRecording(
            outputFile = masterFile,
            withAudio = hasAudioPermission,
            onFinalized = { recordedFile ->
                viewModelScope.launch {
                    _videoProcessingState.value = VideoProcessingState(
                        isProcessing = true,
                        stageLabel = "Preparing Dual Video Export…",
                        progress = 0.02f
                    )
                    try {
                        val result = mediaProcessor.exportDualVideos(
                            masterVideoFile = recordedFile,
                            landscapeFrame = lFrame,
                            portraitFrame = pFrame,
                            saveBehavior = saveBehavior,
                            onProgress = { stage, pct ->
                                _videoProcessingState.value = VideoProcessingState(
                                    isProcessing = true,
                                    stageLabel = stage,
                                    progress = pct
                                )
                            }
                        )
                        _videoProcessingState.value = VideoProcessingState()
                        if (saveBehavior == SaveBehavior.ASK) {
                            _pendingReviewCapture.value = result
                        } else {
                            refreshLatestGalleryThumbnail()
                            showToast("Exported ${result.baseName} (${saveBehavior.label})")
                        }
                    } catch (e: Throwable) {
                        _videoProcessingState.value = VideoProcessingState()
                        showToast("Video export error: ${e.localizedMessage ?: "Unknown"}")
                    }
                }
            },
            onError = { msg ->
                showToast(msg)
            }
        )
    }

    fun togglePauseResumeRecording() {
        cameraController.togglePauseResume()
    }

    fun consumePendingReview() {
        _pendingReviewCapture.value = null
    }

    fun refreshLatestGalleryThumbnail() {
        viewModelScope.launch {
            _latestGalleryPair.value = galleryRepository.loadDualFramePairs().firstOrNull()
        }
    }

    fun clearStatusToast() {
        _statusToast.value = null
    }

    fun showToast(message: String) {
        _statusToast.value = message
    }

    private fun isFrameEditingLocked(): Boolean {
        return recordingState.value.isRecording && settings.value.lockWhileRecording
    }
}
