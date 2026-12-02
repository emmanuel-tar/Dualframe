package com.example.ui.review

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.domain.model.DualCaptureResult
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

@Composable
fun ReviewScreen(
    viewModel: ReviewViewModel,
    onDoneRetake: () -> Unit,
    onSavedNavigateBack: () -> Unit,
    onOpenEditor: (DualCaptureResult) -> Unit
) {
    val context = LocalContext.current
    val result by viewModel.captureResult.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val capture = result
    if (capture == null) {
        LaunchedEffect(Unit) { onDoneRetake() }
        return
    }

    Scaffold(
        containerColor = StudioBackground,
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            viewModel.clearReview()
                            onDoneRetake()
                        },
                        modifier = Modifier.testTag("review_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Retake",
                            tint = HudTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = if (capture.isVideo) "Dual Video Review" else "Dual Photo Review",
                            style = MaterialTheme.typography.titleMedium,
                            color = HudTextPrimary
                        )
                        Text(
                            text = capture.baseName,
                            style = MaterialTheme.typography.labelSmall,
                            color = HudTextSecondary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onOpenEditor(capture) },
                        modifier = Modifier.testTag("review_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit L & P",
                            tint = PortraitAmber
                        )
                    }
                    IconButton(
                        onClick = {
                            viewModel.buildShareIntent()?.let { shareIntent ->
                                context.startActivity(Intent.createChooser(shareIntent, "Share DualFrame Pair"))
                            }
                        },
                        modifier = Modifier.testTag("review_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share Both",
                            tint = LandscapeSkyBlue
                        )
                    }
                }
            }

            // Side-by-side L and P Preview Area
            if (capture.isVideo) {
                SyncedDualVideoReview(
                    capture = capture,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                )
            } else {
                DualPhotoReviewPanes(
                    capture = capture,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                )
            }

            // Save & Retake Action Deck
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioSurface)
                    .border(1.dp, StudioOutline, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .padding(14.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.clearReview()
                            onDoneRetake()
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("review_retake_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retake")
                    }

                    Button(
                        onClick = {
                            viewModel.saveSelection(saveL = true, saveP = true) {
                                viewModel.clearReview()
                                onSavedNavigateBack()
                            }
                        },
                        enabled = !isSaving && !capture.savedToGallery,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LandscapeSkyBlue,
                            contentColor = StudioBlack
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("review_save_both_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = StudioBlack,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (capture.savedToGallery) "Saved" else "Save Both")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.saveSelection(saveL = true, saveP = false) {
                                viewModel.clearReview()
                                onSavedNavigateBack()
                            }
                        },
                        enabled = !isSaving && capture.landscapeUri != null && !capture.savedToGallery,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("review_save_l_button")
                    ) {
                        Text("Save L Only", color = LandscapeSkyBlue, style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.saveSelection(saveL = false, saveP = true) {
                                viewModel.clearReview()
                                onSavedNavigateBack()
                            }
                        },
                        enabled = !isSaving && capture.portraitUri != null && !capture.savedToGallery,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("review_save_p_button")
                    ) {
                        Text("Save P Only", color = PortraitAmber, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun DualPhotoReviewPanes(
    capture: DualCaptureResult,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier) {
        val isWide = maxWidth > maxHeight
        if (isWide) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                PhotoPaneCard(
                    title = "L • ${capture.landscapePresetLabel}",
                    resolution = capture.landscapeResolution,
                    uri = capture.landscapeUri,
                    accent = LandscapeSkyBlue,
                    modifier = Modifier
                        .weight(1.3f)
                        .fillMaxHeight()
                )
                PhotoPaneCard(
                    title = "P • ${capture.portraitPresetLabel}",
                    resolution = capture.portraitResolution,
                    uri = capture.portraitUri,
                    accent = PortraitAmber,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                PhotoPaneCard(
                    title = "L • ${capture.landscapePresetLabel}",
                    resolution = capture.landscapeResolution,
                    uri = capture.landscapeUri,
                    accent = LandscapeSkyBlue,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
                PhotoPaneCard(
                    title = "P • ${capture.portraitPresetLabel}",
                    resolution = capture.portraitResolution,
                    uri = capture.portraitUri,
                    accent = PortraitAmber,
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun PhotoPaneCard(
    title: String,
    resolution: String,
    uri: Uri?,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(StudioBlack)
            .border(1.5.dp, accent, RoundedCornerShape(14.dp))
    ) {
        if (uri != null) {
            AsyncImage(
                model = uri,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.labelMedium, color = accent)
            Text(text = resolution, style = MaterialTheme.typography.labelSmall, color = HudTextSecondary)
        }
    }
}

@Composable
private fun SyncedDualVideoReview(
    capture: DualCaptureResult,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lPlayer = remember(capture.landscapeUri) {
        capture.landscapeUri?.let { uri ->
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(uri))
                repeatMode = Player.REPEAT_MODE_ALL
                prepare()
                playWhenReady = true
            }
        }
    }
    val pPlayer = remember(capture.portraitUri) {
        capture.portraitUri?.let { uri ->
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(uri))
                repeatMode = Player.REPEAT_MODE_ALL
                volume = 0f // avoid dual-audio echo
                prepare()
                playWhenReady = true
            }
        }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(1L) }

    LaunchedEffect(lPlayer, pPlayer) {
        while (true) {
            val master = lPlayer ?: pPlayer
            if (master != null) {
                currentPosMs = master.currentPosition.coerceAtLeast(0L)
                durationMs = master.duration.coerceAtLeast(1L)
                isPlaying = master.isPlaying
            }
            delay(150L)
        }
    }

    DisposableEffect(lPlayer, pPlayer) {
        onDispose {
            lPlayer?.release()
            pPlayer?.release()
        }
    }

    Column(modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (lPlayer != null) {
                VideoPlayerPane(
                    player = lPlayer,
                    title = "L • ${capture.landscapePresetLabel}",
                    resolution = capture.landscapeResolution,
                    accent = LandscapeSkyBlue,
                    modifier = Modifier
                        .weight(1.2f)
                        .fillMaxHeight()
                )
            }
            if (pPlayer != null) {
                VideoPlayerPane(
                    player = pPlayer,
                    title = "P • ${capture.portraitPresetLabel}",
                    resolution = capture.portraitResolution,
                    accent = PortraitAmber,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Synced Transport Controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioSurfaceElevated)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            IconButton(
                onClick = {
                    val targetPlay = !isPlaying
                    if (targetPlay) {
                        lPlayer?.play()
                        pPlayer?.play()
                    } else {
                        lPlayer?.pause()
                        pPlayer?.pause()
                    }
                    isPlaying = targetPlay
                }
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = HudTextPrimary
                )
            }
            Slider(
                value = (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                onValueChange = { frac ->
                    val targetMs = (frac * durationMs).toLong()
                    lPlayer?.seekTo(targetMs)
                    pPlayer?.seekTo(targetMs)
                    currentPosMs = targetMs
                },
                colors = SliderDefaults.colors(thumbColor = LandscapeSkyBlue, activeTrackColor = LandscapeSkyBlue),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    isMuted = !isMuted
                    lPlayer?.volume = if (isMuted) 0f else 1f
                }
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Toggle Sound",
                    tint = HudTextSecondary
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun VideoPlayerPane(
    player: ExoPlayer,
    title: String,
    resolution: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(StudioBlack)
            .border(1.5.dp, accent, RoundedCornerShape(14.dp))
    ) {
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
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.labelMedium, color = accent)
            Text(text = resolution, style = MaterialTheme.typography.labelSmall, color = HudTextSecondary)
        }
    }
}
