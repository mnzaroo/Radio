@file:OptIn(ExperimentalMaterial3Api::class)

package com.mnzaroo.globalradio.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mnzaroo.globalradio.bluetoothOutputName
import com.mnzaroo.globalradio.playback.AlarmConfig

/** Shows whichever panel the front-panel keys opened. */
@Composable
fun PanelHost(vm: MainViewModel) {
    when (vm.panel) {
        Panel.None -> Unit
        Panel.Stations -> StationsPanel(vm, focusSearch = false)
        Panel.Search -> StationsPanel(vm, focusSearch = true)
        Panel.Country -> CountryPanel(vm)
        Panel.Genre -> GenrePanel(vm)
        Panel.Podcasts -> PodcastsPanel(vm)
        Panel.Recordings -> RecordingsPanel(vm)
        Panel.Tone -> TonePanel(vm)
        Panel.Alarm -> AlarmPanel(vm)
        Panel.Settings -> SettingsPanel(vm)
        Panel.Menu -> MenuPanel(vm)
        Panel.Bluetooth -> BluetoothPanel(vm)
        Panel.Guide -> GuidePanel(vm)
        Panel.MyStations -> MyStationsPanel(vm)
    }
}

@Composable
private fun PanelDialog(
    title: String,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .widthIn(max = 640.dp)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close") }
                }
                HorizontalDivider()
                content()
            }
        }
    }
}

@Composable
private fun Centered(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
    }
}

// --- Stations (☰ LIST / SEARCH / band buttons) ---------------------------------------------

@Composable
private fun StationsPanel(vm: MainViewModel, focusSearch: Boolean) {
    val source by vm.source.collectAsState()
    val list by vm.list.collectAsState()
    val player by vm.player.collectAsState()
    val favIds by vm.favoriteIds.collectAsState()
    val favs by vm.favorites.collectAsState()
    val slots = remember(favs) { favs.associate { it.id to it.presetSlot } }

    PanelDialog(title = source.label, onClose = vm::closePanel) {
        if (source.isNetwork) {
            val focus = remember { FocusRequester() }
            OutlinedTextField(
                value = vm.query,
                onValueChange = vm::onQuery,
                singleLine = true,
                placeholder = { Text("Search stations worldwide") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (vm.query.isNotEmpty()) {
                        IconButton(onClick = { vm.onQuery("") }) { Icon(Icons.Filled.Close, "Clear search") }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(focus),
            )
            if (focusSearch) LaunchedEffect(Unit) { focus.requestFocus() }
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = vm.countryCode != null,
                    onClick = { vm.openPanel(Panel.Country) },
                    label = { Text(vm.countryName ?: "All countries") },
                    leadingIcon = { Icon(Icons.Filled.Public, null) },
                )
                FilterChip(
                    selected = vm.tag != null && source == Source.NET,
                    onClick = { vm.openPanel(Panel.Genre) },
                    label = { Text(vm.tag ?: "All genres") },
                    leadingIcon = { Icon(Icons.Filled.LibraryMusic, null) },
                )
                AssistChip(onClick = vm::nearMe, label = { Text("Near me") })
                listOf(Source.FM, Source.MW, Source.SW, Source.NET).forEach { s ->
                    FilterChip(selected = source == s, onClick = { vm.selectSource(s, openList = false) }, label = { Text(s.chip) })
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                source.isNetwork && vm.loading && list.isEmpty() ->
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                source.isNetwork && vm.error != null && list.isEmpty() ->
                    Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(vm.error.orEmpty(), textAlign = TextAlign.Center)
                        Button(onClick = vm::retry, modifier = Modifier.padding(top = 12.dp)) { Text("Retry") }
                    }
                list.isEmpty() -> Centered(
                    when (source) {
                        Source.FAV -> "No favourites yet. Press ♥ while a station plays, or long-press a number key to store a preset."
                        Source.HISTORY -> "Stations you play will show up here."
                        Source.MY -> "No stations yet. Add your own stream under MENU → My stations."
                        else -> "No stations found."
                    },
                )
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(list, key = { _, s -> s.id }) { index, station ->
                        StationRow(
                            station = station,
                            current = player.station?.id == station.id,
                            favorite = station.id in favIds,
                            preset = slots[station.id] ?: 0,
                            onClick = {
                                vm.playFromCurrentList(station)
                                vm.closePanel()
                            },
                            onFavorite = { vm.toggleFavorite(station) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CountryPanel(vm: MainViewModel) {
    var filter by remember { mutableStateOf("") }
    val shown = remember(vm.countries, filter) { vm.countries.filter { it.name.contains(filter, ignoreCase = true) } }
    PanelDialog(title = "Choose a country", onClose = { vm.openPanel(Panel.Stations) }) {
        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            singleLine = true,
            placeholder = { Text("Filter countries") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
        LazyColumn(Modifier.weight(1f)) {
            item {
                ListItem(
                    headlineContent = { Text("All countries") },
                    leadingContent = { Icon(Icons.Filled.Public, null) },
                    modifier = Modifier.clickable { vm.onCountry(null, null) },
                )
            }
            items(shown, key = { it.code }) { c ->
                ListItem(
                    headlineContent = { Text(c.name) },
                    supportingContent = { Text("${c.stationcount} stations") },
                    modifier = Modifier.clickable { vm.onCountry(c.code, c.name) },
                )
            }
            if (vm.countries.isEmpty()) item { Centered("Loading countries… (needs a connection)") }
        }
    }
}

@Composable
private fun GenrePanel(vm: MainViewModel) {
    var typed by remember { mutableStateOf("") }
    val shown = remember(vm.tags, typed) { vm.tags.filter { it.name.contains(typed, ignoreCase = true) } }
    PanelDialog(title = "Choose a genre", onClose = { vm.openPanel(Panel.Stations) }) {
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            singleLine = true,
            placeholder = { Text("Filter or type any genre") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                if (typed.isNotBlank()) {
                    TextButton(onClick = { vm.onTag(typed.trim().lowercase()) }) { Text("Go") }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
        LazyColumn(Modifier.weight(1f)) {
            item {
                ListItem(
                    headlineContent = { Text("All genres") },
                    modifier = Modifier.clickable { vm.onTag(null) },
                )
            }
            items(shown, key = { it.name }) { t ->
                ListItem(
                    headlineContent = { Text(t.name) },
                    supportingContent = { Text("${t.stationcount} stations") },
                    trailingContent = { if (vm.tag == t.name) Icon(Icons.Filled.Star, null) },
                    modifier = Modifier.clickable { vm.onTag(t.name) },
                )
            }
        }
    }
}

// --- Podcasts ---------------------------------------------------------------------------------

@Composable
private fun PodcastsPanel(vm: MainViewModel) {
    val selected = vm.selectedPodcast
    PanelDialog(title = selected?.name ?: "Podcasts", onClose = vm::closePanel) {
        if (selected == null) {
            OutlinedTextField(
                value = vm.podcastQuery,
                onValueChange = vm::onPodcastQuery,
                singleLine = true,
                placeholder = { Text("Search podcasts (empty = top charts)") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
        } else {
            TextButton(onClick = vm::backToPodcasts, modifier = Modifier.padding(horizontal = 8.dp)) {
                Icon(Icons.Filled.ArrowBack, null)
                Text("  All podcasts")
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                vm.podcastLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                vm.podcastError != null -> Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(vm.podcastError.orEmpty(), textAlign = TextAlign.Center)
                    if (selected == null) Button(onClick = vm::retryPodcasts, modifier = Modifier.padding(top = 12.dp)) { Text("Retry") }
                }
                selected == null && vm.podcasts.isEmpty() -> Centered("No podcasts found.")
                selected == null -> LazyColumn(Modifier.fillMaxSize()) {
                    items(vm.podcasts, key = { it.id + it.feedUrl }) { p ->
                        ListItem(
                            leadingContent = { StationLogo(p.artworkUrl, 52.dp) },
                            headlineContent = { Text(p.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(p.artist, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.clickable { vm.openPodcast(p) },
                        )
                    }
                }
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(vm.episodes) { index, e ->
                        ListItem(
                            headlineContent = { Text(e.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(listOf(e.published, e.duration).filter { it.isNotBlank() }.joinToString(" · ")) },
                            trailingContent = { Icon(Icons.Filled.PlayArrow, "Play episode") },
                            modifier = Modifier.clickable { vm.playEpisode(index) },
                        )
                    }
                }
            }
        }
    }
}

// --- Recordings (TF) -----------------------------------------------------------------------------

@Composable
private fun RecordingsPanel(vm: MainViewModel) {
    val recordings by vm.recordings.collectAsState()
    PanelDialog(title = "Recordings", onClose = vm::closePanel) {
        if (recordings.isEmpty()) {
            Centered("No recordings yet.\nPlay a station and press the REC key.")
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(recordings, key = { it.uri.toString() }) { rec ->
                    ListItem(
                        headlineContent = { Text(rec.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text("%.1f MB".format(rec.sizeBytes / 1_048_576.0)) },
                        leadingContent = { Icon(Icons.Filled.PlayArrow, "Play") },
                        trailingContent = {
                            IconButton(onClick = { vm.deleteRecording(rec) }) { Icon(Icons.Filled.Delete, "Delete recording") }
                        },
                        modifier = Modifier.clickable { vm.playRecording(rec) },
                    )
                }
            }
        }
    }
}

// --- Tone (SSB) ---------------------------------------------------------------------------------

@Composable
private fun TonePanel(vm: MainViewModel) {
    val fx by vm.effects.collectAsState()
    val volume by vm.volume.collectAsState()
    PanelDialog(title = "Sound", onClose = vm::closePanel) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Volume", style = MaterialTheme.typography.titleSmall)
            Slider(value = volume, onValueChange = vm::setVolume)
            Text("Bass", style = MaterialTheme.typography.titleSmall)
            Slider(value = fx.bass, onValueChange = vm::setBass, valueRange = -1f..1f)
            Text("Treble", style = MaterialTheme.typography.titleSmall)
            Slider(value = fx.treble, onValueChange = vm::setTreble, valueRange = -1f..1f)
            Text("Presets", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "Flat" to (0f to 0f),
                    "Bass boost" to (0.8f to 0f),
                    "Vocal" to (-0.2f to 0.35f),
                    "Bright" to (0f to 0.8f),
                    "Warm" to (0.4f to -0.4f),
                ).forEach { (name, v) ->
                    AssistChip(onClick = { vm.setBass(v.first); vm.setTreble(v.second) }, label = { Text(name) })
                }
            }
            Text(
                "Tip: the BASS and TREBLE knobs on the radio do the same thing — drag them up/right to boost.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

// --- Alarm & sleep timer ---------------------------------------------------------------------

@Composable
private fun AlarmPanel(vm: MainViewModel) {
    val sleepMs by vm.sleepRemainingMs.collectAsState()
    val initial = vm.alarm
    val time = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    var enabled by remember { mutableStateOf(initial.enabled) }
    var repeat by remember { mutableStateOf(initial.repeatDaily) }
    var stopAfter by remember { mutableIntStateOf(initial.stopAfterMin) }
    var station by remember { mutableStateOf(vm.alarmCandidate()?.takeIf { initial.streamUrl.isBlank() }) }

    fun config(): AlarmConfig {
        val base = initial.copy(enabled = enabled, hour = time.hour, minute = time.minute, repeatDaily = repeat, stopAfterMin = stopAfter)
        val s = station
        return if (s != null) base.copy(stationId = s.id, stationName = s.name, streamUrl = s.streamUrl, faviconUrl = s.faviconUrl) else base
    }

    PanelDialog(title = "Alarm & timer", onClose = vm::closePanel) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Sleep timer", style = MaterialTheme.typography.titleMedium)
            Text(
                sleepMs?.let { "Playback stops in ${it / 60000}:%02d".format(it / 1000 % 60) } ?: "Off",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 45, 60, 90).forEach { m ->
                    AssistChip(onClick = { vm.setSleepTimer(m) }, label = { Text("$m min") })
                }
                if (sleepMs != null) AssistChip(onClick = { vm.setSleepTimer(null) }, label = { Text("Cancel") })
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Alarm — wake up to radio", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }
            TimeInput(state = time)
            val stationText = station?.name ?: initial.stationName.ifBlank { "No station chosen" }
            Text("Station: $stationText", style = MaterialTheme.typography.bodyLarge)
            OutlinedButton(onClick = {
                val s = vm.alarmCandidate()
                if (s != null) station = s else vm.say("Play a station first")
            }) { Text("Use the current / last played station") }

            Text("Stop playing after", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Keep playing", 30 to "30 min", 60 to "1 hour", 90 to "90 min").forEach { (m, label) ->
                    FilterChip(selected = stopAfter == m, onClick = { stopAfter = m }, label = { Text(label) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Repeat every day", modifier = Modifier.weight(1f))
                Switch(checked = repeat, onCheckedChange = { repeat = it })
            }
            Button(onClick = { vm.saveAlarm(config()); vm.closePanel() }, modifier = Modifier.fillMaxWidth()) {
                Text("Save alarm")
            }
        }
    }
}

// --- Settings -----------------------------------------------------------------------------------

@Composable
private fun SettingsPanel(vm: MainViewModel) {
    val brightness by vm.settings.brightness.collectAsState()
    val keepOn by vm.settings.keepScreenOn.collectAsState()
    val keyLight by vm.settings.keyBacklight.collectAsState()
    val haptics by vm.settings.haptics.collectAsState()
    val quickBar by vm.settings.quickBar.collectAsState()

    @Composable
    fun Toggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = { Text(subtitle) },
            trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
            modifier = Modifier.clickable { onChange(!checked) },
        )
    }

    PanelDialog(title = "Setup", onClose = vm::closePanel) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("LCD backlight", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text("Auto")
                    Switch(checked = brightness < 0f, onCheckedChange = { vm.settings.setBrightness(if (it) -1f else 0.8f) }, modifier = Modifier.padding(start = 8.dp))
                }
                Slider(
                    value = if (brightness < 0f) 0.8f else brightness,
                    onValueChange = { vm.settings.setBrightness(it.coerceAtLeast(0.05f)) },
                    enabled = brightness >= 0f,
                )
            }
            Toggle("Keep screen on", "Stops the screen sleeping while the radio is open", keepOn, vm.settings::setKeepScreenOn)
            Toggle("Keypad backlight", "Bright key labels (off = dim)", keyLight, vm.settings::setKeyBacklight)
            Toggle("Haptic feedback", "Vibrate on key presses and knob clicks", haptics, vm.settings::setHaptics)
            Toggle("Quick control bar", "Big prev / play / next buttons at the bottom", quickBar, vm.settings::setQuickBar)
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("Sound, bass & treble") },
                leadingContent = { Icon(Icons.Filled.GraphicEq, null) },
                modifier = Modifier.clickable { vm.openPanel(Panel.Tone) },
            )
            ListItem(
                headlineContent = { Text("Alarm & sleep timer") },
                leadingContent = { Icon(Icons.Filled.Alarm, null) },
                modifier = Modifier.clickable { vm.openPanel(Panel.Alarm) },
            )
            ListItem(
                headlineContent = { Text("Key guide") },
                leadingContent = { Icon(Icons.Filled.Help, null) },
                modifier = Modifier.clickable { vm.openPanel(Panel.Guide) },
            )
        }
    }
}

// --- Menu ---------------------------------------------------------------------------------------

@Composable
private fun MenuPanel(vm: MainViewModel) {
    @Composable
    fun Item(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
        ListItem(
            leadingContent = { Icon(icon, null) },
            headlineContent = { Text(title) },
            supportingContent = { Text(subtitle) },
            modifier = Modifier.clickable(onClick = onClick),
        )
    }
    PanelDialog(title = "Menu", onClose = vm::closePanel) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Item(Icons.Filled.Radio, "Internet radio", "50,000+ stations worldwide") { vm.selectSource(Source.NET) }
            Item(Icons.Filled.Favorite, "Favourites & presets", "Your saved stations") { vm.selectSource(Source.FAV) }
            Item(Icons.Filled.History, "History", "Recently played") { vm.selectSource(Source.HISTORY) }
            Item(Icons.Filled.Podcasts, "Podcasts", "Search millions of shows") { vm.selectSource(Source.POD) }
            Item(Icons.Filled.Star, "My stations", "Add your own stream URL") { vm.openPanel(Panel.MyStations) }
            Item(Icons.Filled.FiberManualRecord, "Recordings", "Saved in Music/GlobalRadio") { vm.selectSource(Source.REC) }
            Item(Icons.Filled.Language, "Country", "Only show stations from one country") { vm.openPanel(Panel.Country) }
            Item(Icons.Filled.LibraryMusic, "Genre", "Rock, jazz, news, …") { vm.openPanel(Panel.Genre) }
            Item(Icons.Filled.GraphicEq, "Sound", "Volume, bass, treble") { vm.openPanel(Panel.Tone) }
            Item(Icons.Filled.Bedtime, "Alarm & sleep timer", "Wake up or fall asleep to radio") { vm.openPanel(Panel.Alarm) }
            Item(Icons.Filled.Bluetooth, "Bluetooth output", "Speakers and headphones") { vm.openPanel(Panel.Bluetooth) }
            Item(Icons.Filled.Settings, "Setup", "Display, keys and feedback") { vm.openPanel(Panel.Settings) }
            Item(Icons.Filled.Help, "Key guide", "What every key and knob does") { vm.openPanel(Panel.Guide) }
            Item(Icons.Filled.Info, "About", "Global Radio 0.2 — stations by radio-browser.info, podcasts via iTunes Search") { vm.say("Global Radio 0.2"); vm.closePanel() }
        }
    }
}

// --- Bluetooth ----------------------------------------------------------------------------------

@Composable
private fun BluetoothPanel(vm: MainViewModel) {
    val ctx = LocalContext.current
    var device by remember { mutableStateOf(bluetoothOutputName(ctx)) }
    PanelDialog(title = "Bluetooth output", onClose = vm::closePanel) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                device?.let { "Playing through: $it" } ?: "No Bluetooth speaker or headphones connected.",
                style = MaterialTheme.typography.titleMedium,
            )
            Text("Connect a device in Android's Bluetooth settings; the radio then plays through it automatically.")
            Button(onClick = {
                runCatching {
                    ctx.startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Open Bluetooth settings") }
            OutlinedButton(onClick = { device = bluetoothOutputName(ctx) }, modifier = Modifier.fillMaxWidth()) { Text("Refresh") }
        }
    }
}

// --- My stations --------------------------------------------------------------------------------

@Composable
private fun MyStationsPanel(vm: MainViewModel) {
    val mine by vm.customStations.collectAsState()
    val player by vm.player.collectAsState()
    val favIds by vm.favoriteIds.collectAsState()
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    val valid = name.isNotBlank() && (url.startsWith("http://") || url.startsWith("https://"))

    PanelDialog(title = "My stations", onClose = vm::closePanel) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Station name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(url, { url = it }, label = { Text("Stream URL (http/https)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(country, { country = it }, label = { Text("Country (optional)") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(
                    enabled = valid,
                    onClick = {
                        vm.addCustomStation(name, url, country)
                        name = ""; url = ""; country = ""
                    },
                ) {
                    Icon(Icons.Filled.Add, null)
                    Text(" Add")
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 8.dp))
        if (mine.isEmpty()) {
            Centered("Add the web address of any internet radio stream and it appears here.")
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(mine, key = { it.id }) { station ->
                    ListItem(
                        headlineContent = { Text(station.name) },
                        supportingContent = { Text(station.streamUrl, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingContent = { StationLogo(station.faviconUrl, 44.dp) },
                        trailingContent = {
                            IconButton(onClick = { vm.deleteCustomStation(station) }) { Icon(Icons.Filled.Delete, "Remove station") }
                        },
                        modifier = Modifier.clickable {
                            vm.play(mine, station)
                            vm.closePanel()
                        },
                    )
                }
            }
        }
    }
}

// --- Key guide ----------------------------------------------------------------------------------

private val guide = listOf(
    "Display" to "Tap = play / pause · swipe left/right = next / previous station · swipe up/down = volume · double-tap = station list · long-press = favourite. The FM / MW / SW / NET / FAV / POD / TF chips switch source.",
    "FM · MW · SW" to "Music, news & talk, and world stations from the global directory. Opens the station list.",
    "BT" to "Shows the connected Bluetooth speaker or headphones and opens Bluetooth settings.",
    "TF" to "Your recordings (the saved-audio 'card').",
    "SSB" to "Sound panel: volume, bass, treble and tone presets.",
    "MENU" to "All features in one list. Long-press for this guide.",
    "OK" to "Plays the number you typed; with nothing typed it opens the list for the current source.",
    "C" to "Clears typed digits, cancels tuning, or closes the open panel.",
    "⏮ ⏯ ⏭" to "Previous / play-pause / next. Long-press ⏮ ⏭ to jump 10 stations; long-press ⏯ to mute.",
    "0 – 9" to "Type a number then OK. In VF mode it picks that position in the current list; in VM mode it plays that preset. Long-press a number to store the playing station as that preset.",
    "VF/VM" to "Switch numbers between list positions (VF) and presets (VM).",
    "♥ FAV" to "Save / remove the playing station (it takes the next free preset). Long-press to open favourites.",
    "REC" to "Start / stop recording the live stream to Music/GlobalRadio.",
    "SETUP" to "Backlight, keypad light, haptics, quick bar.",
    "ALARM" to "Sleep timer and a daily alarm that starts your station.",
    "SEARCH" to "Type to search stations by name.",
    "PODCAST" to "Browse top podcasts or search; pick an episode to play.",
    "GENRE" to "Pick a genre such as jazz, rock or news.",
    "iRadio" to "All internet radio stations ranked by popularity.",
    "LIST" to "Opens the station list for the current source.",
    "COUNTRY" to "Limit stations to a country.",
    "HISTORY" to "Recently played stations.",
    "LOCK" to "Locks every key and knob. Long-press to unlock.",
    "NEAR · RANDOM · MUTE" to "Stations from your own country · surprise me · mute.",
    "TUNING knob" to "Turn (drag up/right or tap right/left half) to jump 5 stations; release and the station plays. For podcasts it skips episodes.",
    "FINE TUNING knob" to "One station per click; for podcasts and recordings it seeks 15 seconds.",
    "VOLUME · BASS · TREBLE" to "Drag up/right to raise, down/left to lower.",
    "Red power key" to "Standby: stops playback and shows the clock.",
)

@Composable
private fun GuidePanel(vm: MainViewModel) {
    PanelDialog(title = "Key guide", onClose = vm::closePanel) {
        LazyColumn(Modifier.weight(1f)) {
            items(guide) { (key, text) ->
                ListItem(
                    headlineContent = { Text(key, style = MaterialTheme.typography.titleSmall) },
                    supportingContent = { Text(text) },
                )
            }
        }
    }
}
