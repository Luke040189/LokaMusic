package com.lokamusic.player.data

import android.content.Context
import android.media.AudioFormat
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import com.lokamusic.player.model.AudioQualityTier
import com.lokamusic.player.model.Track
import com.lokamusic.player.model.TrackDetailedMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.util.Locale

class AudioMetadataReader(private val context: Context) {

    private val metadataCache = LruCache<Long, TrackDetailedMetadata>(200)
    private val lyricsCache = LruCache<Long, String>(100)

    fun getCached(trackId: Long): TrackDetailedMetadata? = metadataCache.get(trackId)

    suspend fun readDetailedMetadata(track: Track): TrackDetailedMetadata = withContext(Dispatchers.IO) {
        metadataCache.get(track.id)?.let { return@withContext it }

        val parsed = inspectContainerTagsAndAudio(track)
        val retrieverInfo = readWithMetadataRetriever(track)
        val extractorInfo = readWithMediaExtractor(track)

        val resolvedTitle = parsed.title?.takeIf { it.isNotBlank() }
            ?: retrieverInfo.title?.takeIf { it.isNotBlank() }
            ?: track.title

        val resolvedArtist = parsed.artist?.takeIf { it.isNotBlank() }
            ?: retrieverInfo.artist?.takeIf { it.isNotBlank() }
            ?: track.artist

        val resolvedAlbumArtist = parsed.albumArtist?.takeIf { it.isNotBlank() }
            ?: retrieverInfo.albumArtist?.takeIf { it.isNotBlank() }

        val resolvedAlbum = parsed.album?.takeIf { it.isNotBlank() }
            ?: retrieverInfo.album?.takeIf { it.isNotBlank() }
            ?: track.album

        val resolvedGenre = parsed.genre?.takeIf { it.isNotBlank() }
            ?: retrieverInfo.genre?.takeIf { it.isNotBlank() }

        val resolvedYear = cleanYear(
            parsed.year ?: retrieverInfo.year
        )

        val resolvedTrackNumber = cleanTrackNumber(
            parsed.trackNumber ?: retrieverInfo.trackNumber
        )

        val rawMime = parsed.mimeType
            ?: extractorInfo.mimeType
            ?: retrieverInfo.mimeType
            ?: track.mimeType

        val codec = resolveCodecName(
            parsedCodec = parsed.codec,
            mimeType = rawMime,
            displayName = track.displayName ?: track.filePath
        )

        val isLossless = isLosslessCodec(codec, rawMime)

        val sampleRateHz = parsed.sampleRateHz
            ?: extractorInfo.sampleRateHz
            ?: retrieverInfo.sampleRateHz

        val bitDepth = parsed.bitDepth
            ?: retrieverInfo.bitsPerSample
            ?: extractorInfo.bitDepth
            ?: if (isLossless) 16 else null

        val channels = parsed.channels
            ?: extractorInfo.channels

        val durationMs = track.durationMs.takeIf { it > 0L }
            ?: retrieverInfo.durationMs
            ?: 0L

        val computedBitrateKbps = when {
            parsed.bitrateKbps != null && parsed.bitrateKbps > 0 -> parsed.bitrateKbps
            retrieverInfo.bitrateKbps != null && retrieverInfo.bitrateKbps > 0 -> retrieverInfo.bitrateKbps
            extractorInfo.bitrateKbps != null && extractorInfo.bitrateKbps > 0 -> extractorInfo.bitrateKbps
            track.sizeBytes > 0L && durationMs > 0L -> ((track.sizeBytes * 8L) / durationMs).toInt().coerceAtLeast(1)
            else -> null
        }

        val qualityTier = classifyQualityTier(
            isLossless = isLossless,
            sampleRateHz = sampleRateHz,
            bitDepth = bitDepth,
            bitrateKbps = computedBitrateKbps
        )

        val embeddedLyrics = parsed.embeddedLyrics?.takeIf { it.isNotBlank() }
        if (embeddedLyrics != null) {
            lyricsCache.put(track.id, embeddedLyrics)
        }

        val result = TrackDetailedMetadata(
            trackId = track.id,
            title = resolvedTitle,
            artist = resolvedArtist,
            albumArtist = resolvedAlbumArtist,
            album = resolvedAlbum,
            genre = resolvedGenre,
            year = resolvedYear,
            trackNumber = resolvedTrackNumber,
            codec = codec,
            mimeType = rawMime,
            bitrateKbps = computedBitrateKbps,
            sampleRateHz = sampleRateHz,
            bitDepth = bitDepth,
            channels = channels,
            durationMs = durationMs,
            sizeBytes = track.sizeBytes,
            filePath = track.filePath,
            folderPath = track.folderPath,
            isLossless = isLossless,
            qualityTier = qualityTier,
            hasEmbeddedLyrics = embeddedLyrics != null
        )

        metadataCache.put(track.id, result)
        result
    }

    suspend fun extractEmbeddedLyrics(track: Track): String? = withContext(Dispatchers.IO) {
        lyricsCache.get(track.id)?.let { return@withContext it }
        val parsed = inspectContainerTagsAndAudio(track)
        val lyrics = parsed.embeddedLyrics?.takeIf { it.isNotBlank() }
        if (lyrics != null) {
            lyricsCache.put(track.id, lyrics)
        }
        lyrics
    }

    private data class PartialMetadata(
        val title: String? = null,
        val artist: String? = null,
        val albumArtist: String? = null,
        val album: String? = null,
        val genre: String? = null,
        val year: String? = null,
        val trackNumber: String? = null,
        val codec: String? = null,
        val mimeType: String? = null,
        val bitrateKbps: Int? = null,
        val sampleRateHz: Int? = null,
        val bitDepth: Int? = null,
        val bitsPerSample: Int? = null,
        val channels: Int? = null,
        val durationMs: Long? = null,
        val embeddedLyrics: String? = null
    )

    private fun readWithMetadataRetriever(track: Track): PartialMetadata {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(context, track.contentUri)
            val bitrateBps = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()
            val sampleRate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
            } else {
                null
            }
            val bitsPerSample = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()
            } else {
                null
            }
            PartialMetadata(
                title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                albumArtist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST),
                album = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                genre = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE),
                year = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                    ?: mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE),
                trackNumber = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER),
                mimeType = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE),
                bitrateKbps = bitrateBps?.let { (it / 1000L).toInt() }?.takeIf { it > 0 },
                sampleRateHz = sampleRate?.takeIf { it > 0 },
                bitsPerSample = bitsPerSample?.takeIf { it > 0 },
                durationMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            )
        } catch (_: Throwable) {
            PartialMetadata()
        } finally {
            try {
                mmr.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun readWithMediaExtractor(track: Track): PartialMetadata {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, track.contentUri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    } else null
                    val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    } else null
                    val bitrateBps = if (format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                        format.getInteger(MediaFormat.KEY_BIT_RATE)
                    } else null
                    val pcmBitDepth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                        format.containsKey(MediaFormat.KEY_PCM_ENCODING)
                    ) {
                        when (format.getInteger(MediaFormat.KEY_PCM_ENCODING)) {
                            AudioFormat.ENCODING_PCM_8BIT -> 8
                            AudioFormat.ENCODING_PCM_16BIT -> 16
                            AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                            AudioFormat.ENCODING_PCM_32BIT -> 32
                            AudioFormat.ENCODING_PCM_FLOAT -> 32
                            else -> null
                        }
                    } else null

                    return PartialMetadata(
                        mimeType = mime,
                        sampleRateHz = sampleRate?.takeIf { it > 0 },
                        channels = channels?.takeIf { it > 0 },
                        bitrateKbps = bitrateBps?.let { it / 1000 }?.takeIf { it > 0 },
                        bitDepth = pcmBitDepth
                    )
                }
            }
            PartialMetadata()
        } catch (_: Throwable) {
            PartialMetadata()
        } finally {
            try {
                extractor.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun inspectContainerTagsAndAudio(track: Track): PartialMetadata {
        return try {
            context.contentResolver.openInputStream(track.contentUri)?.use { raw ->
                val input = BufferedInputStream(raw, 65536)
                input.mark(16)
                val magic = ByteArray(12)
                val read = readFully(input, magic, 12)
                input.reset()
                if (read < 4) return@use PartialMetadata()

                val head4 = String(magic, 0, 4, Charsets.ISO_8859_1)
                val head3 = String(magic, 0, 3, Charsets.ISO_8859_1)
                val sub8 = if (read >= 12) String(magic, 4, 8, Charsets.ISO_8859_1) else ""

                when {
                    head4 == "fLaC" -> parseFlac(input)
                    head4 == "RIFF" && read >= 12 && String(magic, 8, 4, Charsets.ISO_8859_1) == "WAVE" ->
                        parseWav(input)
                    head4 == "OggS" -> parseOgg(input)
                    head3 == "ID3" -> parseId3v2(input)
                    sub8.startsWith("ftyp") -> parseMp4(input)
                    else -> PartialMetadata()
                }
            } ?: PartialMetadata()
        } catch (_: Throwable) {
            PartialMetadata()
        }
    }

    // ——— FLAC Parser (STREAMINFO + VORBIS_COMMENT) ———
    private fun parseFlac(input: InputStream): PartialMetadata {
        val header = ByteArray(4)
        if (readFully(input, header, 4) < 4) return PartialMetadata(codec = "FLAC")

        var sampleRate: Int? = null
        var channels: Int? = null
        var bitDepth: Int? = null
        val tags = mutableMapOf<String, String>()

        var isLast = false
        var safety = 0
        while (!isLast && safety++ < 64) {
            val blockHead = ByteArray(4)
            if (readFully(input, blockHead, 4) < 4) break
            val b0 = blockHead[0].toInt() and 0xFF
            isLast = (b0 and 0x80) != 0
            val blockType = b0 and 0x7F
            val length = ((blockHead[1].toInt() and 0xFF) shl 16) or
                ((blockHead[2].toInt() and 0xFF) shl 8) or
                (blockHead[3].toInt() and 0xFF)

            if (length < 0 || length > 8 * 1024 * 1024) break

            when (blockType) {
                0 -> { // STREAMINFO
                    if (length >= 18) {
                        val info = ByteArray(minOf(length, 34))
                        if (readFully(input, info, info.size) == info.size) {
                            val remaining = length - info.size
                            if (remaining > 0) skipFully(input, remaining.toLong())
                            val bits = ByteBuffer.wrap(info, 10, 8).order(ByteOrder.BIG_ENDIAN).long
                            sampleRate = ((bits ushr 44) and 0xFFFFFL).toInt()
                            channels = (((bits ushr 41) and 0x7L).toInt()) + 1
                            bitDepth = (((bits ushr 36) and 0x1FL).toInt()) + 1
                        }
                    } else {
                        skipFully(input, length.toLong())
                    }
                }
                4 -> { // VORBIS_COMMENT
                    val buf = ByteArray(length)
                    if (readFully(input, buf, length) == length) {
                        parseVorbisComments(buf, 0, tags)
                    }
                }
                else -> skipFully(input, length.toLong())
            }
        }

        val lyrics = tags["SYNCEDLYRICS"] ?: tags["LYRICS"] ?: tags["UNSYNCEDLYRICS"]
            ?: tags.entries.firstOrNull { it.key.startsWith("LYRICS") || it.key.startsWith("UNSYNCEDLYRICS") }?.value

        return PartialMetadata(
            title = tags["TITLE"],
            artist = tags["ARTIST"],
            albumArtist = tags["ALBUMARTIST"] ?: tags["ALBUM ARTIST"],
            album = tags["ALBUM"],
            genre = tags["GENRE"],
            year = tags["DATE"] ?: tags["YEAR"],
            trackNumber = tags["TRACKNUMBER"],
            codec = "FLAC",
            mimeType = "audio/flac",
            sampleRateHz = sampleRate,
            bitDepth = bitDepth,
            channels = channels,
            embeddedLyrics = lyrics
        )
    }

    // ——— WAV Parser (RIFF / fmt ) ———
    private fun parseWav(input: InputStream): PartialMetadata {
        val riffHead = ByteArray(12)
        if (readFully(input, riffHead, 12) < 12) return PartialMetadata(codec = "WAV")

        var sampleRate: Int? = null
        var channels: Int? = null
        var bitDepth: Int? = null
        var bitrateKbps: Int? = null
        var codecName = "WAV"

        var safety = 0
        while (safety++ < 64) {
            val chunkHead = ByteArray(8)
            if (readFully(input, chunkHead, 8) < 8) break
            val id = String(chunkHead, 0, 4, Charsets.ISO_8859_1)
            val size = ByteBuffer.wrap(chunkHead, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
            if (id == "fmt " && size >= 16 && size <= 1024) {
                val fmt = ByteArray(size.toInt())
                if (readFully(input, fmt, fmt.size) == fmt.size) {
                    val bb = ByteBuffer.wrap(fmt).order(ByteOrder.LITTLE_ENDIAN)
                    val formatTag = bb.getShort(0).toInt() and 0xFFFF
                    channels = bb.getShort(2).toInt() and 0xFFFF
                    sampleRate = bb.getInt(4)
                    val byteRate = bb.getInt(8)
                    bitDepth = bb.getShort(14).toInt() and 0xFFFF
                    if (byteRate > 0) bitrateKbps = (byteRate * 8) / 1000
                    codecName = when (formatTag) {
                        3 -> "WAV (IEEE Float)"
                        1, 65534 -> "WAV (PCM)"
                        else -> "WAV"
                    }
                }
                break
            } else if (id == "data") {
                break
            } else {
                val padded = size + (size and 1L)
                if (padded > 0) skipFully(input, padded)
            }
        }

        return PartialMetadata(
            codec = codecName,
            mimeType = "audio/wav",
            sampleRateHz = sampleRate,
            bitDepth = bitDepth,
            channels = channels,
            bitrateKbps = bitrateKbps
        )
    }

    // ——— OGG / OPUS / Vorbis Parser ———
    private fun parseOgg(input: InputStream): PartialMetadata {
        val packets = mutableListOf<ByteArray>()
        var currentPacket = ByteArray(0)

        var pages = 0
        while (pages++ < 16 && packets.size < 2) {
            val header = ByteArray(27)
            if (readFully(input, header, 27) < 27) break
            if (String(header, 0, 4, Charsets.ISO_8859_1) != "OggS") break
            val numSegments = header[26].toInt() and 0xFF
            val segTable = ByteArray(numSegments)
            if (readFully(input, segTable, numSegments) < numSegments) break

            var pagePayloadSize = 0
            for (b in segTable) pagePayloadSize += (b.toInt() and 0xFF)
            if (pagePayloadSize > 2 * 1024 * 1024) break

            val pageData = ByteArray(pagePayloadSize)
            if (readFully(input, pageData, pagePayloadSize) < pagePayloadSize) break

            var offset = 0
            for (segLenByte in segTable) {
                val segLen = segLenByte.toInt() and 0xFF
                if (offset + segLen <= pageData.size) {
                    currentPacket += pageData.copyOfRange(offset, offset + segLen)
                    offset += segLen
                }
                if (segLen < 255) {
                    packets.add(currentPacket)
                    currentPacket = ByteArray(0)
                    if (packets.size >= 2) break
                }
            }
        }

        if (packets.isEmpty()) return PartialMetadata(codec = "OGG")
        val p0 = packets[0]
        var codec = "OGG"
        var mime = "audio/ogg"
        var sampleRate: Int? = null
        var channels: Int? = null
        var bitrateKbps: Int? = null
        val tags = mutableMapOf<String, String>()

        if (p0.size >= 19 && String(p0, 0, 8, Charsets.ISO_8859_1) == "OpusHead") {
            codec = "OPUS"
            mime = "audio/opus"
            channels = p0[9].toInt() and 0xFF
            val inputRate = ByteBuffer.wrap(p0, 12, 4).order(ByteOrder.LITTLE_ENDIAN).int
            sampleRate = if (inputRate > 0) inputRate else 48000
            if (packets.size >= 2) {
                val p1 = packets[1]
                if (p1.size >= 16 && String(p1, 0, 8, Charsets.ISO_8859_1) == "OpusTags") {
                    parseVorbisComments(p1, 8, tags)
                }
            }
        } else if (p0.size >= 30 && p0[0].toInt() == 1 && String(p0, 1, 6, Charsets.ISO_8859_1) == "vorbis") {
            codec = "Vorbis"
            mime = "audio/ogg"
            channels = p0[11].toInt() and 0xFF
            sampleRate = ByteBuffer.wrap(p0, 12, 4).order(ByteOrder.LITTLE_ENDIAN).int
            val nominal = ByteBuffer.wrap(p0, 20, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (nominal > 0) bitrateKbps = nominal / 1000
            if (packets.size >= 2) {
                val p1 = packets[1]
                if (p1.size >= 15 && p1[0].toInt() == 3 && String(p1, 1, 6, Charsets.ISO_8859_1) == "vorbis") {
                    parseVorbisComments(p1, 7, tags)
                }
            }
        }

        val lyrics = tags["SYNCEDLYRICS"] ?: tags["LYRICS"] ?: tags["UNSYNCEDLYRICS"]
            ?: tags.entries.firstOrNull { it.key.startsWith("LYRICS") || it.key.startsWith("UNSYNCEDLYRICS") }?.value

        return PartialMetadata(
            title = tags["TITLE"],
            artist = tags["ARTIST"],
            albumArtist = tags["ALBUMARTIST"] ?: tags["ALBUM ARTIST"],
            album = tags["ALBUM"],
            genre = tags["GENRE"],
            year = tags["DATE"] ?: tags["YEAR"],
            trackNumber = tags["TRACKNUMBER"],
            codec = codec,
            mimeType = mime,
            sampleRateHz = sampleRate?.takeIf { it > 0 },
            channels = channels?.takeIf { it > 0 },
            bitrateKbps = bitrateKbps,
            embeddedLyrics = lyrics
        )
    }

    // ——— ID3v2 Parser (MP3 / SYLT / USLT / Tags) ———
    private fun parseId3v2(input: InputStream): PartialMetadata {
        val header = ByteArray(10)
        if (readFully(input, header, 10) < 10) return PartialMetadata()
        if (String(header, 0, 3, Charsets.ISO_8859_1) != "ID3") return PartialMetadata()

        val majorVersion = header[3].toInt() and 0xFF
        val flags = header[5].toInt() and 0xFF
        val tagSize = decodeSynchsafe(header, 6).coerceAtMost(4 * 1024 * 1024)
        if (tagSize <= 0) return PartialMetadata()

        val data = ByteArray(tagSize)
        val actual = readFully(input, data, tagSize)
        var pos = 0

        // Extended header if bit 6 set
        if ((flags and 0x40) != 0 && actual >= 4) {
            val extSize = if (majorVersion >= 4) {
                decodeSynchsafe(data, 0)
            } else {
                ByteBuffer.wrap(data, 0, 4).order(ByteOrder.BIG_ENDIAN).int + 4
            }
            if (extSize > 0 && extSize < actual) pos = extSize
        }

        var title: String? = null
        var artist: String? = null
        var albumArtist: String? = null
        var album: String? = null
        var genre: String? = null
        var year: String? = null
        var trackNumber: String? = null
        var usltLyrics: String? = null
        var syltLyrics: String? = null

        val frameHeaderSize = if (majorVersion >= 3) 10 else 6
        while (pos + frameHeaderSize <= actual) {
            if (data[pos].toInt() == 0) break // padding

            if (majorVersion < 3) break // ID3v2.2 rare legacy

            val frameId = String(data, pos, 4, Charsets.ISO_8859_1)
            val frameSize = if (majorVersion >= 4) {
                decodeSynchsafe(data, pos + 4)
            } else {
                ByteBuffer.wrap(data, pos + 4, 4).order(ByteOrder.BIG_ENDIAN).int
            }
            pos += 10
            if (frameSize <= 0 || pos + frameSize > actual) break

            when (frameId) {
                "TIT2" -> title = decodeId3TextFrame(data, pos, frameSize)
                "TPE1" -> artist = decodeId3TextFrame(data, pos, frameSize)
                "TPE2" -> albumArtist = decodeId3TextFrame(data, pos, frameSize)
                "TALB" -> album = decodeId3TextFrame(data, pos, frameSize)
                "TCON" -> genre = decodeId3TextFrame(data, pos, frameSize)
                "TYER", "TDRC" -> if (year == null) year = decodeId3TextFrame(data, pos, frameSize)
                "TRCK" -> trackNumber = decodeId3TextFrame(data, pos, frameSize)
                "USLT" -> {
                    val decoded = decodeUsltFrame(data, pos, frameSize)
                    if (!decoded.isNullOrBlank()) usltLyrics = decoded
                }
                "SYLT" -> {
                    val decoded = decodeSyltFrame(data, pos, frameSize)
                    if (!decoded.isNullOrBlank()) syltLyrics = decoded
                }
            }
            pos += frameSize
        }

        return PartialMetadata(
            title = title,
            artist = artist,
            albumArtist = albumArtist,
            album = album,
            genre = genre,
            year = year,
            trackNumber = trackNumber,
            embeddedLyrics = syltLyrics ?: usltLyrics
        )
    }

    // ——— MP4 / M4A / ALAC Parser ———
    private fun parseMp4(input: InputStream): PartialMetadata {
        // Read up to 2MB of container header atoms (usually moov is at start or we skip mdat)
        var title: String? = null
        var artist: String? = null
        var albumArtist: String? = null
        var album: String? = null
        var genre: String? = null
        var year: String? = null
        var trackNumber: String? = null
        var lyrics: String? = null
        var codec: String? = null
        var mimeType: String? = null
        var sampleRateHz: Int? = null
        var bitDepth: Int? = null
        var channels: Int? = null

        fun parseAtoms(bytes: ByteArray, start: Int, end: Int) {
            var pos = start
            while (pos + 8 <= end) {
                var size = ByteBuffer.wrap(bytes, pos, 4).order(ByteOrder.BIG_ENDIAN).int.toLong() and 0xFFFFFFFFL
                val type = String(bytes, pos + 4, 4, Charsets.ISO_8859_1)
                var headerLen = 8
                if (size == 1L && pos + 16 <= end) {
                    size = ByteBuffer.wrap(bytes, pos + 8, 8).order(ByteOrder.BIG_ENDIAN).long
                    headerLen = 16
                } else if (size == 0L) {
                    size = (end - pos).toLong()
                }
                if (size < headerLen || pos + size > end) break
                val childStart = pos + headerLen
                val childEnd = (pos + size).toInt()

                when (type) {
                    "moov", "trak", "mdia", "minf", "stbl", "udta", "ilst" ->
                        parseAtoms(bytes, childStart, childEnd)
                    "meta" -> if (childStart + 4 <= childEnd) {
                        parseAtoms(bytes, childStart + 4, childEnd)
                    }
                    "stsd" -> {
                        if (childStart + 16 <= childEnd) {
                            val entrySize = ByteBuffer.wrap(bytes, childStart + 8, 4).order(ByteOrder.BIG_ENDIAN).int
                            val format = String(bytes, childStart + 12, 4, Charsets.ISO_8859_1)
                            when (format) {
                                "alac" -> {
                                    codec = "ALAC"
                                    mimeType = "audio/alac"
                                    // AudioSampleEntry is 28 bytes after size(4)+type(4)
                                    val entryStart = childStart + 8
                                    if (entryStart + 36 <= childEnd) {
                                        channels = ByteBuffer.wrap(bytes, entryStart + 24, 2).order(ByteOrder.BIG_ENDIAN).short.toInt() and 0xFFFF
                                        bitDepth = ByteBuffer.wrap(bytes, entryStart + 26, 2).order(ByteOrder.BIG_ENDIAN).short.toInt() and 0xFFFF
                                        val srFixed = ByteBuffer.wrap(bytes, entryStart + 32, 4).order(ByteOrder.BIG_ENDIAN).int.toLong() and 0xFFFFFFFFL
                                        sampleRateHz = (srFixed ushr 16).toInt()
                                        // Check nested alac cookie box for exact bitDepth & sampleRate
                                        val magicPos = entryStart + 36
                                        if (magicPos + 36 <= minOf(childEnd, entryStart + entrySize)) {
                                            val boxType = String(bytes, magicPos + 4, 4, Charsets.ISO_8859_1)
                                            if (boxType == "alac") {
                                                val bd = bytes[magicPos + 17].toInt() and 0xFF
                                                if (bd in listOf(16, 20, 24, 32)) bitDepth = bd
                                                val sr = ByteBuffer.wrap(bytes, magicPos + 32, 4).order(ByteOrder.BIG_ENDIAN).int
                                                if (sr in 8000..384000) sampleRateHz = sr
                                            }
                                        }
                                    }
                                }
                                "mp4a" -> {
                                    codec = "AAC"
                                    mimeType = "audio/mp4a-latm"
                                    val entryStart = childStart + 8
                                    if (entryStart + 36 <= childEnd) {
                                        channels = ByteBuffer.wrap(bytes, entryStart + 24, 2).order(ByteOrder.BIG_ENDIAN).short.toInt() and 0xFFFF
                                        val srFixed = ByteBuffer.wrap(bytes, entryStart + 32, 4).order(ByteOrder.BIG_ENDIAN).int.toLong() and 0xFFFFFFFFL
                                        val sr = (srFixed ushr 16).toInt()
                                        if (sr > 0) sampleRateHz = sr
                                    }
                                }
                                "Opus" -> {
                                    codec = "OPUS"
                                    mimeType = "audio/opus"
                                }
                                "fLaC" -> {
                                    codec = "FLAC"
                                    mimeType = "audio/flac"
                                }
                            }
                        }
                    }
                    "\u00A9lyr" -> lyrics = readMp4DataText(bytes, childStart, childEnd)
                    "\u00A9nam" -> title = readMp4DataText(bytes, childStart, childEnd)
                    "\u00A9ART" -> artist = readMp4DataText(bytes, childStart, childEnd)
                    "aART" -> albumArtist = readMp4DataText(bytes, childStart, childEnd)
                    "\u00A9alb" -> album = readMp4DataText(bytes, childStart, childEnd)
                    "\u00A9gen" -> genre = readMp4DataText(bytes, childStart, childEnd)
                    "\u00A9day" -> year = readMp4DataText(bytes, childStart, childEnd)
                    "trkn" -> {
                        val payload = readMp4DataBytes(bytes, childStart, childEnd)
                        if (payload != null && payload.size >= 4) {
                            val num = ByteBuffer.wrap(payload, 2, 2).order(ByteOrder.BIG_ENDIAN).short.toInt() and 0xFFFF
                            if (num > 0) trackNumber = num.toString()
                        }
                    }
                }
                pos = childEnd
            }
        }

        // Stream top-level atoms to skip mdat and only buffer moov (up to 4MB)
        var safety = 0
        while (safety++ < 64) {
            val head = ByteArray(8)
            if (readFully(input, head, 8) < 8) break
            var size = ByteBuffer.wrap(head, 0, 4).order(ByteOrder.BIG_ENDIAN).int.toLong() and 0xFFFFFFFFL
            val type = String(head, 4, 4, Charsets.ISO_8859_1)
            var headerLen = 8L
            if (size == 1L) {
                val ext = ByteArray(8)
                if (readFully(input, ext, 8) < 8) break
                size = ByteBuffer.wrap(ext).order(ByteOrder.BIG_ENDIAN).long
                headerLen = 16L
            }
            val payloadSize = size - headerLen
            if (payloadSize < 0) break

            if (type == "moov" && payloadSize <= 4 * 1024 * 1024) {
                val moovData = ByteArray(payloadSize.toInt())
                if (readFully(input, moovData, moovData.size) == moovData.size) {
                    parseAtoms(moovData, 0, moovData.size)
                }
                break
            } else {
                skipFully(input, payloadSize)
            }
        }

        return PartialMetadata(
            title = title,
            artist = artist,
            albumArtist = albumArtist,
            album = album,
            genre = genre,
            year = year,
            trackNumber = trackNumber,
            codec = codec,
            mimeType = mimeType,
            sampleRateHz = sampleRateHz,
            bitDepth = bitDepth,
            channels = channels,
            embeddedLyrics = lyrics
        )
    }

    private fun readMp4DataBytes(bytes: ByteArray, start: Int, end: Int): ByteArray? {
        var pos = start
        while (pos + 8 <= end) {
            val size = ByteBuffer.wrap(bytes, pos, 4).order(ByteOrder.BIG_ENDIAN).int
            val type = String(bytes, pos + 4, 4, Charsets.ISO_8859_1)
            if (size < 8 || pos + size > end) break
            if (type == "data" && size > 16) {
                return bytes.copyOfRange(pos + 16, pos + size)
            }
            pos += size
        }
        return null
    }

    private fun readMp4DataText(bytes: ByteArray, start: Int, end: Int): String? {
        val raw = readMp4DataBytes(bytes, start, end) ?: return null
        return String(raw, Charsets.UTF_8).trimEnd('\u0000').trim().ifEmpty { null }
    }

    private fun parseVorbisComments(buf: ByteArray, startOffset: Int, out: MutableMap<String, String>) {
        if (startOffset + 4 > buf.size) return
        var pos = startOffset
        val vendorLen = ByteBuffer.wrap(buf, pos, 4).order(ByteOrder.LITTLE_ENDIAN).int
        pos += 4
        if (vendorLen < 0 || pos + vendorLen + 4 > buf.size) return
        pos += vendorLen
        val count = ByteBuffer.wrap(buf, pos, 4).order(ByteOrder.LITTLE_ENDIAN).int
        pos += 4
        for (i in 0 until count.coerceAtMost(512)) {
            if (pos + 4 > buf.size) break
            val len = ByteBuffer.wrap(buf, pos, 4).order(ByteOrder.LITTLE_ENDIAN).int
            pos += 4
            if (len < 0 || pos + len > buf.size) break
            val entry = String(buf, pos, len, Charsets.UTF_8)
            pos += len
            val eq = entry.indexOf('=')
            if (eq > 0) {
                val key = entry.substring(0, eq).uppercase(Locale.US)
                val value = entry.substring(eq + 1).trim()
                if (value.isNotEmpty() && !out.containsKey(key)) {
                    out[key] = value
                }
            }
        }
    }

    private fun decodeSynchsafe(buf: ByteArray, offset: Int): Int {
        return ((buf[offset].toInt() and 0x7F) shl 21) or
            ((buf[offset + 1].toInt() and 0x7F) shl 14) or
            ((buf[offset + 2].toInt() and 0x7F) shl 7) or
            (buf[offset + 3].toInt() and 0x7F)
    }

    private fun id3Charset(encoding: Int): Charset {
        return when (encoding) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
    }

    private fun decodeId3TextFrame(buf: ByteArray, offset: Int, len: Int): String? {
        if (len <= 1) return null
        val encoding = buf[offset].toInt() and 0xFF
        val charset = id3Charset(encoding)
        return String(buf, offset + 1, len - 1, charset)
            .replace("\u0000", "")
            .trim()
            .ifEmpty { null }
    }

    private fun decodeUsltFrame(buf: ByteArray, offset: Int, len: Int): String? {
        if (len <= 4) return null
        val encoding = buf[offset].toInt() and 0xFF
        val charset = id3Charset(encoding)
        val isTwoByte = encoding == 1 || encoding == 2
        var pos = offset + 4 // skip encoding(1) + language(3)
        val end = offset + len
        if (isTwoByte) {
            while (pos + 1 < end) {
                if (buf[pos].toInt() == 0 && buf[pos + 1].toInt() == 0) {
                    pos += 2
                    break
                }
                pos += 2
            }
        } else {
            while (pos < end) {
                if (buf[pos].toInt() == 0) {
                    pos += 1
                    break
                }
                pos += 1
            }
        }
        if (pos >= end) return null
        return String(buf, pos, end - pos, charset).trimEnd('\u0000').trim().ifEmpty { null }
    }

    private fun decodeSyltFrame(buf: ByteArray, offset: Int, len: Int): String? {
        if (len <= 6) return null
        val encoding = buf[offset].toInt() and 0xFF
        val charset = id3Charset(encoding)
        val isTwoByte = encoding == 1 || encoding == 2
        val timeFormat = buf[offset + 4].toInt() and 0xFF
        if (timeFormat != 2) return null // only ms timestamps supported reliably

        var pos = offset + 6 // encoding(1) + lang(3) + timestampFormat(1) + contentType(1)
        val end = offset + len
        // Skip content descriptor
        pos = findNullTerminatorEnd(buf, pos, end, isTwoByte)

        val sb = StringBuilder()
        while (pos < end) {
            val textStart = pos
            val textEnd = findNullTerminatorStart(buf, pos, end, isTwoByte)
            val nextPos = if (isTwoByte) minOf(end, textEnd + 2) else minOf(end, textEnd + 1)
            if (nextPos + 4 > end) break
            val text = String(buf, textStart, textEnd - textStart, charset)
            val ms = ByteBuffer.wrap(buf, nextPos, 4).order(ByteOrder.BIG_ENDIAN).int.toLong() and 0xFFFFFFFFL
            pos = nextPos + 4

            val mins = ms / 60000L
            val secs = (ms % 60000L) / 1000L
            val cs = (ms % 1000L) / 10L
            val tag = String.format(Locale.US, "[%02d:%02d.%02d]", mins, secs, cs)
            if (text.startsWith("\n") || sb.isEmpty()) {
                if (sb.isNotEmpty()) sb.append('\n')
                sb.append(tag).append(text.trimStart('\n', '\r'))
            } else {
                sb.append("<").append(tag.substring(1, tag.length - 1)).append(">").append(text)
            }
        }
        return sb.toString().trim().ifEmpty { null }
    }

    private fun findNullTerminatorStart(buf: ByteArray, start: Int, end: Int, twoByte: Boolean): Int {
        var pos = start
        if (twoByte) {
            while (pos + 1 < end) {
                if (buf[pos].toInt() == 0 && buf[pos + 1].toInt() == 0) return pos
                pos += 2
            }
        } else {
            while (pos < end) {
                if (buf[pos].toInt() == 0) return pos
                pos += 1
            }
        }
        return end
    }

    private fun findNullTerminatorEnd(buf: ByteArray, start: Int, end: Int, twoByte: Boolean): Int {
        val nul = findNullTerminatorStart(buf, start, end, twoByte)
        return if (nul >= end) end else if (twoByte) minOf(end, nul + 2) else minOf(end, nul + 1)
    }

    private fun readFully(input: InputStream, buffer: ByteArray, length: Int): Int {
        var total = 0
        while (total < length) {
            val count = input.read(buffer, total, length - total)
            if (count <= 0) break
            total += count
        }
        return total
    }

    private fun skipFully(input: InputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        while (remaining > 0) {
            val skipped = input.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
            } else {
                if (input.read() == -1) break
                remaining -= 1
            }
        }
    }

    private fun resolveCodecName(parsedCodec: String?, mimeType: String?, displayName: String?): String {
        if (!parsedCodec.isNullOrBlank()) return parsedCodec
        val mime = mimeType?.lowercase(Locale.US).orEmpty()
        val ext = displayName?.substringAfterLast('.', "")?.lowercase(Locale.US).orEmpty()
        return when {
            mime.contains("flac") || ext == "flac" -> "FLAC"
            mime.contains("alac") || ext == "alac" -> "ALAC"
            mime.contains("wav") || mime.contains("raw") || ext == "wav" -> "WAV"
            mime.contains("opus") || ext == "opus" -> "OPUS"
            mime.contains("vorbis") || mime.contains("ogg") || ext == "ogg" -> "OGG Vorbis"
            mime.contains("mp4a") || mime.contains("aac") || ext == "m4a" || ext == "aac" -> "AAC / M4A"
            mime.contains("mpeg") || ext == "mp3" -> "MP3"
            mime.contains("dsd") || ext == "dsf" || ext == "dff" -> "DSD"
            ext.isNotEmpty() -> ext.uppercase(Locale.US)
            else -> "AUDIO"
        }
    }

    private fun isLosslessCodec(codec: String, mimeType: String?): Boolean {
        val c = codec.uppercase(Locale.US)
        val m = mimeType?.lowercase(Locale.US).orEmpty()
        return c.contains("FLAC") || c.contains("WAV") || c.contains("ALAC") ||
            c.contains("PCM") || c.contains("DSD") || c.contains("APE") ||
            m.contains("flac") || m.contains("alac") || m.contains("wav")
    }

    private fun classifyQualityTier(
        isLossless: Boolean,
        sampleRateHz: Int?,
        bitDepth: Int?,
        bitrateKbps: Int?
    ): AudioQualityTier {
        if (isLossless) {
            val isHiRes = (sampleRateHz != null && sampleRateHz > 48000) ||
                (bitDepth != null && bitDepth >= 24)
            return if (isHiRes) AudioQualityTier.HI_RES_LOSSLESS else AudioQualityTier.LOSSLESS
        }
        return if ((bitrateKbps ?: 0) >= 256) {
            AudioQualityTier.HIGH_QUALITY
        } else {
            AudioQualityTier.STANDARD
        }
    }

    private fun cleanYear(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val match = Regex("(19\\d{2}|20\\d{2})").find(raw)
        return match?.value ?: raw.trim().takeIf { it.isNotEmpty() }
    }

    private fun cleanTrackNumber(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().substringBefore('/').toIntOrNull()
        return cleaned?.takeIf { it > 0 }?.toString() ?: raw.trim()
    }
}
