package com.example.ui.gallery

import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.domain.model.EditSessionInput
import com.example.domain.model.GalleryFilter
import com.example.domain.model.GalleryPairItem
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.LandscapeSkyBlue
import com.example.ui.theme.PortraitAmber
import com.example.ui.theme.RecCrimson
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBlack
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    viewModel: GalleryViewModel,
    onNavigateBack: () -> Unit,
    onOpenEditor: (EditSessionInput) -> Unit
) {
    val context = LocalContext.current
    val pairs by viewModel.filteredPairs.collectAsStateWithLifecycle()
    val activeFilter by viewModel.filter.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val selectedPair by viewModel.selectedPair.collectAsStateWithLifecycle()

    var pendingDeletePair by remember { mutableStateOf<GalleryPairItem?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val isVideo = mime.startsWith("video/")
            onOpenEditor(
                EditSessionInput(
                    baseName = "Imported",
                    isVideo = isVideo,
                    landscapeUri = uri,
                    portraitUri = uri,
                    isImportedMedia = true
                )
            )
        }
    }

    Scaffold(
        containerColor = StudioBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Dual Gallery",
                        style = MaterialTheme.typography.titleLarge,
                        color = HudTextPrimary
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("gallery_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Camera",
                            tint = HudTextPrimary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        modifier = Modifier.testTag("gallery_import_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = "Import & Edit Media",
                            tint = PortraitAmber
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = StudioBackground)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Filter chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                GalleryFilter.entries.forEach { filter ->
                    val selected = filter == activeFilter
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.setFilter(filter) },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LandscapeSkyBlue.copy(alpha = 0.22f),
                            selectedLabelColor = LandscapeSkyBlue
                        ),
                        modifier = Modifier.testTag("gallery_filter_${filter.name.lowercase()}")
                    )
                }
            }

            when {
                isLoading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        CircularProgressIndicator(color = LandscapeSkyBlue)
                    }
                }
                pairs.isEmpty() -> {
                    EmptyGalleryState(
                        onReturnToCamera = onNavigateBack,
                        onImportMedia = {
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(pairs, key = { it.baseName }) { pair ->
                            GalleryPairCard(
                                pair = pair,
                                onInspect = { viewModel.selectPair(pair) },
                                onEdit = {
                                    onOpenEditor(
                                        EditSessionInput(
                                            baseName = pair.baseName,
                                            isVideo = pair.isVideo,
                                            landscapeUri = pair.landscapeUri,
                                            portraitUri = pair.portraitUri
                                        )
                                    )
                                },
                                onShare = {
                                    viewModel.buildSharePairIntent(pair)?.let { intent ->
                                        context.startActivity(Intent.createChooser(intent, "Share DualFrame Pair"))
                                    }
                                },
                                onDelete = { pendingDeletePair = pair }
                            )
                        }
                    }
                }
            }
        }
    }

    // Inspector Dialog
    val inspectItem = selectedPair
    if (inspectItem != null) {
        GalleryPairInspectorDialog(
            pair = inspectItem,
            onDismiss = { viewModel.selectPair(null) },
            onEdit = {
                viewModel.selectPair(null)
                onOpenEditor(
                    EditSessionInput(
                        baseName = inspectItem.baseName,
                        isVideo = inspectItem.isVideo,
                        landscapeUri = inspectItem.landscapeUri,
                        portraitUri = inspectItem.portraitUri
                    )
                )
            },
            onShareBoth = {
                viewModel.buildSharePairIntent(inspectItem)?.let { intent ->
                    context.startActivity(Intent.createChooser(intent, "Share DualFrame Pair"))
                }
            },
            onShareSingle = { uri ->
                viewModel.buildShareSingleIntent(uri, inspectItem.isVideo)?.let { intent ->
                    context.startActivity(Intent.createChooser(intent, "Export Clip"))
                }
            },
            onDelete = { pendingDeletePair = inspectItem }
        )
    }

    // Delete Confirmation Dialog
    val deleteTarget = pendingDeletePair
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDeletePair = null },
            containerColor = StudioSurface,
            title = { Text("Delete DualFrame Pair?", color = HudTextPrimary) },
            text = {
                Text(
                    "Remove ${deleteTarget.baseName} (${if (deleteTarget.isVideo) "video" else "photo"} L & P files) from device storage?",
                    color = HudTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePair(deleteTarget)
                        pendingDeletePair = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RecCrimson)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePair = null }) {
                    Text("Cancel", color = HudTextPrimary)
                }
            }
        )
    }
}

@Composable
private fun GalleryPairCard(
    pair: GalleryPairItem,
    onInspect: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val dateLabel = remember(pair.timestampMs) {
        SimpleDateFormat("MMM dd • HH:mm", Locale.US).format(Date(pair.timestampMs))
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = StudioSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioOutline, RoundedCornerShape(16.dp))
            .clickable(onClick = onInspect)
            .testTag("gallery_pair_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (pair.isVideo) Icons.Default.Videocam else Icons.Default.PhotoCamera,
                        contentDescription = null,
                        tint = if (pair.isVideo) RecCrimson else LandscapeSkyBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = pair.baseName,
                            style = MaterialTheme.typography.labelLarge,
                            color = HudTextPrimary
                        )
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = HudTextSecondary
                        )
                    }
                }

                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Pair", tint = PortraitAmber)
                    }
                    IconButton(onClick = onShare) {
                        Icon(Icons.Default.Share, contentDescription = "Share Pair", tint = LandscapeSkyBlue)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Pair", tint = RecCrimson)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                PairThumbnailBox(
                    label = "L",
                    uri = pair.landscapeUri,
                    isVideo = pair.isVideo,
                    accent = LandscapeSkyBlue,
                    modifier = Modifier.weight(1.3f)
                )
                PairThumbnailBox(
                    label = "P",
                    uri = pair.portraitUri,
                    isVideo = pair.isVideo,
                    accent = PortraitAmber,
                    modifier = Modifier.weight(0.85f)
                )
            }
        }
    }
}

@Composable
private fun PairThumbnailBox(
    label: String,
    uri: Uri?,
    isVideo: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioBlack)
            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
    ) {
        if (uri == null) {
            Text("Not saved", style = MaterialTheme.typography.labelSmall, color = HudTextSecondary)
        } else if (!isVideo) {
            AsyncImage(
                model = uri,
                contentDescription = "$label thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val videoFrame by produceState<Bitmap?>(initialValue = null, uri) {
                value = withContext(Dispatchers.IO) {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } catch (_: Throwable) {
                        null
                    } finally {
                        runCatching { retriever.release() }
                    }
                }
            }
            if (videoFrame != null) {
                Image(
                    bitmap = videoFrame!!.asImageBitmap(),
                    contentDescription = "$label video thumbnail",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(accent)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = StudioBlack)
        }
    }
}

@Composable
private fun GalleryPairInspectorDialog(
    pair: GalleryPairItem,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onShareBoth: () -> Unit,
    onShareSingle: (Uri) -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(StudioBackground)
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close", tint = HudTextPrimary)
                }
                Text(pair.baseName, style = MaterialTheme.typography.titleMedium, color = HudTextPrimary)
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Pair", tint = PortraitAmber)
                    }
                    IconButton(onClick = onShareBoth) {
                        Icon(Icons.Default.Share, contentDescription = "Share Both", tint = LandscapeSkyBlue)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Pair", tint = RecCrimson)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (pair.isVideo) {
                val lPlayer = remember(pair.landscapeUri) {
                    pair.landscapeUri?.let { uri ->
                        ExoPlayer.Builder(context).build().apply {
                            setMediaItem(MediaItem.fromUri(uri))
                            repeatMode = Player.REPEAT_MODE_ALL
                            prepare()
                            playWhenReady = true
                        }
                    }
                }
                val pPlayer = remember(pair.portraitUri) {
                    pair.portraitUri?.let { uri ->
                        ExoPlayer.Builder(context).build().apply {
                            setMediaItem(MediaItem.fromUri(uri))
                            repeatMode = Player.REPEAT_MODE_ALL
                            volume = 0f
                            prepare()
                            playWhenReady = true
                        }
                    }
                }
                DisposableEffect(lPlayer, pPlayer) {
                    onDispose {
                        lPlayer?.release()
                        pPlayer?.release()
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    if (lPlayer != null) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = true
                                    player = lPlayer
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1.2f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.5.dp, LandscapeSkyBlue, RoundedCornerShape(12.dp))
                        )
                    }
                    if (pPlayer != null) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = true
                                    player = pPlayer
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.5.dp, PortraitAmber, RoundedCornerShape(12.dp))
                        )
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    pair.landscapeUri?.let { uri ->
                        AsyncImage(
                            model = uri,
                            contentDescription = "Landscape Photo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .weight(1.2f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(StudioBlack)
                                .border(1.5.dp, LandscapeSkyBlue, RoundedCornerShape(12.dp))
                        )
                    }
                    pair.portraitUri?.let { uri ->
                        AsyncImage(
                            model = uri,
                            contentDescription = "Portrait Photo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(StudioBlack)
                                .border(1.5.dp, PortraitAmber, RoundedCornerShape(12.dp))
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                pair.landscapeUri?.let { uri ->
                    OutlinedButton(
                        onClick = { onShareSingle(uri) },
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Text("Export L", color = LandscapeSkyBlue)
                    }
                }
                pair.portraitUri?.let { uri ->
                    OutlinedButton(
                        onClick = { onShareSingle(uri) },
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Text("Export P", color = PortraitAmber)
                    }
                }
                Button(
                    onClick = onShareBoth,
                    colors = ButtonDefaults.buttonColors(containerColor = LandscapeSkyBlue, contentColor = StudioBlack),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text("Share Pair")
                }
            }
        }
    }
}

@Composable
private fun EmptyGalleryState(
    onReturnToCamera: () -> Unit,
    onImportMedia: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(32.dp)
    ) {
        Icon(
            imageVector = Icons.Default.PhotoLibrary,
            contentDescription = null,
            tint = LandscapeSkyBlue,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "No DualFrame Captures Yet",
            style = MaterialTheme.typography.titleMedium,
            color = HudTextPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Shoot a dual photo/video or import media to create paired Landscape (_L) and Portrait (_P) exports.",
            style = MaterialTheme.typography.bodyMedium,
            color = HudTextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onImportMedia,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Import & Edit", color = PortraitAmber)
            }
            Button(
                onClick = onReturnToCamera,
                colors = ButtonDefaults.buttonColors(containerColor = LandscapeSkyBlue, contentColor = StudioBlack),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Back to Camera")
            }
        }
    }
}
