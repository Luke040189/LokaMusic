package com.lokamusic.player

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lokamusic.player.model.LibraryTab
import com.lokamusic.player.model.Track
import com.lokamusic.player.model.TrackDetailedMetadata
import com.lokamusic.player.model.UserPlaylist
import com.lokamusic.player.ui.MusicViewModel
import com.lokamusic.player.ui.components.AddToPlaylistDialog
import com.lokamusic.player.ui.components.CreateOrRenamePlaylistDialog
import com.lokamusic.player.ui.components.MiniPlayer
import com.lokamusic.player.ui.components.TrackInfoDialog
import com.lokamusic.player.ui.screens.AlbumsTab
import com.lokamusic.player.ui.screens.ArtistsTab
import com.lokamusic.player.ui.screens.EqualizerSheetContent
import com.lokamusic.player.ui.screens.FoldersTab
import com.lokamusic.player.ui.screens.HomeScreen
import com.lokamusic.player.ui.screens.NowPlayingScreen
import com.lokamusic.player.ui.screens.PlaylistsTab
import com.lokamusic.player.ui.screens.SongsTab
import com.lokamusic.player.ui.theme.LokaMusicTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LokaMusicTheme {
                LokaMusicApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LokaMusicApp(viewModel: MusicViewModel = viewModel()) {
    val context = LocalContext.current

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionsToRequest = remember {
        buildList {
            add(audioPermission)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[audioPermission] == true ||
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        hasAudioPermission = granted
        if (granted) {
            viewModel.refreshLibrary()
        }
    }

    LaunchedEffect(hasAudioPermission) {
        if (hasAudioPermission) {
            viewModel.refreshLibrary()
        } else {
            permissionLauncher.launch(permissionsToRequest)
        }
    }

    if (!hasAudioPermission) {
        PermissionGateScreen(
            onRequestPermission = { permissionLauncher.launch(permissionsToRequest) },
            onOpenSettings = {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                )
                context.startActivity(intent)
            }
        )
        return
    }

    val filteredTracks by viewModel.filteredTracks.collectAsState()
    val albums by viewModel.albums.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val favoriteTracks by viewModel.favoriteTracks.collectAsState()
    val recentTracks by viewModel.recentTracks.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()

    val allTracks by viewModel.allTracks.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val positionMs by viewModel.positionMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()
    val shuffleEnabled by viewModel.shuffleEnabled.collectAsState()
    val repeatMode by viewModel.repeatMode.collectAsState()
    val playbackSpeed by viewModel.playbackSpeed.collectAsState()
    val queue by viewModel.queue.collectAsState()
    val currentQueueIndex by viewModel.currentQueueIndex.collectAsState()
    val equalizerState by viewModel.equalizerState.collectAsState()
    val sleepTimerState by viewModel.sleepTimerState.collectAsState()

    var selectedTab by remember { mutableStateOf(LibraryTab.HOME) }
    var searchVisible by remember { mutableStateOf(false) }
    var nowPlayingExpanded by remember { mutableStateOf(false) }
    var showEqualizerModal by remember { mutableStateOf(false) }

    var trackForPlaylistDialog by remember { mutableStateOf<Track?>(null) }
    var trackForInfoDialog by remember { mutableStateOf<Track?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistToRename by remember { mutableStateOf<UserPlaylist?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            if (searchVisible) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = viewModel::setSearchQuery,
                                    placeholder = { Text("Cari lagu, artis, album...") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                Text(
                                    text = "LokaMusic",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    if (searchVisible) {
                                        searchVisible = false
                                        viewModel.setSearchQuery("")
                                    } else {
                                        searchVisible = true
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                                    contentDescription = "Cari"
                                )
                            }
                            if (!searchVisible) {
                                IconButton(onClick = { showEqualizerModal = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Equalizer,
                                        contentDescription = "Equalizer"
                                    )
                                }
                                IconButton(onClick = viewModel::refreshLibrary) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Scan ulang lagu"
                                    )
                                }
                            }
                        }
                    )
                    if (isScanning) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            bottomBar = {
                Column {
                    currentTrack?.let { activeTrack ->
                        MiniPlayer(
                            track = activeTrack,
                            isPlaying = isPlaying,
                            positionMs = positionMs,
                            durationMs = durationMs,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onNext = viewModel::skipNext,
                            onClick = { nowPlayingExpanded = true }
                        )
                    }
                    NavigationBar {
                        LibraryTab.entries.forEach { tab ->
                            val icon = when (tab) {
                                LibraryTab.HOME -> Icons.Rounded.LibraryMusic
                                LibraryTab.SONGS -> Icons.Rounded.MusicNote
                                LibraryTab.ALBUMS -> Icons.Rounded.Album
                                LibraryTab.ARTISTS -> Icons.Rounded.Person
                                LibraryTab.FOLDERS -> Icons.Rounded.Folder
                                LibraryTab.PLAYLISTS -> Icons.Rounded.QueueMusic
                            }
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val listBottomPadding = PaddingValues(bottom = 16.dp)
                when (selectedTab) {
                    LibraryTab.HOME -> HomeScreen(
                        currentTrack = currentTrack,
                        isPlaying = isPlaying,
                        recentTracks = recentTracks,
                        allTracks = allTracks,
                        albums = albums,
                        currentTrackId = currentTrack?.id,
                        favoriteIds = favoriteIds,
                        bottomPadding = listBottomPadding,
                        onPlayTrack = viewModel::playTrack,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onShuffleAll = { viewModel.shuffleAndPlay(allTracks) },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onPlayNext = viewModel::playNext,
                        onAddToQueue = viewModel::addToQueue,
                        onAddToPlaylist = { trackForPlaylistDialog = it },
                        onShowTrackInfo = { trackForInfoDialog = it },
                        onOpenNowPlaying = { nowPlayingExpanded = true }
                    )

                    LibraryTab.SONGS -> SongsTab(
                        tracks = filteredTracks,
                        currentTrackId = currentTrack?.id,
                        isPlaying = isPlaying,
                        favoriteIds = favoriteIds,
                        sortOption = sortOption,
                        bottomPadding = listBottomPadding,
                        onSortChange = viewModel::setSortOption,
                        onShuffleAll = { viewModel.shuffleAndPlay(filteredTracks) },
                        onPlayTrack = { viewModel.playTrack(it, filteredTracks) },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onPlayNext = viewModel::playNext,
                        onAddToQueue = viewModel::addToQueue,
                        onAddToPlaylist = { trackForPlaylistDialog = it },
                        onShowTrackInfo = { trackForInfoDialog = it }
                    )

                    LibraryTab.ALBUMS -> AlbumsTab(
                        albums = albums,
                        currentTrackId = currentTrack?.id,
                        isPlaying = isPlaying,
                        favoriteIds = favoriteIds,
                        bottomPadding = listBottomPadding,
                        onPlayTrack = viewModel::playTrack,
                        onShuffleList = viewModel::shuffleAndPlay,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onPlayNext = viewModel::playNext,
                        onAddToQueue = viewModel::addToQueue,
                        onAddToPlaylist = { trackForPlaylistDialog = it },
                        onShowTrackInfo = { trackForInfoDialog = it }
                    )

                    LibraryTab.ARTISTS -> ArtistsTab(
                        artists = artists,
                        currentTrackId = currentTrack?.id,
                        isPlaying = isPlaying,
                        favoriteIds = favoriteIds,
                        bottomPadding = listBottomPadding,
                        onPlayTrack = viewModel::playTrack,
                        onShuffleList = viewModel::shuffleAndPlay,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onPlayNext = viewModel::playNext,
                        onAddToQueue = viewModel::addToQueue,
                        onAddToPlaylist = { trackForPlaylistDialog = it },
                        onShowTrackInfo = { trackForInfoDialog = it }
                    )

                    LibraryTab.FOLDERS -> FoldersTab(
                        folders = folders,
                        currentTrackId = currentTrack?.id,
                        isPlaying = isPlaying,
                        favoriteIds = favoriteIds,
                        bottomPadding = listBottomPadding,
                        onPlayTrack = viewModel::playTrack,
                        onShuffleList = viewModel::shuffleAndPlay,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onPlayNext = viewModel::playNext,
                        onAddToQueue = viewModel::addToQueue,
                        onAddToPlaylist = { trackForPlaylistDialog = it },
                        onShowTrackInfo = { trackForInfoDialog = it }
                    )

                    LibraryTab.PLAYLISTS -> PlaylistsTab(
                        playlists = playlists,
                        favoriteTracks = favoriteTracks,
                        recentTracks = recentTracks,
                        tracksResolver = viewModel::tracksForPlaylist,
                        currentTrackId = currentTrack?.id,
                        isPlaying = isPlaying,
                        favoriteIds = favoriteIds,
                        bottomPadding = listBottomPadding,
                        onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                        onRenamePlaylistClick = { playlistToRename = it },
                        onDeletePlaylist = { viewModel.deletePlaylist(it.id) },
                        onPlayTrack = viewModel::playTrack,
                        onShuffleList = viewModel::shuffleAndPlay,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onPlayNext = viewModel::playNext,
                        onAddToQueue = viewModel::addToQueue,
                        onAddToPlaylist = { trackForPlaylistDialog = it },
                        onShowTrackInfo = { trackForInfoDialog = it },
                        onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist
                    )
                }
            }
        }

        // Fullscreen Now Playing Overlay
        AnimatedVisibility(
            visible = nowPlayingExpanded && currentTrack != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            currentTrack?.let { active ->
                NowPlayingScreen(
                    track = active,
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    playbackSpeed = playbackSpeed,
                    isFavorite = active.id in favoriteIds,
                    queue = queue,
                    currentQueueIndex = currentQueueIndex,
                    equalizerState = equalizerState,
                    sleepTimerState = sleepTimerState,
                    onDismiss = { nowPlayingExpanded = false },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onPrevious = viewModel::skipPrevious,
                    onNext = viewModel::skipNext,
                    onSeekTo = viewModel::seekTo,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onPlaybackSpeedChange = viewModel::setPlaybackSpeed,
                    onToggleFavorite = { viewModel.toggleFavorite(active.id) },
                    onAddToPlaylist = { trackForPlaylistDialog = active },
                    onShowTrackInfo = { trackForInfoDialog = active },
                    onJumpToQueueIndex = viewModel::jumpToQueueIndex,
                    onRemoveFromQueue = viewModel::removeFromQueue,
                    onClearUpcomingQueue = viewModel::clearUpcomingQueue,
                    onEqualizerToggle = viewModel::setEqualizerEnabled,
                    onEqualizerBandChange = viewModel::setEqualizerBand,
                    onEqualizerPresetSelect = viewModel::useEqualizerPreset,
                    onBassBoostChange = viewModel::setBassBoost,
                    onStartSleepTimer = viewModel::startSleepTimer,
                    onStopAfterCurrentTrack = viewModel::stopAfterCurrentTrack,
                    onCancelSleepTimer = viewModel::cancelSleepTimer
                )
            }
        }
    }

    // Dialogs & BottomSheets
    trackForPlaylistDialog?.let { track ->
        AddToPlaylistDialog(
            track = track,
            playlists = playlists,
            onDismiss = { trackForPlaylistDialog = null },
            onSelectPlaylist = { playlist ->
                viewModel.addTrackToPlaylist(playlist.id, track.id)
                trackForPlaylistDialog = null
            },
            onCreateNewWithTrack = { name ->
                viewModel.createPlaylist(name, initialTrackId = track.id)
                trackForPlaylistDialog = null
            }
        )
    }

    trackForInfoDialog?.let { track ->
        var detailedMetadata by remember(track.id) { mutableStateOf<TrackDetailedMetadata?>(null) }
        var isLoadingMetadata by remember(track.id) { mutableStateOf(true) }
        LaunchedEffect(track.id) {
            isLoadingMetadata = true
            detailedMetadata = try {
                viewModel.loadDetailedMetadata(track)
            } catch (_: Throwable) {
                null
            } finally {
                isLoadingMetadata = false
            }
        }
        TrackInfoDialog(
            track = track,
            metadata = detailedMetadata,
            isLoading = isLoadingMetadata,
            onDismiss = { trackForInfoDialog = null }
        )
    }

    if (showCreatePlaylistDialog) {
        CreateOrRenamePlaylistDialog(
            title = "Buat Playlist Baru",
            confirmLabel = "Buat",
            onDismiss = { showCreatePlaylistDialog = false },
            onConfirm = { name ->
                viewModel.createPlaylist(name)
                showCreatePlaylistDialog = false
            }
        )
    }

    playlistToRename?.let { target ->
        CreateOrRenamePlaylistDialog(
            title = "Ganti Nama Playlist",
            initialName = target.name,
            confirmLabel = "Simpan",
            onDismiss = { playlistToRename = null },
            onConfirm = { newName ->
                viewModel.renamePlaylist(target.id, newName)
                playlistToRename = null
            }
        )
    }

    if (showEqualizerModal) {
        ModalBottomSheet(onDismissRequest = { showEqualizerModal = false }) {
            EqualizerSheetContent(
                state = equalizerState,
                onToggle = viewModel::setEqualizerEnabled,
                onBandChange = viewModel::setEqualizerBand,
                onPresetSelect = viewModel::useEqualizerPreset,
                onBassBoostChange = viewModel::setBassBoost
            )
        }
    }
}

@Composable
private fun PermissionGateScreen(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.LibraryMusic,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(72.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Izin Akses Audio Lokal",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "LokaMusic memerlukan izin membaca file audio di perangkat kamu agar bisa memindai dan memutar musik secara offline.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onRequestPermission,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Izinkan Akses Musik")
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onOpenSettings,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Buka Pengaturan Aplikasi")
        }
    }
}
