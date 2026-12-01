package com.lokamusic.player.audio

import com.lokamusic.player.model.SleepTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object SleepTimerManager {

    private val timerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private var onExpireCallback: (() -> Unit)? = null

    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    fun bindExpireAction(action: () -> Unit) {
        onExpireCallback = action
    }

    fun startMinutes(minutes: Int) {
        timerJob?.cancel()
        val totalSeconds = minutes.coerceAtLeast(1) * 60L
        _state.value = SleepTimerState(
            isActive = true,
            remainingSeconds = totalSeconds,
            stopAfterCurrentTrack = false
        )
        timerJob = timerScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1000L)
                remaining -= 1
                _state.value = _state.value.copy(remainingSeconds = remaining)
            }
            _state.value = SleepTimerState()
            onExpireCallback?.invoke()
        }
    }

    fun setStopAfterCurrentTrack() {
        timerJob?.cancel()
        _state.value = SleepTimerState(
            isActive = true,
            remainingSeconds = 0L,
            stopAfterCurrentTrack = true
        )
    }

    fun onTrackTransitioned() {
        if (_state.value.stopAfterCurrentTrack) {
            _state.value = SleepTimerState()
            onExpireCallback?.invoke()
        }
    }

    fun cancel() {
        timerJob?.cancel()
        timerJob = null
        _state.value = SleepTimerState()
    }
}
