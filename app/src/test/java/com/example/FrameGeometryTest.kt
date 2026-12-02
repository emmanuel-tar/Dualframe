package com.example

import com.example.domain.math.FrameGeometry
import com.example.domain.model.FrameHandle
import com.example.domain.model.LandscapePreset
import com.example.domain.model.PortraitPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameGeometryTest {

    @Test
    fun defaultFramesPreserveTargetPixelAspect() {
        val sensorAspect = 4f / 3f
        val lFrame = FrameGeometry.createDefaultLandscape(LandscapePreset.RATIO_16_9, sensorAspect)
        val pFrame = FrameGeometry.createDefaultPortrait(PortraitPreset.RATIO_9_16, sensorAspect)

        assertEquals(16f / 9f, lFrame.pixelAspect(sensorAspect), 0.02f)
        assertEquals(9f / 16f, pFrame.pixelAspect(sensorAspect), 0.02f)
        assertTrue(lFrame.x >= 0f && lFrame.right <= 1f)
        assertTrue(pFrame.y >= 0f && pFrame.bottom <= 1f)
    }

    @Test
    fun aspectLockedHandleResizeMaintainsAspectAndBounds() {
        val sensorAspect = 16f / 9f
        val pFrame = FrameGeometry.createDefaultPortrait(PortraitPreset.RATIO_9_16, sensorAspect)
        val resized = FrameGeometry.resizeByHandle(
            frame = pFrame,
            handle = FrameHandle.BOTTOM_RIGHT,
            dxNorm = -0.05f,
            dyNorm = -0.10f,
            sensorAspect = sensorAspect
        )

        assertEquals(9f / 16f, resized.pixelAspect(sensorAspect), 0.02f)
        assertTrue(resized.x >= 0f && resized.right <= 1f)
        assertTrue(resized.y >= 0f && resized.bottom <= 1f)
    }

    @Test
    fun magneticSnapSnapsToSensorCenter() {
        val sensorAspect = 4f / 3f
        val pFrame = FrameGeometry.createDefaultPortrait(PortraitPreset.RATIO_4_5, sensorAspect)
            .copy(x = 0.25f, y = 0.06f)
        val targetCenterDx = (0.5f - pFrame.width / 2f) - pFrame.x + 0.005f
        val (moved, guides) = FrameGeometry.moveFrameWithSnap(pFrame, targetCenterDx, 0f, snapEnabled = true)

        assertTrue(guides.snapCenterX)
        assertEquals(0.5f, moved.centerX, 0.002f)
    }

    @Test
    fun media3CropBoundsStayInValidNdcRange() {
        val sensorAspect = 4f / 3f
        val lFrame = FrameGeometry.createDefaultLandscape(LandscapePreset.RATIO_16_9, sensorAspect)
        val bounds = FrameGeometry.toMedia3CropBounds(lFrame)

        assertTrue(bounds.left >= -1f && bounds.left < bounds.right && bounds.right <= 1f)
        assertTrue(bounds.bottom >= -1f && bounds.bottom < bounds.top && bounds.top <= 1f)
    }
}
