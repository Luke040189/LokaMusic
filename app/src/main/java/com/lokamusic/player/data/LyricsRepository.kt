package com.lokamusic.player.data

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.lokamusic.player.model.LyricsData
import com.lokamusic.player.model.LyricsSource
import com.lokamusic.player.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.Charset

class LyricsRepository(
    private val context: Context,
    private val metadataReader: AudioMetadataReader
) {

    private val importedLyricsDir: File
        get() = File(context.filesDir, "lyrics").apply { mkdirs() }

    suspend fun loadLyrics(track: Track): LyricsData = withContext(Dispatchers.IO) {
        // 1. Imported / cached .lrc specifically attached by user
        val importedFile = File(importedLyricsDir, "${track.id}.lrc")
        if (importedFile.exists() && importedFile.canRead()) {
            readTextSafely(importedFile)?.let { text ->
                val parsed = LyricsParser.parse(text, LyricsSource.IMPORTED_LRC, track.durationMs)
                if (parsed.lines.isNotEmpty()) return@withContext parsed
            }
        }

        // 2. Sibling .lrc file next to audio file
        findSiblingLrcText(track)?.let { text ->
            val parsed = LyricsParser.parse(text, LyricsSource.EXTERNAL_LRC, track.durationMs)
            if (parsed.lines.isNotEmpty()) return@withContext parsed
        }

        // 3. SAF custom lyrics folder (if configured in Settings)
        val safFolderStr = AppSettingsManager.settings.value.customLyricsFolderUri
        if (!safFolderStr.isNullOrBlank()) {
            findSafLrcText(track, safFolderStr)?.let { text ->
                val parsed = LyricsParser.parse(text, LyricsSource.EXTERNAL_LRC, track.durationMs)
                if (parsed.lines.isNotEmpty()) return@withContext parsed
            }
        }

        // 4. MediaStore.Files fallback for .lrc files
        findMediaStoreLrcText(track)?.let { text ->
            val parsed = LyricsParser.parse(text, LyricsSource.EXTERNAL_LRC, track.durationMs)
            if (parsed.lines.isNotEmpty()) return@withContext parsed
        }

        // 5. Embedded lyrics from audio metadata (ID3v2 USLT/SYLT, FLAC/OGG VorbisComment, M4A ©lyr)
        metadataReader.extractEmbeddedLyrics(track)?.let { embedded ->
            val parsed = LyricsParser.parse(embedded, LyricsSource.EMBEDDED_SYNCED, track.durationMs)
            if (parsed.lines.isNotEmpty()) return@withContext parsed
        }

        LyricsData()
    }

    suspend fun importLrcForTrack(track: Track, uri: Uri): LyricsData = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@withContext LyricsData()
        val text = decodeBytesSmart(bytes)
        if (text.isBlank()) return@withContext LyricsData()

        val target = File(importedLyricsDir, "${track.id}.lrc")
        target.writeText(text, Charsets.UTF_8)
        LyricsParser.parse(text, LyricsSource.IMPORTED_LRC, track.durationMs)
    }

    private fun baseFileNames(track: Track): List<String> {
        val candidates = linkedSetOf<String>()
        track.filePath?.let { path ->
            val name = File(path).nameWithoutExtension
            if (name.isNotBlank()) candidates.add(name)
        }
        track.displayName?.let { dn ->
            val base = dn.substringBeforeLast('.', dn)
            if (base.isNotBlank()) candidates.add(base)
        }
        if (track.title.isNotBlank()) {
            candidates.add(track.title)
            candidates.add("${track.artist} - ${track.title}")
        }
        return candidates.toList()
    }

    private fun findSiblingLrcText(track: Track): String? {
        val filePath = track.filePath ?: return null
        val audioFile = File(filePath)
        val parent = audioFile.parentFile ?: return null
        if (!parent.exists()) return null

        val exactNames = listOf(
            "${audioFile.nameWithoutExtension}.lrc",
            "${audioFile.nameWithoutExtension}.LRC"
        )
        for (name in exactNames) {
            val candidate = File(parent, name)
            if (candidate.exists() && candidate.isFile && candidate.canRead()) {
                return readTextSafely(candidate)
            }
        }

        // Case-insensitive directory scan fallback
        val baseLower = audioFile.nameWithoutExtension.lowercase()
        val matched = parent.listFiles()?.firstOrNull { file ->
            file.isFile &&
                file.extension.equals("lrc", ignoreCase = true) &&
                file.nameWithoutExtension.lowercase() == baseLower
        }
        return matched?.takeIf { it.canRead() }?.let { readTextSafely(it) }
    }

    private fun findSafLrcText(track: Track, treeUriStr: String): String? {
        return try {
            val treeUri = Uri.parse(treeUriStr)
            val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return null
            val bases = baseFileNames(track).map { it.lowercase() }.toSet()
            val match = rootDoc.listFiles().firstOrNull { doc ->
                val name = doc.name ?: return@firstOrNull false
                doc.isFile &&
                    name.endsWith(".lrc", ignoreCase = true) &&
                    name.substringBeforeLast('.').lowercase() in bases
            } ?: return null
            context.contentResolver.openInputStream(match.uri)?.use { stream ->
                decodeBytesSmart(stream.readBytes())
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun findMediaStoreLrcText(track: Track): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val baseName = track.filePath?.let { File(it).nameWithoutExtension }
            ?: track.displayName?.substringBeforeLast('.')
            ?: return null
        val targetDisplayName = "$baseName.lrc"

        return try {
            val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
            val projection = arrayOf(MediaStore.Files.FileColumns._ID)
            val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} = ?"
            context.contentResolver.query(
                collection,
                projection,
                selection,
                arrayOf(targetDisplayName),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID))
                    val uri = Uri.withAppendedPath(collection, id.toString())
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        decodeBytesSmart(stream.readBytes())
                    }
                } else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun readTextSafely(file: File): String? {
        return try {
            decodeBytesSmart(file.readBytes())
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeBytesSmart(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        return when {
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> {
                val utf8 = String(bytes, Charsets.UTF_8)
                if (utf8.contains('\uFFFD')) {
                    String(bytes, Charset.forName("ISO-8859-1"))
                } else {
                    utf8
                }
            }
        }
    }
}
