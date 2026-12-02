package com.example.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.domain.model.GalleryPairItem
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GalleryRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private data class RawMediaEntry(
        val uri: Uri,
        val displayName: String,
        val dateAddedSec: Long,
        val sizeBytes: Long,
        val durationMs: Long,
        val isVideo: Boolean
    )

    suspend fun loadDualFramePairs(): List<GalleryPairItem> = withContext(Dispatchers.IO) {
        val entries = mutableListOf<RawMediaEntry>()
        entries += queryImages()
        entries += queryVideos()

        val grouped = linkedMapOf<String, MutableList<RawMediaEntry>>()
        for (entry in entries.sortedByDescending { it.dateAddedSec }) {
            val baseName = extractBaseName(entry.displayName)
            grouped.getOrPut(baseName) { mutableListOf() }.add(entry)
        }

        grouped.map { (baseName, list) ->
            val lEntry = list.find { it.displayName.contains("_L.", ignoreCase = true) }
            val pEntry = list.find { it.displayName.contains("_P.", ignoreCase = true) }
            val primary = lEntry ?: pEntry ?: list.first()
            GalleryPairItem(
                baseName = baseName,
                timestampMs = primary.dateAddedSec * 1000L,
                isVideo = primary.isVideo,
                landscapeUri = lEntry?.uri,
                portraitUri = pEntry?.uri,
                landscapeSizeBytes = lEntry?.sizeBytes ?: 0L,
                portraitSizeBytes = pEntry?.sizeBytes ?: 0L,
                durationMs = primary.durationMs
            )
        }.sortedByDescending { it.timestampMs }
    }

    suspend fun deletePair(item: GalleryPairItem): Boolean = withContext(Dispatchers.IO) {
        var allDeleted = true
        listOfNotNull(item.landscapeUri, item.portraitUri).forEach { uri ->
            val deleted = runCatching {
                if (uri.scheme == "file") {
                    uri.path?.let { java.io.File(it).delete() } ?: false
                } else {
                    context.contentResolver.delete(uri, null, null) > 0
                }
            }.getOrDefault(false)
            if (!deleted) allDeleted = false
        }
        allDeleted
    }

    private fun queryImages(): List<RawMediaEntry> {
        val result = mutableListOf<RawMediaEntry>()
        val projection = mutableListOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.SIZE
        )
        val selection: String
        val selectionArgs: Array<String>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
            selectionArgs = arrayOf("%DualFrame%")
        } else {
            @Suppress("DEPRECATION")
            selection = "${MediaStore.Images.Media.DATA} LIKE ?"
            selectionArgs = arrayOf("%/DualFrame/%")
        }

        runCatching {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection.toTypedArray(),
                selection,
                selectionArgs,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val date = cursor.getLong(dateCol)
                    val size = cursor.getLong(sizeCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    result += RawMediaEntry(uri, name, date, size, 0L, false)
                }
            }
        }
        return result
    }

    private fun queryVideos(): List<RawMediaEntry> {
        val result = mutableListOf<RawMediaEntry>()
        val projection = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION
        )
        val selection: String
        val selectionArgs: Array<String>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
            selectionArgs = arrayOf("%DualFrame%")
        } else {
            @Suppress("DEPRECATION")
            selection = "${MediaStore.Video.Media.DATA} LIKE ?"
            selectionArgs = arrayOf("%/DualFrame/%")
        }

        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection.toTypedArray(),
                selection,
                selectionArgs,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val date = cursor.getLong(dateCol)
                    val size = cursor.getLong(sizeCol)
                    val dur = cursor.getLong(durCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    result += RawMediaEntry(uri, name, date, size, dur, true)
                }
            }
        }
        return result
    }

    private fun extractBaseName(displayName: String): String {
        val noExt = displayName.substringBeforeLast('.')
        return when {
            noExt.endsWith("_L", ignoreCase = true) -> noExt.dropLast(2)
            noExt.endsWith("_P", ignoreCase = true) -> noExt.dropLast(2)
            else -> noExt
        }
    }
}
