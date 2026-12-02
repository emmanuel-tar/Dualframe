package com.example.domain.math

import android.graphics.Rect
import com.example.domain.model.FrameHandle
import com.example.domain.model.FrameKind
import com.example.domain.model.LandscapePreset
import com.example.domain.model.Media3CropBounds
import com.example.domain.model.NormalizedFrame
import com.example.domain.model.PortraitPreset
import com.example.domain.model.SnapGuideState
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object FrameGeometry {
    const val MIN_NORM_SIZE = 0.14f
    private const val SNAP_THRESHOLD = 0.018f

    fun createDefaultLandscape(
        preset: LandscapePreset,
        sensorAspect: Float
    ): NormalizedFrame {
        if (preset == LandscapePreset.FULL) {
            return NormalizedFrame(
                kind = FrameKind.LANDSCAPE,
                x = 0f,
                y = 0f,
                width = 1f,
                height = 1f,
                aspectLocked = false,
                positionLocked = false,
                landscapePreset = preset,
                lockedPixelAspect = null
            )
        }
        val safeSensorAspect = sensorAspect.coerceAtLeast(0.25f)
        val targetAspect = preset.aspectRatio ?: (16f / 9f)
        val (w, h) = fitCenteredBox(
            targetPixelAspect = targetAspect,
            sensorAspect = safeSensorAspect,
            preferredFill = 0.86f
        )
        return NormalizedFrame(
            kind = FrameKind.LANDSCAPE,
            x = (1f - w) / 2f,
            y = (1f - h) / 2f,
            width = w,
            height = h,
            aspectLocked = preset != LandscapePreset.FREE,
            positionLocked = false,
            landscapePreset = preset,
            lockedPixelAspect = preset.aspectRatio
        )
    }

    fun createDefaultPortrait(
        preset: PortraitPreset,
        sensorAspect: Float
    ): NormalizedFrame {
        val safeSensorAspect = sensorAspect.coerceAtLeast(0.25f)
        val targetAspect = preset.aspectRatio ?: (9f / 16f)
        val (w, h) = fitCenteredBox(
            targetPixelAspect = targetAspect,
            sensorAspect = safeSensorAspect,
            preferredFill = 0.86f
        )
        return NormalizedFrame(
            kind = FrameKind.PORTRAIT,
            x = (1f - w) / 2f,
            y = (1f - h) / 2f,
            width = w,
            height = h,
            aspectLocked = preset != PortraitPreset.FREE,
            positionLocked = false,
            portraitPreset = preset,
            lockedPixelAspect = preset.aspectRatio
        )
    }

    fun applyLandscapePreset(
        current: NormalizedFrame,
        preset: LandscapePreset,
        sensorAspect: Float
    ): NormalizedFrame {
        if (preset == LandscapePreset.FULL) {
            return current.copy(
                x = 0f,
                y = 0f,
                width = 1f,
                height = 1f,
                aspectLocked = false,
                landscapePreset = preset,
                lockedPixelAspect = null
            )
        }
        if (preset == LandscapePreset.FREE) {
            return current.copy(
                aspectLocked = false,
                landscapePreset = preset,
                lockedPixelAspect = null
            )
        }
        val targetAspect = preset.aspectRatio ?: (16f / 9f)
        return resizeToAspectAroundCenter(
            current = current,
            targetPixelAspect = targetAspect,
            sensorAspect = sensorAspect
        ).copy(
            aspectLocked = true,
            landscapePreset = preset,
            lockedPixelAspect = targetAspect
        )
    }

    fun applyPortraitPreset(
        current: NormalizedFrame,
        preset: PortraitPreset,
        sensorAspect: Float
    ): NormalizedFrame {
        if (preset == PortraitPreset.FREE) {
            return current.copy(
                aspectLocked = false,
                portraitPreset = preset,
                lockedPixelAspect = null
            )
        }
        val targetAspect = preset.aspectRatio ?: (9f / 16f)
        return resizeToAspectAroundCenter(
            current = current,
            targetPixelAspect = targetAspect,
            sensorAspect = sensorAspect
        ).copy(
            aspectLocked = true,
            portraitPreset = preset,
            lockedPixelAspect = targetAspect
        )
    }

    fun toggleAspectLock(frame: NormalizedFrame, sensorAspect: Float): NormalizedFrame {
        val nextLocked = !frame.aspectLocked
        return if (nextLocked) {
            frame.copy(
                aspectLocked = true,
                lockedPixelAspect = frame.pixelAspect(sensorAspect)
            )
        } else {
            when (frame.kind) {
                FrameKind.LANDSCAPE -> frame.copy(
                    aspectLocked = false,
                    landscapePreset = LandscapePreset.FREE,
                    lockedPixelAspect = null
                )
                FrameKind.PORTRAIT -> frame.copy(
                    aspectLocked = false,
                    portraitPreset = PortraitPreset.FREE,
                    lockedPixelAspect = null
                )
            }
        }
    }

    fun centerFrame(frame: NormalizedFrame): NormalizedFrame {
        if (frame.positionLocked) return frame
        return frame.copy(
            x = ((1f - frame.width) / 2f).coerceIn(0f, 1f - frame.width),
            y = ((1f - frame.height) / 2f).coerceIn(0f, 1f - frame.height)
        )
    }

    fun moveFrameWithSnap(
        frame: NormalizedFrame,
        dxNorm: Float,
        dyNorm: Float,
        snapEnabled: Boolean
    ): Pair<NormalizedFrame, SnapGuideState> {
        if (frame.positionLocked) return frame to SnapGuideState()

        val maxX = (1f - frame.width).coerceAtLeast(0f)
        val maxY = (1f - frame.height).coerceAtLeast(0f)
        var newX = (frame.x + dxNorm).coerceIn(0f, maxX)
        var newY = (frame.y + dyNorm).coerceIn(0f, maxY)

        if (!snapEnabled) {
            return frame.copy(x = newX, y = newY) to SnapGuideState()
        }

        var snapCX = false
        var snapCY = false
        var snapL3 = false
        var snapR3 = false
        var snapT3 = false
        var snapB3 = false

        val cx = newX + frame.width / 2f
        if (abs(cx - 0.5f) < SNAP_THRESHOLD) {
            newX = (0.5f - frame.width / 2f).coerceIn(0f, maxX)
            snapCX = true
        } else if (abs(newX - 1f / 3f) < SNAP_THRESHOLD) {
            newX = (1f / 3f).coerceIn(0f, maxX)
            snapL3 = true
        } else if (abs((newX + frame.width) - 2f / 3f) < SNAP_THRESHOLD) {
            newX = (2f / 3f - frame.width).coerceIn(0f, maxX)
            snapR3 = true
        }

        val cy = newY + frame.height / 2f
        if (abs(cy - 0.5f) < SNAP_THRESHOLD) {
            newY = (0.5f - frame.height / 2f).coerceIn(0f, maxY)
            snapCY = true
        } else if (abs(newY - 1f / 3f) < SNAP_THRESHOLD) {
            newY = (1f / 3f).coerceIn(0f, maxY)
            snapT3 = true
        } else if (abs((newY + frame.height) - 2f / 3f) < SNAP_THRESHOLD) {
            newY = (2f / 3f - frame.height).coerceIn(0f, maxY)
            snapB3 = true
        }

        return frame.copy(x = newX, y = newY) to SnapGuideState(
            snapCenterX = snapCX,
            snapCenterY = snapCY,
            snapLeftThird = snapL3,
            snapRightThird = snapR3,
            snapTopThird = snapT3,
            snapBottomThird = snapB3
        )
    }

    fun resizeByHandle(
        frame: NormalizedFrame,
        handle: FrameHandle,
        dxNorm: Float,
        dyNorm: Float,
        sensorAspect: Float
    ): NormalizedFrame {
        if (frame.positionLocked) return frame
        val safeSensorAspect = sensorAspect.coerceAtLeast(0.25f)
        val lockedPixelAspect = if (frame.aspectLocked) {
            frame.lockedPixelAspect ?: frame.pixelAspect(safeSensorAspect)
        } else null

        if (lockedPixelAspect == null) {
            return resizeFree(frame, handle, dxNorm, dyNorm)
        }

        val normAspect = (lockedPixelAspect / safeSensorAspect).coerceIn(0.15f, 6.0f)
        val minW = max(MIN_NORM_SIZE, MIN_NORM_SIZE * normAspect)
        val minH = minW / normAspect

        return when (handle) {
            FrameHandle.BOTTOM_RIGHT -> {
                val anchorX = frame.x
                val anchorY = frame.y
                val maxW = min(1f - anchorX, (1f - anchorY) * normAspect)
                val targetW = ((frame.width + dxNorm) + (frame.height + dyNorm) * normAspect) / 2f
                val w = targetW.coerceIn(minW.coerceAtMost(maxW), maxW)
                val h = w / normAspect
                frame.copy(x = anchorX, y = anchorY, width = w, height = h)
            }
            FrameHandle.TOP_LEFT -> {
                val anchorR = frame.right
                val anchorB = frame.bottom
                val maxW = min(anchorR, anchorB * normAspect)
                val targetW = ((frame.width - dxNorm) + (frame.height - dyNorm) * normAspect) / 2f
                val w = targetW.coerceIn(minW.coerceAtMost(maxW), maxW)
                val h = w / normAspect
                frame.copy(x = anchorR - w, y = anchorB - h, width = w, height = h)
            }
            FrameHandle.TOP_RIGHT -> {
                val anchorX = frame.x
                val anchorB = frame.bottom
                val maxW = min(1f - anchorX, anchorB * normAspect)
                val targetW = ((frame.width + dxNorm) + (frame.height - dyNorm) * normAspect) / 2f
                val w = targetW.coerceIn(minW.coerceAtMost(maxW), maxW)
                val h = w / normAspect
                frame.copy(x = anchorX, y = anchorB - h, width = w, height = h)
            }
            FrameHandle.BOTTOM_LEFT -> {
                val anchorR = frame.right
                val anchorY = frame.y
                val maxW = min(anchorR, (1f - anchorY) * normAspect)
                val targetW = ((frame.width - dxNorm) + (frame.height + dyNorm) * normAspect) / 2f
                val w = targetW.coerceIn(minW.coerceAtMost(maxW), maxW)
                val h = w / normAspect
                frame.copy(x = anchorR - w, y = anchorY, width = w, height = h)
            }
            FrameHandle.RIGHT -> {
                val anchorX = frame.x
                val cy = frame.centerY
                val maxHByCenter = 2f * min(cy, 1f - cy)
                val maxW = min(1f - anchorX, maxHByCenter * normAspect)
                val w = (frame.width + dxNorm).coerceIn(minW.coerceAtMost(maxW), maxW)
                val h = w / normAspect
                frame.copy(x = anchorX, y = (cy - h / 2f).coerceIn(0f, 1f - h), width = w, height = h)
            }
            FrameHandle.LEFT -> {
                val anchorR = frame.right
                val cy = frame.centerY
                val maxHByCenter = 2f * min(cy, 1f - cy)
                val maxW = min(anchorR, maxHByCenter * normAspect)
                val w = (frame.width - dxNorm).coerceIn(minW.coerceAtMost(maxW), maxW)
                val h = w / normAspect
                frame.copy(x = anchorR - w, y = (cy - h / 2f).coerceIn(0f, 1f - h), width = w, height = h)
            }
            FrameHandle.BOTTOM -> {
                val anchorY = frame.y
                val cx = frame.centerX
                val maxWByCenter = 2f * min(cx, 1f - cx)
                val maxH = min(1f - anchorY, maxWByCenter / normAspect)
                val h = (frame.height + dyNorm).coerceIn(minH.coerceAtMost(maxH), maxH)
                val w = h * normAspect
                frame.copy(x = (cx - w / 2f).coerceIn(0f, 1f - w), y = anchorY, width = w, height = h)
            }
            FrameHandle.TOP -> {
                val anchorB = frame.bottom
                val cx = frame.centerX
                val maxWByCenter = 2f * min(cx, 1f - cx)
                val maxH = min(anchorB, maxWByCenter / normAspect)
                val h = (frame.height - dyNorm).coerceIn(minH.coerceAtMost(maxH), maxH)
                val w = h * normAspect
                frame.copy(x = (cx - w / 2f).coerceIn(0f, 1f - w), y = anchorB - h, width = w, height = h)
            }
        }
    }

    fun resizeByPinch(
        frame: NormalizedFrame,
        zoomScale: Float,
        sensorAspect: Float
    ): NormalizedFrame {
        if (frame.positionLocked) return frame
        val safeScale = zoomScale.coerceIn(0.8f, 1.25f)
        val safeSensorAspect = sensorAspect.coerceAtLeast(0.25f)
        val normAspect = if (frame.aspectLocked) {
            ((frame.lockedPixelAspect ?: frame.pixelAspect(safeSensorAspect)) / safeSensorAspect)
                .coerceIn(0.15f, 6.0f)
        } else {
            (frame.width / frame.height).coerceIn(0.15f, 6.0f)
        }

        val minW = max(MIN_NORM_SIZE, MIN_NORM_SIZE * normAspect)
        val maxW = min(1f, 1f * normAspect)
        val newW = (frame.width * safeScale).coerceIn(minW.coerceAtMost(maxW), maxW)
        val newH = (newW / normAspect).coerceIn(MIN_NORM_SIZE, 1f)
        val finalW = (newH * normAspect).coerceIn(MIN_NORM_SIZE, 1f)

        val cx = frame.centerX
        val cy = frame.centerY
        val newX = (cx - finalW / 2f).coerceIn(0f, (1f - finalW).coerceAtLeast(0f))
        val newY = (cy - newH / 2f).coerceIn(0f, (1f - newH).coerceAtLeast(0f))
        return frame.copy(x = newX, y = newY, width = finalW, height = newH)
    }

    fun adjustSizeSlider(
        frame: NormalizedFrame,
        sizeFraction: Float,
        sensorAspect: Float
    ): NormalizedFrame {
        val f = sizeFraction.coerceIn(0f, 1f)
        val safeSensorAspect = sensorAspect.coerceAtLeast(0.25f)
        val normAspect = ((frame.lockedPixelAspect ?: frame.pixelAspect(safeSensorAspect)) / safeSensorAspect)
            .coerceIn(0.15f, 6.0f)
        val minW = max(MIN_NORM_SIZE, MIN_NORM_SIZE * normAspect).coerceAtMost(1f)
        val maxW = min(1f, 1f * normAspect)
        val w = (minW + (maxW - minW) * f).coerceIn(minW, maxW)
        val h = (w / normAspect).coerceIn(MIN_NORM_SIZE, 1f)
        val cx = frame.centerX
        val cy = frame.centerY
        val x = (cx - w / 2f).coerceIn(0f, (1f - w).coerceAtLeast(0f))
        val y = (cy - h / 2f).coerceIn(0f, (1f - h).coerceAtLeast(0f))
        return frame.copy(x = x, y = y, width = w, height = h)
    }

    fun getSizeSliderFraction(frame: NormalizedFrame, sensorAspect: Float): Float {
        val safeSensorAspect = sensorAspect.coerceAtLeast(0.25f)
        val normAspect = ((frame.lockedPixelAspect ?: frame.pixelAspect(safeSensorAspect)) / safeSensorAspect)
            .coerceIn(0.15f, 6.0f)
        val minW = max(MIN_NORM_SIZE, MIN_NORM_SIZE * normAspect).coerceAtMost(1f)
        val maxW = min(1f, 1f * normAspect)
        val span = (maxW - minW).coerceAtLeast(0.001f)
        return ((frame.width - minW) / span).coerceIn(0f, 1f)
    }

    fun adjustPosXSlider(frame: NormalizedFrame, fraction: Float): NormalizedFrame {
        if (frame.positionLocked) return frame
        val maxX = (1f - frame.width).coerceAtLeast(0f)
        return frame.copy(x = (fraction.coerceIn(0f, 1f) * maxX))
    }

    fun adjustPosYSlider(frame: NormalizedFrame, fraction: Float): NormalizedFrame {
        if (frame.positionLocked) return frame
        val maxY = (1f - frame.height).coerceAtLeast(0f)
        return frame.copy(y = (fraction.coerceIn(0f, 1f) * maxY))
    }

    fun getPosXFraction(frame: NormalizedFrame): Float {
        val maxX = (1f - frame.width).coerceAtLeast(0.0001f)
        return if (frame.width >= 0.999f) 0.5f else (frame.x / maxX).coerceIn(0f, 1f)
    }

    fun getPosYFraction(frame: NormalizedFrame): Float {
        val maxY = (1f - frame.height).coerceAtLeast(0.0001f)
        return if (frame.height >= 0.999f) 0.5f else (frame.y / maxY).coerceIn(0f, 1f)
    }

    fun toPixelRect(frame: NormalizedFrame, imageWidth: Int, imageHeight: Int): Rect {
        val left = (frame.x * imageWidth).roundToInt().coerceIn(0, (imageWidth - 2).coerceAtLeast(0))
        val top = (frame.y * imageHeight).roundToInt().coerceIn(0, (imageHeight - 2).coerceAtLeast(0))
        val right = ((frame.x + frame.width) * imageWidth).roundToInt().coerceIn(left + 2, imageWidth)
        val bottom = ((frame.y + frame.height) * imageHeight).roundToInt().coerceIn(top + 2, imageHeight)
        return Rect(left, top, right, bottom)
    }

    fun toMedia3CropBounds(frame: NormalizedFrame): Media3CropBounds {
        val left = (frame.x.coerceIn(0f, 0.95f) * 2f - 1f).coerceIn(-1f, 0.95f)
        val right = ((frame.x + frame.width).coerceIn(frame.x + 0.05f, 1f) * 2f - 1f).coerceIn(left + 0.05f, 1f)
        val top = (1f - frame.y.coerceIn(0f, 0.95f) * 2f).coerceIn(-0.95f, 1f)
        val bottom = (1f - (frame.y + frame.height).coerceIn(frame.y + 0.05f, 1f) * 2f).coerceIn(-1f, top - 0.05f)
        return Media3CropBounds(left = left, right = right, bottom = bottom, top = top)
    }

    private fun resizeFree(
        frame: NormalizedFrame,
        handle: FrameHandle,
        dxNorm: Float,
        dyNorm: Float
    ): NormalizedFrame {
        var l = frame.x
        var t = frame.y
        var r = frame.right
        var b = frame.bottom

        when (handle) {
            FrameHandle.TOP_LEFT -> {
                l = (l + dxNorm).coerceIn(0f, r - MIN_NORM_SIZE)
                t = (t + dyNorm).coerceIn(0f, b - MIN_NORM_SIZE)
            }
            FrameHandle.TOP -> {
                t = (t + dyNorm).coerceIn(0f, b - MIN_NORM_SIZE)
            }
            FrameHandle.TOP_RIGHT -> {
                r = (r + dxNorm).coerceIn(l + MIN_NORM_SIZE, 1f)
                t = (t + dyNorm).coerceIn(0f, b - MIN_NORM_SIZE)
            }
            FrameHandle.RIGHT -> {
                r = (r + dxNorm).coerceIn(l + MIN_NORM_SIZE, 1f)
            }
            FrameHandle.BOTTOM_RIGHT -> {
                r = (r + dxNorm).coerceIn(l + MIN_NORM_SIZE, 1f)
                b = (b + dyNorm).coerceIn(t + MIN_NORM_SIZE, 1f)
            }
            FrameHandle.BOTTOM -> {
                b = (b + dyNorm).coerceIn(t + MIN_NORM_SIZE, 1f)
            }
            FrameHandle.BOTTOM_LEFT -> {
                l = (l + dxNorm).coerceIn(0f, r - MIN_NORM_SIZE)
                b = (b + dyNorm).coerceIn(t + MIN_NORM_SIZE, 1f)
            }
            FrameHandle.LEFT -> {
                l = (l + dxNorm).coerceIn(0f, r - MIN_NORM_SIZE)
            }
        }
        return frame.copy(x = l, y = t, width = r - l, height = b - t)
    }

    private fun resizeToAspectAroundCenter(
        current: NormalizedFrame,
        targetPixelAspect: Float,
        sensorAspect: Float
    ): NormalizedFrame {
        val safeSensorAspect = sensorAspect.coerceAtLeast(0.25f)
        val normAspect = (targetPixelAspect / safeSensorAspect).coerceIn(0.15f, 6.0f)
        val currentArea = (current.width * current.height).coerceIn(0.08f, 0.78f)
        var w = kotlin.math.sqrt(currentArea * normAspect)
        var h = w / normAspect
        if (w > 0.92f) {
            w = 0.92f
            h = w / normAspect
        }
        if (h > 0.92f) {
            h = 0.92f
            w = h * normAspect
        }
        w = w.coerceIn(MIN_NORM_SIZE, 1f)
        h = h.coerceIn(MIN_NORM_SIZE, 1f)
        val newX = (current.centerX - w / 2f).coerceIn(0f, (1f - w).coerceAtLeast(0f))
        val newY = (current.centerY - h / 2f).coerceIn(0f, (1f - h).coerceAtLeast(0f))
        return current.copy(x = newX, y = newY, width = w, height = h)
    }

    private fun fitCenteredBox(
        targetPixelAspect: Float,
        sensorAspect: Float,
        preferredFill: Float
    ): Pair<Float, Float> {
        val normAspect = (targetPixelAspect / sensorAspect).coerceIn(0.15f, 6.0f)
        var w: Float
        var h: Float
        if (normAspect >= 1f) {
            w = preferredFill.coerceIn(0.25f, 0.95f)
            h = w / normAspect
            if (h > 0.92f) {
                h = 0.92f
                w = h * normAspect
            }
        } else {
            h = preferredFill.coerceIn(0.25f, 0.92f)
            w = h * normAspect
            if (w > 0.95f) {
                w = 0.95f
                h = w / normAspect
            }
        }
        return w.coerceIn(MIN_NORM_SIZE, 1f) to h.coerceIn(MIN_NORM_SIZE, 1f)
    }
}
