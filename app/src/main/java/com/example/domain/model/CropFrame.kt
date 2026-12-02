package com.example.domain.model

enum class FrameKind {
    LANDSCAPE,
    PORTRAIT
}

enum class LandscapePreset(val label: String, val aspectRatio: Float?) {
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_3_2("3:2", 3f / 2f),
    RATIO_4_3("4:3", 4f / 3f),
    RATIO_21_9("21:9", 21f / 9f),
    FULL("Full", null),
    FREE("Free", null)
}

enum class PortraitPreset(val label: String, val aspectRatio: Float?) {
    RATIO_9_16("9:16", 9f / 16f),
    RATIO_4_5("4:5", 4f / 5f),
    RATIO_3_4("3:4", 3f / 4f),
    RATIO_1_1("1:1", 1f),
    FREE("Free", null)
}

enum class FrameHandle {
    TOP_LEFT,
    TOP,
    TOP_RIGHT,
    RIGHT,
    BOTTOM_RIGHT,
    BOTTOM,
    BOTTOM_LEFT,
    LEFT
}

data class NormalizedFrame(
    val kind: FrameKind,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val aspectLocked: Boolean = true,
    val positionLocked: Boolean = false,
    val landscapePreset: LandscapePreset = LandscapePreset.RATIO_16_9,
    val portraitPreset: PortraitPreset = PortraitPreset.RATIO_9_16,
    val lockedPixelAspect: Float? = null
) {
    val centerX: Float get() = x + width / 2f
    val centerY: Float get() = y + height / 2f
    val right: Float get() = x + width
    val bottom: Float get() = y + height

    val presetLabel: String
        get() = when (kind) {
            FrameKind.LANDSCAPE -> landscapePreset.label
            FrameKind.PORTRAIT -> portraitPreset.label
        }

    fun pixelAspect(sensorAspect: Float): Float {
        return if (sensorAspect > 0f) (width / height) * sensorAspect else 1f
    }
}

data class SnapGuideState(
    val snapCenterX: Boolean = false,
    val snapCenterY: Boolean = false,
    val snapLeftThird: Boolean = false,
    val snapRightThird: Boolean = false,
    val snapTopThird: Boolean = false,
    val snapBottomThird: Boolean = false
) {
    val hasAnySnap: Boolean
        get() = snapCenterX || snapCenterY || snapLeftThird || snapRightThird || snapTopThird || snapBottomThird
}

data class Media3CropBounds(
    val left: Float,
    val right: Float,
    val bottom: Float,
    val top: Float
)
