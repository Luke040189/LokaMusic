package com.lokamusic.player.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.lokamusic.player.model.Track
import com.lokamusic.player.model.TrackDetailedMetadata
import com.lokamusic.player.model.UserPlaylist

@Composable
fun CreateOrRenamePlaylistDialog(
    title: String,
    initialName: String = "",
    confirmLabel: String = "Simpan",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Nama Playlist") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text.trim()) },
                enabled = text.isNotBlank()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun AddToPlaylistDialog(
    track: Track,
    playlists: List<UserPlaylist>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (UserPlaylist) -> Unit,
    onCreateNewWithTrack: (String) -> Unit
) {
    var showCreateInput by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Tambah ke Playlist",
                maxLines = 1
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (showCreateInput) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Nama playlist baru") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCreateInput = true }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Buat Playlist Baru",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }

                    HorizontalDivider()

                    if (playlists.isEmpty()) {
                        Text(
                            text = "Belum ada playlist tersimpan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(playlists, key = { it.id }) { playlist ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectPlaylist(playlist) }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QueueMusic,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = playlist.name,
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                        Text(
                                            text = "${playlist.trackIds.size} lagu",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (showCreateInput) {
                TextButton(
                    onClick = { onCreateNewWithTrack(newName.trim()) },
                    enabled = newName.isNotBlank()
                ) {
                    Text("Buat & Tambah")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}

@Composable
fun TrackInfoDialog(
    track: Track,
    metadata: TrackDetailedMetadata?,
    isLoading: Boolean,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Info Detail Lagu",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (isLoading && metadata == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Membaca metadata audio...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (metadata != null) {
                    AudioQualityBadgeRow(
                        metadata = metadata,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                    HorizontalDivider(modifier = Modifier.padding(bottom = 6.dp))

                    InfoRow(label = "Judul", value = metadata.title)
                    InfoRow(label = "Artis", value = metadata.artist)
                    InfoRow(label = "Artis Album", value = metadata.albumArtist ?: "-")
                    InfoRow(label = "Album", value = metadata.album)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        InfoRow(
                            label = "Genre",
                            value = metadata.genre ?: "-",
                            modifier = Modifier.weight(1f)
                        )
                        InfoRow(
                            label = "Tahun",
                            value = metadata.year ?: "-",
                            modifier = Modifier.weight(0.6f)
                        )
                        InfoRow(
                            label = "No. Trek",
                            value = metadata.trackNumber ?: "-",
                            modifier = Modifier.weight(0.6f)
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        InfoRow(
                            label = "Codec",
                            value = metadata.codec,
                            modifier = Modifier.weight(1f)
                        )
                        InfoRow(
                            label = "Bitrate",
                            value = metadata.bitrateKbps?.let { "$it kbps" } ?: "-",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        InfoRow(
                            label = "Sample Rate",
                            value = metadata.formattedSampleRate() ?: "-",
                            modifier = Modifier.weight(1f)
                        )
                        InfoRow(
                            label = "Bit Depth",
                            value = metadata.bitDepth?.let { "${it}-bit" } ?: "-",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val channelLabel = when (metadata.channels) {
                            1 -> "Mono (1 ch)"
                            2 -> "Stereo (2 ch)"
                            null -> "-"
                            else -> "${metadata.channels} ch"
                        }
                        InfoRow(
                            label = "Channel",
                            value = channelLabel,
                            modifier = Modifier.weight(1f)
                        )
                        InfoRow(
                            label = "Lirik Tertanam",
                            value = if (metadata.hasEmbeddedLyrics) "Tersedia" else "Tidak ada",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        InfoRow(
                            label = "Durasi",
                            value = formatDuration(metadata.durationMs),
                            modifier = Modifier.weight(1f)
                        )
                        InfoRow(
                            label = "Ukuran File",
                            value = formatFileSize(metadata.sizeBytes),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    InfoRow(
                        label = "Lokasi File",
                        value = metadata.filePath ?: metadata.folderPath
                    )
                } else {
                    InfoRow(label = "Judul", value = track.title)
                    InfoRow(label = "Artis", value = track.artist)
                    InfoRow(label = "Album", value = track.album)
                    InfoRow(label = "Durasi", value = formatDuration(track.durationMs))
                    InfoRow(label = "Ukuran", value = formatFileSize(track.sizeBytes))
                    InfoRow(label = "Folder", value = track.filePath ?: track.folderPath)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(vertical = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
