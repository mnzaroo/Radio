package com.mnzaroo.globalradio.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Counts down and then calls [onExpire] (which pauses playback). */
class SleepTimer(
    private val scope: CoroutineScope,
    private val onExpire: () -> Unit,
) {
    private val _remainingMs = MutableStateFlow<Long?>(null)
    val remainingMs: StateFlow<Long?> = _remainingMs.asStateFlow()

    private var job: Job? = null

    fun start(minutes: Int) {
        cancel()
        job = scope.launch {
            var left = minutes * 60_000L
            while (left > 0) {
                _remainingMs.value = left
                delay(1_000)
                left -= 1_000
            }
            _remainingMs.value = null
            onExpire()
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _remainingMs.value = null
    }
}
