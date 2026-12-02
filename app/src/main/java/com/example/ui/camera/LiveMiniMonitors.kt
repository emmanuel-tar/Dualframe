package com.example.ui.camera

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.domain.math.FrameGeometry
import com.example.domain.model.FrameKind
import com.example.domain.model.NormalizedFrame
import com.example.ui.theme.HudScrim
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.LandscapeSkyBlue
import com.example.ui.theme.PortraitAmber
import com.example.ui.theme.StudioBlack
import com.example.ui.theme.StudioOutline

@Composable
fun LiveMiniMonitors(
    liveBitmap: Bitmap?,
    landscapeFrame: NormalizedFrame,
    portraitFrame: NormalizedFrame,
    sensorAspect: Float,
    activeFrameKind: FrameKind,
    onSelectFrame: (FrameKind) -> Unit,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(liveBitmap) { liveBitmap?.asImageBitmap() }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = modifier
            .background(HudScrim, RoundedCornerShape(12.dp))
            .border(1.dp, StudioOutline, RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        MiniMonitorWindow(
            title = "L LIVE",
            presetLabel = landscapeFrame.presetLabel,
            frame = landscapeFrame,
            sensorAspect = sensorAspect,
            imageBitmap = imageBitmap,
            accentColor = LandscapeSkyBlue,
            isSelected = activeFrameKind == FrameKind.LANDSCAPE,
            modifier = Modifier
                .width(96.dp)
                .testTag("mini_monitor_l")
                .clickable { onSelectFrame(FrameKind.LANDSCAPE) }
        )
        MiniMonitorWindow(
            title = "P LIVE",
            presetLabel = portraitFrame.presetLabel,
            frame = portraitFrame,
            sensorAspect = sensorAspect,
            imageBitmap = imageBitmap,
            accentColor = PortraitAmber,
            isSelected = activeFrameKind == FrameKind.PORTRAIT,
            modifier = Modifier
                .width(64.dp)
                .testTag("mini_monitor_p")
                .clickable { onSelectFrame(FrameKind.PORTRAIT) }
        )
    }
}

@Composable
private fun MiniMonitorWindow(
    title: String,
    presetLabel: String,
    frame: NormalizedFrame,
    sensorAspect: Float,
    imageBitmap: androidx.compose.ui.graphics.ImageBitmap?,
    accentColor: Color,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val displayAspect = frame.pixelAspect(sensorAspect).coerceIn(0.45f, 2.4f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = presetLabel,
                style = MaterialTheme.typography.labelSmall,
                color = HudTextPrimary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .aspectRatio(displayAspect)
                .clip(RoundedCornerShape(6.dp))
                .background(StudioBlack)
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) accentColor else accentColor.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(6.dp)
                )
        ) {
            if (imageBitmap != null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cropRect = FrameGeometry.toPixelRect(
                        frame = frame,
                        imageWidth = imageBitmap.width,
                        imageHeight = imageBitmap.height
                    )
                    drawImage(
                        image = imageBitmap,
                        srcOffset = IntOffset(cropRect.left, cropRect.top),
                        srcSize = IntSize(cropRect.width().coerceAtLeast(2), cropRect.height().coerceAtLeast(2)),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))
                    )
                }
            }
        }
    }
}
