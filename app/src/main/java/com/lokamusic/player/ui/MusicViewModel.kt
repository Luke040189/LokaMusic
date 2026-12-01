package com.lokamusic.player.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.lokamusic.player.audio.AudioEffectsManager
import com.lokamusic.player.audio.AudioEngineController
import com.lokamusic.player.audio.SleepTimerManager
import com.lokamusic.player.data.AppSettingsManager
import com.lokamusic.player.data.AudioMetadataReader
import com.lokamusic.player.data.LyricsRepository
import com.lokamusic.player.data.PlaylistStorage
import com.lokamusic.player.data.TrackRepository
import com.lokamusic.player.model.ActiveAudioOutputInfo
import com.lokamusic.player.model.AlbumGroup
import com.lokamusic.player.model.AppSettings
import com.lokamusic.player.model.ArtistGroup
import com.lokamusic.player.model.AudioOutputMode
import com.lokamusic.player.model.EqualizerState
import com.lokamusic.player.model.FolderGroup
import com.lokamusic.player.model.FolderOption
import com.lokamusic.player.model.LyricsData
import com.lokamusic.player.model.RepeatModeState
import com.lokamusic.player.model.SleepTimerState
import com.lokamusic.player.model.SortOption
import com.lokamusic.player.model.Track
import com.lokamusic.player.model.TrackDetailedMetadata
import com.lokamusic.player.model.UserPlaylist
import com.lokamusic.player.service.PlaybackService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TrackRepository(application)
    private val storage = PlaylistStorage(application)
    private val metadataReader = AudioMetadataReader(application)
    private val lyricsRepository = LyricsRepository(application, metadataReader)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var activeTrackDetailJob: Job? = null
    private var activeLyricsJob: Job? = null
    private var lastLoadedTrackId: Long? = null

    private val _allTracks = MutableStateFlow<List<Track>>(emptyList())
    val allTracks: StateFlow<List<Track>> = _allTracks.asStateFlow()

    private val _folderOptions = MutableStateFlow<List<FolderOption>>(emptyList())
    val folderOptions: StateFlow<List<FolderOption>> = _folderOptions.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.TITLE_ASC)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _favoriteIds = MutableStateFlow(storage.loadFavoriteIds())
    val favoriteIds: StateFlow<Set<Long>> = _favoriteIds.asStateFlow()

    private val _recentIds = MutableStateFlow(storage.loadRecentIds())

    private val _playlists = MutableStateFlow(storage.loadPlaylists())
    val playlists: StateFlow<List<UserPlaylist>> = _playlists.asStateFlow()

    private val _queue = MutableStateFlow<List<Track>>(emptyList())
    val queue: StateFlow<List<Track>> = _queue.asStateFlow()

    private val _currentQueueIndex = MutableStateFlow(-1)
    val currentQueueIndex: StateFlow<Int> = _currentQueueIndex.asStateFlow()

    private val _currentTrack = MutableStateFlow<Track?>(null)
    val currentTrack: StateFlow<Track?> = _currentTrack.asStateFlow()

    private val _currentTrackMetadata = MutableStateFlow<TrackDetailedMetadata?>(null)
    val currentTrackMetadata: StateFlow<TrackDetailedMetadata?> = _currentTrackMetadata.asStateFlow()

    private val _currentLyrics = MutableStateFlow(LyricsData())
    val currentLyrics: StateFlow<LyricsData> = _currentLyrics.asStateFlow()

    private val _isLoadingLyrics = MutableStateFlow(false)
    val isLoadingLyrics: StateFlow<Boolean> = _isLoadingLyrics.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatModeState.OFF)
    val repeatMode: StateFlow<RepeatModeState> = _repeatMode.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    val settings: StateFlow<AppSettings> = AppSettingsManager.settings
    val activeAudioOutputInfo: StateFlow<ActiveAudioOutputInfo> = AudioEngineController.activeOutputInfo
    val equalizerState: StateFlow<EqualizerState> = AudioEffectsManager.state
    val sleepTimerState: StateFlow<SleepTimerState> = SleepTimerManager.state

    val filteredTracks: StateFlow<List<Track>> = combine(
        _allTracks,
        _searchQuery,
        _sortOption
    ) { tracks, query, sort ->
        val trimmed = query.trim()
        val matched = if (trimmed.isEmpty()) {
            tracks
        } else {
            tracks.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.artist.contains(trimmed, ignoreCase = true) ||
                    it.album.contains(trimmed, ignoreCase = true)
            }
        }
        when (sort) {
            SortOption.TITLE_ASC -> matched.sortedBy { it.title.lowercase() }
            SortOption.DATE_DESC -> matched.sortedByDescending { it.dateAddedSec }
            SortOption.ARTIST_ASC -> matched.sortedBy { it.artist.lowercase() }
            SortOption.DURATION_DESC -> matched.sortedByDescending { it.durationMs }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albums: StateFlow<List<AlbumGroup>> = combine(_allTracks, _searchQuery) { tracks, query ->
        val trimmed = query.trim()
        tracks.groupBy { it.albumId }
            .map { (albumId, group) ->
                val first = group.first()
                AlbumGroup(
                    albumId = albumId,
                    name = first.album,
                    artist = first.artist,
                    artUri = first.albumArtUri,
                    tracks = group.sortedBy { it.title.lowercase() }
                )
            }
            .filter {
                trimmed.isEmpty() ||
                    it.name.contains(trimmed, ignoreCase = true) ||
                    it.artist.contains(trimmed, ignoreCase = true)
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artists: StateFlow<List<ArtistGroup>> = combine(_allTracks, _searchQuery) { tracks, query ->
        val trimmed = query.trim()
        tracks.groupBy { it.artist }
            .map { (artistName, group) ->
                ArtistGroup(
                    name = artistName,
                    tracks = group.sortedBy { it.title.lowercase() },
                    albumCount = group.map { it.albumId }.distinct().size
                )
            }
            .filter {
                trimmed.isEmpty() || it.name.contains(trimmed, ignoreCase = true)
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<FolderGroup>> = combine(_allTracks, _searchQuery) { tracks, query ->
        val trimmed = query.trim()
        tracks.groupBy { it.folderPath }
            .map { (path, group) ->
                FolderGroup(
                    name = group.first().folderName,
                    path = path,
                    tracks = group.sortedBy { it.title.lowercase() }
                )
            }
            .filter {
                trimmed.isEmpty() ||
                    it.name.contains(trimmed, ignoreCase = true) ||
                    it.path.contains(trimmed, ignoreCase = true)
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteTracks: StateFlow<List<Track>> = combine(_allTracks, _favoriteIds) { tracks, favs ->
        tracks.filter { it.id in favs }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentTracks: StateFlow<List<Track>> = combine(_allTracks, _recentIds) { tracks, recents ->
        val map = tracks.associateBy { it.id }
        recents.mapNotNull { map[it] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncFromController()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromController()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _repeatMode.value = when (repeatMode) {
                Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                else -> RepeatModeState.OFF
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _shuffleEnabled.value = shuffleModeEnabled
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _playbackSpeed.value = playbackParameters.speed
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            syncQueueFromController()
            syncFromController()
        }
    }

    init {
        AppSettingsManager.init(application)
        AudioEffectsManager.init(application)
        AudioEngineController.refreshDeviceInfo(application, AppSettingsManager.settings.value)
        connectController()
        startProgressTicker()
    }

    private fun connectController() {
        val context = getApplication<Application>()
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                val controller = future.get()
                mediaController = controller
                controller.addListener(playerListener)
                syncQueueFromController()
                syncFromController()
                _isPlaying.value = controller.isPlaying
                _shuffleEnabled.value = controller.shuffleModeEnabled
                _playbackSpeed.value = controller.playbackParameters.speed
                _repeatMode.value = when (controller.repeatMode) {
                    Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                    Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                    else -> RepeatModeState.OFF
                }
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun startProgressTicker() {
        viewModelScope.launch {
            while (true) {
                val controller = mediaController
                if (controller != null && controller.isPlaying) {
                    _positionMs.value = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration
                    if (dur > 0) _durationMs.value = dur
                }
                delay(60L)
            }
        }
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            _isScanning.value = true
            try {
                val result = repository.scanLibrary()
                _allTracks.value = result.tracks
                _folderOptions.value = result.folderOptions
                syncQueueFromController()
                syncFromController()
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOption(option: SortOption) {
        _sortOption.value = option
    }

    fun playTrack(track: Track, list: List<Track> = filteredTracks.value) {
        val controller = mediaController ?: return
        val sourceList = if (list.isEmpty()) listOf(track) else list
        val startIndex = sourceList.indexOfFirst { it.id == track.id }.coerceAtLeast(0)

        val mediaItems = sourceList.map { it.toMediaItem() }
        _queue.value = sourceList
        controller.setMediaItems(mediaItems, startIndex, 0L)
        controller.prepare()
        controller.play()
        recordRecent(track.id)
    }

    fun shuffleAndPlay(list: List<Track>) {
        if (list.isEmpty()) return
        val controller = mediaController ?: return
        val startIndex = list.indices.random()
        controller.shuffleModeEnabled = true
        _shuffleEnabled.value = true
        val mediaItems = list.map { it.toMediaItem() }
        _queue.value = list
        controller.setMediaItems(mediaItems, startIndex, 0L)
        controller.prepare()
        controller.play()
        recordRecent(list[startIndex].id)
    }

    fun playNext(track: Track) {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) {
            playTrack(track, listOf(track))
            return
        }
        val insertIndex = (controller.currentMediaItemIndex + 1).coerceAtMost(controller.mediaItemCount)
        controller.addMediaItem(insertIndex, track.toMediaItem())
        syncQueueFromController()
    }

    fun addToQueue(track: Track) {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) {
            playTrack(track, listOf(track))
            return
        }
        controller.addMediaItem(track.toMediaItem())
        syncQueueFromController()
    }

    fun jumpToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.seekToDefaultPosition(index)
            controller.play()
        }
    }

    fun removeFromQueue(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount && controller.mediaItemCount > 1) {
            controller.removeMediaItem(index)
            syncQueueFromController()
            syncFromController()
        }
    }

    fun clearUpcomingQueue() {
        val controller = mediaController ?: return
        val currentIdx = controller.currentMediaItemIndex
        if (currentIdx < 0 || controller.mediaItemCount <= 1) return
        if (currentIdx < controller.mediaItemCount - 1) {
            controller.removeMediaItems(currentIdx + 1, controller.mediaItemCount)
        }
        if (currentIdx > 0) {
            controller.removeMediaItems(0, currentIdx)
        }
        syncQueueFromController()
        syncFromController()
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.mediaItemCount == 0 && _allTracks.value.isNotEmpty()) {
                playTrack(_allTracks.value.first(), _allTracks.value)
            } else {
                controller.play()
            }
        }
    }

    fun skipNext() {
        mediaController?.let {
            if (it.hasNextMediaItem()) {
                it.seekToNextMediaItem()
                it.play()
            } else if (it.mediaItemCount > 1) {
                it.seekToDefaultPosition(0)
                it.play()
            }
        }
    }

    fun skipPrevious() {
        mediaController?.let {
            if (it.currentPosition > 3000L) {
                it.seekTo(0L)
            } else if (it.hasPreviousMediaItem()) {
                it.seekToPreviousMediaItem()
                it.play()
            } else if (it.mediaItemCount > 1) {
                it.seekToDefaultPosition(it.mediaItemCount - 1)
                it.play()
            } else {
                it.seekTo(0L)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs.coerceAtLeast(0L))
        _positionMs.value = positionMs.coerceAtLeast(0L)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackSpeed(clamped)
        _playbackSpeed.value = clamped
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val next = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = next
        _shuffleEnabled.value = next
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val nextMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = nextMode
    }

    fun toggleFavorite(trackId: Long) {
        val updated = _favoriteIds.value.toMutableSet()
        if (!updated.add(trackId)) {
            updated.remove(trackId)
        }
        _favoriteIds.value = updated
        storage.saveFavoriteIds(updated)
    }

    fun createPlaylist(name: String, initialTrackId: Long? = null): UserPlaylist? {
        val clean = name.trim()
        if (clean.isEmpty()) return null
        val created = storage.createPlaylist(
            name = clean,
            initialTrackIds = initialTrackId?.let { listOf(it) } ?: emptyList()
        )
        val updated = _playlists.value + created
        _playlists.value = updated
        storage.savePlaylists(updated)
        return created
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        val updated = _playlists.value.map {
            if (it.id == playlistId) it.copy(name = clean) else it
        }
        _playlists.value = updated
        storage.savePlaylists(updated)
    }

    fun deletePlaylist(playlistId: String) {
        val updated = _playlists.value.filterNot { it.id == playlistId }
        _playlists.value = updated
        storage.savePlaylists(updated)
    }

    fun addTrackToPlaylist(playlistId: String, trackId: Long) {
        val updated = _playlists.value.map { playlist ->
            if (playlist.id == playlistId && trackId !in playlist.trackIds) {
                playlist.copy(trackIds = playlist.trackIds + trackId)
            } else {
                playlist
            }
        }
        _playlists.value = updated
        storage.savePlaylists(updated)
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: Long) {
        val updated = _playlists.value.map { playlist ->
            if (playlist.id == playlistId) {
                playlist.copy(trackIds = playlist.trackIds.filterNot { it == trackId })
            } else {
                playlist
            }
        }
        _playlists.value = updated
        storage.savePlaylists(updated)
    }

    fun tracksForPlaylist(playlist: UserPlaylist): List<Track> {
        val trackMap = _allTracks.value.associateBy { it.id }
        return playlist.trackIds.mapNotNull { trackMap[it] }
    }

    // Equalizer controls
    fun setEqualizerEnabled(enabled: Boolean) = AudioEffectsManager.setEnabled(enabled)
    fun setEqualizerBand(bandIndex: Short, levelMb: Short) =
        AudioEffectsManager.setBandLevel(bandIndex, levelMb)
    fun useEqualizerPreset(presetIndex: Int) = AudioEffectsManager.usePreset(presetIndex)
    fun setBassBoost(strength: Int) = AudioEffectsManager.setBassBoost(strength)

    // Sleep timer controls
    fun startSleepTimer(minutes: Int) = SleepTimerManager.startMinutes(minutes)
    fun stopAfterCurrentTrack() = SleepTimerManager.setStopAfterCurrentTrack()
    fun cancelSleepTimer() = SleepTimerManager.cancel()

    // Settings controls
    fun setScanAllFolders(scanAll: Boolean) {
        AppSettingsManager.update { it.copy(scanAllFolders = scanAll) }
        refreshLibrary()
    }

    fun toggleIncludedFolder(path: String) {
        AppSettingsManager.update { current ->
            val next = current.includedFolderPaths.toMutableSet()
            if (!next.add(path)) next.remove(path)
            current.copy(includedFolderPaths = next)
        }
        refreshLibrary()
    }

    fun toggleExcludedFolder(path: String) {
        AppSettingsManager.update { current ->
            val next = current.excludedFolderPaths.toMutableSet()
            if (!next.add(path)) next.remove(path)
            current.copy(excludedFolderPaths = next)
        }
        refreshLibrary()
    }

    fun setMinDurationSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 600)
        AppSettingsManager.update { it.copy(minDurationSeconds = clamped) }
        refreshLibrary()
    }

    fun setAudioOutputMode(mode: AudioOutputMode) {
        AppSettingsManager.update { it.copy(audioOutputMode = mode) }
        AudioEngineController.notifySettingsChanged(rebuildEngine = true)
    }

    fun setPreferFfmpegDecoder(enabled: Boolean) {
        AppSettingsManager.update { it.copy(preferFfmpegDecoder = enabled) }
        AudioEngineController.notifySettingsChanged(rebuildEngine = true)
    }

    fun setAudioOffloadEnabled(enabled: Boolean) {
        AppSettingsManager.update { it.copy(audioOffloadEnabled = enabled) }
        AudioEngineController.notifySettingsChanged(rebuildEngine = false)
    }

    fun setSkipSilenceEnabled(enabled: Boolean) {
        AppSettingsManager.update { it.copy(skipSilenceEnabled = enabled) }
        AudioEngineController.notifySettingsChanged(rebuildEngine = false)
    }

    fun setBitPerfectUsbDac(enabled: Boolean) {
        AppSettingsManager.update { it.copy(bitPerfectUsbDac = enabled) }
        AudioEngineController.notifySettingsChanged(rebuildEngine = false)
    }

    fun setCustomLyricsFolderUri(uri: String?) {
        AppSettingsManager.update { it.copy(customLyricsFolderUri = uri) }
        _currentTrack.value?.let { loadLyricsForTrack(it) }
    }

    // Detailed metadata & lyrics
    suspend fun loadDetailedMetadata(track: Track): TrackDetailedMetadata {
        return metadataReader.readDetailedMetadata(track)
    }

    fun importLyricsForCurrentTrack(uri: Uri) {
        val track = _currentTrack.value ?: return
        viewModelScope.launch {
            _isLoadingLyrics.value = true
            try {
                val imported = lyricsRepository.importLrcForTrack(track, uri)
                if (imported.lines.isNotEmpty()) {
                    _currentLyrics.value = imported
                }
            } finally {
                _isLoadingLyrics.value = false
            }
        }
    }

    fun reloadCurrentLyrics() {
        _currentTrack.value?.let { loadLyricsForTrack(it) }
    }

    private fun loadMetadataAndLyricsForTrack(track: Track) {
        activeTrackDetailJob?.cancel()
        _currentTrackMetadata.value = metadataReader.getCached(track.id)
        activeTrackDetailJob = viewModelScope.launch {
            val detail = metadataReader.readDetailedMetadata(track)
            if (_currentTrack.value?.id == track.id) {
                _currentTrackMetadata.value = detail
            }
        }
        loadLyricsForTrack(track)
    }

    private fun loadLyricsForTrack(track: Track) {
        activeLyricsJob?.cancel()
        _currentLyrics.value = LyricsData()
        activeLyricsJob = viewModelScope.launch {
            _isLoadingLyrics.value = true
            try {
                val lyrics = lyricsRepository.loadLyrics(track)
                if (_currentTrack.value?.id == track.id) {
                    _currentLyrics.value = lyrics
                }
            } finally {
                if (_currentTrack.value?.id == track.id) {
                    _isLoadingLyrics.value = false
                }
            }
        }
    }

    private fun recordRecent(trackId: Long) {
        val updated = (listOf(trackId) + _recentIds.value.filterNot { it == trackId }).take(30)
        _recentIds.value = updated
        storage.saveRecentIds(updated)
    }

    private fun syncQueueFromController() {
        val controller = mediaController ?: return
        val byId = _allTracks.value.associateBy { it.id }
        val resolved = buildList {
            for (i in 0 until controller.mediaItemCount) {
                val item = controller.getMediaItemAt(i)
                val id = item.mediaId.toLongOrNull()
                val found = id?.let { byId[it] } ?: item.toFallbackTrack()
                if (found != null) add(found)
            }
        }
        if (resolved.isNotEmpty()) {
            _queue.value = resolved
        }
    }

    private fun syncFromController() {
        val controller = mediaController ?: return
        val index = controller.currentMediaItemIndex
        _currentQueueIndex.value = index
        val currentItem = controller.currentMediaItem
        val currentId = currentItem?.mediaId?.toLongOrNull()
        val track = currentId?.let { id ->
            _allTracks.value.firstOrNull { it.id == id }
                ?: _queue.value.firstOrNull { it.id == id }
        } ?: currentItem?.toFallbackTrack()
        if (track != null && track.id != _currentTrack.value?.id) {
            recordRecent(track.id)
        }
        _currentTrack.value = track
        if (track == null) {
            lastLoadedTrackId = null
            _currentTrackMetadata.value = null
            _currentLyrics.value = LyricsData()
        } else if (track.id != lastLoadedTrackId) {
            lastLoadedTrackId = track.id
            loadMetadataAndLyricsForTrack(track)
        }
        _positionMs.value = controller.currentPosition.coerceAtLeast(0L)
        val dur = controller.duration
        _durationMs.value = when {
            dur > 0 -> dur
            track != null -> track.durationMs
            else -> 0L
        }
    }

    private fun MediaItem.toFallbackTrack(): Track? {
        val idLong = mediaId.toLongOrNull() ?: return null
        val uri = localConfiguration?.uri ?: return null
        return Track(
            id = idLong,
            title = mediaMetadata.title?.toString() ?: "Unknown Title",
            artist = mediaMetadata.artist?.toString() ?: "Unknown Artist",
            album = mediaMetadata.albumTitle?.toString() ?: "Unknown Album",
            albumId = 0L,
            durationMs = 0L,
            contentUri = uri,
            albumArtUri = mediaMetadata.artworkUri ?: Uri.EMPTY,
            folderName = "Internal Storage",
            folderPath = "/",
            dateAddedSec = 0L,
            sizeBytes = 0L
        )
    }

    private fun Track.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(albumArtUri)
            .build()

        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(metadata)
            .build()
    }

    override fun onCleared() {
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
