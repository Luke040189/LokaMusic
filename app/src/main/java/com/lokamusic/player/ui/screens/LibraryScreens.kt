package com.lokamusic.player.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lokamusic.player.model.AlbumGroup
import com.lokamusic.player.model.ArtistGroup
import com.lokamusic.player.model.FolderGroup
import com.lokamusic.player.model.SortOption
import com.lokamusic.player.model.Track
import com.lokamusic.player.model.UserPlaylist
import com.lokamusic.player.ui.components.AlbumArt
import com.lokamusic.player.ui.components.TrackRow

@Composable
fun SongsTab(
    tracks: List<Track>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    sortOption: SortOption,
    bottomPadding: PaddingValues,
    onSortChange: (SortOption) -> Unit,
    onShuffleAll: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onShowTrackInfo: (Track) -> Unit
) {
    var sortMenuOpen by remember { mutableStateOf(false) }

    if (tracks.isEmpty()) {
        EmptyLibraryMessage(
            title = "Belum ada lagu ditemukan",
            subtitle = "Pastikan ada file audio (MP3/FLAC/WAV/M4A) di penyimpanan HP kamu."
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = bottomPadding
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FilledTonalButton(onClick = onShuffleAll) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Acak (${tracks.size})")
                }

                Box {
                    TextButton(onClick = { sortMenuOpen = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(sortOption.label)
                    }
                    DropdownMenu(
                        expanded = sortMenuOpen,
                        onDismissRequest = { sortMenuOpen = false }
                    ) {
                        SortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    sortMenuOpen = false
                                    onSortChange(option)
                                }
                            )
                        }
                    }
                }
            }
        }

        items(tracks, key = { it.id }) { track ->
            TrackRow(
                track = track,
                isCurrent = track.id == currentTrackId,
                isPlaying = isPlaying,
                isFavorite = track.id in favoriteIds,
                onClick = { onPlayTrack(track) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                onPlayNext = { onPlayNext(track) },
                onAddToQueue = { onAddToQueue(track) },
                onAddToPlaylist = { onAddToPlaylist(track) },
                onShowInfo = { onShowTrackInfo(track) }
            )
        }
    }
}

@Composable
fun AlbumsTab(
    albums: List<AlbumGroup>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    bottomPadding: PaddingValues,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onShuffleList: (List<Track>) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onShowTrackInfo: (Track) -> Unit
) {
    var selectedAlbumId by remember { mutableStateOf<Long?>(null) }
    val selectedAlbum = albums.firstOrNull { it.albumId == selectedAlbumId }

    if (selectedAlbum != null) {
        BackHandler { selectedAlbumId = null }
        GroupDetailScreen(
            title = selectedAlbum.name,
            subtitle = "${selectedAlbum.artist} • ${selectedAlbum.tracks.size} lagu",
            tracks = selectedAlbum.tracks,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            favoriteIds = favoriteIds,
            bottomPadding = bottomPadding,
            onBack = { selectedAlbumId = null },
            onShuffle = { onShuffleList(selectedAlbum.tracks) },
            onPlayTrack = { onPlayTrack(it, selectedAlbum.tracks) },
            onToggleFavorite = onToggleFavorite,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onShowTrackInfo = onShowTrackInfo
        )
        return
    }

    if (albums.isEmpty()) {
        EmptyLibraryMessage("Tidak ada album", "Album akan muncul otomatis dari metadata lagu lokal.")
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = 12.dp,
            bottom = bottomPadding.calculateBottomPadding() + 12.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(albums, key = { it.albumId }) { album ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedAlbumId = album.albumId },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                )
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    AlbumArt(
                        artUri = album.artUri,
                        contentDescription = album.name,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                        cornerRadius = 12.dp,
                        iconSize = 36.dp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = album.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${album.artist} • ${album.tracks.size} lagu",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ArtistsTab(
    artists: List<ArtistGroup>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    bottomPadding: PaddingValues,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onShuffleList: (List<Track>) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onShowTrackInfo: (Track) -> Unit
) {
    var selectedArtistName by remember { mutableStateOf<String?>(null) }
    val selectedArtist = artists.firstOrNull { it.name == selectedArtistName }

    if (selectedArtist != null) {
        BackHandler { selectedArtistName = null }
        GroupDetailScreen(
            title = selectedArtist.name,
            subtitle = "${selectedArtist.albumCount} album • ${selectedArtist.tracks.size} lagu",
            tracks = selectedArtist.tracks,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            favoriteIds = favoriteIds,
            bottomPadding = bottomPadding,
            onBack = { selectedArtistName = null },
            onShuffle = { onShuffleList(selectedArtist.tracks) },
            onPlayTrack = { onPlayTrack(it, selectedArtist.tracks) },
            onToggleFavorite = onToggleFavorite,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onShowTrackInfo = onShowTrackInfo
        )
        return
    }

    if (artists.isEmpty()) {
        EmptyLibraryMessage("Tidak ada artis", "Daftar artis akan muncul setelah lagu terbaca.")
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = bottomPadding
    ) {
        items(artists, key = { it.name }) { artist ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedArtistName = artist.name }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artist.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${artist.albumCount} album • ${artist.tracks.size} lagu",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun FoldersTab(
    folders: List<FolderGroup>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    bottomPadding: PaddingValues,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onShuffleList: (List<Track>) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onShowTrackInfo: (Track) -> Unit
) {
    var selectedFolderPath by remember { mutableStateOf<String?>(null) }
    val selectedFolder = folders.firstOrNull { it.path == selectedFolderPath }

    if (selectedFolder != null) {
        BackHandler { selectedFolderPath = null }
        GroupDetailScreen(
            title = selectedFolder.name,
            subtitle = "${selectedFolder.path} • ${selectedFolder.tracks.size} lagu",
            tracks = selectedFolder.tracks,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            favoriteIds = favoriteIds,
            bottomPadding = bottomPadding,
            onBack = { selectedFolderPath = null },
            onShuffle = { onShuffleList(selectedFolder.tracks) },
            onPlayTrack = { onPlayTrack(it, selectedFolder.tracks) },
            onToggleFavorite = onToggleFavorite,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onShowTrackInfo = onShowTrackInfo
        )
        return
    }

    if (folders.isEmpty()) {
        EmptyLibraryMessage("Tidak ada folder audio", "Folder musik lokal akan tampil di sini.")
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = bottomPadding
    ) {
        items(folders, key = { it.path }) { folder ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedFolderPath = folder.path }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${folder.tracks.size} lagu • ${folder.path}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private enum class SpecialPlaylistView { FAVORITES, RECENT }

@Composable
fun PlaylistsTab(
    playlists: List<UserPlaylist>,
    favoriteTracks: List<Track>,
    recentTracks: List<Track>,
    tracksResolver: (UserPlaylist) -> List<Track>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    bottomPadding: PaddingValues,
    onCreatePlaylistClick: () -> Unit,
    onRenamePlaylistClick: (UserPlaylist) -> Unit,
    onDeletePlaylist: (UserPlaylist) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onShuffleList: (List<Track>) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onShowTrackInfo: (Track) -> Unit,
    onRemoveTrackFromPlaylist: (String, Long) -> Unit
) {
    var specialView by remember { mutableStateOf<SpecialPlaylistView?>(null) }
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }
    val selectedPlaylist = playlists.firstOrNull { it.id == selectedPlaylistId }

    when {
        specialView == SpecialPlaylistView.FAVORITES -> {
            BackHandler { specialView = null }
            GroupDetailScreen(
                title = "Lagu Favorit",
                subtitle = "${favoriteTracks.size} lagu disukai",
                tracks = favoriteTracks,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                favoriteIds = favoriteIds,
                bottomPadding = bottomPadding,
                onBack = { specialView = null },
                onShuffle = { onShuffleList(favoriteTracks) },
                onPlayTrack = { onPlayTrack(it, favoriteTracks) },
                onToggleFavorite = onToggleFavorite,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onAddToPlaylist = onAddToPlaylist,
                onShowTrackInfo = onShowTrackInfo
            )
            return
        }

        specialView == SpecialPlaylistView.RECENT -> {
            BackHandler { specialView = null }
            GroupDetailScreen(
                title = "Baru Diputar",
                subtitle = "${recentTracks.size} lagu terakhir",
                tracks = recentTracks,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                favoriteIds = favoriteIds,
                bottomPadding = bottomPadding,
                onBack = { specialView = null },
                onShuffle = { onShuffleList(recentTracks) },
                onPlayTrack = { onPlayTrack(it, recentTracks) },
                onToggleFavorite = onToggleFavorite,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onAddToPlaylist = onAddToPlaylist,
                onShowTrackInfo = onShowTrackInfo
            )
            return
        }

        selectedPlaylist != null -> {
            BackHandler { selectedPlaylistId = null }
            val resolved = tracksResolver(selectedPlaylist)
            GroupDetailScreen(
                title = selectedPlaylist.name,
                subtitle = "${resolved.size} lagu",
                tracks = resolved,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                favoriteIds = favoriteIds,
                bottomPadding = bottomPadding,
                onBack = { selectedPlaylistId = null },
                onShuffle = { onShuffleList(resolved) },
                onPlayTrack = { onPlayTrack(it, resolved) },
                onToggleFavorite = onToggleFavorite,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onAddToPlaylist = onAddToPlaylist,
                onShowTrackInfo = onShowTrackInfo,
                onRemoveFromPlaylist = { track ->
                    onRemoveTrackFromPlaylist(selectedPlaylist.id, track.id)
                }
            )
            return
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = bottomPadding
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SmartPlaylistCard(
                    title = "Favorit",
                    count = "${favoriteTracks.size} lagu",
                    icon = Icons.Rounded.Favorite,
                    onClick = { specialView = SpecialPlaylistView.FAVORITES },
                    modifier = Modifier.weight(1f)
                )
                SmartPlaylistCard(
                    title = "Baru Diputar",
                    count = "${recentTracks.size} lagu",
                    icon = Icons.Rounded.History,
                    onClick = { specialView = SpecialPlaylistView.RECENT },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Playlist Saya",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Button(onClick = onCreatePlaylistClick) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buat")
                }
            }
        }

        if (playlists.isEmpty()) {
            item {
                Text(
                    text = "Belum ada playlist custom. Tap tombol Buat untuk bikin playlist baru.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        } else {
            items(playlists, key = { it.id }) { playlist ->
                var menuOpen by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedPlaylistId = playlist.id }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.QueueMusic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlist.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${playlist.trackIds.size} lagu",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi playlist")
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Ganti Nama") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onRenamePlaylistClick(playlist)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Hapus Playlist") },
                                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onDeletePlaylist(playlist)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartPlaylistCard(
    title: String,
    count: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = count,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GroupDetailScreen(
    title: String,
    subtitle: String,
    tracks: List<Track>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onShuffle: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onShowTrackInfo: (Track) -> Unit,
    onRemoveFromPlaylist: ((Track) -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali"
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (tracks.isNotEmpty()) {
                FilledIconButton(
                    onClick = { onPlayTrack(tracks.first()) },
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Putar semua"
                    )
                }
                FilledTonalButton(
                    onClick = onShuffle,
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Acak")
                }
            }
        }
        HorizontalDivider()

        if (tracks.isEmpty()) {
            EmptyLibraryMessage("Kosong", "Belum ada lagu di daftar ini.")
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = bottomPadding
            ) {
                items(tracks, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        isPlaying = isPlaying,
                        isFavorite = track.id in favoriteIds,
                        onClick = { onPlayTrack(track) },
                        onToggleFavorite = { onToggleFavorite(track.id) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onShowInfo = { onShowTrackInfo(track) },
                        onRemoveFromPlaylist = onRemoveFromPlaylist?.let { fn -> { fn(track) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryMessage(title: String, subtitle: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
