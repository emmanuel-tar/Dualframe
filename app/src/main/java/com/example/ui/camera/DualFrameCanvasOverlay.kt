package com.example.ui.camera

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.domain.model.FocusReticleState
import com.example.domain.model.FrameHandle
import com.example.domain.model.FrameKind
import com.example.domain.model.GridMode
import com.example.domain.model.NormalizedFrame
import com.example.domain.model.SnapGuideState
import com.example.ui.theme.HudScrim
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.LandscapeSkyBlue
import com.example.ui.theme.LevelEmerald
import com.example.ui.theme.PortraitAmber
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private enum class DragInteractionMode {
    NONE,
    MOVE_FRAME,
    RESIZE_HANDLE,
    PINCH_FRAME
}

@Composable
fun DualFrameCanvasOverlay(
    landscapeFrame: NormalizedFrame,
    portraitFrame: NormalizedFrame,
    activeFrameKind: FrameKind,
    snapGuides: SnapGuideState,
    gridMode: GridMode,
    maskOpacity: Float,
    rollDegrees: Float,
    focusReticle: FocusReticleState?,
    hapticsEnabled: Boolean,
    isEditingLocked: Boolean,
    onSelectFrame: (FrameKind) -> Unit,
    onMoveFrame: (FrameKind, Float, Float) -> Unit,
    onEndMove: () -> Unit,
    onResizeHandle: (FrameKind, FrameHandle, Float, Float) -> Unit,
    onPinchResize: (Float) -> Unit,
    onDoubleTapFrame: (FrameKind) -> Unit,
    onTapToFocus: (Float, Float, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val handleHitRadiusPx = with(density) { 24.dp.toPx() } // 48dp diameter touch target

    val currentL by rememberUpdatedState(landscapeFrame)
    val currentP by rememberUpdatedState(portraitFrame)
    val currentActive by rememberUpdatedState(activeFrameKind)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val currentLocked by rememberUpdatedState(isEditingLocked)

    var lastTapTimeMs by remember { mutableStateOf(0L) }
    var lastTapKind by remember { mutableStateOf<FrameKind?>(null) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val viewW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val viewH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("dual_frame_overlay")
                .pointerInput(viewW, viewH) {
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        val downPos = firstDown.position
                        val downTime = System.currentTimeMillis()
                        var totalMoved = 0f
                        var interactionMode = DragInteractionMode.NONE
                        var targetKind: FrameKind? = null
                        var targetHandle: FrameHandle? = null

                        val activeFrame = if (currentActive == FrameKind.LANDSCAPE) currentL else currentP
                        val otherFrame = if (currentActive == FrameKind.LANDSCAPE) currentP else currentL

                        // 1. Check 8 handles on active frame first (48dp touch target)
                        if (!currentLocked && !activeFrame.positionLocked) {
                            targetHandle = hitTestHandle(downPos, activeFrame, viewW, viewH, handleHitRadiusPx)
                            if (targetHandle != null) {
                                interactionMode = DragInteractionMode.RESIZE_HANDLE
                                targetKind = activeFrame.kind
                            }
                        }

                        // 2. Check inside active frame, then inside other frame
                        if (interactionMode == DragInteractionMode.NONE) {
                            when {
                                isInsideFrame(downPos, activeFrame, viewW, viewH) -> {
                                    interactionMode = DragInteractionMode.MOVE_FRAME
                                    targetKind = activeFrame.kind
                                }
                                isInsideFrame(downPos, otherFrame, viewW, viewH) -> {
                                    interactionMode = DragInteractionMode.MOVE_FRAME
                                    targetKind = otherFrame.kind
                                    onSelectFrame(otherFrame.kind)
                                    if (currentHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }

                        var prevPointerCount = 1
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break

                            if (pressed.size >= 2) {
                                // Two-finger pinch-to-resize active frame
                                if (!currentLocked) {
                                    interactionMode = DragInteractionMode.PINCH_FRAME
                                    val zoom = event.calculateZoom()
                                    if (abs(zoom - 1f) > 0.002f) {
                                        onPinchResize(zoom)
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                                prevPointerCount = pressed.size
                                continue
                            }

                            if (prevPointerCount >= 2 && pressed.size == 1) {
                                prevPointerCount = 1
                                continue
                            }

                            val change = pressed.first()
                            val delta = change.positionChange()
                            totalMoved += hypot(delta.x, delta.y)

                            if (totalMoved > 6f && !currentLocked) {
                                val dxNorm = delta.x / viewW
                                val dyNorm = delta.y / viewH
                                when (interactionMode) {
                                    DragInteractionMode.RESIZE_HANDLE -> {
                                        val k = targetKind
                                        val h = targetHandle
                                        if (k != null && h != null) {
                                            onResizeHandle(k, h, dxNorm, dyNorm)
                                            change.consume()
                                        }
                                    }
                                    DragInteractionMode.MOVE_FRAME -> {
                                        val k = targetKind
                                        if (k != null) {
                                            onMoveFrame(k, dxNorm, dyNorm)
                                            change.consume()
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                        }

                        onEndMove()

                        val elapsed = System.currentTimeMillis() - downTime
                        if (totalMoved < 14f) {
                            val tappedKind = targetKind
                            if (tappedKind != null) {
                                val isDoubleTap = (downTime - lastTapTimeMs) < 320L && lastTapKind == tappedKind
                                if (isDoubleTap) {
                                    onDoubleTapFrame(tappedKind)
                                    if (currentHaptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    lastTapTimeMs = 0L
                                    lastTapKind = null
                                } else {
                                    onSelectFrame(tappedKind)
                                    lastTapTimeMs = downTime
                                    lastTapKind = tappedKind
                                }
                            } else {
                                // Outside both frames -> Tap-to-Focus or Long-Press AE/AF lock
                                val lockAeAf = elapsed > 450L
                                onTapToFocus(
                                    (downPos.x / viewW).coerceIn(0f, 1f),
                                    (downPos.y / viewH).coerceIn(0f, 1f),
                                    lockAeAf
                                )
                                if (currentHaptics) {
                                    haptic.performHapticFeedback(
                                        if (lockAeAf) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
                                    )
                                }
                            }
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // 1. Dual-cutout mask: everything inside L or P stays 100% bright
                val lRect = frameToRect(landscapeFrame, w, h)
                val pRect = frameToRect(portraitFrame, w, h)

                val fullPath = Path().apply { addRect(Rect(0f, 0f, w, h)) }
                val lPath = Path().apply { addRect(lRect) }
                val pPath = Path().apply { addRect(pRect) }
                val afterL = Path.combine(PathOperation.Difference, fullPath, lPath)
                val maskedPath = Path.combine(PathOperation.Difference, afterL, pPath)

                drawPath(
                    path = maskedPath,
                    color = Color.Black.copy(alpha = maskOpacity)
                )

                // 2. Grid lines inside active frame
                val activeRect = if (activeFrameKind == FrameKind.LANDSCAPE) lRect else pRect
                drawCompositionGrid(activeRect, gridMode)

                // 3. Snap alignment guides
                if (snapGuides.hasAnySnap) {
                    drawSnapGuides(snapGuides, w, h)
                }

                // 4. Draw inactive frame first, then active frame on top
                if (activeFrameKind == FrameKind.LANDSCAPE) {
                    drawFrameOutline(portraitFrame, pRect, PortraitAmber, isActive = false)
                    drawFrameOutline(landscapeFrame, lRect, LandscapeSkyBlue, isActive = true)
                } else {
                    drawFrameOutline(landscapeFrame, lRect, LandscapeSkyBlue, isActive = false)
                    drawFrameOutline(portraitFrame, pRect, PortraitAmber, isActive = true)
                }

                // 5. Sensor Horizon Level indicator at center
                drawHorizonLevel(rollDegrees, w, h)

                // 6. Tap-to-Focus reticle
                if (focusReticle != null) {
                    drawFocusReticle(focusReticle, w, h)
                }
            }

            // Frame floating badges ("L 16:9", "P 9:16") with lock indicators
            FrameBadgeChip(
                frame = landscapeFrame,
                labelPrefix = "L",
                accentColor = LandscapeSkyBlue,
                isActive = activeFrameKind == FrameKind.LANDSCAPE,
                containerW = viewW,
                containerH = viewH
            )
            FrameBadgeChip(
                frame = portraitFrame,
                labelPrefix = "P",
                accentColor = PortraitAmber,
                isActive = activeFrameKind == FrameKind.PORTRAIT,
                containerW = viewW,
                containerH = viewH
            )

            // Horizon degrees badge when near-center or tilted
            val isLevel = abs(rollDegrees) <= 1.2f
            AnimatedVisibility(
                visible = true,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(HudScrim, RoundedCornerShape(99.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (isLevel) "0.0° LEVEL" else String.format("%.1f°", rollDegrees),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isLevel) LevelEmerald else HudTextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun FrameBadgeChip(
    frame: NormalizedFrame,
    labelPrefix: String,
    accentColor: Color,
    isActive: Boolean,
    containerW: Float,
    containerH: Float
) {
    val leftPx = (frame.x * containerW).roundToInt() + 10
    val topPx = (frame.y * containerH).roundToInt() + 10
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .offset { IntOffset(leftPx, topPx) }
            .background(
                color = if (isActive) accentColor else HudScrim,
                shape = RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Text(
            text = "$labelPrefix • ${frame.presetLabel}",
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) Color.Black else accentColor
        )
        if (frame.positionLocked || frame.aspectLocked) {
            Spacer(modifier = Modifier.width(4.dp))
            if (frame.positionLocked) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Position Locked",
                    tint = if (isActive) Color.Black else accentColor,
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

private fun frameToRect(frame: NormalizedFrame, w: Float, h: Float): Rect {
    return Rect(
        left = frame.x * w,
        top = frame.y * h,
        right = (frame.x + frame.width) * w,
        bottom = (frame.y + frame.height) * h
    )
}

private fun isInsideFrame(pos: Offset, frame: NormalizedFrame, w: Float, h: Float): Boolean {
    val rect = frameToRect(frame, w, h)
    return pos.x in rect.left..rect.right && pos.y in rect.top..rect.bottom
}

private fun hitTestHandle(
    pos: Offset,
    frame: NormalizedFrame,
    w: Float,
    h: Float,
    hitRadiusPx: Float
): FrameHandle? {
    val r = frameToRect(frame, w, h)
    val candidates = listOf(
        FrameHandle.TOP_LEFT to Offset(r.left, r.top),
        FrameHandle.TOP_RIGHT to Offset(r.right, r.top),
        FrameHandle.BOTTOM_RIGHT to Offset(r.right, r.bottom),
        FrameHandle.BOTTOM_LEFT to Offset(r.left, r.bottom),
        FrameHandle.TOP to Offset(r.center.x, r.top),
        FrameHandle.RIGHT to Offset(r.right, r.center.y),
        FrameHandle.BOTTOM to Offset(r.center.x, r.bottom),
        FrameHandle.LEFT to Offset(r.left, r.center.y)
    )
    var bestHandle: FrameHandle? = null
    var bestDist = hitRadiusPx
    for ((handle, center) in candidates) {
        val dist = hypot(pos.x - center.x, pos.y - center.y)
        if (dist <= bestDist) {
            bestDist = dist
            bestHandle = handle
        }
    }
    return bestHandle
}

private fun DrawScope.drawFrameOutline(
    frame: NormalizedFrame,
    rect: Rect,
    color: Color,
    isActive: Boolean
) {
    val strokeWidth = if (isActive) 2.5.dp.toPx() else 1.5.dp.toPx()
    val alpha = if (isActive) 1f else 0.72f
    val borderColor = color.copy(alpha = alpha)

    drawRect(
        color = borderColor,
        topLeft = rect.topLeft,
        size = rect.size,
        style = Stroke(width = strokeWidth)
    )

    if (!isActive) return

    // 8 precision handles (4 corner brackets + 4 edge pills)
    val cornerLen = min(16.dp.toPx(), min(rect.width, rect.height) * 0.25f)
    val handleStroke = 4.dp.toPx()

    // Corners
    // Top-left
    drawLine(color, rect.topLeft, rect.topLeft + Offset(cornerLen, 0f), strokeWidth = handleStroke)
    drawLine(color, rect.topLeft, rect.topLeft + Offset(0f, cornerLen), strokeWidth = handleStroke)
    // Top-right
    drawLine(color, rect.topRight, rect.topRight + Offset(-cornerLen, 0f), strokeWidth = handleStroke)
    drawLine(color, rect.topRight, rect.topRight + Offset(0f, cornerLen), strokeWidth = handleStroke)
    // Bottom-right
    drawLine(color, rect.bottomRight, rect.bottomRight + Offset(-cornerLen, 0f), strokeWidth = handleStroke)
    drawLine(color, rect.bottomRight, rect.bottomRight + Offset(0f, -cornerLen), strokeWidth = handleStroke)
    // Bottom-left
    drawLine(color, rect.bottomLeft, rect.bottomLeft + Offset(cornerLen, 0f), strokeWidth = handleStroke)
    drawLine(color, rect.bottomLeft, rect.bottomLeft + Offset(0f, -cornerLen), strokeWidth = handleStroke)

    // 4 Edge mid-handles
    val pillW = 18.dp.toPx()
    val pillThick = 4.5.dp.toPx()
    val cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
    if (!frame.positionLocked) {
        drawRoundRect(
            color = color,
            topLeft = Offset(rect.center.x - pillW / 2f, rect.top - pillThick / 2f),
            size = Size(pillW, pillThick),
            cornerRadius = cornerRadius
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(rect.center.x - pillW / 2f, rect.bottom - pillThick / 2f),
            size = Size(pillW, pillThick),
            cornerRadius = cornerRadius
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(rect.left - pillThick / 2f, rect.center.y - pillW / 2f),
            size = Size(pillThick, pillW),
            cornerRadius = cornerRadius
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(rect.right - pillThick / 2f, rect.center.y - pillW / 2f),
            size = Size(pillThick, pillW),
            cornerRadius = cornerRadius
        )
    }
}

private fun DrawScope.drawCompositionGrid(rect: Rect, gridMode: GridMode) {
    if (gridMode == GridMode.OFF) return
    val lineColor = Color.White.copy(alpha = 0.28f)
    val stroke = 0.8.dp.toPx()

    when (gridMode) {
        GridMode.THIRDS -> {
            for (i in 1..2) {
                val x = rect.left + rect.width * (i / 3f)
                val y = rect.top + rect.height * (i / 3f)
                drawLine(lineColor, Offset(x, rect.top), Offset(x, rect.bottom), stroke)
                drawLine(lineColor, Offset(rect.left, y), Offset(rect.right, y), stroke)
            }
        }
        GridMode.GOLDEN -> {
            val phi1 = 0.382f
            val phi2 = 0.618f
            listOf(phi1, phi2).forEach { f ->
                val x = rect.left + rect.width * f
                val y = rect.top + rect.height * f
                drawLine(lineColor, Offset(x, rect.top), Offset(x, rect.bottom), stroke)
                drawLine(lineColor, Offset(rect.left, y), Offset(rect.right, y), stroke)
            }
        }
        GridMode.CROSSHAIR -> {
            val cx = rect.center.x
            val cy = rect.center.y
            val arm = min(rect.width, rect.height) * 0.08f
            drawLine(lineColor.copy(alpha = 0.6f), Offset(cx - arm, cy), Offset(cx + arm, cy), 1.4.dp.toPx())
            drawLine(lineColor.copy(alpha = 0.6f), Offset(cx, cy - arm), Offset(cx, cy + arm), 1.4.dp.toPx())
            drawCircle(lineColor.copy(alpha = 0.45f), radius = arm * 0.45f, center = Offset(cx, cy), style = Stroke(1.dp.toPx()))
        }
        GridMode.OFF -> Unit
    }
}

private fun DrawScope.drawSnapGuides(guides: SnapGuideState, w: Float, h: Float) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
    val color = Color.White.copy(alpha = 0.85f)
    val stroke = 1.2.dp.toPx()

    if (guides.snapCenterX) drawLine(color, Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), stroke, pathEffect = dash)
    if (guides.snapCenterY) drawLine(color, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), stroke, pathEffect = dash)
    if (guides.snapLeftThird) drawLine(color, Offset(w / 3f, 0f), Offset(w / 3f, h), stroke, pathEffect = dash)
    if (guides.snapRightThird) drawLine(color, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), stroke, pathEffect = dash)
    if (guides.snapTopThird) drawLine(color, Offset(0f, h / 3f), Offset(w, h / 3f), stroke, pathEffect = dash)
    if (guides.snapBottomThird) drawLine(color, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), stroke, pathEffect = dash)
}

private fun DrawScope.drawHorizonLevel(rollDegrees: Float, w: Float, h: Float) {
    val isLevel = abs(rollDegrees) <= 1.2f
    val color = if (isLevel) LevelEmerald else Color.White.copy(alpha = 0.55f)
    val cx = w / 2f
    val cy = h / 2f
    val halfLine = 26.dp.toPx()

    // Fixed reference ticks
    drawLine(Color.White.copy(alpha = 0.35f), Offset(cx - halfLine - 8.dp.toPx(), cy), Offset(cx - halfLine, cy), 1.5.dp.toPx())
    drawLine(Color.White.copy(alpha = 0.35f), Offset(cx + halfLine, cy), Offset(cx + halfLine + 8.dp.toPx(), cy), 1.5.dp.toPx())

    rotate(degrees = -rollDegrees, pivot = Offset(cx, cy)) {
        drawLine(
            color = color,
            start = Offset(cx - halfLine * 0.75f, cy),
            end = Offset(cx + halfLine * 0.75f, cy),
            strokeWidth = if (isLevel) 2.2.dp.toPx() else 1.5.dp.toPx()
        )
    }
}

private fun DrawScope.drawFocusReticle(focus: FocusReticleState, w: Float, h: Float) {
    val center = Offset(focus.normX * w, focus.normY * h)
    val color = if (focus.locked) PortraitAmber else Color.White
    val radius = 26.dp.toPx()
    drawCircle(
        color = color,
        radius = radius,
        center = center,
        style = Stroke(width = 1.8.dp.toPx())
    )
    drawCircle(
        color = color.copy(alpha = 0.85f),
        radius = 3.dp.toPx(),
        center = center
    )
}
