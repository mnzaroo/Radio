package com.mnzaroo.globalradio.ui

import android.app.Application
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mnzaroo.globalradio.GlobalRadioApp
import com.mnzaroo.globalradio.data.ApiCountry
import com.mnzaroo.globalradio.data.ApiTag
import com.mnzaroo.globalradio.data.Episode
import com.mnzaroo.globalradio.data.Podcast
import com.mnzaroo.globalradio.data.Station
import com.mnzaroo.globalradio.playback.AlarmConfig
import com.mnzaroo.globalradio.playback.AlarmScheduler
import com.mnzaroo.globalradio.playback.AlarmStore
import com.mnzaroo.globalradio.playback.AudioEffects
import com.mnzaroo.globalradio.playback.Recording
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/** What the radio is currently "tuned" to. The chip labels mirror the band indicators on the display. */
enum class Source(val chip: String, val label: String) {
    FM("FM", "Music stations"),
    MW("MW", "News & talk"),
    SW("SW", "World stations"),
    NET("NET", "Internet radio"),
    FAV("FAV", "Favourites / presets"),
    POD("POD", "Podcasts"),
    REC("TF", "Recordings"),
    HISTORY("HIS", "History"),
    MY("MY", "My stations"),
    ;

    val isNetwork: Boolean get() = this == FM || this == MW || this == SW || this == NET
}

enum class Panel {
    None, Stations, Search, Country, Genre, Podcasts, Recordings, Tone, Alarm,
    Settings, Menu, Bluetooth, Guide, MyStations,
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as GlobalRadioApp).container
    private val repo = container.repo
    private val audio = app.getSystemService(AudioManager::class.java)
    private val alarmStore = AlarmStore(app)

    private fun <T> Flow<T>.hot(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    // --- Shared state -------------------------------------------------------------------------
    val settings = container.settings
    val player = container.player.state
    val sleepRemainingMs = container.sleep.remainingMs
    val recorder = container.recorder.state
    val recordings = container.recorder.recordings
    val effects = AudioEffects.settings

    val favorites = repo.favorites.hot(emptyList())
    val customStations = repo.custom.hot(emptyList())
    val recents = repo.recents.hot(emptyList())
    val favoriteIds = repo.favoriteIds.map { it.toSet() }.hot(emptySet())

    private val _source = MutableStateFlow(Source.NET)
    val source: StateFlow<Source> = _source.asStateFlow()

    private val results = MutableStateFlow<List<Station>>(emptyList())

    /** Stations of the current source: what the tuning knobs and the ☰ list operate on. */
    val list: StateFlow<List<Station>> =
        combine(_source, results, favorites, recents, customStations) { s, r, f, h, c ->
            when (s) {
                Source.FAV -> f
                Source.HISTORY -> h
                Source.MY -> c
                Source.POD, Source.REC -> emptyList()
                else -> r
            }
        }.hot(emptyList())

    // --- Radio "front panel" state --------------------------------------------------------------
    var panel by mutableStateOf(Panel.None)
        private set
    /** true = VF (numbers pick from the current list), false = VM (numbers pick presets). */
    var vfMode by mutableStateOf(true)
        private set
    var locked by mutableStateOf(false)
        private set
    var standby by mutableStateOf(false)
        private set
    var entry by mutableStateOf("")
        private set
    var message by mutableStateOf<String?>(null)
        private set
    /** Station highlighted while the tuning knob is being turned (not yet playing). */
    var tuneIndex by mutableStateOf<Int?>(null)
        private set

    val volume = MutableStateFlow(0f)
    val muted = MutableStateFlow(false)

    // --- Station browsing -----------------------------------------------------------------------
    var query by mutableStateOf("")
        private set
    var countryCode by mutableStateOf<String?>(null)
        private set
    var countryName by mutableStateOf<String?>(null)
        private set
    var tag by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var countries by mutableStateOf<List<ApiCountry>>(emptyList())
        private set
    var tags by mutableStateOf<List<ApiTag>>(emptyList())
        private set

    // --- Podcasts -------------------------------------------------------------------------------
    var podcasts by mutableStateOf<List<Podcast>>(emptyList())
        private set
    var podcastQuery by mutableStateOf("")
        private set
    var podcastLoading by mutableStateOf(false)
        private set
    var podcastError by mutableStateOf<String?>(null)
        private set
    var selectedPodcast by mutableStateOf<Podcast?>(null)
        private set
    var episodes by mutableStateOf<List<Episode>>(emptyList())
        private set

    // --- Alarm ----------------------------------------------------------------------------------
    var alarm by mutableStateOf(alarmStore.load())
        private set

    private var searchJob: Job? = null
    private var tuneJob: Job? = null
    private var entryJob: Job? = null
    private var messageJob: Job? = null
    private var podcastJob: Job? = null

    private val volumeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = readVolume()
    }

    init {
        container.player.connect()
        container.recorder.refresh()
        readVolume()
        app.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, volumeObserver)
        reload(0)
        loadFilters()
    }

    override fun onCleared() {
        getApplication<Application>().contentResolver.unregisterContentObserver(volumeObserver)
        super.onCleared()
    }

    // --- Key gating -----------------------------------------------------------------------------
    /** Runs [action] unless the keys are locked or the radio is in standby. */
    fun gated(action: () -> Unit) {
        when {
            standby -> say("Standby — press power to switch on")
            locked -> say("Keys locked — long-press the lock key")
            else -> action()
        }
    }

    fun gate(action: () -> Unit): () -> Unit = { gated(action) }

    fun say(text: String) {
        message = text
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            delay(2_500)
            message = null
        }
    }

    // --- Panels ---------------------------------------------------------------------------------
    fun openPanel(p: Panel) {
        panel = p
        if (p == Panel.Podcasts) openPodcasts()
    }

    fun closePanel() {
        panel = Panel.None
    }

    // --- Sources / browsing ---------------------------------------------------------------------
    fun selectSource(s: Source, openList: Boolean = true) {
        _source.value = s
        tuneIndex = null
        when (s) {
            Source.POD -> openPanel(Panel.Podcasts)
            Source.REC -> openPanel(Panel.Recordings)
            else -> {
                if (s.isNetwork) reload(0)
                if (openList) panel = Panel.Stations
            }
        }
    }

    fun onQuery(value: String) {
        query = value
        if (!_source.value.isNetwork) _source.value = Source.NET
        reload(400)
    }

    fun onTag(name: String?) {
        tag = if (tag == name) null else name
        _source.value = Source.NET
        reload(0)
        panel = Panel.Stations
    }

    fun onCountry(code: String?, name: String?) {
        countryCode = code
        countryName = name
        if (!_source.value.isNetwork) _source.value = Source.NET
        reload(0)
        panel = Panel.Stations
    }

    fun nearMe() {
        val cc = Locale.getDefault().country
        if (cc.isBlank()) {
            say("Country unknown")
            return
        }
        countryCode = cc
        countryName = Locale.getDefault().displayCountry
        _source.value = Source.NET
        reload(0)
        panel = Panel.Stations
        say("Stations in ${countryName}")
    }

    fun retry() {
        if (countries.isEmpty()) loadFilters()
        reload(0)
    }

    private fun loadFilters() {
        viewModelScope.launch {
            try {
                countries = repo.countries()
                tags = repo.tags()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    private fun reload(debounceMs: Long) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounceMs > 0) delay(debounceMs)
            loading = true
            error = null
            val bandTag = when (_source.value) {
                Source.FM -> "music"
                Source.MW -> "news"
                Source.SW -> "world"
                else -> tag
            }
            try {
                results.value = repo.search(query, countryCode, bandTag)
                tuneIndex = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "Couldn't reach the radio directory. Check your connection."
            }
            loading = false
        }
    }

    // --- Playback keys --------------------------------------------------------------------------
    fun play(list: List<Station>, station: Station) {
        val index = list.indexOfFirst { it.id == station.id }
        if (index < 0) return
        tuneIndex = null
        container.player.play(list, index)
    }

    fun playFromCurrentList(station: Station) = play(list.value, station)

    fun togglePlay() {
        val p = player.value
        if (!p.hasMedia) {
            val start = recents.value.firstOrNull() ?: favorites.value.firstOrNull() ?: list.value.firstOrNull()
            if (start != null) {
                container.player.play(listOf(start), 0)
            } else {
                say("Pick a station with ☰ or OK")
                openPanel(Panel.Stations)
            }
            return
        }
        container.player.togglePlay()
    }

    /** ⏮ / ⏭ : step through the current list (or queue for podcasts / recordings). */
    fun step(delta: Int) {
        val p = player.value
        val l = list.value
        val current = p.station?.let { s -> l.indexOfFirst { it.id == s.id } } ?: -1
        if (p.station != null && current >= 0 && l.size > 1) {
            val n = ((current + delta) % l.size + l.size) % l.size
            container.player.play(l, n)
        } else if (delta > 0) {
            container.player.next()
        } else {
            container.player.previous()
        }
    }

    /**
     * Tuning knobs. For live radio they move through the station list (the new station starts
     * playing once the knob stops); for podcasts / recordings [seekSeconds] seeks instead.
     */
    fun tune(steps: Int, seekSeconds: Int = 0) {
        val p = player.value
        val onDemand = p.hasMedia && p.station == null
        if (onDemand) {
            if (seekSeconds != 0) {
                container.player.seekBy(steps * seekSeconds * 1000L)
            } else if (steps > 0) {
                container.player.next()
            } else {
                container.player.previous()
            }
            return
        }
        val l = list.value
        if (l.isEmpty()) {
            say(if (loading) "Loading stations…" else "No stations — choose a band")
            return
        }
        val current = tuneIndex ?: p.station?.let { s -> l.indexOfFirst { it.id == s.id } }?.takeIf { it >= 0 } ?: -1
        val base = if (current < 0) (if (steps > 0) -1 else 0) else current
        val n = ((base + steps) % l.size + l.size) % l.size
        tuneIndex = n
        tuneJob?.cancel()
        tuneJob = viewModelScope.launch {
            delay(700)
            val latest = list.value
            val target = tuneIndex
            if (target != null && target in latest.indices) container.player.play(latest, target)
            tuneIndex = null
        }
    }

    fun toggleFavoriteCurrent() {
        val st = tuneIndex?.let { list.value.getOrNull(it) } ?: player.value.station
        if (st == null) {
            say("No station to save")
            return
        }
        val wasFav = st.id in favoriteIds.value
        viewModelScope.launch { repo.toggleFavorite(st) }
        say(if (wasFav) "Removed from favourites" else "Saved to favourites")
    }

    fun toggleFavorite(station: Station) {
        viewModelScope.launch { repo.toggleFavorite(station) }
    }

    fun savePreset(slot: Int) {
        val st = player.value.station
        if (st == null) {
            say("Play a station first")
            return
        }
        viewModelScope.launch { repo.assignPreset(st, slot) }
        say("Saved to preset $slot")
    }

    // --- Number keys ----------------------------------------------------------------------------
    fun digit(c: Char) {
        if (entry.length >= 4) return
        entry += c
        entryJob?.cancel()
        entryJob = viewModelScope.launch {
            delay(5_000)
            entry = ""
        }
    }

    fun ok() {
        val e = entry
        if (e.isEmpty()) {
            when (_source.value) {
                Source.POD -> openPanel(Panel.Podcasts)
                Source.REC -> openPanel(Panel.Recordings)
                else -> openPanel(Panel.Stations)
            }
            return
        }
        entry = ""
        entryJob?.cancel()
        val n = e.toIntOrNull() ?: return
        if (vfMode) {
            val l = list.value
            if (n in 1..l.size) play(l, l[n - 1]) else say("No station $n in this list")
        } else {
            val fav = favorites.value
            val st = fav.firstOrNull { it.presetSlot == n }
            if (st != null) {
                play(fav, st)
                say("Preset $n")
            } else {
                say("Preset $n is empty — long-press a number to save")
            }
        }
    }

    fun clear() {
        when {
            entry.isNotEmpty() -> {
                entry = ""
                entryJob?.cancel()
            }
            tuneIndex != null -> {
                tuneJob?.cancel()
                tuneIndex = null
            }
            panel != Panel.None -> panel = Panel.None
            else -> say("Ready")
        }
    }

    fun toggleVfMode() {
        vfMode = !vfMode
        say(if (vfMode) "VF — numbers pick from the list" else "VM — numbers pick presets")
    }

    fun toggleLock() {
        locked = !locked
        say(if (locked) "Keys locked" else "Keys unlocked")
    }

    fun power() {
        if (!standby) {
            standby = true
            entry = ""
            panel = Panel.None
            container.recorder.stop()
            container.player.stopAndClear()
        } else {
            standby = false
            togglePlay()
        }
    }

    fun randomStation() {
        val l = list.value.ifEmpty { results.value }
        if (l.isEmpty()) {
            say("No stations to pick from yet")
            return
        }
        play(l, l.random())
        say("Random station")
    }

    // --- Volume ---------------------------------------------------------------------------------
    private fun readVolume() {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        volume.value = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat()
        muted.value = audio.isStreamMute(AudioManager.STREAM_MUSIC)
    }

    fun setVolume(value: Float) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        runCatching {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (value * max).roundToInt().coerceIn(0, max), 0)
        }
        readVolume()
    }

    fun nudgeVolume(delta: Float) = setVolume((volume.value + delta).coerceIn(0f, 1f))

    fun toggleMute() {
        runCatching {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, 0)
        }
        readVolume()
        say(if (muted.value) "Muted" else "Sound on")
    }

    // --- Tone / sleep / record ------------------------------------------------------------------
    fun setBass(value: Float) = AudioEffects.setBass(value)
    fun setTreble(value: Float) = AudioEffects.setTreble(value)
    fun resetEffects() = AudioEffects.reset()

    fun setSleepTimer(minutes: Int?) {
        if (minutes == null) container.sleep.cancel() else container.sleep.start(minutes)
        say(if (minutes == null) "Sleep timer off" else "Sleep in $minutes min")
    }

    fun toggleRecording() {
        val st = player.value.station
        if (st == null) {
            say("Recording works on live stations")
            return
        }
        container.recorder.toggle(st)
        say(if (recorder.value.recording) "Recording stopped" else "Recording started")
    }

    fun dismissRecorderMessage() = container.recorder.clearMessage()

    fun playRecording(recording: Recording) {
        container.player.playFile(recording.uri, recording.name)
        panel = Panel.None
    }

    fun deleteRecording(recording: Recording) = container.recorder.delete(recording)

    // --- My stations ----------------------------------------------------------------------------
    fun addCustomStation(name: String, url: String, country: String) {
        viewModelScope.launch { repo.addCustom(name, url, country) }
        say("Station added")
    }

    fun deleteCustomStation(station: Station) {
        viewModelScope.launch { repo.deleteCustom(station) }
    }

    // --- Podcasts -------------------------------------------------------------------------------
    private fun openPodcasts() {
        if (podcasts.isEmpty() && !podcastLoading) loadPodcasts(podcastQuery, 0)
    }

    fun onPodcastQuery(value: String) {
        podcastQuery = value
        selectedPodcast = null
        loadPodcasts(value, 400)
    }

    private fun loadPodcasts(term: String, debounceMs: Long) {
        podcastJob?.cancel()
        podcastJob = viewModelScope.launch {
            if (debounceMs > 0) delay(debounceMs)
            podcastLoading = true
            podcastError = null
            try {
                podcasts = if (term.isBlank()) {
                    container.podcasts.top(Locale.getDefault().country)
                } else {
                    container.podcasts.search(term)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                podcastError = "Couldn't load podcasts. Check your connection."
            }
            podcastLoading = false
        }
    }

    fun retryPodcasts() = loadPodcasts(podcastQuery, 0)

    fun openPodcast(p: Podcast) {
        selectedPodcast = p
        episodes = emptyList()
        podcastJob?.cancel()
        podcastJob = viewModelScope.launch {
            podcastLoading = true
            podcastError = null
            try {
                episodes = container.podcasts.episodes(p)
                if (episodes.isEmpty()) podcastError = "No episodes found."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                podcastError = "Couldn't load episodes."
            }
            podcastLoading = false
        }
    }

    fun backToPodcasts() {
        selectedPodcast = null
        podcastError = null
    }

    fun playEpisode(index: Int) {
        container.player.playEpisodes(episodes, index, selectedPodcast?.name.orEmpty())
        panel = Panel.None
    }

    // --- Alarm ----------------------------------------------------------------------------------
    /** The station that would be used for a new alarm: playing now, else the last played. */
    fun alarmCandidate(): Station? =
        player.value.station ?: recents.value.firstOrNull() ?: favorites.value.firstOrNull()

    fun saveAlarm(config: AlarmConfig) {
        alarm = config
        alarmStore.save(config)
        val app = getApplication<Application>()
        if (config.enabled && config.hasStation) {
            AlarmScheduler.schedule(app, config)
            say("Alarm set for ${config.timeText}")
        } else {
            AlarmScheduler.cancel(app)
            say(if (config.enabled) "Choose a station for the alarm" else "Alarm off")
        }
    }
}
