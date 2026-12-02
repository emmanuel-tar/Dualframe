package com.example.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.math.FrameGeometry
import com.example.domain.model.FrameKind
import com.example.domain.model.LandscapePreset
import com.example.domain.model.NormalizedFrame
import com.example.domain.model.PortraitPreset
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.LandscapeSkyBlue
import com.example.ui.theme.PortraitAmber
import com.example.ui.theme.StudioBlack
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import kotlin.math.roundToInt

@Composable
fun AdjustDrawer(
    activeFrame: NormalizedFrame,
    sensorAspect: Float,
    onSelectFrame: (FrameKind) -> Unit,
    onSelectLandscapePreset: (LandscapePreset) -> Unit,
    onSelectPortraitPreset: (PortraitPreset) -> Unit,
    onSizeChange: (Float) -> Unit,
    onPosXChange: (Float) -> Unit,
    onPosYChange: (Float) -> Unit,
    onToggleAspectLock: () -> Unit,
    onTogglePositionLock: () -> Unit,
    onCenterFrame: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (activeFrame.kind == FrameKind.LANDSCAPE) LandscapeSkyBlue else PortraitAmber
    val sizeFrac = FrameGeometry.getSizeSliderFraction(activeFrame, sensorAspect)
    val posXFrac = FrameGeometry.getPosXFraction(activeFrame)
    val posYFrac = FrameGeometry.getPosYFraction(activeFrame)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StudioSurface.copy(alpha = 0.95f))
            .border(1.dp, StudioOutline, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("adjust_drawer")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FrameSwitchPill(
                    label = "Landscape (L)",
                    selected = activeFrame.kind == FrameKind.LANDSCAPE,
                    accent = LandscapeSkyBlue,
                    onClick = { onSelectFrame(FrameKind.LANDSCAPE) },
                    modifier = Modifier.testTag("adjust_tab_l")
                )
                FrameSwitchPill(
                    label = "Portrait (P)",
                    selected = activeFrame.kind == FrameKind.PORTRAIT,
                    accent = PortraitAmber,
                    onClick = { onSelectFrame(FrameKind.PORTRAIT) },
                    modifier = Modifier.testTag("adjust_tab_p")
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleAspectLock,
                    modifier = Modifier.testTag("toggle_aspect_lock")
                ) {
                    Icon(
                        imageVector = Icons.Default.AspectRatio,
                        contentDescription = if (activeFrame.aspectLocked) "Aspect Locked" else "Aspect Free",
                        tint = if (activeFrame.aspectLocked) accent else HudTextSecondary
                    )
                }
                IconButton(
                    onClick = onTogglePositionLock,
                    modifier = Modifier.testTag("toggle_position_lock")
                ) {
                    Icon(
                        imageVector = if (activeFrame.positionLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = if (activeFrame.positionLocked) "Position Locked" else "Position Unlocked",
                        tint = if (activeFrame.positionLocked) accent else HudTextSecondary
                    )
                }
                IconButton(
                    onClick = onCenterFrame,
                    modifier = Modifier.testTag("center_frame_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CenterFocusStrong,
                        contentDescription = "Center Frame",
                        tint = HudTextPrimary
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_adjust_drawer")) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Adjust Drawer",
                        tint = HudTextSecondary
                    )
                }
            }
        }

        // Aspect Ratio Preset Chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp)
        ) {
            if (activeFrame.kind == FrameKind.LANDSCAPE) {
                LandscapePreset.entries.forEach { preset ->
                    val selected = activeFrame.landscapePreset == preset
                    PresetChip(
                        label = preset.label,
                        selected = selected,
                        accent = LandscapeSkyBlue,
                        onClick = { onSelectLandscapePreset(preset) }
                    )
                }
            } else {
                PortraitPreset.entries.forEach { preset ->
                    val selected = activeFrame.portraitPreset == preset
                    PresetChip(
                        label = preset.label,
                        selected = selected,
                        accent = PortraitAmber,
                        onClick = { onSelectPortraitPreset(preset) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        PrecisionSliderRow(
            label = "SIZE",
            valueLabel = "${(activeFrame.width * 100f).roundToInt()}% × ${(activeFrame.height * 100f).roundToInt()}%",
            value = sizeFrac,
            accent = accent,
            onValueChange = onSizeChange,
            testTag = "slider_frame_size"
        )
        PrecisionSliderRow(
            label = "POS X",
            valueLabel = "${(posXFrac * 100f).roundToInt()}%",
            value = posXFrac,
            accent = accent,
            enabled = !activeFrame.positionLocked,
            onValueChange = onPosXChange,
            testTag = "slider_frame_pos_x"
        )
        PrecisionSliderRow(
            label = "POS Y",
            valueLabel = "${(posYFrac * 100f).roundToInt()}%",
            value = posYFrac,
            accent = accent,
            enabled = !activeFrame.positionLocked,
            onValueChange = onPosYChange,
            testTag = "slider_frame_pos_y"
        )
    }
}

@Composable
private fun FrameSwitchPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent else StudioSurfaceElevated)
            .border(1.dp, if (selected) accent else StudioOutline, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) StudioBlack else HudTextPrimary
        )
    }
}

@Composable
private fun PresetChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.copy(alpha = 0.2f) else StudioSurfaceElevated)
            .border(1.dp, if (selected) accent else StudioOutline, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) accent else HudTextPrimary
        )
    }
}

@Composable
private fun PrecisionSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    accent: Color,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = HudTextSecondary,
            modifier = Modifier.width(48.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = StudioOutline
            ),
            modifier = Modifier
                .weight(1f)
                .height(34.dp)
                .testTag(testTag)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = valueLabel,
            style = MaterialTheme.typography.labelSmall,
            color = HudTextPrimary,
            modifier = Modifier.width(68.dp)
        )
    }
}
