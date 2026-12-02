package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.camera.core.ImageProxy
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.Crop
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.domain.math.FrameGeometry
import com.example.domain.model.DualCaptureResult
import com.example.domain.model.EditColorUtils
import com.example.domain.model.EditParams
import com.example.domain.model.EditSessionInput
import com.example.domain.model.NormalizedFrame
import com.example.domain.model.SaveBehavior
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.roundToInt

@Singleton
class MediaProcessingRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val timestampFormatter = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
    private val exifFormatter = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)

    private val captureCacheDir: File
        get() = File(context.cacheDir, "dualframe_captures").apply { mkdirs() }

    suspend fun processDualPhoto(
        imageProxy: ImageProxy,
        mirrorFront: Boolean,
        landscapeFrame: NormalizedFrame,
        portraitFrame: NormalizedFrame,
        saveBehavior: SaveBehavior
    ): DualCaptureResult = withContext(Dispatchers.Default) {
        val rotationDegrees = imageProxy.imageInfo.rotationDegrees
        val sourceBitmap = decodeImageProxyToBitmap(imageProxy)
        val orientedBitmap = orientBitmap(sourceBitmap, rotationDegrees, mirrorFront)
        if (orientedBitmap !== sourceBitmap) {
            sourceBitmap.recycle()
        }

        val fullW = orientedBitmap.width
        val fullH = orientedBitmap.height
        val lRect = FrameGeometry.toPixelRect(landscapeFrame, fullW, fullH)
        val pRect = FrameGeometry.toPixelRect(portraitFrame, fullW, fullH)

        val lBitmap = Bitmap.createBitmap(
            orientedBitmap,
            lRect.left,
            lRect.top,
            lRect.width().coerceAtLeast(2),
            lRect.height().coerceAtLeast(2)
        )
        val pBitmap = Bitmap.createBitmap(
            orientedBitmap,
            pRect.left,
            pRect.top,
            pRect.width().coerceAtLeast(2),
            pRect.height().coerceAtLeast(2)
        )
        orientedBitmap.recycle()

        val baseName = "DualFrame_${timestampFormatter.format(Date())}"
        val lCacheFile = File(captureCacheDir, "${baseName}_L.jpg")
        val pCacheFile = File(captureCacheDir, "${baseName}_P.jpg")

        saveBitmapWithExif(
            bitmap = lBitmap,
            destFile = lCacheFile,
            tag = "DualFrame Landscape (${landscapeFrame.presetLabel})"
        )
        saveBitmapWithExif(
            bitmap = pBitmap,
            destFile = pCacheFile,
            tag = "DualFrame Portrait (${portraitFrame.presetLabel})"
        )

        val lDims = "${lBitmap.width}x${lBitmap.height}"
        val pDims = "${pBitmap.width}x${pBitmap.height}"
        lBitmap.recycle()
        pBitmap.recycle()

        var lUri: Uri? = fileToProviderUri(lCacheFile)
        var pUri: Uri? = fileToProviderUri(pCacheFile)
        var saved = false

        when (saveBehavior) {
            SaveBehavior.BOTH -> {
                lUri = publishImageToMediaStore(lCacheFile, "${baseName}_L.jpg")
                pUri = publishImageToMediaStore(pCacheFile, "${baseName}_P.jpg")
                saved = true
            }
            SaveBehavior.L_ONLY -> {
                lUri = publishImageToMediaStore(lCacheFile, "${baseName}_L.jpg")
                pUri = null
                saved = true
            }
            SaveBehavior.P_ONLY -> {
                lUri = null
                pUri = publishImageToMediaStore(pCacheFile, "${baseName}_P.jpg")
                saved = true
            }
            SaveBehavior.ASK -> Unit
        }

        DualCaptureResult(
            id = UUID.randomUUID().toString(),
            isVideo = false,
            baseName = baseName,
            landscapeUri = lUri,
            portraitUri = pUri,
            landscapeFilePath = lCacheFile.absolutePath,
            portraitFilePath = pCacheFile.absolutePath,
            landscapePresetLabel = landscapeFrame.presetLabel,
            portraitPresetLabel = portraitFrame.presetLabel,
            landscapeResolution = lDims,
            portraitResolution = pDims,
            savedToGallery = saved
        )
    }

    suspend fun exportDualVideos(
        masterVideoFile: File,
        landscapeFrame: NormalizedFrame,
        portraitFrame: NormalizedFrame,
        saveBehavior: SaveBehavior,
        onProgress: (stage: String, progress: Float) -> Unit
    ): DualCaptureResult = withContext(Dispatchers.IO) {
        val baseName = "DualFrame_${timestampFormatter.format(Date())}"
        val lOutFile = File(captureCacheDir, "${baseName}_L.mp4")
        val pOutFile = File(captureCacheDir, "${baseName}_P.mp4")

        val exportL = saveBehavior != SaveBehavior.P_ONLY
        val exportP = saveBehavior != SaveBehavior.L_ONLY

        val lCrop = FrameGeometry.toMedia3CropBounds(landscapeFrame)
        val pCrop = FrameGeometry.toMedia3CropBounds(portraitFrame)

        if (exportL) {
            onProgress("Exporting Landscape (_L)", 0.05f)
            transformVideoWithCrop(
                inputFile = masterVideoFile,
                outputFile = lOutFile,
                crop = Crop(lCrop.left, lCrop.right, lCrop.bottom, lCrop.top),
                onProgress = { pct ->
                    val overall = if (exportP) pct * 0.5f else pct
                    onProgress("Exporting Landscape (_L)", overall)
                }
            )
        }

        if (exportP) {
            onProgress("Exporting Portrait (_P)", if (exportL) 0.52f else 0.05f)
            transformVideoWithCrop(
                inputFile = masterVideoFile,
                outputFile = pOutFile,
                crop = Crop(pCrop.left, pCrop.right, pCrop.bottom, pCrop.top),
                onProgress = { pct ->
                    val overall = if (exportL) 0.5f + pct * 0.5f else pct
                    onProgress("Exporting Portrait (_P)", overall)
                }
            )
        }

        val lRes = if (lOutFile.exists()) readVideoDimensions(lOutFile) else "--"
        val pRes = if (pOutFile.exists()) readVideoDimensions(pOutFile) else "--"

        var lUri: Uri? = if (lOutFile.exists()) fileToProviderUri(lOutFile) else null
        var pUri: Uri? = if (pOutFile.exists()) fileToProviderUri(pOutFile) else null
        var saved = false

        when (saveBehavior) {
            SaveBehavior.BOTH -> {
                if (lOutFile.exists()) lUri = publishVideoToMediaStore(lOutFile, "${baseName}_L.mp4")
                if (pOutFile.exists()) pUri = publishVideoToMediaStore(pOutFile, "${baseName}_P.mp4")
                saved = true
            }
            SaveBehavior.L_ONLY -> {
                if (lOutFile.exists()) lUri = publishVideoToMediaStore(lOutFile, "${baseName}_L.mp4")
                pUri = null
                saved = true
            }
            SaveBehavior.P_ONLY -> {
                lUri = null
                if (pOutFile.exists()) pUri = publishVideoToMediaStore(pOutFile, "${baseName}_P.mp4")
                saved = true
            }
            SaveBehavior.ASK -> Unit
        }

        // Remove temporary master video once cropped exports exist
        if (masterVideoFile.exists()) {
            masterVideoFile.delete()
        }

        onProgress("Done", 1f)

        DualCaptureResult(
            id = UUID.randomUUID().toString(),
            isVideo = true,
            baseName = baseName,
            landscapeUri = lUri,
            portraitUri = pUri,
            landscapeFilePath = lOutFile.takeIf { it.exists() }?.absolutePath,
            portraitFilePath = pOutFile.takeIf { it.exists() }?.absolutePath,
            landscapePresetLabel = landscapeFrame.presetLabel,
            portraitPresetLabel = portraitFrame.presetLabel,
            landscapeResolution = lRes,
            portraitResolution = pRes,
            savedToGallery = saved
        )
    }

    suspend fun commitCaptureToGallery(
        result: DualCaptureResult,
        saveLandscape: Boolean,
        savePortrait: Boolean
    ): DualCaptureResult = withContext(Dispatchers.IO) {
        var newLUri = result.landscapeUri
        var newPUri = result.portraitUri

        if (saveLandscape && result.landscapeFilePath != null) {
            val lFile = File(result.landscapeFilePath)
            if (lFile.exists()) {
                newLUri = if (result.isVideo) {
                    publishVideoToMediaStore(lFile, "${result.baseName}_L.mp4")
                } else {
                    publishImageToMediaStore(lFile, "${result.baseName}_L.jpg")
                }
            }
        } else if (!saveLandscape) {
            newLUri = null
        }

        if (savePortrait && result.portraitFilePath != null) {
            val pFile = File(result.portraitFilePath)
            if (pFile.exists()) {
                newPUri = if (result.isVideo) {
                    publishVideoToMediaStore(pFile, "${result.baseName}_P.mp4")
                } else {
                    publishImageToMediaStore(pFile, "${result.baseName}_P.jpg")
                }
            }
        } else if (!savePortrait) {
            newPUri = null
        }

        result.copy(
            landscapeUri = newLUri,
            portraitUri = newPUri,
            savedToGallery = true
        )
    }

    fun buildShareIntent(uris: List<Uri>, isVideo: Boolean): Intent? {
        val validUris = uris.distinct()
        if (validUris.isEmpty()) return null
        val mime = if (isVideo) "video/mp4" else "image/jpeg"

        return if (validUris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, validUris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mime
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(validUris))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    fun createMasterVideoTempFile(): File {
        return File(captureCacheDir, "master_${System.currentTimeMillis()}.mp4")
    }

    @OptIn(UnstableApi::class)
    fun buildMedia3VideoEffects(params: EditParams): List<Effect> {
        val effects = mutableListOf<Effect>()
        if (params.preset.grayscale) {
            effects += RgbFilter.createGrayscaleFilter()
        } else if (abs(params.saturation) > 0.5f) {
            effects += HslAdjustment.Builder()
                .adjustSaturation(params.saturation.coerceIn(-100f, 100f))
                .build()
        }
        if (abs(params.brightness) > 0.005f) {
            effects += Brightness(params.brightness.coerceIn(-0.9f, 0.9f))
        }
        if (abs(params.contrast) > 0.005f) {
            effects += Contrast(params.contrast.coerceIn(-0.9f, 0.9f))
        }
        if (abs(params.warmth) > 0.005f) {
            val r = (1f + params.warmth * 0.35f).coerceIn(0.6f, 1.4f)
            val b = (1f - params.warmth * 0.35f).coerceIn(0.6f, 1.4f)
            effects += RgbAdjustment.Builder()
                .setRedScale(r)
                .setBlueScale(b)
                .build()
        }
        if (params.rotationDegrees != 0 || params.flipHorizontal) {
            val media3Angle = if (params.flipHorizontal) {
                params.rotationDegrees.toFloat()
            } else {
                (-params.rotationDegrees).toFloat()
            }
            effects += ScaleAndRotateTransformation.Builder()
                .setRotationDegrees(media3Angle)
                .setScale(if (params.flipHorizontal) -1f else 1f, 1f)
                .build()
        }
        if (params.hasCrop) {
            val left = (params.cropLeft.coerceIn(0f, 0.95f) * 2f - 1f).coerceIn(-1f, 0.95f)
            val right = (params.cropRight.coerceIn(params.cropLeft + 0.05f, 1f) * 2f - 1f).coerceIn(left + 0.05f, 1f)
            val top = (1f - params.cropTop.coerceIn(0f, 0.95f) * 2f).coerceIn(-0.95f, 1f)
            val bottom = (1f - params.cropBottom.coerceIn(params.cropTop + 0.05f, 1f) * 2f).coerceIn(-1f, top - 0.05f)
            effects += Crop(left, right, bottom, top)
        }
        return effects
    }

    suspend fun readVideoMetadata(uri: Uri): Triple<Long, Int, Int> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1920
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1080
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) Triple(dur, h, w) else Triple(dur, w, h)
        } catch (_: Throwable) {
            Triple(0L, 1920, 1080)
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun exportEditedPhotos(
        session: EditSessionInput,
        lParams: EditParams?,
        pParams: EditParams?
    ): DualCaptureResult = withContext(Dispatchers.Default) {
        val baseName = "DualFrame_${timestampFormatter.format(Date())}_EDIT"
        var lUri: Uri? = null
        var pUri: Uri? = null
        var lPath: String? = null
        var pPath: String? = null
        var lDims = "--"
        var pDims = "--"

        if (lParams != null && session.landscapeUri != null) {
            val lFile = File(captureCacheDir, "${baseName}_L.jpg")
            val dims = renderEditedPhotoToFile(
                sourceUri = session.landscapeUri,
                params = lParams,
                destFile = lFile,
                exifComment = "DualFrame Edited L (${lParams.preset.label})"
            )
            lDims = dims
            lPath = lFile.absolutePath
            lUri = publishImageToMediaStore(lFile, "${baseName}_L.jpg")
        }

        if (pParams != null && session.portraitUri != null) {
            val pFile = File(captureCacheDir, "${baseName}_P.jpg")
            val dims = renderEditedPhotoToFile(
                sourceUri = session.portraitUri,
                params = pParams,
                destFile = pFile,
                exifComment = "DualFrame Edited P (${pParams.preset.label})"
            )
            pDims = dims
            pPath = pFile.absolutePath
            pUri = publishImageToMediaStore(pFile, "${baseName}_P.jpg")
        }

        DualCaptureResult(
            id = UUID.randomUUID().toString(),
            isVideo = false,
            baseName = baseName,
            landscapeUri = lUri,
            portraitUri = pUri,
            landscapeFilePath = lPath,
            portraitFilePath = pPath,
            landscapePresetLabel = lParams?.cropRatio?.label ?: "Edit",
            portraitPresetLabel = pParams?.cropRatio?.label ?: "Edit",
            landscapeResolution = lDims,
            portraitResolution = pDims,
            savedToGallery = true
        )
    }

    suspend fun exportEditedVideos(
        session: EditSessionInput,
        lParams: EditParams?,
        pParams: EditParams?,
        onProgress: (stage: String, progress: Float) -> Unit
    ): DualCaptureResult = withContext(Dispatchers.IO) {
        val baseName = "DualFrame_${timestampFormatter.format(Date())}_EDIT"
        val exportL = lParams != null && session.landscapeUri != null
        val exportP = pParams != null && session.portraitUri != null

        var lUri: Uri? = null
        var pUri: Uri? = null
        var lPath: String? = null
        var pPath: String? = null
        var lDims = "--"
        var pDims = "--"

        if (exportL) {
            val lFile = File(captureCacheDir, "${baseName}_L.mp4")
            onProgress("Exporting Edited Landscape (_L)", 0.05f)
            transformEditedVideo(
                inputUri = session.landscapeUri!!,
                outputFile = lFile,
                params = lParams!!,
                onProgress = { pct ->
                    onProgress("Exporting Edited Landscape (_L)", if (exportP) pct * 0.5f else pct)
                }
            )
            lDims = readVideoDimensions(lFile)
            lPath = lFile.absolutePath
            lUri = publishVideoToMediaStore(lFile, "${baseName}_L.mp4")
        }

        if (exportP) {
            val pFile = File(captureCacheDir, "${baseName}_P.mp4")
            onProgress("Exporting Edited Portrait (_P)", if (exportL) 0.52f else 0.05f)
            transformEditedVideo(
                inputUri = session.portraitUri!!,
                outputFile = pFile,
                params = pParams!!,
                onProgress = { pct ->
                    onProgress("Exporting Edited Portrait (_P)", if (exportL) 0.5f + pct * 0.5f else pct)
                }
            )
            pDims = readVideoDimensions(pFile)
            pPath = pFile.absolutePath
            pUri = publishVideoToMediaStore(pFile, "${baseName}_P.mp4")
        }

        onProgress("Done", 1f)

        DualCaptureResult(
            id = UUID.randomUUID().toString(),
            isVideo = true,
            baseName = baseName,
            landscapeUri = lUri,
            portraitUri = pUri,
            landscapeFilePath = lPath,
            portraitFilePath = pPath,
            landscapePresetLabel = lParams?.cropRatio?.label ?: "Edit",
            portraitPresetLabel = pParams?.cropRatio?.label ?: "Edit",
            landscapeResolution = lDims,
            portraitResolution = pDims,
            savedToGallery = true
        )
    }

    private fun renderEditedPhotoToFile(
        sourceUri: Uri,
        params: EditParams,
        destFile: File,
        exifComment: String
    ): String {
        val raw = context.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input)
        } ?: throw IllegalStateException("Unable to decode image")

        val exifOrientation = runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val exifRotation = when (exifOrientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        val exifMatrix = if (exifRotation != 0f) {
            Matrix().apply { postRotate(exifRotation) }
        } else null
        val upright = if (exifMatrix != null) {
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, exifMatrix, true).also {
                if (it !== raw) raw.recycle()
            }
        } else {
            raw
        }

        val oriented = if (params.rotationDegrees != 0 || params.flipHorizontal) {
            val userMatrix = Matrix().apply {
                if (params.rotationDegrees != 0) postRotate(params.rotationDegrees.toFloat())
                if (params.flipHorizontal) postScale(-1f, 1f)
            }
            Bitmap.createBitmap(upright, 0, 0, upright.width, upright.height, userMatrix, true).also {
                if (it !== upright) upright.recycle()
            }
        } else {
            upright
        }

        val left = (params.cropLeft * oriented.width).roundToInt().coerceIn(0, (oriented.width - 2).coerceAtLeast(0))
        val top = (params.cropTop * oriented.height).roundToInt().coerceIn(0, (oriented.height - 2).coerceAtLeast(0))
        val right = (params.cropRight * oriented.width).roundToInt().coerceIn(left + 2, oriented.width)
        val bottom = (params.cropBottom * oriented.height).roundToInt().coerceIn(top + 2, oriented.height)

        val cropped = Bitmap.createBitmap(
            oriented,
            left,
            top,
            (right - left).coerceAtLeast(2),
            (bottom - top).coerceAtLeast(2)
        )
        if (cropped !== oriented) oriented.recycle()

        val graded = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(graded)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(EditColorUtils.buildAndroidColorMatrix(params))
        }
        canvas.drawBitmap(cropped, 0f, 0f, paint)
        cropped.recycle()

        saveBitmapWithExif(graded, destFile, exifComment)
        val dims = "${graded.width}x${graded.height}"
        graded.recycle()
        return dims
    }

    @OptIn(UnstableApi::class)
    private suspend fun transformEditedVideo(
        inputUri: Uri,
        outputFile: File,
        params: EditParams,
        onProgress: (Float) -> Unit
    ) {
        val mediaItemBuilder = MediaItem.Builder().setUri(inputUri)
        if (params.hasTrim) {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(params.trimStartMs.coerceAtLeast(0L))
                    .setEndPositionMs(params.trimEndMs.coerceAtLeast(params.trimStartMs + 200L))
                    .build()
            )
        }
        val editedMediaItem = EditedMediaItem.Builder(mediaItemBuilder.build())
            .setEffects(Effects(emptyList(), buildMedia3VideoEffects(params)))
            .build()
        runTransformer(editedMediaItem, outputFile, onProgress)
    }

    @OptIn(UnstableApi::class)
    private suspend fun transformVideoWithCrop(
        inputFile: File,
        outputFile: File,
        crop: Crop,
        onProgress: (Float) -> Unit
    ) {
        val mediaItem = MediaItem.fromUri(Uri.fromFile(inputFile))
        val editedMediaItem = EditedMediaItem.Builder(mediaItem)
            .setEffects(Effects(emptyList(), listOf(crop)))
            .build()
        runTransformer(editedMediaItem, outputFile, onProgress)
    }

    @OptIn(UnstableApi::class)
    private suspend fun runTransformer(
        editedMediaItem: EditedMediaItem,
        outputFile: File,
        onProgress: (Float) -> Unit
    ) = withContext(Dispatchers.Main) {
        if (outputFile.exists()) outputFile.delete()

        suspendCancellableCoroutine { continuation ->
            val mainHandler = Handler(Looper.getMainLooper())
            var finished = false
            val progressHolder = ProgressHolder()
            var transformer: Transformer? = null

            val progressRunnable = object : Runnable {
                override fun run() {
                    if (finished) return
                    val t = transformer ?: return
                    val state = t.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress((progressHolder.progress / 100f).coerceIn(0f, 0.99f))
                    }
                    if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                        mainHandler.postDelayed(this, 120L)
                    }
                }
            }

            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    finished = true
                    mainHandler.removeCallbacks(progressRunnable)
                    onProgress(1f)
                    if (continuation.isActive) {
                        continuation.resume(Unit)
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    finished = true
                    mainHandler.removeCallbacks(progressRunnable)
                    if (continuation.isActive) {
                        continuation.resumeWithException(exportException)
                    }
                }
            }

            transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .addListener(listener)
                .build()

            transformer.start(editedMediaItem, outputFile.absolutePath)
            mainHandler.postDelayed(progressRunnable, 120L)

            continuation.invokeOnCancellation {
                finished = true
                mainHandler.removeCallbacks(progressRunnable)
                mainHandler.post { transformer.cancel() }
            }
        }
    }

    private fun decodeImageProxyToBitmap(imageProxy: ImageProxy): Bitmap {
        return try {
            val buffer = imageProxy.planes[0].buffer
            val bytes = ByteArray(buffer.remaining())
            buffer.get(bytes)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: imageProxy.toBitmap()
        } catch (_: Throwable) {
            imageProxy.toBitmap()
        }
    }

    private fun orientBitmap(bitmap: Bitmap, rotationDegrees: Int, mirrorHorizontal: Boolean): Bitmap {
        if (rotationDegrees == 0 && !mirrorHorizontal) return bitmap
        val matrix = Matrix().apply {
            if (rotationDegrees != 0) {
                postRotate(rotationDegrees.toFloat())
            }
            if (mirrorHorizontal) {
                postScale(-1f, 1f)
            }
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun saveBitmapWithExif(bitmap: Bitmap, destFile: File, tag: String) {
        FileOutputStream(destFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }
        runCatching {
            val exif = ExifInterface(destFile.absolutePath)
            exif.setAttribute(ExifInterface.TAG_MAKE, Build.MANUFACTURER)
            exif.setAttribute(ExifInterface.TAG_MODEL, Build.MODEL)
            exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, exifFormatter.format(Date()))
            exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            exif.setAttribute(ExifInterface.TAG_USER_COMMENT, tag)
            exif.saveAttributes()
        }
    }

    private fun publishImageToMediaStore(sourceFile: File, displayName: String): Uri {
        val resolver = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/DualFrame"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return fileToProviderUri(sourceFile)
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "DualFrame"
            ).apply { mkdirs() }
            val dest = File(dir, displayName)
            sourceFile.copyTo(dest, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf("image/jpeg"), null)
            Uri.fromFile(dest)
        }
    }

    private fun publishVideoToMediaStore(sourceFile: File, displayName: String): Uri {
        val resolver = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MOVIES}/DualFrame"
                )
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return fileToProviderUri(sourceFile)
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                "DualFrame"
            ).apply { mkdirs() }
            val dest = File(dir, displayName)
            sourceFile.copyTo(dest, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf("video/mp4"), null)
            Uri.fromFile(dest)
        }
    }

    private fun readVideoDimensions(videoFile: File): String {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoFile.absolutePath)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) "${h}x${w}" else "${w}x${h}"
        } catch (_: Throwable) {
            "--"
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun fileToProviderUri(file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}
