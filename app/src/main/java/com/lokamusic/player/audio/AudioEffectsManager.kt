package com.lokamusic.player.audio

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import com.lokamusic.player.data.PlaylistStorage
import com.lokamusic.player.model.EqualizerBand
import com.lokamusic.player.model.EqualizerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AudioEffectsManager {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var attachedSessionId: Int = 0
    private var storage: PlaylistStorage? = null
    private var savedPrefs: PlaylistStorage.SavedAudioEffects = PlaylistStorage.SavedAudioEffects()

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (storage != null) return
        val store = PlaylistStorage(context.applicationContext)
        storage = store
        savedPrefs = store.loadAudioEffects()
        _state.value = _state.value.copy(
            isEnabled = savedPrefs.isEnabled,
            currentPreset = savedPrefs.currentPreset,
            bassBoostStrength = savedPrefs.bassBoostStrength
        )
    }

    @Synchronized
    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId == 0 || audioSessionId == attachedSessionId) return
        releaseInternal()
        attachedSessionId = audioSessionId

        try {
            val eq = Equalizer(0, audioSessionId).apply {
                if (savedPrefs.currentPreset in 0 until numberOfPresets) {
                    usePreset(savedPrefs.currentPreset.toShort())
                } else if (savedPrefs.bandLevelsMb.isNotEmpty()) {
                    val range = bandLevelRange
                    val count = minOf(numberOfBands.toInt(), savedPrefs.bandLevelsMb.size)
                    for (i in 0 until count) {
                        setBandLevel(
                            i.toShort(),
                            savedPrefs.bandLevelsMb[i].coerceIn(range[0], range[1])
                        )
                    }
                }
                enabled = savedPrefs.isEnabled
            }
            equalizer = eq

            val bb = try {
                BassBoost(0, audioSessionId).apply {
                    enabled = savedPrefs.isEnabled && savedPrefs.bassBoostStrength > 0
                    if (strengthSupported) {
                        setStrength(savedPrefs.bassBoostStrength.coerceIn(0, 1000).toShort())
                    }
                }
            } catch (_: Throwable) {
                null
            }
            bassBoost = bb

            refreshState()
        } catch (_: Throwable) {
            releaseInternal()
            _state.value = EqualizerState(isAvailable = false)
        }
    }

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        try {
            equalizer?.enabled = enabled
            bassBoost?.enabled = enabled && _state.value.bassBoostStrength > 0
            _state.value = _state.value.copy(isEnabled = enabled)
            persistCurrentState()
        } catch (_: Throwable) {
        }
    }

    @Synchronized
    fun setBandLevel(bandIndex: Short, levelMb: Short) {
        val eq = equalizer ?: return
        try {
            val range = eq.bandLevelRange
            val clamped = levelMb.coerceIn(range[0], range[1])
            eq.setBandLevel(bandIndex, clamped)
            refreshState(customPreset = true)
            persistCurrentState()
        } catch (_: Throwable) {
        }
    }

    @Synchronized
    fun usePreset(presetIndex: Int) {
        val eq = equalizer ?: return
        try {
            if (presetIndex in 0 until eq.numberOfPresets) {
                eq.usePreset(presetIndex.toShort())
                refreshState(presetOverride = presetIndex)
                persistCurrentState()
            }
        } catch (_: Throwable) {
        }
    }

    @Synchronized
    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        try {
            bassBoost?.let { bb ->
                if (bb.strengthSupported) {
                    bb.enabled = _state.value.isEnabled && clamped > 0
                    bb.setStrength(clamped.toShort())
                }
            }
            _state.value = _state.value.copy(bassBoostStrength = clamped)
            persistCurrentState()
        } catch (_: Throwable) {
        }
    }

    @Synchronized
    fun release() {
        releaseInternal()
        attachedSessionId = 0
    }

    private fun releaseInternal() {
        try {
            equalizer?.release()
        } catch (_: Throwable) {
        }
        try {
            bassBoost?.release()
        } catch (_: Throwable) {
        }
        equalizer = null
        bassBoost = null
    }

    private fun persistCurrentState() {
        val current = _state.value
        val updated = PlaylistStorage.SavedAudioEffects(
            isEnabled = current.isEnabled,
            currentPreset = current.currentPreset,
            bandLevelsMb = current.bands.map { it.levelMb },
            bassBoostStrength = current.bassBoostStrength
        )
        savedPrefs = updated
        storage?.saveAudioEffects(updated)
    }

    private fun refreshState(customPreset: Boolean = false, presetOverride: Int? = null) {
        val eq = equalizer ?: return
        try {
            val range = eq.bandLevelRange
            val bandCount = eq.numberOfBands.toInt()
            val bands = buildList {
                for (i in 0 until bandCount) {
                    val idx = i.toShort()
                    add(
                        EqualizerBand(
                            index = idx,
                            centerFreqHz = eq.getCenterFreq(idx) / 1000,
                            levelMb = eq.getBandLevel(idx)
                        )
                    )
                }
            }
            val presets = buildList {
                for (i in 0 until eq.numberOfPresets.toInt()) {
                    add(eq.getPresetName(i.toShort()))
                }
            }
            val activePreset = when {
                customPreset -> -1
                presetOverride != null -> presetOverride
                else -> _state.value.currentPreset
            }
            _state.value = EqualizerState(
                isAvailable = true,
                isEnabled = eq.enabled,
                minBandLevelMb = range[0],
                maxBandLevelMb = range[1],
                bands = bands,
                presets = presets,
                currentPreset = activePreset,
                bassBoostStrength = _state.value.bassBoostStrength
            )
        } catch (_: Throwable) {
        }
    }
}
