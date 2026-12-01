package com.lokamusic.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lokamusic.player.model.AlbumGroup
import com.lokamusic.player.model.Track
import com.lokamusic.player.ui.components.AlbumArt
import com.lokamusic.player.ui.components.AlbumCard
import com.lokamusic.player.ui.components.CompactTrackCard
import com.lokamusic.player.ui.components.EqualizerBars
import com.lokamusic.player.ui.components.TrackRow

/**
 * Home / Dashboard screen shown first when the user opens the app.
 * Surfaces: hero (current/last track), recently played, recently added, and albums strip.
 */
@Composable
fun HomeScreen(
    currentTrack: Track?,
    isPlaying: Boolean,
    recentTracks: List<Track>,
    allTracks: List<Track>,
    albums: List<AlbumGroup>,
    currentTrackId: Long?,
    favoriteIds: Set<Long>,
    bottomPadding: PaddingValues,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onTogglePlayPause: () -> Unit,
    onShuffleAll: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onShowTrackInfo: (Track) -> Unit,
    onOpenNowPlaying: () -> Unit
) {
    val newlyAdded = remember(allTracks) {
        allTracks.sortedByDescending { it.dateAddedSec }.take(15)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = bottomPadding
    ) {
        // ——— Hero section ———
        item {
            HeroSection(
                currentTrack = currentTrack,
                isPlaying = isPlaying,
                allTracks = allTracks,
                onPlayAll = { if (allTracks.isNotEmpty()) onPlayTrack(allTracks.first(), allTracks) },
                onTogglePlayPause = onTogglePlayPause,
                onShuffleAll = onShuffleAll,
                onOpenNowPlaying = onOpenNowPlaying
            )
        }

        // ——— Recently played ———
        if (recentTracks.isNotEmpty()) {
            item {
                SectionHeader(
                    icon = Icons.Rounded.History,
                    title = "Baru Diputar"
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(recentTracks.take(10), key = { "recent-${it.id}" }) { track ->
                        CompactTrackCard(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            onClick = { onPlayTrack(track, recentTracks) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onShowInfo = { onShowTrackInfo(track) },
                            modifier = Modifier.width(220.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        // ——— Recent albums ———
        if (albums.isNotEmpty()) {
            item {
                SectionHeader(
                    icon = Icons.Rounded.Album,
                    title = "Album"
                )
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    albums.take(8).forEach { album ->
                        AlbumCard(
                            album = album,
                            onClick = { onPlayTrack(album.tracks.first(), album.tracks) },
                            modifier = Modifier.width(150.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        // ——— Newly added ———
        if (newlyAdded.isNotEmpty()) {
            item {
                SectionHeader(
                    icon = Icons.Rounded.MusicNote,
                    title = "Baru Ditambahkan"
                )
            }
            items(newlyAdded, key = { "new-${it.id}" }) { track ->
                TrackRow(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    isPlaying = isPlaying,
                    isFavorite = track.id in favoriteIds,
                    onClick = { onPlayTrack(track, newlyAdded) },
                    onToggleFavorite = { onToggleFavorite(track.id) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                    onShowInfo = { onShowTrackInfo(track) }
                )
            }
        }
    }
}

@Composable
private fun HeroSection(
    currentTrack: Track?,
    isPlaying: Boolean,
    allTracks: List<Track>,
    onPlayAll: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onShuffleAll: () -> Unit,
    onOpenNowPlaying: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .let { base ->
                if (currentTrack != null) base.clickable(onClick = onOpenNowPlaying) else base
            }
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        if (currentTrack != null) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArt(
                    artUri = currentTrack.albumArtUri,
                    contentDescription = currentTrack.title,
                    modifier = Modifier
                        .size(112.dp)
                        .shadow(12.dp, RoundedCornerShape(18.dp)),
                    cornerRadius = 18.dp,
                    iconSize = 44.dp
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isPlaying) {
                            EqualizerBars(
                                isPlaying = true,
                                barWidth = 2.5.dp,
                                maxBarHeight = 12.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = if (isPlaying) "Sedang Diputar" else "Terakhir Diputar",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = currentTrack.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = currentTrack.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledIconButton(
                            onClick = onTogglePlayPause,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Jeda" else "Putar"
                            )
                        }
                        FilledTonalButton(onClick = onShuffleAll) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Acak Semua")
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${allTracks.size} lagu tersedia",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(onClick = onPlayAll, enabled = allTracks.isNotEmpty()) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Putar Semua")
                    }
                    FilledTonalButton(onClick = onShuffleAll, enabled = allTracks.isNotEmpty()) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Acak")
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}


