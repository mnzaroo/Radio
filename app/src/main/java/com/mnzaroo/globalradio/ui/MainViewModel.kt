package com.mnzaroo.globalradio.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mnzaroo.globalradio.GlobalRadioApp
import com.mnzaroo.globalradio.data.ApiCountry
import com.mnzaroo.globalradio.data.ApiTag
import com.mnzaroo.globalradio.data.Station
import com.mnzaroo.globalradio.playback.AudioEffects
import com.mnzaroo.globalradio.playback.Recording
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as GlobalRadioApp).container
    private val repo = container.repo

    private fun <T> kotlinx.coroutines.flow.Flow<T>.hot(initial: T) =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    // --- Playback & library state -------------------------------------------------------------
    val player = container.player.state
    val sleepRemainingMs = container.sleep.remainingMs
    val recorder = container.recorder.state
    val recordings = container.recorder.recordings
    val effects = AudioEffects.settings

    val favorites = repo.favorites.hot(emptyList())
    val customStations = repo.custom.hot(emptyList())
    val recents = repo.recents.hot(emptyList())
    val favoriteIds = repo.favoriteIds.map { it.toSet() }.hot(emptySet())

    // --- Discover state -----------------------------------------------------------------------
    var query by mutableStateOf("")
        private set
    var countryCode by mutableStateOf<String?>(null)
        private set
    var countryName by mutableStateOf<String?>(null)
        private set
    var tag by mutableStateOf<String?>(null)
        private set
    var results by mutableStateOf<List<Station>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var countries by mutableStateOf<List<ApiCountry>>(emptyList())
        private set
    var tags by mutableStateOf<List<ApiTag>>(emptyList())
        private set

    private var searchJob: Job? = null

    init {
        container.player.connect()
        container.recorder.refresh()
        search(debounceMs = 0)
        loadFilters()
    }

    private fun loadFilters() {
        viewModelScope.launch {
            try {
                countries = repo.countries()
                tags = repo.tags()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Filters are optional; search will surface connectivity errors.
            }
        }
    }

    fun onQuery(value: String) {
        query = value
        search(debounceMs = 400)
    }

    fun onTag(name: String) {
        tag = if (tag == name) null else name
        search(debounceMs = 0)
    }

    fun onCountry(code: String?, name: String?) {
        countryCode = code
        countryName = name
        search(debounceMs = 0)
    }

    fun retry() {
        if (countries.isEmpty()) loadFilters()
        search(debounceMs = 0)
    }

    private fun search(debounceMs: Long) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounceMs > 0) delay(debounceMs)
            loading = true
            error = null
            try {
                results = repo.search(query, countryCode, tag)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "Couldn't reach the radio directory. Check your connection."
            }
            loading = false
        }
    }

    // --- Actions ------------------------------------------------------------------------------
    fun play(list: List<Station>, station: Station) {
        container.player.play(list, list.indexOfFirst { it.id == station.id })
    }

    fun togglePlay() = container.player.togglePlay()
    fun next() = container.player.next()
    fun previous() = container.player.previous()

    fun toggleFavorite(station: Station) {
        viewModelScope.launch { repo.toggleFavorite(station) }
    }

    fun addCustomStation(name: String, url: String, country: String) {
        viewModelScope.launch { repo.addCustom(name, url, country) }
    }

    fun deleteCustomStation(station: Station) {
        viewModelScope.launch { repo.deleteCustom(station) }
    }

    fun setSleepTimer(minutes: Int?) {
        if (minutes == null) container.sleep.cancel() else container.sleep.start(minutes)
    }

    fun setBass(value: Float) = AudioEffects.setBass(value)
    fun setTreble(value: Float) = AudioEffects.setTreble(value)
    fun resetEffects() = AudioEffects.reset()

    fun toggleRecording() {
        player.value.station?.let { container.recorder.toggle(it) }
    }

    fun dismissRecorderMessage() = container.recorder.clearMessage()

    fun playRecording(recording: Recording) =
        container.player.playFile(recording.uri, recording.name)

    fun deleteRecording(recording: Recording) = container.recorder.delete(recording)
}
