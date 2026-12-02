package com.example.ui.edit

import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.domain.model.DualCaptureResult
import com.example.domain.model.EditColorUtils
import com.example.domain.model.EditCropRatio
import com.example.domain.model.EditFilterPreset
import com.example.domain.model.EditParams
import com.example.domain.model.EditTarget
import com.example.domain.model.EditToolTab
import com.example.domain.model.FrameKind
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.LandscapeSkyBlue
import com.example.ui.theme.PortraitAmber
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBlack
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun EditScreen(
    viewModel: EditViewModel,
    onNavigateBack: () -> Unit,
    onExportCompleted: (DualCaptureResult) -> Unit
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val activeTarget by viewModel.activeTarget.collectAsStateWithLifecycle()
    val previewKind by viewModel.previewKind.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val lParams by viewModel.lParams.collectAsStateWithLifecycle()
    val pParams by viewModel.pParams.collectAsStateWithLifecycle()
    val isComparingOriginal by viewModel.isComparingOriginal.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()
    val exportStage by viewModel.exportStage.collectAsStateWithLifecycle()
    val exportProgress by viewModel.exportProgress.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val lMediaAspect by viewModel.lMediaAspect.collectAsStateWithLifecycle()
    val pMediaAspect by viewModel.pMediaAspect.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(errorMessage) {
        val msg = errorMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    val currentSession = session
    if (currentSession == null) {
        LaunchedEffect(Unit) { onNavigateBack() }
        return
    }

    val activeParams = if (previewKind == FrameKind.LANDSCAPE) lParams else pParams
    val activeUri = if (previewKind == FrameKind.LANDSCAPE) currentSession.landscapeUri else currentSession.portraitUri
    val activeBaseAspect = if (previewKind == FrameKind.LANDSCAPE) lMediaAspect else pMediaAspect
    val previewAccent = if (previewKind == FrameKind.LANDSCAPE) LandscapeSkyBlue else PortraitAmber

    Scaffold(
        containerColor = StudioBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                viewModel.closeSession()
                                onNavigateBack()
                            },
                            modifier = Modifier.testTag("edit_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close Editor",
                                tint = HudTextPrimary
                            )
                        }
                        Text(
                            text = "Studio Editor",
                            style = MaterialTheme.typography.titleMedium,
                            color = HudTextPrimary
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Hold-to-compare Original toggle
                        IconButton(
                            onClick = { viewModel.setComparingOriginal(!isComparingOriginal) },
                            modifier = Modifier.testTag("edit_compare_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Compare,
                                contentDescription = "Compare Original",
                                tint = if (isComparingOriginal) PortraitAmber else HudTextSecondary
                            )
                        }
                        IconButton(
                            onClick = { viewModel.resetAllEdits() },
                            modifier = Modifier.testTag("edit_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reset All Edits",
                                tint = HudTextSecondary
                            )
                        }
                        Button(
                            onClick = { viewModel.exportEdits(onExportCompleted) },
                            enabled = !isExporting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LandscapeSkyBlue,
                                contentColor = StudioBlack
                            ),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("edit_export_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // Target & Preview Selector Bar
                if (currentSession.landscapeUri != null && currentSession.portraitUri != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        EditTargetChip(
                            label = "Edit Both",
                            selected = activeTarget == EditTarget.BOTH,
                            accent = Color.White,
                            onClick = { viewModel.setTarget(EditTarget.BOTH) }
                        )
                        EditTargetChip(
                            label = "Landscape (L)",
                            selected = activeTarget == EditTarget.LANDSCAPE || (activeTarget == EditTarget.BOTH && previewKind == FrameKind.LANDSCAPE),
                            accent = LandscapeSkyBlue,
                            onClick = {
                                if (activeTarget == EditTarget.BOTH) {
                                    viewModel.setPreviewKind(FrameKind.LANDSCAPE)
                                } else {
                                    viewModel.setTarget(EditTarget.LANDSCAPE)
                                }
                            }
                        )
                        EditTargetChip(
                            label = "Portrait (P)",
                            selected = activeTarget == EditTarget.PORTRAIT || (activeTarget == EditTarget.BOTH && previewKind == FrameKind.PORTRAIT),
                            accent = PortraitAmber,
                            onClick = {
                                if (activeTarget == EditTarget.BOTH) {
                                    viewModel.setPreviewKind(FrameKind.PORTRAIT)
                                } else {
                                    viewModel.setTarget(EditTarget.PORTRAIT)
                                }
                            }
                        )
                    }
                }

                // Live Preview Stage
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(StudioBlack)
                        .padding(10.dp)
                ) {
                    if (activeUri != null) {
                        if (currentSession.isVideo) {
                            EditableVideoPreviewStage(
                                uri = activeUri,
                                baseAspect = activeBaseAspect,
                                params = if (isComparingOriginal) EditParams(durationMs = activeParams.durationMs, trimEndMs = activeParams.durationMs) else activeParams,
                                showCropOverlay = activeTab == EditToolTab.CROP && !isComparingOriginal,
                                accentColor = previewAccent,
                                effects = if (isComparingOriginal) emptyList() else viewModel.buildPreviewVideoEffects(activeParams),
                                onMoveCrop = { dx, dy -> viewModel.moveCropBox(dx, dy) },
                                onScaleCrop = { scale -> viewModel.scaleCropBox(scale) }
                            )
                        } else {
                            EditablePhotoPreviewStage(
                                uri = activeUri,
                                params = if (isComparingOriginal) EditParams() else activeParams,
                                showCropOverlay = activeTab == EditToolTab.CROP && !isComparingOriginal,
                                accentColor = previewAccent,
                                onNaturalAspectResolved = { aspect ->
                                    viewModel.onPhotoIntrinsicAspectResolved(previewKind, aspect)
                                },
                                onMoveCrop = { dx, dy -> viewModel.moveCropBox(dx, dy) },
                                onScaleCrop = { scale -> viewModel.scaleCropBox(scale) }
                            )
                        }
                    }

                    if (isComparingOriginal) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(PortraitAmber)
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("ORIGINAL", style = MaterialTheme.typography.labelSmall, color = StudioBlack)
                        }
                    }
                }

                // Bottom Tool Deck
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioSurface)
                        .border(1.dp, StudioOutline, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    // Tab Row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val tabs = if (currentSession.isVideo) {
                            EditToolTab.entries
                        } else {
                            listOf(EditToolTab.LOOKS, EditToolTab.CROP)
                        }
                        tabs.forEach { tab ->
                            val selected = tab == activeTab
                            val icon = when (tab) {
                                EditToolTab.LOOKS -> Icons.Default.Palette
                                EditToolTab.CROP -> Icons.Default.Crop
                                EditToolTab.TRIM -> Icons.Default.ContentCut
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) LandscapeSkyBlue.copy(alpha = 0.2f) else StudioSurfaceElevated)
                                    .border(
                                        1.dp,
                                        if (selected) LandscapeSkyBlue else StudioOutline,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { viewModel.setActiveTab(tab) }
                                    .testTag("edit_tab_${tab.name.lowercase()}")
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) LandscapeSkyBlue else HudTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) LandscapeSkyBlue else HudTextPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    when (activeTab) {
                        EditToolTab.LOOKS -> LooksAndColorControls(
                            params = activeParams,
                            onSelectPreset = { viewModel.applyFilterPreset(it) },
                            onBrightness = { viewModel.setBrightness(it) },
                            onContrast = { viewModel.setContrast(it) },
                            onSaturation = { viewModel.setSaturation(it) },
                            onWarmth = { viewModel.setWarmth(it) }
                        )
                        EditToolTab.CROP -> CropAndTransformControls(
                            params = activeParams,
                            accent = previewAccent,
                            onSelectRatio = { ratio -> viewModel.selectCropRatio(ratio) },
                            onRotate90 = { viewModel.rotate90() },
                            onFlipH = { viewModel.toggleFlipHorizontal() },
                            onResetCrop = { viewModel.resetCrop() }
                        )
                        EditToolTab.TRIM -> TrimVideoControls(
                            params = activeParams,
                            onRangeChanged = { start, end -> viewModel.updateTrimRange(start, end) }
                        )
                    }
                }
            }

            if (isExporting) {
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
                            Text("Exporting Edits", style = MaterialTheme.typography.titleMedium, color = HudTextPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(exportStage, style = MaterialTheme.typography.bodyMedium, color = LandscapeSkyBlue)
                            Spacer(modifier = Modifier.height(14.dp))
                            LinearProgressIndicator(
                                progress = { exportProgress.coerceIn(0f, 1f) },
                                color = LandscapeSkyBlue,
                                trackColor = StudioSurfaceElevated,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp))
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${(exportProgress * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = HudTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditablePhotoPreviewStage(
    uri: Uri,
    params: EditParams,
    showCropOverlay: Boolean,
    accentColor: Color,
    onNaturalAspectResolved: (Float) -> Unit,
    onMoveCrop: (Float, Float) -> Unit,
    onScaleCrop: (Float) -> Unit
) {
    var naturalAspect by remember(uri) { mutableFloatStateOf(4f / 3f) }
    val colorMatrix = remember(params) {
        ColorMatrix(EditColorUtils.buildAndroidColorMatrix(params).array)
    }

    val isQuarterTurn = params.rotationDegrees == 90 || params.rotationDegrees == 270
    val effectiveAspect = if (isQuarterTurn) {
        (1f / naturalAspect).coerceIn(0.35f, 2.6f)
    } else {
        naturalAspect.coerceIn(0.35f, 2.6f)
    }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier.aspectRatio(effectiveAspect)
    ) {
        val boxW = maxWidth
        val boxH = maxHeight
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = if (params.flipHorizontal) -1f else 1f
                }
        ) {
            AsyncImage(
                model = uri,
                contentDescription = "Editable Photo Preview",
                contentScale = ContentScale.FillBounds,
                colorFilter = ColorFilter.colorMatrix(colorMatrix),
                onSuccess = { state ->
                    val d = state.painter.intrinsicSize
                    if (d.width > 0f && d.height > 0f) {
                        val resolved = d.width / d.height
                        naturalAspect = resolved
                        onNaturalAspectResolved(resolved)
                    }
                },
                modifier = Modifier
                    .requiredSize(
                        width = if (isQuarterTurn) boxH else boxW,
                        height = if (isQuarterTurn) boxW else boxH
                    )
                    .graphicsLayer {
                        rotationZ = params.rotationDegrees.toFloat()
                    }
            )
        }

        if (showCropOverlay || params.hasCrop) {
            InteractiveCropBoxOverlay(
                params = params,
                accentColor = accentColor,
                interactive = showCropOverlay,
                onMoveCrop = onMoveCrop,
                onScaleCrop = onScaleCrop
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun EditableVideoPreviewStage(
    uri: Uri,
    baseAspect: Float,
    params: EditParams,
    showCropOverlay: Boolean,
    accentColor: Color,
    effects: List<androidx.media3.common.Effect>,
    onMoveCrop: (Float, Float) -> Unit,
    onScaleCrop: (Float) -> Unit
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(true) }

    val effectiveAspect = if (params.rotationDegrees == 90 || params.rotationDegrees == 270) {
        (1f / baseAspect).coerceIn(0.35f, 2.6f)
    } else {
        baseAspect.coerceIn(0.35f, 2.6f)
    }

    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_ALL
            prepare()
            playWhenReady = true
        }
    }

    LaunchedEffect(effects) {
        player.setVideoEffects(effects)
    }

    LaunchedEffect(params.trimStartMs, params.trimEndMs, params.durationMs) {
        while (true) {
            if (params.durationMs > 0L && params.trimEndMs > params.trimStartMs) {
                val pos = player.currentPosition
                if (pos < params.trimStartMs || pos > params.trimEndMs) {
                    player.seekTo(params.trimStartMs)
                }
            }
            delay(120L)
        }
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.aspectRatio(effectiveAspect)) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        this.player = player
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { it.player = player },
                modifier = Modifier.fillMaxSize()
            )

            if (showCropOverlay || params.hasCrop) {
                InteractiveCropBoxOverlay(
                    params = params,
                    accentColor = accentColor,
                    interactive = showCropOverlay,
                    onMoveCrop = onMoveCrop,
                    onScaleCrop = onScaleCrop
                )
            }
        }

        IconButton(
            onClick = {
                isPlaying = !isPlaying
                if (isPlaying) player.play() else player.pause()
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(Color.Black.copy(alpha = 0.65f))
                .testTag("edit_video_play_pause_button")
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.White
            )
        }
    }
}

@Composable
private fun InteractiveCropBoxOverlay(
    params: EditParams,
    accentColor: Color,
    interactive: Boolean,
    onMoveCrop: (Float, Float) -> Unit,
    onScaleCrop: (Float) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        val gestureMod = if (interactive) {
            Modifier.pointerInput(w, h) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size >= 2) {
                            val zoom = event.calculateZoom()
                            if (abs(zoom - 1f) > 0.002f) {
                                onScaleCrop(zoom)
                            }
                            event.changes.forEach { it.consume() }
                        } else {
                            val delta = pressed.first().positionChange()
                            onMoveCrop(delta.x / w, delta.y / h)
                            pressed.first().consume()
                        }
                    }
                }
            }
        } else Modifier

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(gestureMod)
        ) {
            val rect = Rect(
                left = params.cropLeft * size.width,
                top = params.cropTop * size.height,
                right = params.cropRight * size.width,
                bottom = params.cropBottom * size.height
            )
            val full = Path().apply { addRect(Rect(0f, 0f, size.width, size.height)) }
            val inner = Path().apply { addRect(rect) }
            val mask = Path.combine(PathOperation.Difference, full, inner)
            drawPath(mask, Color.Black.copy(alpha = 0.62f))
            drawRect(accentColor, topLeft = rect.topLeft, size = rect.size, style = Stroke(2.dp.toPx()))
            // Rule of thirds inside crop box
            for (i in 1..2) {
                val gx = rect.left + rect.width * (i / 3f)
                val gy = rect.top + rect.height * (i / 3f)
                drawLine(Color.White.copy(alpha = 0.35f), Offset(gx, rect.top), Offset(gx, rect.bottom), 1.dp.toPx())
                drawLine(Color.White.copy(alpha = 0.35f), Offset(rect.left, gy), Offset(rect.right, gy), 1.dp.toPx())
            }
            if (interactive) {
                val tick = 14.dp.toPx().coerceAtMost(rect.width * 0.25f).coerceAtMost(rect.height * 0.25f)
                val strokeW = 3.5.dp.toPx()
                // Top-left
                drawLine(accentColor, rect.topLeft, Offset(rect.left + tick, rect.top), strokeW)
                drawLine(accentColor, rect.topLeft, Offset(rect.left, rect.top + tick), strokeW)
                // Top-right
                drawLine(accentColor, Offset(rect.right, rect.top), Offset(rect.right - tick, rect.top), strokeW)
                drawLine(accentColor, Offset(rect.right, rect.top), Offset(rect.right, rect.top + tick), strokeW)
                // Bottom-left
                drawLine(accentColor, Offset(rect.left, rect.bottom), Offset(rect.left + tick, rect.bottom), strokeW)
                drawLine(accentColor, Offset(rect.left, rect.bottom), Offset(rect.left, rect.bottom - tick), strokeW)
                // Bottom-right
                drawLine(accentColor, Offset(rect.right, rect.bottom), Offset(rect.right - tick, rect.bottom), strokeW)
                drawLine(accentColor, Offset(rect.right, rect.bottom), Offset(rect.right, rect.bottom - tick), strokeW)
            }
        }
    }
}

@Composable
private fun LooksAndColorControls(
    params: EditParams,
    onSelectPreset: (EditFilterPreset) -> Unit,
    onBrightness: (Float) -> Unit,
    onContrast: (Float) -> Unit,
    onSaturation: (Float) -> Unit,
    onWarmth: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            EditFilterPreset.entries.forEach { preset ->
                val selected = params.preset == preset
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) LandscapeSkyBlue else StudioSurfaceElevated)
                        .border(1.dp, if (selected) LandscapeSkyBlue else StudioOutline, RoundedCornerShape(10.dp))
                        .clickable { onSelectPreset(preset) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("edit_preset_${preset.name.lowercase()}")
                ) {
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) StudioBlack else HudTextPrimary
                    )
                }
            }
        }

        EditSliderRow("EXPOSURE", params.brightness, -0.45f..0.45f, 100f, LandscapeSkyBlue, onBrightness)
        EditSliderRow("CONTRAST", params.contrast, -0.45f..0.55f, 100f, PortraitAmber, onContrast)
        EditSliderRow("SATURATION", params.saturation, -100f..60f, 1f, LandscapeSkyBlue, onSaturation)
        EditSliderRow("WARMTH", params.warmth, -0.4f..0.4f, 100f, PortraitAmber, onWarmth)
    }
}

@Composable
private fun CropAndTransformControls(
    params: EditParams,
    accent: Color,
    onSelectRatio: (EditCropRatio) -> Unit,
    onRotate90: () -> Unit,
    onFlipH: () -> Unit,
    onResetCrop: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            EditCropRatio.entries.forEach { ratio ->
                val selected = params.cropRatio == ratio
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) accent else StudioSurfaceElevated)
                        .border(1.dp, if (selected) accent else StudioOutline, RoundedCornerShape(8.dp))
                        .clickable { onSelectRatio(ratio) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("edit_crop_ratio_${ratio.name.lowercase()}")
                ) {
                    Text(
                        text = ratio.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) StudioBlack else HudTextPrimary
                    )
                }
            }
        }

        Text(
            text = "Drag inside preview to reframe or pinch to zoom crop area.",
            style = MaterialTheme.typography.bodyMedium,
            color = HudTextSecondary
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onRotate90,
                modifier = Modifier.weight(1f).height(44.dp).testTag("edit_rotate_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Rotate ${params.rotationDegrees}°", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onFlipH,
                modifier = Modifier.weight(1f).height(44.dp).testTag("edit_flip_button")
            ) {
                Icon(Icons.Default.Flip, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (params.flipHorizontal) "Flipped" else "Flip H", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onResetCrop,
                modifier = Modifier.weight(0.9f).height(44.dp).testTag("edit_reset_crop_button")
            ) {
                Text("Reset", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun TrimVideoControls(
    params: EditParams,
    onRangeChanged: (Long, Long) -> Unit
) {
    val dur = params.durationMs.coerceAtLeast(1000L).toFloat()
    val startVal = params.trimStartMs.toFloat().coerceIn(0f, dur)
    val endVal = (if (params.trimEndMs > 0L) params.trimEndMs else params.durationMs).toFloat().coerceIn(startVal, dur)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "IN ${formatMs(startVal.toLong())}",
                style = MaterialTheme.typography.labelMedium,
                color = LandscapeSkyBlue
            )
            Text(
                text = "CLIP ${formatMs((endVal - startVal).toLong())}",
                style = MaterialTheme.typography.labelMedium,
                color = HudTextPrimary
            )
            Text(
                text = "OUT ${formatMs(endVal.toLong())}",
                style = MaterialTheme.typography.labelMedium,
                color = PortraitAmber
            )
        }
        RangeSlider(
            value = startVal..endVal,
            onValueChange = { range ->
                onRangeChanged(range.start.toLong(), range.endInclusive.toLong())
            },
            valueRange = 0f..dur,
            colors = SliderDefaults.colors(
                thumbColor = LandscapeSkyBlue,
                activeTrackColor = LandscapeSkyBlue
            )
        )
    }
}

@Composable
private fun EditSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    displayMultiplier: Float,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = HudTextSecondary,
            modifier = Modifier.width(76.dp)
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = StudioOutline
            ),
            modifier = Modifier.weight(1f).height(32.dp)
        )
        Text(
            text = String.format(Locale.US, "%.0f", value * displayMultiplier),
            style = MaterialTheme.typography.labelSmall,
            color = HudTextPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.width(38.dp)
        )
    }
}

@Composable
private fun EditTargetChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(if (selected) accent else StudioSurfaceElevated)
            .border(1.dp, if (selected) accent else StudioOutline, RoundedCornerShape(99.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) StudioBlack else accent
        )
    }
}

private fun formatMs(ms: Long): String {
    val totalTenths = (ms / 100L).coerceAtLeast(0L)
    val secs = (totalTenths / 10L) % 60L
    val mins = (totalTenths / 600L)
    val tenths = totalTenths % 10L
    return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
}
