package com.lokamusic.player.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.lokamusic.player.model.EqualizerState
import com.lokamusic.player.model.RepeatModeState
import com.lokamusic.player.model.SleepTimerState
import com.lokamusic.player.model.Track
import com.lokamusic.player.ui.components.AlbumArt
import com.lokamusic.player.ui.components.formatDuration
import com.lokamusic.player.ui.components.formatSecondsCountdown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    val context = LocalContext.current

    var showQueueSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showTimerSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }

    // ===== DYNAMIC COLOR DARI COVER - BARU BOS =====
    var extractedColor by remember { mutableStateOf(Color(0xFF2A1A4A)) }
    LaunchedEffect(track.albumArtUri, track.title) {
        withContext(Dispatchers.IO) {
            try {
                val loader = ImageLoader(context)
                val request = ImageRequest.Builder(context)
                    .data(track.albumArtUri ?: track.title)
                    .allowHardware(false)
                    .build()
                val result = loader.execute(request)
                if (result is SuccessResult) {
                    val bitmap = result.drawable.toBitmap()
                    val palette = Palette.from(bitmap).generate()
                    val dominant = palette.getDominantSwatch()
                        ?: palette.vibrantSwatch
                        ?: palette.mutedSwatch
                    dominant?.let {
                        extractedColor = Color(it.rgb)
                    }
                }
            } catch (e: Exception) { /* biarin ungu kalo gagal */ }
        }
    }
    val animatedArtColor by animateColorAsState(
        targetValue = extractedColor,
        animationSpec = tween(600),
        label = "artColor"
    )
    val isDarkArt = animatedArtColor.luminance() < 0.35f
    val accentColor = if (isDarkArt) animatedArtColor.copy(alpha = 1f).let {
        // Terangin dikit biar tombol keliatan di background gelap
        Color(
            red = (it.red * 0.7f + 0.3f).coerceIn(0f, 1f),
            green = (it.green * 0.7f + 0.3f).coerceIn(0f, 1f),
            blue = (it.blue * 0.7f + 0.3f).coerceIn(0f, 1f)
        )
    } else animatedArtColor
    val onArtColor = Color.White
    val onArtVariant = Color.White.copy(alpha = 0.70f)

    val artScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.92f,
        animationSpec = tween(durationMillis = 320),
        label = "album_art_scale"
    )

    var isSeeking by remember { mutableStateOf(false) }
    var sliderDragPos by remember { mutableFloatStateOf(0f) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val displayPosMs = if (isSeeking) (sliderDragPos * safeDuration).toLong() else positionMs.coerceIn(0L, safeDuration)
    val sliderValue = if (isSeeking) sliderDragPos else (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        animatedArtColor.copy(alpha = 0.95f),
                        animatedArtColor.copy(alpha = 0.55f),
                        Color(0xFF0A0A0A),
                        Color(0xFF0A0A0A)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Tutup", Modifier.size(30.dp), tint = onArtColor)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("SEDANG DIPUTAR", style = MaterialTheme.typography.labelSmall, color = onArtVariant)
                    if (sleepTimerState.isActive) {
                        val timerLabel = if (sleepTimerState.stopAfterCurrentTrack) "Berhenti akhir lagu" else "Timer ${formatSecondsCountdown(sleepTimerState.remainingSeconds)}"
                        Text(timerLabel, style = MaterialTheme.typography.labelSmall, color = onArtColor, fontWeight = FontWeight.SemiBold)
                    }
                }
                IconButton(onClick = { showQueueSheet = true }) {
                    Icon(Icons.Rounded.QueueMusic, "Antrean", tint = onArtColor)
                }
            }

            Spacer(modifier = Modifier.weight(0.6f))

            AlbumArt(
                artUri = track.albumArtUri,
                contentDescription = track.title,
                modifier = Modifier.fillMaxWidth(0.84f).aspectRatio(1f)
                    .graphicsLayer { scaleX = artScale; scaleY = artScale }
                    .shadow(28.dp, RoundedCornerShape(24.dp), ambientColor = animatedArtColor, spotColor = animatedArtColor),
                cornerRadius = 24.dp,
                iconSize = 72.dp
            )

            Spacer(modifier = Modifier.weight(0.7f))

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = onArtColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text("${track.artist} • ${track.album}", style = MaterialTheme.typography.bodyMedium, color = onArtVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onToggleFavorite() }) {
                    Icon(if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorit", tint = if (isFavorite) accentColor else onArtVariant)
                }
                IconButton(onClick = onAddToPlaylist) { Icon(Icons.Rounded.PlaylistAdd, "Tambah ke Playlist", tint = onArtColor) }
                IconButton(onClick = onShowTrackInfo) { Icon(Icons.Rounded.Info, "Info Lagu", tint = onArtColor) }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Slider(
                value = sliderValue,
                onValueChange = { isSeeking = true; sliderDragPos = it },
                onValueChangeFinished = { isSeeking = false; onSeekTo((sliderDragPos * safeDuration).toLong()) },
                modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.30f)
                )
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(displayPosMs), style = MaterialTheme.typography.labelMedium, color = onArtVariant)
                Text(formatDuration(durationMs), style = MaterialTheme.typography.labelMedium, color = onArtVariant)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onToggleShuffle() }) {
                    Icon(Icons.Rounded.Shuffle, "Acak", tint = if (shuffleEnabled) Color.White else onArtVariant)
                }
                IconButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onPrevious() }, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Sebelumnya", Modifier.size(34.dp), tint = onArtColor)
                }
                FilledIconButton(
                    onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onTogglePlayPause() },
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Color.Black)
                ) {
                    Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (isPlaying) "Jeda" else "Putar", Modifier.size(38.dp))
                }
                IconButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onNext() }, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Berikutnya", Modifier.size(34.dp), tint = onArtColor)
                }
                IconButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onCycleRepeat() }) {
                    val icon = if (repeatMode == RepeatModeState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                    val tint = if (repeatMode == RepeatModeState.OFF) onArtVariant else Color.White
                    Icon(icon, "Ulangi", tint = tint)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = { showEqualizerSheet = true }) {
                    Icon(Icons.Rounded.Equalizer, null, Modifier.size(18.dp), tint = onArtColor)
                    Spacer(modifier = Modifier.width(6.dp)); Text("Equalizer", color = onArtColor)
                }
                val isCustomSpeed = playbackSpeed != 1.0f
                TextButton(onClick = { showSpeedSheet = true }) {
                    Icon(Icons.Rounded.Speed, null, Modifier.size(18.dp), tint = onArtColor)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(formatPlaybackSpeed(playbackSpeed), color = onArtColor, fontWeight = if (isCustomSpeed) FontWeight.Bold else FontWeight.Medium)
                }
                TextButton(onClick = { showTimerSheet = true }) {
                    Icon(Icons.Rounded.Timer, null, Modifier.size(18.dp), tint = onArtColor)
                    Spacer(modifier = Modifier.width(6.dp)); Text(if (sleepTimerState.isActive) "Timer Aktif" else "Sleep Timer", color = onArtColor)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(onDismissRequest = { showQueueSheet = false }) {
            QueueSheetContent(queue = queue, currentIndex = currentQueueIndex, isPlaying = isPlaying,
                onSelectIndex = { onJumpToQueueIndex(it); showQueueSheet = false },
                onRemoveIndex = onRemoveFromQueue, onClearUpcoming = onClearUpcomingQueue)
        }
    }
    if (showEqualizerSheet) {
        ModalBottomSheet(onDismissRequest = { showEqualizerSheet = false }) {
            EqualizerSheetContent(state = equalizerState, onToggle = onEqualizerToggle, onBandChange = onEqualizerBandChange, onPresetSelect = onEqualizerPresetSelect, onBassBoostChange = onBassBoostChange)
        }
    }
    if (showSpeedSheet) {
        ModalBottomSheet(onDismissRequest = { showSpeedSheet = false }) {
            PlaybackSpeedSheetContent(speed = playbackSpeed, onSpeedChange = onPlaybackSpeedChange)
        }
    }
    if (showTimerSheet) {
        ModalBottomSheet(onDismissRequest = { showTimerSheet = false }) {
            SleepTimerSheetContent(state = sleepTimerState,
                onSelectMinutes = { onStartSleepTimer(it); showTimerSheet = false },
                onStopAfterCurrent = { onStopAfterCurrentTrack(); showTimerSheet = false },
                onCancel = { onCancelSleepTimer(); showTimerSheet = false }
            )
        }
    }
}
