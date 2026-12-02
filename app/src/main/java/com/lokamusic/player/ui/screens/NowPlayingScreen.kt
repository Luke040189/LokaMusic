package com.lokamusic.player.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lokamusic.player.model.EqualizerState
import com.lokamusic.player.model.RepeatModeState
import com.lokamusic.player.model.SleepTimerState
import com.lokamusic.player.model.Track
import com.lokamusic.player.ui.components.AlbumArt
import com.lokamusic.player.ui.components.EqualizerBars
import com.lokamusic.player.ui.components.formatDuration
import com.lokamusic.player.ui.components.formatSecondsCountdown

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    track: Track,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: RepeatModeState,
    playbackSpeed: Float,
    isFavorite: Boolean,
    queue: List<Track>,
    currentQueueIndex: Int,
    equalizerState: EqualizerState,
    sleepTimerState: SleepTimerState,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShowTrackInfo: () -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onClearUpcomingQueue: () -> Unit,
    onEqualizerToggle: (Boolean) -> Unit,
    onEqualizerBandChange: (Short, Short) -> Unit,
    onEqualizerPresetSelect: (Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onStopAfterCurrentTrack: () -> Unit,
    onCancelSleepTimer: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val haptics = LocalHapticFeedback.current

    var showQueueSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showTimerSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
	var showLyricsSheet by remember { mutableStateOf(false) }

    val artScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.92f,
        animationSpec = tween(durationMillis = 320),
        label = "album_art_scale"
    )

    var isSeeking by remember { mutableStateOf(false) }
    var sliderDragPos by remember { mutableFloatStateOf(0f) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val displayPosMs = if (isSeeking) {
        (sliderDragPos * safeDuration).toLong()
    } else {
        positionMs.coerceIn(0L, safeDuration)
    }
    val sliderValue = if (isSeeking) {
        sliderDragPos
    } else {
        (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Tutup",
                        modifier = Modifier.size(30.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "SEDANG DIPUTAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (sleepTimerState.isActive) {
                        val timerLabel = if (sleepTimerState.stopAfterCurrentTrack) {
                            "Berhenti akhir lagu"
                        } else {
                            "Timer ${formatSecondsCountdown(sleepTimerState.remainingSeconds)}"
                        }
                        Text(
                            text = timerLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                IconButton(onClick = { showQueueSheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.QueueMusic,
                        contentDescription = "Antrean",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.6f))

            // Album Art
            AlbumArt(
                artUri = track.albumArtUri,
                contentDescription = track.title,
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .aspectRatio(1f)
                    .graphicsLayer {
                        scaleX = artScale
                        scaleY = artScale
                    }
                    .shadow(18.dp, RoundedCornerShape(24.dp)),
                cornerRadius = 24.dp,
                iconSize = 72.dp
            )

            Spacer(modifier = Modifier.weight(0.7f))

            // Track Info + Favorite + Playlist + Details
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
						color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${track.artist} • ${track.album}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleFavorite()
                    }
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorit",
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onAddToPlaylist) {
                    Icon(
                        imageVector = Icons.Rounded.PlaylistAdd,
                        contentDescription = "Tambah ke Playlist",
						tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(onClick = onShowTrackInfo) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Info Lagu",
						tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // SeekBar
            Slider(
                value = sliderValue,
                onValueChange = {
                    isSeeking = true
                    sliderDragPos = it
                },
                onValueChangeFinished = {
                    isSeeking = false
                    onSeekTo((sliderDragPos * safeDuration).toLong())
                },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration(displayPosMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatDuration(durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Main Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleShuffle()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Acak",
                        tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPrevious()
                    },
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Sebelumnya",
                        modifier = Modifier.size(34.dp),
						tint = MaterialTheme.colorScheme.onSurface,
                    )
                }

                FilledIconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onTogglePlayPause()
                    },
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Jeda" else "Putar",
                        modifier = Modifier.size(38.dp)
                    )
                }

                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onNext()
                    },
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Berikutnya",
                        modifier = Modifier.size(34.dp),
						tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onCycleRepeat()
                    }
                ) {
                    val icon = if (repeatMode == RepeatModeState.ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    }
                    val tint = if (repeatMode == RepeatModeState.OFF) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = "Ulangi",
                        tint = tint
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Utility Bar: Equalizer, Speed & Sleep Timer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TextButton(onClick = { showEqualizerSheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Equalizer")
                }

                val isCustomSpeed = playbackSpeed != 1.0f
                TextButton(onClick = { showSpeedSheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = formatPlaybackSpeed(playbackSpeed),
                        fontWeight = if (isCustomSpeed) FontWeight.Bold else FontWeight.Medium
                    )
                }

                TextButton(onClick = { showTimerSheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (sleepTimerState.isActive) "Timer Aktif" else "Sleep Timer")
                }
				TextButton(onClick = { showLyricsSheet = true }) {
    Icon(
        imageVector = Icons.Rounded.Mic,
        contentDescription = null,
        modifier = Modifier.size(18.dp)
    )
    Spacer(modifier = Modifier.width(6.dp))
    Text("Lirik")
				}
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(onDismissRequest = { showQueueSheet = false }) {
            QueueSheetContent(
                queue = queue,
                currentIndex = currentQueueIndex,
                isPlaying = isPlaying,
                onSelectIndex = {
                    onJumpToQueueIndex(it)
                    showQueueSheet = false
                },
                onRemoveIndex = onRemoveFromQueue,
                onClearUpcoming = onClearUpcomingQueue
            )
        }
    }

    if (showEqualizerSheet) {
        ModalBottomSheet(onDismissRequest = { showEqualizerSheet = false }) {
            EqualizerSheetContent(
                state = equalizerState,
                onToggle = onEqualizerToggle,
                onBandChange = onEqualizerBandChange,
                onPresetSelect = onEqualizerPresetSelect,
                onBassBoostChange = onBassBoostChange
            )
        }
    }

    if (showSpeedSheet) {
        ModalBottomSheet(onDismissRequest = { showSpeedSheet = false }) {
            PlaybackSpeedSheetContent(
                speed = playbackSpeed,
                onSpeedChange = onPlaybackSpeedChange
            )
        }
    }

    if (showTimerSheet) {
        ModalBottomSheet(onDismissRequest = { showTimerSheet = false }) {
            SleepTimerSheetContent(
                state = sleepTimerState,
                onSelectMinutes = {
                    onStartSleepTimer(it)
                    showTimerSheet = false
                },
                onStopAfterCurrent = {
                    onStopAfterCurrentTrack()
                    showTimerSheet = false
                },
                onCancel = {
                    onCancelSleepTimer()
                    showTimerSheet = false
                }
            )
        }
    }
    if (showLyricsSheet) {
        ModalBottomSheet(onDismissRequest = { showLyricsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Lirik belum tersedia untuk lagu ini.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
	}

@Composable
private fun QueueSheetContent(
    queue: List<Track>,
    currentIndex: Int,
    isPlaying: Boolean,
    onSelectIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onClearUpcoming: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Antrean Putar (${queue.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (queue.size > 1) {
                TextButton(onClick = onClearUpcoming) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bersihkan")
                }
            }
        }
        HorizontalDivider()
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            itemsIndexed(queue) { index, item ->
                val isCurrent = index == currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectIndex(index) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AlbumArt(
                        artUri = item.albumArtUri,
                        contentDescription = item.title,
                        modifier = Modifier.size(42.dp),
                        cornerRadius = 8.dp,
                        iconSize = 18.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isCurrent) {
                        EqualizerBars(
                            isPlaying = isPlaying,
                            barWidth = 3.dp,
                            maxBarHeight = 16.dp,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                    } else if (queue.size > 1) {
                        IconButton(onClick = { onRemoveIndex(index) }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hapus dari antrean",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaybackSpeedSheetContent(
    speed: Float,
    onSpeedChange: (Float) -> Unit
) {
    val presets = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Kecepatan Putar",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (speed != 1.0f) {
                TextButton(onClick = { onSpeedChange(1.0f) }) {
                    Text("Reset (1.0x)")
                }
            } else {
                Text(
                    text = formatPlaybackSpeed(speed),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { preset ->
                val selected = kotlin.math.abs(speed - preset) < 0.02f
                FilterChip(
                    selected = selected,
                    onClick = { onSpeedChange(preset) },
                    label = { Text(formatPlaybackSpeed(preset)) }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Atur Halus",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatPlaybackSpeed(speed),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Slider(
            value = speed.coerceIn(0.5f, 2.0f),
            onValueChange = { raw ->
                val stepped = kotlin.math.round(raw * 20f) / 20f
                onSpeedChange(stepped)
            },
            valueRange = 0.5f..2.0f
        )
    }
}

private fun formatPlaybackSpeed(speed: Float): String {
    val formatted = String.format(java.util.Locale.US, "%.2f", speed)
        .trimEnd('0')
        .trimEnd('.')
    return if ('.' in formatted) "${formatted}x" else "${formatted}.0x"
}

@Composable
fun EqualizerSheetContent(
    state: EqualizerState,
    onToggle: (Boolean) -> Unit,
    onBandChange: (Short, Short) -> Unit,
    onPresetSelect: (Int) -> Unit,
    onBassBoostChange: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Equalizer & Bass Boost",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Switch(
                checked = state.isEnabled,
                onCheckedChange = onToggle,
                enabled = state.isAvailable
            )
        }

        if (!state.isAvailable) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Putar lagu terlebih dahulu atau perangkat belum mendukung audio effect sesi ini.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return
        }

        if (state.presets.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.presets.forEachIndexed { idx, presetName ->
                    FilterChip(
                        selected = state.currentPreset == idx,
                        onClick = { onPresetSelect(idx) },
                        enabled = state.isEnabled,
                        label = { Text(presetName) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val minLevel = state.minBandLevelMb.toFloat()
        val maxLevel = state.maxBandLevelMb.toFloat().coerceAtLeast(minLevel + 1f)

        state.bands.forEach { band ->
            val freqLabel = if (band.centerFreqHz >= 1000) {
                "${band.centerFreqHz / 1000} kHz"
            } else {
                "${band.centerFreqHz} Hz"
            }
            val dbValue = band.levelMb / 100f
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = freqLabel,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.width(62.dp)
                )
                Slider(
                    value = band.levelMb.toFloat(),
                    onValueChange = { onBandChange(band.index, it.toInt().toShort()) },
                    valueRange = minLevel..maxLevel,
                    enabled = state.isEnabled,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${if (dbValue >= 0) "+" else ""}${dbValue.toInt()} dB",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.width(46.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Bass Boost (${state.bassBoostStrength / 10}%)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium
        )
        Slider(
            value = state.bassBoostStrength.toFloat(),
            onValueChange = { onBassBoostChange(it.toInt()) },
            valueRange = 0f..1000f,
            enabled = state.isEnabled
        )
    }
}

@Composable
fun SleepTimerSheetContent(
    state: SleepTimerState,
    onSelectMinutes: (Int) -> Unit,
    onStopAfterCurrent: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Text(
            text = "Sleep Timer",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (state.isActive) {
                if (state.stopAfterCurrentTrack) {
                    "Musik akan berhenti setelah lagu ini selesai."
                } else {
                    "Sisa waktu: ${formatSecondsCountdown(state.remainingSeconds)}"
                }
            } else {
                "Atur waktu berhenti otomatis"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))

        val options = listOf(10, 15, 30, 45, 60)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { mins ->
                FilledTonalButton(onClick = { onSelectMinutes(mins) }) {
                    Text("$mins menit")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onStopAfterCurrent),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Text(
                text = "Berhenti setelah lagu ini selesai",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(14.dp)
            )
        }

        if (state.isActive) {
            Spacer(modifier = Modifier.height(10.dp))
            TextButton(
                onClick = onCancel,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Matikan Timer")
            }
        }
    }
}
if (showLyricsSheet) {
    ModalBottomSheet(onDismissRequest = { showLyricsSheet = false }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Lirik - ${track.title}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Lirik belum tersedia untuk lagu ini.\n\nNanti di sini kita tampilin lirik yang udah ke-sync sama lagu.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
