package com.example.domain.model

import android.hardware.camera2.CaptureRequest
import android.net.Uri

enum class CaptureMode {
    PHOTO,
    VIDEO
}

enum class FlashMode(val label: String) {
    OFF("Off"),
    AUTO("Auto"),
    ON("On"),
    TORCH("Torch")
}

enum class TimerOption(val seconds: Int, val label: String) {
    OFF(0, "Off"),
    SEC_3(3, "3s"),
    SEC_5(5, "5s"),
    SEC_10(10, "10s")
}

enum class GridMode(val label: String) {
    OFF("Off"),
    THIRDS("3x3"),
    GOLDEN("Golden"),
    CROSSHAIR("Cross")
}

enum class VideoResolution(val label: String, val shortLabel: String, val heightPx: Int) {
    UHD_4K("4K UHD", "4K", 2160),
    FHD_1080P("1080p FHD", "1080p", 1080),
    HD_720P("720p HD", "720p", 720)
}

enum class VideoFps(val fps: Int, val label: String) {
    FPS_30(30, "30fps"),
    FPS_60(60, "60fps")
}

enum class WhiteBalancePreset(val label: String, val awbMode: Int) {
    AUTO("AWB", CaptureRequest.CONTROL_AWB_MODE_AUTO),
    DAYLIGHT("Day", CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT),
    CLOUDY("Cloudy", CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT),
    TUNGSTEN("Tungsten", CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT),
    FLUORESCENT("Fluores", CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT),
    SHADE("Shade", CaptureRequest.CONTROL_AWB_MODE_SHADE)
}

enum class SaveBehavior(val label: String, val description: String) {
    ASK("Ask on Review", "Inspect both L & P frames before saving"),
    BOTH("Save Both", "Automatically save L & P to gallery"),
    L_ONLY("Landscape Only", "Save only the Landscape crop"),
    P_ONLY("Portrait Only", "Save only the Portrait crop")
}

data class AppSettings(
    val defaultLandscapePreset: LandscapePreset = LandscapePreset.RATIO_16_9,
    val defaultPortraitPreset: PortraitPreset = PortraitPreset.RATIO_9_16,
    val saveBehavior: SaveBehavior = SaveBehavior.ASK,
    val maskOpacity: Float = 0.62f,
    val snapGuidesEnabled: Boolean = true,
    val lockWhileRecording: Boolean = true,
    val mirrorFrontCamera: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val defaultGridMode: GridMode = GridMode.THIRDS,
    val defaultResolution: VideoResolution = VideoResolution.FHD_1080P,
    val defaultFps: VideoFps = VideoFps.FPS_30
)

data class FocusReticleState(
    val normX: Float,
    val normY: Float,
    val locked: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class RecordingState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedMs: Long = 0L
)

data class VideoProcessingState(
    val isProcessing: Boolean = false,
    val stageLabel: String = "",
    val progress: Float = 0f
)

data class DualCaptureResult(
    val id: String,
    val isVideo: Boolean,
    val baseName: String,
    val landscapeUri: Uri?,
    val portraitUri: Uri?,
    val landscapeFilePath: String? = null,
    val portraitFilePath: String? = null,
    val landscapePresetLabel: String,
    val portraitPresetLabel: String,
    val landscapeResolution: String,
    val portraitResolution: String,
    val savedToGallery: Boolean
)

enum class GalleryFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos")
}

data class GalleryPairItem(
    val baseName: String,
    val timestampMs: Long,
    val isVideo: Boolean,
    val landscapeUri: Uri?,
    val portraitUri: Uri?,
    val landscapeSizeBytes: Long = 0L,
    val portraitSizeBytes: Long = 0L,
    val durationMs: Long = 0L
)
