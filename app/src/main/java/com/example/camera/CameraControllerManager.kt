package com.example.camera

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.hardware.camera2.CaptureRequest
import android.util.Range
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.domain.model.CaptureMode
import com.example.domain.model.FlashMode
import com.example.domain.model.RecordingState
import com.example.domain.model.VideoFps
import com.example.domain.model.VideoResolution
import com.example.domain.model.WhiteBalancePreset
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CameraControllerManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val mainExecutor by lazy { ContextCompat.getMainExecutor(context) }

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var previewUseCase: Preview? = null
    private var imageCaptureUseCase: ImageCapture? = null
    private var videoCaptureUseCase: VideoCapture<Recorder>? = null
    private var imageAnalysisUseCase: ImageAnalysis? = null
    private var activeRecording: Recording? = null
    private var currentPreviewView: PreviewView? = null

    private var lastAnalysisTimestamp = 0L

    private val _sensorAspect = MutableStateFlow(4f / 3f)
    val sensorAspect: StateFlow<Float> = _sensorAspect.asStateFlow()

    private val _zoomRatio = MutableStateFlow(1f)
    val zoomRatio: StateFlow<Float> = _zoomRatio.asStateFlow()

    private val _zoomRange = MutableStateFlow(1f..4f)
    val zoomRange: StateFlow<ClosedFloatingPointRange<Float>> = _zoomRange.asStateFlow()

    private val _evIndex = MutableStateFlow(0)
    val evIndex: StateFlow<Int> = _evIndex.asStateFlow()

    private val _evRange = MutableStateFlow(-4..4)
    val evRange: StateFlow<IntRange> = _evRange.asStateFlow()

    private val _evStep = MutableStateFlow(0.5f)
    val evStep: StateFlow<Float> = _evStep.asStateFlow()

    private val _hasFlashUnit = MutableStateFlow(false)
    val hasFlashUnit: StateFlow<Boolean> = _hasFlashUnit.asStateFlow()

    private val _liveAnalysisBitmap = MutableStateFlow<Bitmap?>(null)
    val liveAnalysisBitmap: StateFlow<Bitmap?> = _liveAnalysisBitmap.asStateFlow()

    private val _recordingState = MutableStateFlow(RecordingState())
    val recordingState: StateFlow<RecordingState> = _recordingState.asStateFlow()

    private val _cameraError = MutableStateFlow<String?>(null)
    val cameraError: StateFlow<String?> = _cameraError.asStateFlow()

    @OptIn(ExperimentalCamera2Interop::class)
    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        isFrontCamera: Boolean,
        captureMode: CaptureMode,
        flashMode: FlashMode,
        resolution: VideoResolution,
        fps: VideoFps,
        whiteBalance: WhiteBalancePreset
    ) {
        currentPreviewView = previewView
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                val provider = future.get()
                cameraProvider = provider
                val selector = if (isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                val ratioPref = if (captureMode == CaptureMode.PHOTO) {
                    AspectRatio.RATIO_4_3
                } else {
                    AspectRatio.RATIO_16_9
                }

                val resSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(
                        AspectRatioStrategy(ratioPref, AspectRatioStrategy.FALLBACK_RULE_AUTO)
                    )
                    .build()

                val previewBuilder = Preview.Builder()
                    .setResolutionSelector(resSelector)
                applyCamera2Params(previewBuilder, whiteBalance, fps)

                val preview = previewBuilder.build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                previewUseCase = preview

                val imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setResolutionSelector(resSelector)
                    .setFlashMode(mapImageCaptureFlash(flashMode))
                    .build()
                imageCaptureUseCase = imageCapture

                val quality = when (resolution) {
                    VideoResolution.UHD_4K -> Quality.UHD
                    VideoResolution.FHD_1080P -> Quality.FHD
                    VideoResolution.HD_720P -> Quality.HD
                }
                val recorder = Recorder.Builder()
                    .setQualitySelector(
                        QualitySelector.from(
                            quality,
                            FallbackStrategy.higherQualityOrLowerThan(Quality.FHD)
                        )
                    )
                    .build()
                val videoCapture = VideoCapture.withOutput(recorder)
                videoCaptureUseCase = videoCapture

                val imageAnalysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                imageAnalysis.setAnalyzer(analysisExecutor) { proxy ->
                    handleAnalysisFrame(proxy, isFrontCamera)
                }
                imageAnalysisUseCase = imageAnalysis

                provider.unbindAll()

                val primaryUseCases: List<UseCase> = when (captureMode) {
                    CaptureMode.PHOTO -> listOf(preview, imageCapture, imageAnalysis)
                    CaptureMode.VIDEO -> listOf(preview, videoCapture, imageAnalysis)
                }

                val boundCamera = try {
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        *primaryUseCases.toTypedArray()
                    )
                } catch (_: IllegalArgumentException) {
                    // Fallback for constrained devices that only support 2 streams
                    val minimal = when (captureMode) {
                        CaptureMode.PHOTO -> listOf(preview, imageCapture)
                        CaptureMode.VIDEO -> listOf(preview, videoCapture)
                    }
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        *minimal.toTypedArray()
                    )
                }

                camera = boundCamera
                observeCameraState(boundCamera, flashMode)
                updateSensorAspectFromPreview(preview)
                _cameraError.value = null
            }.onFailure { err ->
                _cameraError.value = err.localizedMessage ?: "Unable to bind camera"
            }
        }, mainExecutor)
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun applyCamera2Params(
        previewBuilder: Preview.Builder,
        whiteBalance: WhiteBalancePreset,
        fps: VideoFps
    ) {
        val extender = Camera2Interop.Extender(previewBuilder)
        extender.setCaptureRequestOption(
            CaptureRequest.CONTROL_AWB_MODE,
            whiteBalance.awbMode
        )
        if (fps == VideoFps.FPS_60) {
            extender.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                Range(30, 60)
            )
        }
    }

    private fun observeCameraState(boundCamera: Camera, flashMode: FlashMode) {
        val info = boundCamera.cameraInfo
        _hasFlashUnit.value = info.hasFlashUnit()
        if (info.hasFlashUnit()) {
            boundCamera.cameraControl.enableTorch(flashMode == FlashMode.TORCH)
        }

        val exposureState = info.exposureState
        if (exposureState.isExposureCompensationSupported) {
            val range = exposureState.exposureCompensationRange
            _evRange.value = range.lower..range.upper
            _evStep.value = exposureState.exposureCompensationStep.toFloat()
            _evIndex.value = exposureState.exposureCompensationIndex
        } else {
            _evRange.value = 0..0
            _evIndex.value = 0
        }

        val zoomState = info.zoomState.value
        if (zoomState != null) {
            _zoomRange.value = zoomState.minZoomRatio..zoomState.maxZoomRatio.coerceAtLeast(1f)
            _zoomRatio.value = zoomState.zoomRatio
        }
    }

    private fun updateSensorAspectFromPreview(preview: Preview) {
        val res = preview.resolutionInfo?.resolution
        if (res != null && res.width > 0 && res.height > 0) {
            val rot = preview.resolutionInfo?.rotationDegrees ?: 0
            val w = if (rot == 90 || rot == 270) res.height else res.width
            val h = if (rot == 90 || rot == 270) res.width else res.height
            _sensorAspect.value = w.toFloat() / h.toFloat()
        }
    }

    private fun handleAnalysisFrame(proxy: ImageProxy, mirrorHorizontal: Boolean) {
        try {
            val now = System.currentTimeMillis()
            if (now - lastAnalysisTimestamp < 66L) return // ~15fps for low-overhead mini-monitors
            lastAnalysisTimestamp = now

            val rot = proxy.imageInfo.rotationDegrees
            val rawBitmap = proxy.toBitmap()
            val matrix = Matrix().apply {
                if (rot != 0) postRotate(rot.toFloat())
                if (mirrorHorizontal) postScale(-1f, 1f)
            }
            val oriented = if (rot != 0 || mirrorHorizontal) {
                Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, false)
            } else {
                rawBitmap
            }
            if (oriented !== rawBitmap) rawBitmap.recycle()

            val aspect = oriented.width.toFloat() / oriented.height.toFloat().coerceAtLeast(1f)
            if (kotlin.math.abs(aspect - _sensorAspect.value) > 0.02f) {
                _sensorAspect.value = aspect
            }
            _liveAnalysisBitmap.value = oriented
        } catch (_: Throwable) {
        } finally {
            proxy.close()
        }
    }

    fun takePhoto(
        onCaptured: (ImageProxy) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        val capture = imageCaptureUseCase ?: run {
            onError(IllegalStateException("Camera not ready"))
            return
        }
        capture.takePicture(
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    onCaptured(image)
                }

                override fun onError(exception: ImageCaptureException) {
                    onError(exception)
                }
            }
        )
    }

    @SuppressLint("MissingPermission")
    fun startVideoRecording(
        outputFile: File,
        withAudio: Boolean,
        onFinalized: (File) -> Unit,
        onError: (String) -> Unit
    ) {
        val videoCapture = videoCaptureUseCase ?: run {
            onError("VideoCapture not ready")
            return
        }
        if (activeRecording != null) return

        val outputOptions = FileOutputOptions.Builder(outputFile).build()
        var pending = videoCapture.output.prepareRecording(context, outputOptions)
        if (withAudio) {
            pending = pending.withAudioEnabled()
        }

        activeRecording = pending.start(mainExecutor) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    _recordingState.value = RecordingState(isRecording = true, isPaused = false, elapsedMs = 0L)
                }
                is VideoRecordEvent.Pause -> {
                    _recordingState.value = _recordingState.value.copy(isPaused = true)
                }
                is VideoRecordEvent.Resume -> {
                    _recordingState.value = _recordingState.value.copy(isPaused = false)
                }
                is VideoRecordEvent.Status -> {
                    val elapsedMs = TimeUnit.NANOSECONDS.toMillis(event.recordingStats.recordedDurationNanos)
                    _recordingState.value = _recordingState.value.copy(
                        isRecording = true,
                        elapsedMs = elapsedMs
                    )
                }
                is VideoRecordEvent.Finalize -> {
                    activeRecording = null
                    _recordingState.value = RecordingState()
                    if (event.hasError()) {
                        onError("Recording failed (code ${event.error})")
                    } else {
                        onFinalized(outputFile)
                    }
                }
            }
        }
    }

    fun togglePauseResume() {
        val recording = activeRecording ?: return
        if (_recordingState.value.isPaused) {
            recording.resume()
        } else {
            recording.pause()
        }
    }

    fun stopVideoRecording() {
        activeRecording?.stop()
    }

    fun setFlashMode(flashMode: FlashMode) {
        imageCaptureUseCase?.flashMode = mapImageCaptureFlash(flashMode)
        val cam = camera ?: return
        if (cam.cameraInfo.hasFlashUnit()) {
            cam.cameraControl.enableTorch(flashMode == FlashMode.TORCH)
        }
    }

    fun setZoomRatio(ratio: Float) {
        val cam = camera ?: return
        val clamped = ratio.coerceIn(_zoomRange.value.start, _zoomRange.value.endInclusive)
        cam.cameraControl.setZoomRatio(clamped)
        _zoomRatio.value = clamped
    }

    fun setExposureCompensation(index: Int) {
        val cam = camera ?: return
        val clamped = index.coerceIn(_evRange.value.first, _evRange.value.last)
        cam.cameraControl.setExposureCompensationIndex(clamped)
        _evIndex.value = clamped
    }

    fun tapToFocus(
        normX: Float,
        normY: Float,
        lockAeAf: Boolean
    ) {
        val cam = camera ?: return
        val pv = currentPreviewView ?: return
        if (pv.width <= 0 || pv.height <= 0) return

        val factory = pv.meteringPointFactory
        val point = factory.createPoint(normX * pv.width, normY * pv.height)
        val builder = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
        )
        if (lockAeAf) {
            builder.disableAutoCancel()
        } else {
            builder.setAutoCancelDuration(3, TimeUnit.SECONDS)
        }
        cam.cameraControl.startFocusAndMetering(builder.build())
    }

    private fun mapImageCaptureFlash(mode: FlashMode): Int {
        return when (mode) {
            FlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
            FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
            FlashMode.ON, FlashMode.TORCH -> ImageCapture.FLASH_MODE_ON
        }
    }
}
