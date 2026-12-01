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
    val sizeBytes: Long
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
