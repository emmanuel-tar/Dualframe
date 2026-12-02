package com.example.ui.camera

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.domain.model.CaptureMode
import com.example.domain.model.DualCaptureResult
import com.example.domain.model.FlashMode
import com.example.domain.model.FrameKind
import com.example.domain.model.GridMode
import com.example.domain.model.VideoFps
import com.example.domain.model.VideoResolution
import com.example.domain.model.WhiteBalancePreset
import com.example.ui.theme.HudScrim
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.LandscapeSkyBlue
import com.example.ui.theme.LevelEmerald
import com.example.ui.theme.PortraitAmber
import com.example.ui.theme.RecCrimson
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBlack
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    onOpenReview: (DualCaptureResult) -> Unit,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val sensorAspect by viewModel.sensorAspect.collectAsStateWithLifecycle()
    val landscapeFrame by viewModel.landscapeFrame.collectAsStateWithLifecycle()
    val portraitFrame by viewModel.portraitFrame.collectAsStateWithLifecycle()
    val activeFrameKind by viewModel.activeFrameKind.collectAsStateWithLifecycle()
    val snapGuides by viewModel.snapGuides.collectAsStateWithLifecycle()
    val captureMode by viewModel.captureMode.collectAsStateWithLifecycle()
    val isFrontCamera by viewModel.isFrontCamera.collectAsStateWithLifecycle()
    val flashMode by viewModel.flashMode.collectAsStateWithLifecycle()
    val timerOption by viewModel.timerOption.collectAsStateWithLifecycle()
    val countdownLeft by viewModel.countdownLeft.collectAsStateWithLifecycle()
    val gridMode by viewModel.gridMode.collectAsStateWithLifecycle()
    val videoResolution by viewModel.videoResolution.collectAsStateWithLifecycle()
    val videoFps by viewModel.videoFps.collectAsStateWithLifecycle()
    val whiteBalance by viewModel.whiteBalance.collectAsStateWithLifecycle()
    val focusReticle by viewModel.focusReticle.collectAsStateWithLifecycle()
    val aeAfLocked by viewModel.aeAfLocked.collectAsStateWithLifecycle()
    val rollDegrees by viewModel.rollDegrees.collectAsStateWithLifecycle()
    val zoomRatio by viewModel.zoomRatio.collectAsStateWithLifecycle()
    val zoomRange by viewModel.zoomRange.collectAsStateWithLifecycle()
    val evIndex by viewModel.evIndex.collectAsStateWithLifecycle()
    val evRange by viewModel.evRange.collectAsStateWithLifecycle()
    val hasFlashUnit by viewModel.hasFlashUnit.collectAsStateWithLifecycle()
    val liveBitmap by viewModel.liveAnalysisBitmap.collectAsStateWithLifecycle()
    val recordingState by viewModel.recordingState.collectAsStateWithLifecycle()
    val videoProcessing by viewModel.videoProcessingState.collectAsStateWithLifecycle()
    val adjustDrawerOpen by viewModel.adjustDrawerOpen.collectAsStateWithLifecycle()
    val miniMonitorsVisible by viewModel.miniMonitorsVisible.collectAsStateWithLifecycle()
    val proControlsOpen by viewModel.proControlsOpen.collectAsStateWithLifecycle()
    val shutterFlash by viewModel.shutterFlash.collectAsStateWithLifecycle()
    val pendingReview by viewModel.pendingReviewCapture.collectAsStateWithLifecycle()
    val latestGalleryPair by viewModel.latestGalleryPair.collectAsStateWithLifecycle()
    val statusToast by viewModel.statusToast.collectAsStateWithLifecycle()
    val cameraError by viewModel.cameraError.collectAsStateWithLifecycle()

    var landscapeOrientationLocked by remember { mutableStateOf(false) }

    // Permissions state
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val requiredPermissions = remember {
        buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }.toTypedArray()
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPerm = results[Manifest.permission.CAMERA]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
        hasAudioPerm = results[Manifest.permission.RECORD_AUDIO]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCameraPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                hasAudioPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                viewModel.refreshLatestGalleryThumbnail()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(pendingReview) {
        val result = pendingReview
        if (result != null) {
            viewModel.consumePendingReview()
            onOpenReview(result)
        }
    }

    LaunchedEffect(statusToast) {
        if (statusToast != null) {
            delay(2800L)
            viewModel.clearStatusToast()
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }

    LaunchedEffect(
        hasCameraPerm,
        isFrontCamera,
        captureMode,
        videoResolution,
        videoFps,
        whiteBalance
    ) {
        if (hasCameraPerm) {
            viewModel.bindCamera(lifecycleOwner, previewView)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBlack)
    ) {
        if (!hasCameraPerm) {
            PermissionRationaleScreen(
                onRequestPermissions = { permLauncher.launch(requiredPermissions) },
                onOpenAppSettings = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                    )
                }
            )
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                val isLandscapeLayout = maxWidth > maxHeight

                if (isLandscapeLayout) {
                    LandscapeStudioLayout(
                        viewModel = viewModel,
                        previewView = previewView,
                        sensorAspect = sensorAspect,
                        landscapeFrame = landscapeFrame,
                        portraitFrame = portraitFrame,
                        activeFrameKind = activeFrameKind,
                        snapGuides = snapGuides,
                        gridMode = gridMode,
                        maskOpacity = settings.maskOpacity,
                        rollDegrees = rollDegrees,
                        focusReticle = focusReticle,
                        aeAfLocked = aeAfLocked,
                        flashMode = flashMode,
                        hasFlashUnit = hasFlashUnit,
                        timerOption = timerOption,
                        captureMode = captureMode,
                        videoResolution = videoResolution,
                        videoFps = videoFps,
                        whiteBalance = whiteBalance,
                        zoomRatio = zoomRatio,
                        zoomRange = zoomRange,
                        evIndex = evIndex,
                        evRange = evRange,
                        liveBitmap = liveBitmap,
                        recordingState = recordingState,
                        adjustDrawerOpen = adjustDrawerOpen,
                        miniMonitorsVisible = miniMonitorsVisible,
                        proControlsOpen = proControlsOpen,
                        hapticsEnabled = settings.hapticsEnabled,
                        isEditingLocked = recordingState.isRecording && settings.lockWhileRecording,
                        latestGalleryPair = latestGalleryPair,
                        hasAudioPerm = hasAudioPerm,
                        landscapeOrientationLocked = landscapeOrientationLocked,
                        onToggleOrientation = {
                            val activity = context as? Activity
                            landscapeOrientationLocked = !landscapeOrientationLocked
                            activity?.requestedOrientation = if (landscapeOrientationLocked) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            }
                        },
                        onRequestAudioPerm = { permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) },
                        onOpenGallery = onOpenGallery,
                        onOpenSettings = onOpenSettings
                    )
                } else {
                    PortraitStudioLayout(
                        viewModel = viewModel,
                        previewView = previewView,
                        sensorAspect = sensorAspect,
                        landscapeFrame = landscapeFrame,
                        portraitFrame = portraitFrame,
                        activeFrameKind = activeFrameKind,
                        snapGuides = snapGuides,
                        gridMode = gridMode,
                        maskOpacity = settings.maskOpacity,
                        rollDegrees = rollDegrees,
                        focusReticle = focusReticle,
                        aeAfLocked = aeAfLocked,
                        flashMode = flashMode,
                        hasFlashUnit = hasFlashUnit,
                        timerOption = timerOption,
                        captureMode = captureMode,
                        videoResolution = videoResolution,
                        videoFps = videoFps,
                        whiteBalance = whiteBalance,
                        zoomRatio = zoomRatio,
                        zoomRange = zoomRange,
                        evIndex = evIndex,
                        evRange = evRange,
                        liveBitmap = liveBitmap,
                        recordingState = recordingState,
                        adjustDrawerOpen = adjustDrawerOpen,
                        miniMonitorsVisible = miniMonitorsVisible,
                        proControlsOpen = proControlsOpen,
                        hapticsEnabled = settings.hapticsEnabled,
                        isEditingLocked = recordingState.isRecording && settings.lockWhileRecording,
                        latestGalleryPair = latestGalleryPair,
                        hasAudioPerm = hasAudioPerm,
                        landscapeOrientationLocked = landscapeOrientationLocked,
                        onToggleOrientation = {
                            val activity = context as? Activity
                            landscapeOrientationLocked = !landscapeOrientationLocked
                            activity?.requestedOrientation = if (landscapeOrientationLocked) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            }
                        },
                        onRequestAudioPerm = { permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) },
                        onOpenGallery = onOpenGallery,
                        onOpenSettings = onOpenSettings
                    )
                }
            }
        }

        // Shutter flash animation
        AnimatedVisibility(
            visible = shutterFlash,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.65f))
            )
        }

        // Countdown timer overlay
        if (countdownLeft != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
            ) {
                Text(
                    text = countdownLeft.toString(),
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 84.sp),
                    color = HudTextPrimary
                )
            }
        }

        // Media3 Transformer Export progress modal
        if (videoProcessing.isProcessing) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioSurface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .widthIn(max = 340.dp)
                        .padding(24.dp)
                        .border(1.dp, StudioOutline, RoundedCornerShape(18.dp))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = "Dual Video Export",
                            style = MaterialTheme.typography.titleMedium,
                            color = HudTextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = videoProcessing.stageLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LandscapeSkyBlue
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        LinearProgressIndicator(
                            progress = { videoProcessing.progress.coerceIn(0f, 1f) },
                            color = LandscapeSkyBlue,
                            trackColor = StudioSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(99.dp))
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${(videoProcessing.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = HudTextSecondary
                        )
                    }
                }
            }
        }

        // Toast pill
        val message = statusToast ?: cameraError
        AnimatedVisibility(
            visible = message != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 56.dp)
        ) {
            if (message != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(StudioSurfaceElevated)
                        .border(1.dp, StudioOutline, RoundedCornerShape(99.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = HudTextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun LandscapeStudioLayout(
    viewModel: CameraViewModel,
    previewView: PreviewView,
    sensorAspect: Float,
    landscapeFrame: com.example.domain.model.NormalizedFrame,
    portraitFrame: com.example.domain.model.NormalizedFrame,
    activeFrameKind: FrameKind,
    snapGuides: com.example.domain.model.SnapGuideState,
    gridMode: GridMode,
    maskOpacity: Float,
    rollDegrees: Float,
    focusReticle: com.example.domain.model.FocusReticleState?,
    aeAfLocked: Boolean,
    flashMode: FlashMode,
    hasFlashUnit: Boolean,
    timerOption: com.example.domain.model.TimerOption,
    captureMode: CaptureMode,
    videoResolution: VideoResolution,
    videoFps: VideoFps,
    whiteBalance: WhiteBalancePreset,
    zoomRatio: Float,
    zoomRange: ClosedFloatingPointRange<Float>,
    evIndex: Int,
    evRange: IntRange,
    liveBitmap: android.graphics.Bitmap?,
    recordingState: com.example.domain.model.RecordingState,
    adjustDrawerOpen: Boolean,
    miniMonitorsVisible: Boolean,
    proControlsOpen: Boolean,
    hapticsEnabled: Boolean,
    isEditingLocked: Boolean,
    latestGalleryPair: com.example.domain.model.GalleryPairItem?,
    hasAudioPerm: Boolean,
    landscapeOrientationLocked: Boolean,
    onToggleOrientation: () -> Unit,
    onRequestAudioPerm: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    Row(modifier = Modifier.fillMaxSize()) {
        // Left Pro Tool Rail
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxHeight()
                .width(62.dp)
                .background(StudioBackground)
                .padding(vertical = 10.dp)
        ) {
            HudIconButton(
                icon = flashIcon(flashMode),
                contentDescription = "Flash ${flashMode.label}",
                tint = if (flashMode == FlashMode.OFF) HudTextSecondary else PortraitAmber,
                enabled = hasFlashUnit,
                onClick = { viewModel.cycleFlashMode() },
                testTag = "btn_flash"
            )
            HudIconButton(
                icon = Icons.Default.Timer,
                contentDescription = "Timer ${timerOption.label}",
                tint = if (timerOption.seconds > 0) LandscapeSkyBlue else HudTextSecondary,
                badgeText = if (timerOption.seconds > 0) timerOption.label else null,
                onClick = { viewModel.cycleTimerOption() },
                testTag = "btn_timer"
            )
            HudIconButton(
                icon = Icons.Default.GridOn,
                contentDescription = "Grid ${gridMode.label}",
                tint = if (gridMode != GridMode.OFF) LandscapeSkyBlue else HudTextSecondary,
                onClick = { viewModel.cycleGridMode() },
                testTag = "btn_grid"
            )
            HudIconButton(
                icon = Icons.Default.Tune,
                contentDescription = "Pro Controls",
                tint = if (proControlsOpen) LandscapeSkyBlue else HudTextSecondary,
                onClick = { viewModel.toggleProControls() },
                testTag = "btn_pro_controls"
            )
            HudIconButton(
                icon = Icons.Default.PictureInPictureAlt,
                contentDescription = "Toggle Live Mini Monitors",
                tint = if (miniMonitorsVisible) LandscapeSkyBlue else HudTextSecondary,
                onClick = { viewModel.toggleMiniMonitors() },
                testTag = "btn_mini_monitors"
            )
            HudIconButton(
                icon = Icons.Default.ScreenRotation,
                contentDescription = "Orientation Lock",
                tint = if (landscapeOrientationLocked) PortraitAmber else HudTextSecondary,
                onClick = onToggleOrientation,
                testTag = "btn_orientation"
            )
            HudIconButton(
                icon = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = HudTextPrimary,
                onClick = onOpenSettings,
                testTag = "btn_settings"
            )
        }

        // Center Full-Sensor Viewfinder
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(StudioBlack)
        ) {
            FullSensorViewport(
                previewView = previewView,
                sensorAspect = sensorAspect,
                landscapeFrame = landscapeFrame,
                portraitFrame = portraitFrame,
                activeFrameKind = activeFrameKind,
                snapGuides = snapGuides,
                gridMode = gridMode,
                maskOpacity = maskOpacity,
                rollDegrees = rollDegrees,
                focusReticle = focusReticle,
                hapticsEnabled = hapticsEnabled,
                isEditingLocked = isEditingLocked,
                viewModel = viewModel
            )

            // Recording badge or Active L/P info pill at top-center
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
            ) {
                if (recordingState.isRecording) {
                    RecordingPill(
                        elapsedMs = recordingState.elapsedMs,
                        isPaused = recordingState.isPaused
                    )
                } else {
                    ActiveFrameHudStrip(
                        activeFrameKind = activeFrameKind,
                        landscapePreset = landscapeFrame.presetLabel,
                        portraitPreset = portraitFrame.presetLabel,
                        aeAfLocked = aeAfLocked,
                        onSelectFrame = { viewModel.selectFrame(it) },
                        onUnlockAeAf = { viewModel.unlockAeAf() }
                    )
                }

                if (captureMode == CaptureMode.VIDEO && !hasAudioPerm) {
                    MicPermissionChip(onClick = onRequestAudioPerm)
                }
            }

            if (miniMonitorsVisible) {
                LiveMiniMonitors(
                    liveBitmap = liveBitmap,
                    landscapeFrame = landscapeFrame,
                    portraitFrame = portraitFrame,
                    sensorAspect = sensorAspect,
                    activeFrameKind = activeFrameKind,
                    onSelectFrame = { viewModel.selectFrame(it) },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                )
            }

            if (adjustDrawerOpen) {
                val active = if (activeFrameKind == FrameKind.LANDSCAPE) landscapeFrame else portraitFrame
                AdjustDrawer(
                    activeFrame = active,
                    sensorAspect = sensorAspect,
                    onSelectFrame = { viewModel.selectFrame(it) },
                    onSelectLandscapePreset = { viewModel.applyLandscapePreset(it) },
                    onSelectPortraitPreset = { viewModel.applyPortraitPreset(it) },
                    onSizeChange = { viewModel.adjustActiveFrameSize(it) },
                    onPosXChange = { viewModel.adjustActiveFramePosX(it) },
                    onPosYChange = { viewModel.adjustActiveFramePosY(it) },
                    onToggleAspectLock = { viewModel.toggleAspectLock(activeFrameKind) },
                    onTogglePositionLock = { viewModel.togglePositionLock(activeFrameKind) },
                    onCenterFrame = { viewModel.centerFrame(activeFrameKind) },
                    onClose = { viewModel.toggleAdjustDrawer() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = 460.dp)
                        .padding(10.dp)
                )
            } else if (proControlsOpen) {
                ProControlsPanel(
                    captureMode = captureMode,
                    videoResolution = videoResolution,
                    videoFps = videoFps,
                    whiteBalance = whiteBalance,
                    zoomRatio = zoomRatio,
                    zoomRange = zoomRange,
                    evIndex = evIndex,
                    evRange = evRange,
                    onResolutionSelected = { viewModel.setVideoResolution(it) },
                    onFpsSelected = { viewModel.setVideoFps(it) },
                    onWhiteBalanceSelected = { viewModel.setWhiteBalance(it) },
                    onZoomChanged = { viewModel.setZoomRatio(it) },
                    onEvChanged = { viewModel.setExposureIndex(it) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = 480.dp)
                        .padding(10.dp)
                )
            }
        }

        // Right Shutter & Mode Deck
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxHeight()
                .width(96.dp)
                .background(StudioBackground)
                .padding(vertical = 12.dp, horizontal = 8.dp)
        ) {
            // Switch Camera / Gallery
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HudIconButton(
                    icon = Icons.Default.Cameraswitch,
                    contentDescription = "Switch Camera",
                    tint = HudTextPrimary,
                    enabled = !recordingState.isRecording,
                    onClick = { viewModel.switchCamera() },
                    testTag = "btn_switch_camera"
                )
                ModePillSwitch(
                    captureMode = captureMode,
                    enabled = !recordingState.isRecording,
                    onModeSelected = { viewModel.setCaptureMode(it) }
                )
            }

            // Shutter + Recording Pause/Resume
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (recordingState.isRecording) {
                    IconButton(
                        onClick = { viewModel.togglePauseResumeRecording() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(StudioSurfaceElevated)
                            .testTag("btn_pause_resume")
                    ) {
                        Icon(
                            imageVector = if (recordingState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (recordingState.isPaused) "Resume Recording" else "Pause Recording",
                            tint = PortraitAmber
                        )
                    }
                }

                ShutterButton(
                    captureMode = captureMode,
                    isRecording = recordingState.isRecording,
                    onClick = {
                        viewModel.onShutterPressed(hasAudioPerm) {
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                )
            }

            // Adjust Drawer + Gallery Thumbnail
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HudIconButton(
                    icon = Icons.Default.Crop,
                    contentDescription = "Adjust Frames",
                    tint = if (adjustDrawerOpen) PortraitAmber else HudTextPrimary,
                    onClick = { viewModel.toggleAdjustDrawer() },
                    testTag = "btn_adjust_drawer"
                )
                GalleryThumbnailButton(
                    latestPair = latestGalleryPair,
                    onClick = onOpenGallery
                )
            }
        }
    }
}

@Composable
private fun PortraitStudioLayout(
    viewModel: CameraViewModel,
    previewView: PreviewView,
    sensorAspect: Float,
    landscapeFrame: com.example.domain.model.NormalizedFrame,
    portraitFrame: com.example.domain.model.NormalizedFrame,
    activeFrameKind: FrameKind,
    snapGuides: com.example.domain.model.SnapGuideState,
    gridMode: GridMode,
    maskOpacity: Float,
    rollDegrees: Float,
    focusReticle: com.example.domain.model.FocusReticleState?,
    aeAfLocked: Boolean,
    flashMode: FlashMode,
    hasFlashUnit: Boolean,
    timerOption: com.example.domain.model.TimerOption,
    captureMode: CaptureMode,
    videoResolution: VideoResolution,
    videoFps: VideoFps,
    whiteBalance: WhiteBalancePreset,
    zoomRatio: Float,
    zoomRange: ClosedFloatingPointRange<Float>,
    evIndex: Int,
    evRange: IntRange,
    liveBitmap: android.graphics.Bitmap?,
    recordingState: com.example.domain.model.RecordingState,
    adjustDrawerOpen: Boolean,
    miniMonitorsVisible: Boolean,
    proControlsOpen: Boolean,
    hapticsEnabled: Boolean,
    isEditingLocked: Boolean,
    latestGalleryPair: com.example.domain.model.GalleryPairItem?,
    hasAudioPerm: Boolean,
    landscapeOrientationLocked: Boolean,
    onToggleOrientation: () -> Unit,
    onRequestAudioPerm: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBackground)
    ) {
        // Top Pro Control Bar
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            HudIconButton(
                icon = flashIcon(flashMode),
                contentDescription = "Flash ${flashMode.label}",
                tint = if (flashMode == FlashMode.OFF) HudTextSecondary else PortraitAmber,
                enabled = hasFlashUnit,
                onClick = { viewModel.cycleFlashMode() },
                testTag = "btn_flash"
            )
            HudIconButton(
                icon = Icons.Default.Timer,
                contentDescription = "Timer ${timerOption.label}",
                tint = if (timerOption.seconds > 0) LandscapeSkyBlue else HudTextSecondary,
                badgeText = if (timerOption.seconds > 0) timerOption.label else null,
                onClick = { viewModel.cycleTimerOption() },
                testTag = "btn_timer"
            )
            HudIconButton(
                icon = Icons.Default.GridOn,
                contentDescription = "Grid ${gridMode.label}",
                tint = if (gridMode != GridMode.OFF) LandscapeSkyBlue else HudTextSecondary,
                onClick = { viewModel.cycleGridMode() },
                testTag = "btn_grid"
            )
            HudIconButton(
                icon = Icons.Default.Tune,
                contentDescription = "Pro Controls",
                tint = if (proControlsOpen) LandscapeSkyBlue else HudTextSecondary,
                onClick = { viewModel.toggleProControls() },
                testTag = "btn_pro_controls"
            )
            HudIconButton(
                icon = Icons.Default.PictureInPictureAlt,
                contentDescription = "Toggle Live Mini Monitors",
                tint = if (miniMonitorsVisible) LandscapeSkyBlue else HudTextSecondary,
                onClick = { viewModel.toggleMiniMonitors() },
                testTag = "btn_mini_monitors"
            )
            HudIconButton(
                icon = Icons.Default.ScreenRotation,
                contentDescription = "Landscape Viewfinder Lock",
                tint = if (landscapeOrientationLocked) PortraitAmber else HudTextSecondary,
                onClick = onToggleOrientation,
                testTag = "btn_orientation"
            )
            HudIconButton(
                icon = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = HudTextPrimary,
                onClick = onOpenSettings,
                testTag = "btn_settings"
            )
        }

        // Active Frame & Recording Status Strip
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            if (recordingState.isRecording) {
                RecordingPill(
                    elapsedMs = recordingState.elapsedMs,
                    isPaused = recordingState.isPaused
                )
            } else {
                ActiveFrameHudStrip(
                    activeFrameKind = activeFrameKind,
                    landscapePreset = landscapeFrame.presetLabel,
                    portraitPreset = portraitFrame.presetLabel,
                    aeAfLocked = aeAfLocked,
                    onSelectFrame = { viewModel.selectFrame(it) },
                    onUnlockAeAf = { viewModel.unlockAeAf() }
                )
            }
            if (captureMode == CaptureMode.VIDEO && !hasAudioPerm) {
                Spacer(modifier = Modifier.width(8.dp))
                MicPermissionChip(onClick = onRequestAudioPerm)
            }
        }

        // Full-Sensor Viewfinder Stage
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(StudioBlack)
        ) {
            FullSensorViewport(
                previewView = previewView,
                sensorAspect = sensorAspect,
                landscapeFrame = landscapeFrame,
                portraitFrame = portraitFrame,
                activeFrameKind = activeFrameKind,
                snapGuides = snapGuides,
                gridMode = gridMode,
                maskOpacity = maskOpacity,
                rollDegrees = rollDegrees,
                focusReticle = focusReticle,
                hapticsEnabled = hapticsEnabled,
                isEditingLocked = isEditingLocked,
                viewModel = viewModel
            )

            if (miniMonitorsVisible && !adjustDrawerOpen) {
                LiveMiniMonitors(
                    liveBitmap = liveBitmap,
                    landscapeFrame = landscapeFrame,
                    portraitFrame = portraitFrame,
                    sensorAspect = sensorAspect,
                    activeFrameKind = activeFrameKind,
                    onSelectFrame = { viewModel.selectFrame(it) },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                )
            }
        }

        // Adjust Drawer or Pro Controls Deck
        if (adjustDrawerOpen) {
            val active = if (activeFrameKind == FrameKind.LANDSCAPE) landscapeFrame else portraitFrame
            AdjustDrawer(
                activeFrame = active,
                sensorAspect = sensorAspect,
                onSelectFrame = { viewModel.selectFrame(it) },
                onSelectLandscapePreset = { viewModel.applyLandscapePreset(it) },
                onSelectPortraitPreset = { viewModel.applyPortraitPreset(it) },
                onSizeChange = { viewModel.adjustActiveFrameSize(it) },
                onPosXChange = { viewModel.adjustActiveFramePosX(it) },
                onPosYChange = { viewModel.adjustActiveFramePosY(it) },
                onToggleAspectLock = { viewModel.toggleAspectLock(activeFrameKind) },
                onTogglePositionLock = { viewModel.togglePositionLock(activeFrameKind) },
                onCenterFrame = { viewModel.centerFrame(activeFrameKind) },
                onClose = { viewModel.toggleAdjustDrawer() },
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        } else if (proControlsOpen) {
            ProControlsPanel(
                captureMode = captureMode,
                videoResolution = videoResolution,
                videoFps = videoFps,
                whiteBalance = whiteBalance,
                zoomRatio = zoomRatio,
                zoomRange = zoomRange,
                evIndex = evIndex,
                evRange = evRange,
                onResolutionSelected = { viewModel.setVideoResolution(it) },
                onFpsSelected = { viewModel.setVideoFps(it) },
                onWhiteBalanceSelected = { viewModel.setWhiteBalance(it) },
                onZoomChanged = { viewModel.setZoomRatio(it) },
                onEvChanged = { viewModel.setExposureIndex(it) },
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        // Bottom Capture Deck
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            ModePillSwitch(
                captureMode = captureMode,
                enabled = !recordingState.isRecording,
                onModeSelected = { viewModel.setCaptureMode(it) }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                GalleryThumbnailButton(
                    latestPair = latestGalleryPair,
                    onClick = onOpenGallery
                )
                HudIconButton(
                    icon = Icons.Default.Crop,
                    contentDescription = "Adjust Frames",
                    tint = if (adjustDrawerOpen) PortraitAmber else HudTextPrimary,
                    onClick = { viewModel.toggleAdjustDrawer() },
                    testTag = "btn_adjust_drawer"
                )
                ShutterButton(
                    captureMode = captureMode,
                    isRecording = recordingState.isRecording,
                    onClick = {
                        viewModel.onShutterPressed(hasAudioPerm) {
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                )
                if (recordingState.isRecording) {
                    IconButton(
                        onClick = { viewModel.togglePauseResumeRecording() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(StudioSurfaceElevated)
                            .testTag("btn_pause_resume")
                    ) {
                        Icon(
                            imageVector = if (recordingState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (recordingState.isPaused) "Resume Recording" else "Pause Recording",
                            tint = PortraitAmber
                        )
                    }
                } else {
                    HudIconButton(
                        icon = Icons.Default.Cameraswitch,
                        contentDescription = "Switch Camera",
                        tint = HudTextPrimary,
                        onClick = { viewModel.switchCamera() },
                        testTag = "btn_switch_camera"
                    )
                }
                Spacer(modifier = Modifier.width(48.dp))
            }
        }
    }
}

@Composable
private fun FullSensorViewport(
    previewView: PreviewView,
    sensorAspect: Float,
    landscapeFrame: com.example.domain.model.NormalizedFrame,
    portraitFrame: com.example.domain.model.NormalizedFrame,
    activeFrameKind: FrameKind,
    snapGuides: com.example.domain.model.SnapGuideState,
    gridMode: GridMode,
    maskOpacity: Float,
    rollDegrees: Float,
    focusReticle: com.example.domain.model.FocusReticleState?,
    hapticsEnabled: Boolean,
    isEditingLocked: Boolean,
    viewModel: CameraViewModel
) {
    Box(
        modifier = Modifier
            .aspectRatio(sensorAspect.coerceIn(0.45f, 2.2f))
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )
        DualFrameCanvasOverlay(
            landscapeFrame = landscapeFrame,
            portraitFrame = portraitFrame,
            activeFrameKind = activeFrameKind,
            snapGuides = snapGuides,
            gridMode = gridMode,
            maskOpacity = maskOpacity,
            rollDegrees = rollDegrees,
            focusReticle = focusReticle,
            hapticsEnabled = hapticsEnabled,
            isEditingLocked = isEditingLocked,
            onSelectFrame = { viewModel.selectFrame(it) },
            onMoveFrame = { kind, dx, dy -> viewModel.moveFrame(kind, dx, dy) },
            onEndMove = { viewModel.clearSnapGuides() },
            onResizeHandle = { kind, handle, dx, dy -> viewModel.resizeFrameByHandle(kind, handle, dx, dy) },
            onPinchResize = { zoom -> viewModel.resizeActiveFrameByPinch(zoom) },
            onDoubleTapFrame = { kind -> viewModel.centerFrame(kind) },
            onTapToFocus = { x, y, lock -> viewModel.onTapToFocus(x, y, lock) },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun ActiveFrameHudStrip(
    activeFrameKind: FrameKind,
    landscapePreset: String,
    portraitPreset: String,
    aeAfLocked: Boolean,
    onSelectFrame: (FrameKind) -> Unit,
    onUnlockAeAf: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(HudScrim)
            .border(1.dp, StudioOutline, RoundedCornerShape(99.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        FrameHudChip(
            label = "L $landscapePreset",
            selected = activeFrameKind == FrameKind.LANDSCAPE,
            accent = LandscapeSkyBlue,
            onClick = { onSelectFrame(FrameKind.LANDSCAPE) },
            testTag = "hud_chip_l"
        )
        FrameHudChip(
            label = "P $portraitPreset",
            selected = activeFrameKind == FrameKind.PORTRAIT,
            accent = PortraitAmber,
            onClick = { onSelectFrame(FrameKind.PORTRAIT) },
            testTag = "hud_chip_p"
        )
        if (aeAfLocked) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(PortraitAmber.copy(alpha = 0.2f))
                    .clickable(onClick = onUnlockAeAf)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Unlock AE/AF",
                    tint = PortraitAmber,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text("AE/AF", style = MaterialTheme.typography.labelSmall, color = PortraitAmber)
            }
        }
    }
}

@Composable
private fun FrameHudChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .testTag(testTag)
            .clip(RoundedCornerShape(99.dp))
            .background(if (selected) accent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) StudioBlack else accent
        )
    }
}

@Composable
private fun RecordingPill(elapsedMs: Long, isPaused: Boolean) {
    val totalSec = (elapsedMs / 1000L).toInt()
    val min = totalSec / 60
    val sec = totalSec % 60
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(RecCrimson)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = String.format(Locale.US, "%s %02d:%02d", if (isPaused) "PAUSED" else "REC", min, sec),
            style = MaterialTheme.typography.labelMedium,
            color = Color.White
        )
    }
}

@Composable
private fun MicPermissionChip(onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(PortraitAmber.copy(alpha = 0.22f))
            .border(1.dp, PortraitAmber, RoundedCornerShape(99.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Mic,
            contentDescription = "Enable Microphone",
            tint = PortraitAmber,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text("Enable Mic", style = MaterialTheme.typography.labelSmall, color = PortraitAmber)
    }
}

@Composable
private fun ProControlsPanel(
    captureMode: CaptureMode,
    videoResolution: VideoResolution,
    videoFps: VideoFps,
    whiteBalance: WhiteBalancePreset,
    zoomRatio: Float,
    zoomRange: ClosedFloatingPointRange<Float>,
    evIndex: Int,
    evRange: IntRange,
    onResolutionSelected: (VideoResolution) -> Unit,
    onFpsSelected: (VideoFps) -> Unit,
    onWhiteBalanceSelected: (WhiteBalancePreset) -> Unit,
    onZoomChanged: (Float) -> Unit,
    onEvChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StudioSurface.copy(alpha = 0.95f))
            .border(1.dp, StudioOutline, RoundedCornerShape(16.dp))
            .padding(12.dp)
            .testTag("pro_controls_panel")
    ) {
        if (captureMode == CaptureMode.VIDEO) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                VideoResolution.entries.forEach { res ->
                    ProChip(
                        label = res.shortLabel,
                        selected = res == videoResolution,
                        onClick = { onResolutionSelected(res) }
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                VideoFps.entries.forEach { fps ->
                    ProChip(
                        label = fps.label,
                        selected = fps == videoFps,
                        onClick = { onFpsSelected(fps) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        // White Balance
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            WhiteBalancePreset.entries.forEach { wb ->
                ProChip(
                    label = wb.label,
                    selected = wb == whiteBalance,
                    onClick = { onWhiteBalanceSelected(wb) }
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Zoom Slider
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ZOOM", style = MaterialTheme.typography.labelSmall, color = HudTextSecondary, modifier = Modifier.width(44.dp))
            Slider(
                value = zoomRatio.coerceIn(zoomRange.start, zoomRange.endInclusive),
                onValueChange = onZoomChanged,
                valueRange = zoomRange,
                colors = SliderDefaults.colors(thumbColor = LandscapeSkyBlue, activeTrackColor = LandscapeSkyBlue),
                modifier = Modifier.weight(1f).height(34.dp)
            )
            Text(
                text = String.format(Locale.US, "%.1fx", zoomRatio),
                style = MaterialTheme.typography.labelSmall,
                color = HudTextPrimary,
                modifier = Modifier.width(44.dp),
                textAlign = TextAlign.End
            )
        }

        // EV Slider
        if (evRange.last > evRange.first) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("EV", style = MaterialTheme.typography.labelSmall, color = HudTextSecondary, modifier = Modifier.width(44.dp))
                Slider(
                    value = evIndex.toFloat(),
                    onValueChange = { onEvChanged(it.toInt()) },
                    valueRange = evRange.first.toFloat()..evRange.last.toFloat(),
                    colors = SliderDefaults.colors(thumbColor = PortraitAmber, activeTrackColor = PortraitAmber),
                    modifier = Modifier.weight(1f).height(34.dp)
                )
                Text(
                    text = if (evIndex > 0) "+$evIndex" else "$evIndex",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudTextPrimary,
                    modifier = Modifier.width(44.dp),
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

@Composable
private fun ProChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) LandscapeSkyBlue.copy(alpha = 0.22f) else StudioSurfaceElevated)
            .border(1.dp, if (selected) LandscapeSkyBlue else StudioOutline, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) LandscapeSkyBlue else HudTextPrimary
        )
    }
}

@Composable
private fun ModePillSwitch(
    captureMode: CaptureMode,
    enabled: Boolean,
    onModeSelected: (CaptureMode) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(StudioSurface)
            .border(1.dp, StudioOutline, RoundedCornerShape(99.dp))
            .padding(3.dp)
    ) {
        CaptureMode.entries.forEach { mode ->
            val selected = mode == captureMode
            val accent = if (mode == CaptureMode.PHOTO) LandscapeSkyBlue else RecCrimson
            Box(
                modifier = Modifier
                    .testTag("mode_${mode.name.lowercase()}")
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (selected) accent else Color.Transparent)
                    .clickable(enabled = enabled) { onModeSelected(mode) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = if (mode == CaptureMode.PHOTO) Icons.Default.PhotoCamera else Icons.Default.Videocam,
                    contentDescription = mode.name,
                    tint = if (selected) Color.White else HudTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ShutterButton(
    captureMode: CaptureMode,
    isRecording: Boolean,
    onClick: () -> Unit
) {
    val ringColor = if (captureMode == CaptureMode.VIDEO || isRecording) RecCrimson else Color.White
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .border(3.5.dp, ringColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(6.dp)
            .testTag("shutter_button")
    ) {
        if (isRecording) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(RecCrimson)
            ) {
                Icon(
                    imageVector = Icons.Default.Stop,
                    contentDescription = "Stop Recording",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(if (captureMode == CaptureMode.VIDEO) RecCrimson else Color.White)
            )
        }
    }
}

@Composable
private fun GalleryThumbnailButton(
    latestPair: com.example.domain.model.GalleryPairItem?,
    onClick: () -> Unit
) {
    val thumbUri = latestPair?.landscapeUri ?: latestPair?.portraitUri
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSurfaceElevated)
            .border(1.5.dp, StudioOutline, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("btn_gallery")
    ) {
        if (thumbUri != null && latestPair?.isVideo == false) {
            AsyncImage(
                model = thumbUri,
                contentDescription = "Open Dual Gallery",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Default.PhotoLibrary,
                contentDescription = "Open Dual Gallery",
                tint = HudTextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun HudIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    enabled: Boolean = true,
    badgeText: String? = null,
    onClick: () -> Unit,
    testTag: String
) {
    Box(contentAlignment = Alignment.Center) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .size(48.dp)
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) tint else tint.copy(alpha = 0.35f)
            )
        }
        if (badgeText != null) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp)
            )
        }
    }
}

@Composable
private fun PermissionRationaleScreen(
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBackground)
            .padding(24.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .widthIn(max = 440.dp)
                .border(1.dp, StudioOutline, RoundedCornerShape(20.dp))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(width = 44.dp, height = 28.dp)
                            .border(2.dp, LandscapeSkyBlue, RoundedCornerShape(6.dp))
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 24.dp, height = 38.dp)
                            .border(2.dp, PortraitAmber, RoundedCornerShape(6.dp))
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Camera & Audio Access",
                    style = MaterialTheme.typography.titleLarge,
                    color = HudTextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "DualFrame Camera needs Camera access to render the live sensor feed for simultaneous Landscape & Portrait framing, and Microphone access to record audio in dual-crop videos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onRequestPermissions,
                    colors = ButtonDefaults.buttonColors(containerColor = LandscapeSkyBlue, contentColor = StudioBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("grant_permissions_button")
                ) {
                    Text("Grant Camera & Mic Access", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenAppSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Open System Settings", color = HudTextPrimary)
                }
            }
        }
    }
}

private fun flashIcon(mode: FlashMode): ImageVector {
    return when (mode) {
        FlashMode.OFF -> Icons.Default.FlashOff
        FlashMode.AUTO -> Icons.Default.FlashAuto
        FlashMode.ON -> Icons.Default.FlashOn
        FlashMode.TORCH -> Icons.Default.Highlight
    }
}
