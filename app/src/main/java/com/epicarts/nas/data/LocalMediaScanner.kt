package com.epicarts.nas.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.Color
import com.epicarts.nas.ui.RecentFileItem
import com.epicarts.nas.ui.StorageUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private data class ScannedEntry(
    val uri: Uri,
    val name: String,
    val dateModifiedSec: Long,
    val badgeText: String,
    val badgeBg: Color,
    val badgeTint: Color
)

object LocalMediaScanner {

    suspend fun scan(context: Context, currentState: StorageUiState): StorageUiState =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val entries = mutableListOf<ScannedEntry>()

            val imagesCount = queryCollection(
                resolver = resolver,
                collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                badgeText = "IMG",
                badgeBg = Color(0xFF1D2D44),
                badgeTint = Color(0xFF7CB4FF),
                outEntries = entries
            )
            val videosCount = queryCollection(
                resolver = resolver,
                collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                badgeText = "VID",
                badgeBg = Color(0xFF361D2B),
                badgeTint = Color(0xFFFF7A90),
                outEntries = entries
            )
            val audioCount = queryCollection(
                resolver = resolver,
                collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                badgeText = "AUD",
                badgeBg = Color(0xFF1E332A),
                badgeTint = Color(0xFF74E0A8),
                outEntries = entries
            )

            val documentsCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                queryCollection(
                    resolver = resolver,
                    collection = MediaStore.Files.getContentUri("external"),
                    badgeText = "DOC",
                    badgeBg = Color(0xFF2B2640),
                    badgeTint = Color(0xFFB8A6FF),
                    outEntries = entries,
                    selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?",
                    selectionArgs = arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_DOCUMENT.toString())
                )
            } else {
                0
            }

            val apksCount = countApks(Environment.getExternalStorageDirectory())

            val recent = entries
                .sortedByDescending { it.dateModifiedSec }
                .take(12)
                .mapIndexed { index, entry ->
                    RecentFileItem(
                        id = "${entry.uri}_$index",
                        name = entry.name,
                        badgeText = entry.badgeText,
                        badgeBg = entry.badgeBg,
                        badgeTint = entry.badgeTint
                    )
                }

            currentState.copy(
                recentFiles = recent,
                imagesCount = imagesCount,
                videosCount = videosCount,
                audioCount = audioCount,
                documentsCount = documentsCount,
                apksCount = apksCount,
                isRefreshing = false
            )
        }

    private fun queryCollection(
        resolver: android.content.ContentResolver,
        collection: Uri,
        badgeText: String,
        badgeBg: Color,
        badgeTint: Color,
        outEntries: MutableList<ScannedEntry>,
        selection: String? = null,
        selectionArgs: Array<String>? = null
    ): Int {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        var count = 0
        resolver.query(
            collection,
            projection,
            selection,
            selectionArgs,
            "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)

            while (cursor.moveToNext()) {
                count++
                if (outEntries.size < 80) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: "File"
                    val dateSec = cursor.getLong(dateCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    outEntries.add(
                        ScannedEntry(
                            uri = contentUri,
                            name = name,
                            dateModifiedSec = dateSec,
                            badgeText = badgeText,
                            badgeBg = badgeBg,
                            badgeTint = badgeTint
                        )
                    )
                }
            }
        }
        return count
    }

    private fun countApks(root: File): Int {
        if (!root.exists() || !root.canRead()) return 0
        var count = 0
        val stack = ArrayDeque<File>()
        stack.add(root)
        var visitedDirs = 0
        while (stack.isNotEmpty() && visitedDirs < 600) {
            val dir = stack.removeFirst()
            val children = dir.listFiles() ?: continue
            visitedDirs++
            for (child in children) {
                if (child.isDirectory) {
                    if (!child.name.startsWith(".")) stack.add(child)
                } else if (child.name.endsWith(".apk", ignoreCase = true)) {
                    count++
                }
            }
        }
        return count
    }
}
