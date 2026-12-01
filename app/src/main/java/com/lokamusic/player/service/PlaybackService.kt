package com.lokamusic.player.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.lokamusic.player.MainActivity
import com.lokamusic.player.audio.AudioEffectsManager
import com.lokamusic.player.audio.AudioEngineController
import com.lokamusic.player.audio.SleepTimerManager
import com.lokamusic.player.data.AppSettingsManager
import com.lokamusic.player.model.AppSettings
import com.lokamusic.player.model.AudioOutputMode

class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private var audioManager: AudioManager? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            AudioEngineController.refreshDeviceInfo(this@PlaybackService, AppSettingsManager.settings.value)
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            AudioEngineController.refreshDeviceInfo(this@PlaybackService, AppSettingsManager.settings.value)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            AudioEffectsManager.attachToSession(audioSessionId)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                SleepTimerManager.onTrackTransitioned()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                SleepTimerManager.onTrackTransitioned()
            }
        }
    }

    @OptIn(UnstableApi::class)
    private val analyticsListener = object : AnalyticsListener {
        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long
        ) {
            AudioEngineController.updateActiveDecoder(decoderName)
        }

        override fun onAudioTrackInitialized(
            eventTime: AnalyticsListener.EventTime,
            audioTrackConfig: AudioSink.AudioTrackConfig
        ) {
            AudioEngineController.updateAudioTrackState(
                sampleRateHz = audioTrackConfig.sampleRate,
                encoding = audioTrackConfig.encoding,
                channelConfig = audioTrackConfig.channelConfig,
                offload = audioTrackConfig.offload
            )
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        AppSettingsManager.init(this)
        AudioEffectsManager.init(this)

        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioManager?.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)
        AudioEngineController.refreshDeviceInfo(this, AppSettingsManager.settings.value)

        val exoPlayer = buildExoPlayer(AppSettingsManager.settings.value)
        player = exoPlayer

        SleepTimerManager.bindExpireAction {
            player?.pause()
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionActivity)
            .build()

        AudioEngineController.registerServiceListener { rebuildEngine ->
            mainHandler.post {
                applySettingsChange(rebuildEngine)
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun buildExoPlayer(settings: AppSettings): ExoPlayer {
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val extensionMode = if (settings.preferFfmpegDecoder) {
            DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
        } else {
            DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
        }

        // Preserve >16-bit precision for HI_RES_AUTO and FLOAT_32 via float output pipeline,
        // while PCM_16 forces standard 16-bit PCM for legacy compatibility.
        val enableFloatOutput = settings.audioOutputMode != AudioOutputMode.PCM_16

        val renderersFactory = DefaultRenderersFactory(this)
            .setExtensionRendererMode(extensionMode)
            .setEnableDecoderFallback(true)
            .setEnableAudioFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(true)

        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)

        val exoPlayer = ExoPlayer.Builder(
            this,
            renderersFactory,
            DefaultMediaSourceFactory(this, extractorsFactory)
        )
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setSkipSilenceEnabled(settings.skipSilenceEnabled)
            .build()

        applyTrackSelectionOffload(exoPlayer, settings.audioOffloadEnabled)

        exoPlayer.addListener(playerListener)
        exoPlayer.addAnalyticsListener(analyticsListener)

        if (exoPlayer.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            AudioEffectsManager.attachToSession(exoPlayer.audioSessionId)
        }
        return exoPlayer
    }

    @OptIn(UnstableApi::class)
    private fun applyTrackSelectionOffload(exoPlayer: ExoPlayer, offloadEnabled: Boolean) {
        val offloadMode = if (offloadEnabled) {
            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
        } else {
            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
        }
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setAudioOffloadPreferences(
                TrackSelectionParameters.AudioOffloadPreferences.Builder()
                    .setAudioOffloadMode(offloadMode)
                    .build()
            )
            .build()
    }

    @OptIn(UnstableApi::class)
    private fun applySettingsChange(rebuildEngine: Boolean) {
        val settings = AppSettingsManager.settings.value
        AudioEngineController.refreshDeviceInfo(this, settings)

        val currentPlayer = player ?: return
        if (!rebuildEngine) {
            currentPlayer.skipSilenceEnabled = settings.skipSilenceEnabled
            applyTrackSelectionOffload(currentPlayer, settings.audioOffloadEnabled)
            return
        }

        // Preserve queue, track position, and playback state when rebuilding renderer pipeline
        val items = buildList {
            for (i in 0 until currentPlayer.mediaItemCount) {
                add(currentPlayer.getMediaItemAt(i))
            }
        }
        val currentIndex = currentPlayer.currentMediaItemIndex
        val currentPos = currentPlayer.currentPosition.coerceAtLeast(0L)
        val wasPlaying = currentPlayer.playWhenReady
        val repeatMode = currentPlayer.repeatMode
        val shuffleEnabled = currentPlayer.shuffleModeEnabled
        val playbackParams = currentPlayer.playbackParameters

        currentPlayer.removeListener(playerListener)
        currentPlayer.removeAnalyticsListener(analyticsListener)
        currentPlayer.release()
        AudioEngineController.resetPlaybackStreamState()

        val nextPlayer = buildExoPlayer(settings)
        nextPlayer.repeatMode = repeatMode
        nextPlayer.shuffleModeEnabled = shuffleEnabled
        nextPlayer.playbackParameters = playbackParams
        if (items.isNotEmpty() && currentIndex in items.indices) {
            nextPlayer.setMediaItems(items, currentIndex, currentPos)
            nextPlayer.prepare()
            nextPlayer.playWhenReady = wasPlaying
        }

        player = nextPlayer
        mediaSession?.player = nextPlayer
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = mediaSession?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        AudioEngineController.unregisterServiceListener()
        audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback)
        SleepTimerManager.cancel()
        AudioEffectsManager.release()
        mediaSession?.run {
            player.removeListener(playerListener)
            player.release()
            release()
        }
        mediaSession = null
        player = null
        super.onDestroy()
    }
}

