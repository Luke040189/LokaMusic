package com.lokamusic.player.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.lokamusic.player.model.FolderOption
import com.lokamusic.player.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class LibraryScanResult(
    val tracks: List<Track>,
    val folderOptions: List<FolderOption>
)

class TrackRepository(private val context: Context) {

    suspend fun scanLibrary(): LibraryScanResult = withContext(Dispatchers.IO) {
        AppSettingsManager.init(context)
        val settings = AppSettingsManager.settings.value
        val minDurationMs = settings.minDurationSeconds.coerceAtLeast(0) * 1000L

        val rawTracks = mutableListOf<Track>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.MIME_TYPE)
            @Suppress("DEPRECATION")
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = if (minDurationMs > 0L) {
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= $minDurationMs"
        } else {
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
        }
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

        context.contentResolver.query(
            collection,
            projection,
            selection,
            null,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val mimeTypeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            @Suppress("DEPRECATION")
            val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                -1
            }

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown Title"
                val rawArtist = cursor.getString(artistCol)
                val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") {
                    "Unknown Artist"
                } else {
                    rawArtist
                }
                val rawAlbum = cursor.getString(albumCol)
                val album = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") {
                    "Unknown Album"
                } else {
                    rawAlbum
                }
                val albumId = cursor.getLong(albumIdCol)
                val duration = cursor.getLong(durationCol)
                val dateAdded = cursor.getLong(dateCol)
                val size = cursor.getLong(sizeCol)
                val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol) else null
                val mimeType = if (mimeTypeCol >= 0) cursor.getString(mimeTypeCol) else null
                val dataPath = if (dataCol >= 0) cursor.getString(dataCol) else null
                val relPath = if (relPathCol >= 0) cursor.getString(relPathCol) else null

                val resolvedFilePath = resolveFilePath(dataPath, relPath, displayName)
                val (folderName, folderPath) = extractFolderInfo(relPath, dataPath)

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id
                )
                val albumArtUri = ContentUris.withAppendedId(albumArtBaseUri, albumId)

                rawTracks.add(
                    Track(
                        id = id,
                        title = title,
                        artist = artist,
                        album = album,
                        albumId = albumId,
                        durationMs = duration,
                        contentUri = contentUri,
                        albumArtUri = albumArtUri,
                        folderName = folderName,
                        folderPath = folderPath,
                        dateAddedSec = dateAdded,
                        sizeBytes = size,
                        filePath = resolvedFilePath,
                        displayName = displayName,
                        mimeType = mimeType
                    )
                )
            }
        }

        val folderOptions = rawTracks
            .groupBy { it.folderPath }
            .map { (path, group) ->
                FolderOption(
                    name = group.first().folderName,
                    path = path,
                    trackCount = group.size
                )
            }
            .sortedBy { it.name.lowercase() }

        val filtered = rawTracks.filter { track ->
            val excluded = track.folderPath in settings.excludedFolderPaths
            if (excluded) {
                false
            } else if (!settings.scanAllFolders && settings.includedFolderPaths.isNotEmpty()) {
                track.folderPath in settings.includedFolderPaths
            } else {
                true
            }
        }

        LibraryScanResult(tracks = filtered, folderOptions = folderOptions)
    }

    suspend fun scanLocalTracks(): List<Track> = scanLibrary().tracks

    private fun resolveFilePath(dataPath: String?, relPath: String?, displayName: String?): String? {
        if (!dataPath.isNullOrBlank()) return dataPath
        if (!relPath.isNullOrBlank() && !displayName.isNullOrBlank()) {
            val root = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
            val cleanRel = relPath.trim('/')
            return if (cleanRel.isEmpty()) "$root/$displayName" else "$root/$cleanRel/$displayName"
        }
        return null
    }

    private fun extractFolderInfo(relPath: String?, dataPath: String?): Pair<String, String> {
        if (!relPath.isNullOrBlank()) {
            val cleanPath = relPath.trimEnd('/')
            val name = cleanPath.substringAfterLast('/', cleanPath.ifEmpty { "Internal Storage" })
            val displayPath = if (cleanPath.isEmpty()) "/" else cleanPath
            return name to displayPath
        }
        if (!dataPath.isNullOrBlank()) {
            val parent = File(dataPath).parentFile
            val name = parent?.name?.ifBlank { "Internal Storage" } ?: "Internal Storage"
            val path = parent?.absolutePath ?: "/"
            return name to path
        }
        return "Internal Storage" to "/"
    }
}

