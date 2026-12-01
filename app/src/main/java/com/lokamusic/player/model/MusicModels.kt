package com.lokamusic.player.model

import android.net.Uri

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val contentUri: Uri,
    val albumArtUri: Uri,
    val folderName: String,
    val folderPath: String,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val filePath: String? = null,
    val displayName: String? = null,
    val mimeType: String? = null
)

enum class AudioQualityTier(val label: String) {
    HI_RES_LOSSLESS("HI-RES LOSSLESS"),
    LOSSLESS("LOSSLESS"),
    HIGH_QUALITY("HIGH QUALITY"),
    STANDARD("STANDARD")
}

data class TrackDetailedMetadata(
    val trackId: Long,
    val title: String,
    val artist: String,
    val albumArtist: String?,
    val album: String,
    val genre: String?,
    val year: String?,
    val trackNumber: String?,
    val codec: String,
    val mimeType: String?,
    val bitrateKbps: Int?,
    val sampleRateHz: Int?,
    val bitDepth: Int?,
    val channels: Int?,
    val durationMs: Long,
    val sizeBytes: Long,
    val filePath: String?,
    val folderPath: String,
    val isLossless: Boolean,
    val qualityTier: AudioQualityTier,
    val hasEmbeddedLyrics: Boolean = false
) {
    fun formattedSampleRate(): String? {
        val hz = sampleRateHz ?: return null
        if (hz <= 0) return null
        val khz = hz / 1000.0
        return if (hz % 1000 == 0) {
            "${hz / 1000} kHz"
        } else {
            String.format(java.util.Locale.US, "%.1f kHz", khz)
        }
    }

    fun compactSpecBadge(): String {
        val parts = buildList {
            add(codec)
            val rate = formattedSampleRate()
            if (bitDepth != null && bitDepth > 0 && rate != null) {
                add("${bitDepth}-bit/$rate")
            } else {
                if (bitDepth != null && bitDepth > 0) add("${bitDepth}-bit")
                if (bitrateKbps != null && bitrateKbps > 0) add("$bitrateKbps kbps")
                if (rate != null) add(rate)
            }
        }
        return parts.joinToString(" • ")
    }
}

enum class AudioOutputMode(val label: String, val description: String) {
    HI_RES_AUTO(
        label = "Hi-Res Lossless (Asli)",
        description = "Pertahankan sample rate & bit depth asli tanpa resampling paksa"
    ),
    FLOAT_32(
        label = "32-bit Float (Presisi Tinggi)",
        description = "Aktifkan output floating-point 32-bit untuk headroom DSP & EQ"
    ),
    PCM_16(
        label = "PCM 16-bit Standar",
        description = "Kompatibilitas maksimal untuk perangkat audio lama & Bluetooth SBC"
    )
}

data class AppSettings(
    val scanAllFolders: Boolean = true,
    val includedFolderPaths: Set<String> = emptySet(),
    val excludedFolderPaths: Set<String> = emptySet(),
    val minDurationSeconds: Int = 5,
    val audioOutputMode: AudioOutputMode = AudioOutputMode.HI_RES_AUTO,
    val preferFfmpegDecoder: Boolean = true,
    val audioOffloadEnabled: Boolean = false,
    val skipSilenceEnabled: Boolean = false,
    val bitPerfectUsbDac: Boolean = true,
    val customLyricsFolderUri: String? = null
)

data class FolderOption(
    val name: String,
    val path: String,
    val trackCount: Int
)

data class ActiveAudioOutputInfo(
    val deviceName: String = "Speaker Perangkat",
    val deviceTypeLabel: String = "Speaker",
    val supportedSampleRatesHz: List<Int> = emptyList(),
    val activeSampleRateHz: Int? = null,
    val activeEncodingLabel: String? = null,
    val activeChannels: Int? = null,
    val isOffloadActive: Boolean = false,
    val isFfmpegAvailable: Boolean = false,
    val activeDecoderName: String? = null
)

data class LyricWord(
    val text: String,
    val startTimeMs: Long,
    val endTimeMs: Long
)

data class LyricLine(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList(),
    val isWordSynced: Boolean = false
)

enum class LyricsSource(val label: String) {
    EXTERNAL_LRC("File .LRC"),
    IMPORTED_LRC("LRC Terimpor"),
    EMBEDDED_SYNCED("Embedded Sync"),
    EMBEDDED_UNSYNCED("Embedded Teks"),
    NONE("Tidak Ada")
}

data class LyricsData(
    val lines: List<LyricLine> = emptyList(),
    val isSynced: Boolean = false,
    val isWordSynced: Boolean = false,
    val source: LyricsSource = LyricsSource.NONE
)

data class AlbumGroup(
    val albumId: Long,
    val name: String,
    val artist: String,
    val artUri: Uri,
    val tracks: List<Track>
)

data class ArtistGroup(
    val name: String,
    val tracks: List<Track>,
    val albumCount: Int
)

data class FolderGroup(
    val name: String,
    val path: String,
    val tracks: List<Track>
)

data class UserPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<Long>,
    val createdAtMs: Long
)

enum class SortOption(val label: String) {
    TITLE_ASC("Judul A-Z"),
    DATE_DESC("Terbaru"),
    ARTIST_ASC("Artis A-Z"),
    DURATION_DESC("Durasi")
}

enum class LibraryTab(val label: String) {
    HOME("Beranda"),
    SONGS("Lagu"),
    ALBUMS("Album"),
    ARTISTS("Artis"),
    FOLDERS("Folder"),
    PLAYLISTS("Playlist")
}

enum class RepeatModeState {
    OFF,
    ALL,
    ONE
}

data class EqualizerBand(
    val index: Short,
    val centerFreqHz: Int,
    val levelMb: Short
)

data class EqualizerState(
    val isAvailable: Boolean = false,
    val isEnabled: Boolean = false,
    val minBandLevelMb: Short = -1500,
    val maxBandLevelMb: Short = 1500,
    val bands: List<EqualizerBand> = emptyList(),
    val presets: List<String> = emptyList(),
    val currentPreset: Int = -1,
    val bassBoostStrength: Int = 0
)

data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingSeconds: Long = 0L,
    val stopAfterCurrentTrack: Boolean = false
)
