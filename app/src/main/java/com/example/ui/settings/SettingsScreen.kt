package com.example.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.LandscapePreset
import com.example.domain.model.PortraitPreset
import com.example.domain.model.SaveBehavior
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.LandscapeSkyBlue
import com.example.ui.theme.PortraitAmber
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBlack
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = StudioBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "DualFrame Settings",
                        style = MaterialTheme.typography.titleLarge,
                        color = HudTextPrimary
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = HudTextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = StudioBackground)
            )
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                // Default Aspect Ratios
                SettingsSectionCard(title = "Default Aspect Ratios") {
                    Text(
                        text = "Landscape Frame (L)",
                        style = MaterialTheme.typography.labelLarge,
                        color = LandscapeSkyBlue
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        LandscapePreset.entries.forEach { preset ->
                            SelectableSettingChip(
                                label = preset.label,
                                selected = settings.defaultLandscapePreset == preset,
                                accent = LandscapeSkyBlue,
                                onClick = { viewModel.setDefaultLandscapePreset(preset) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Portrait Frame (P)",
                        style = MaterialTheme.typography.labelLarge,
                        color = PortraitAmber
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        PortraitPreset.entries.forEach { preset ->
                            SelectableSettingChip(
                                label = preset.label,
                                selected = settings.defaultPortraitPreset == preset,
                                accent = PortraitAmber,
                                onClick = { viewModel.setDefaultPortraitPreset(preset) }
                            )
                        }
                    }
                }

                // Save Behavior
                SettingsSectionCard(title = "Save Behavior") {
                    SaveBehavior.entries.forEach { behavior ->
                        val selected = settings.saveBehavior == behavior
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) LandscapeSkyBlue.copy(alpha = 0.14f) else StudioSurfaceElevated
                                )
                                .border(
                                    1.dp,
                                    if (selected) LandscapeSkyBlue else StudioOutline,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { viewModel.setSaveBehavior(behavior) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = behavior.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) LandscapeSkyBlue else HudTextPrimary
                                )
                                Text(
                                    text = behavior.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HudTextSecondary
                                )
                            }
                        }
                    }
                }

                // Viewfinder Mask & Interaction
                SettingsSectionCard(title = "Viewfinder & Framing") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Mask Dimming Opacity",
                            style = MaterialTheme.typography.bodyLarge,
                            color = HudTextPrimary
                        )
                        Text(
                            text = "${(settings.maskOpacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = LandscapeSkyBlue
                        )
                    }
                    Slider(
                        value = settings.maskOpacity,
                        onValueChange = { viewModel.setMaskOpacity(it) },
                        valueRange = 0.2f..0.9f,
                        colors = SliderDefaults.colors(
                            thumbColor = LandscapeSkyBlue,
                            activeTrackColor = LandscapeSkyBlue
                        )
                    )

                    SettingToggleRow(
                        title = "Magnetic Snap Guides",
                        subtitle = "Snap frames to sensor center and rule of thirds",
                        checked = settings.snapGuidesEnabled,
                        onCheckedChange = { viewModel.setSnapGuidesEnabled(it) }
                    )

                    SettingToggleRow(
                        title = "Lock Frames While Recording",
                        subtitle = "Prevent accidental drag or resize during video capture",
                        checked = settings.lockWhileRecording,
                        onCheckedChange = { viewModel.setLockWhileRecording(it) }
                    )

                    SettingToggleRow(
                        title = "Mirror Front Camera Photos",
                        subtitle = "Flip front-camera captures horizontally to match preview",
                        checked = settings.mirrorFrontCamera,
                        onCheckedChange = { viewModel.setMirrorFrontCamera(it) }
                    )

                    SettingToggleRow(
                        title = "Haptic Feedback",
                        subtitle = "Tactile vibration on shutter, focus lock, and frame snap",
                        checked = settings.hapticsEnabled,
                        onCheckedChange = { viewModel.setHapticsEnabled(it) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StudioSurface)
            .border(1.dp, StudioOutline, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = HudTextPrimary
        )
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun SelectableSettingChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent else StudioSurfaceElevated)
            .border(1.dp, if (selected) accent else StudioOutline, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) StudioBlack else HudTextPrimary
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = HudTextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = HudTextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = StudioBlack,
                checkedTrackColor = LandscapeSkyBlue
            )
        )
    }
}
