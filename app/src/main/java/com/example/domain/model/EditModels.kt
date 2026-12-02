package com.example.domain.model

import android.graphics.ColorMatrix
import android.net.Uri
import kotlin.math.abs

enum class EditFilterPreset(
    val label: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val warmth: Float,
    val grayscale: Boolean = false
) {
    ORIGINAL("Original", 0f, 0f, 0f, 0f, false),
    CINEMA("Cinema", -0.04f, 0.22f, 12f, 0.14f, false),
    VIVID("Vivid", 0.04f, 0.14f, 34f, 0.05f, false),
    WARM("Golden", 0.05f, 0.08f, 14f, 0.30f, false),
    COOL("Arctic", 0.02f, 0.10f, -8f, -0.28f, false),
    NOIR("Noir", 0f, 0.32f, -100f, 0f, true),
    FADE("Fade", 0.08f, -0.14f, -16f, 0.08f, false)
}

enum class EditCropRatio(val label: String, val ratio: Float?) {
    ORIGINAL("Orig", null),
    FREE("Free", null),
    R_16_9("16:9", 16f / 9f),
    R_9_16("9:16", 9f / 16f),
    R_4_5("4:5", 4f / 5f),
    R_1_1("1:1", 1f),
    R_3_2("3:2", 3f / 2f)
}

enum class EditTarget(val label: String) {
    LANDSCAPE("Landscape (L)"),
    PORTRAIT("Portrait (P)"),
    BOTH("Apply to Both")
}

enum class EditToolTab(val label: String) {
    LOOKS("Looks & Color"),
    CROP("Crop & Transform"),
    TRIM("Trim")
}

data class EditParams(
    val preset: EditFilterPreset = EditFilterPreset.ORIGINAL,
    val brightness: Float = 0f,    // -0.45f .. 0.45f
    val contrast: Float = 0f,      // -0.45f .. 0.55f
    val saturation: Float = 0f,    // -100f .. 60f (0f = normal, -100f = grayscale)
    val warmth: Float = 0f,        // -0.4f .. 0.4f
    val rotationDegrees: Int = 0,  // 0, 90, 180, 270
    val flipHorizontal: Boolean = false,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val cropRatio: EditCropRatio = EditCropRatio.ORIGINAL,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val durationMs: Long = 0L
) {
    val hasCrop: Boolean
        get() = cropLeft > 0.005f || cropTop > 0.005f || cropRight < 0.995f || cropBottom < 0.995f

    val hasTrim: Boolean
        get() = durationMs > 0L && (trimStartMs > 50L || (trimEndMs > 0L && trimEndMs < durationMs - 50L))

    val isModified: Boolean
        get() = abs(brightness) > 0.005f ||
            abs(contrast) > 0.005f ||
            abs(saturation) > 0.5f ||
            abs(warmth) > 0.005f ||
            preset.grayscale ||
            rotationDegrees != 0 ||
            flipHorizontal ||
            hasCrop ||
            hasTrim
}

data class EditSessionInput(
    val baseName: String,
    val isVideo: Boolean,
    val landscapeUri: Uri?,
    val portraitUri: Uri?,
    val isImportedMedia: Boolean = false
)

object EditColorUtils {
    fun buildAndroidColorMatrix(params: EditParams): ColorMatrix {
        val result = ColorMatrix()

        // 1. Saturation
        val satScale = if (params.preset.grayscale) {
            0f
        } else {
            (1f + params.saturation / 100f).coerceIn(0f, 2f)
        }
        val satMatrix = ColorMatrix().apply { setSaturation(satScale) }
        result.postConcat(satMatrix)

        // 2. Contrast + Brightness
        val c = (1f + params.contrast).coerceIn(0.4f, 1.8f)
        val cOffset = (-0.5f * c + 0.5f) * 255f
        val bOffset = params.brightness * 255f

        // 3. Warmth (red/blue balance)
        val rScale = (1f + params.warmth * 0.45f).coerceIn(0.6f, 1.4f)
        val bScale = (1f - params.warmth * 0.45f).coerceIn(0.6f, 1.4f)

        val toneMatrix = ColorMatrix(
            floatArrayOf(
                c * rScale, 0f, 0f, 0f, cOffset + bOffset,
                0f, c, 0f, 0f, cOffset + bOffset,
                0f, 0f, c * bScale, 0f, cOffset + bOffset,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(toneMatrix)
        return result
    }
}
