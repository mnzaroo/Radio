package com.mnzaroo.globalradio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DeskBg = Color(0xFF0E0F11)
private val BodyColor = Color(0xFF1A1B1E)
private val BodyEdge = Color(0xFF2E3034)
private val RedBadge = Color(0xFFC62828)

/**
 * The radio. Three layouts share the same parts:
 *  - portrait: scrolling device (band row, LCD, keypad, knob row) + a quick-control bar
 *  - landscape on a phone: LCD on the left, keypad on the right, knobs on the edges
 *  - landscape on a tablet: the full device with speaker grille
 */
@Composable
fun RadioScreen(vm: MainViewModel) {
    val backlight by vm.settings.keyBacklight.collectAsState()
    CompositionLocalProvider(LocalKeyBacklight provides backlight) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(DeskBg)
                .safeDrawingPadding(),
        ) {
            when {
                maxWidth <= maxHeight -> PortraitRadio(vm)
                maxHeight < 520.dp -> CompactLandscapeRadio(vm)
                else -> TabletLandscapeRadio(vm, wide = maxWidth > 1000.dp)
            }
            PanelHost(vm)
        }
    }
}

@Composable
private fun PortraitRadio(vm: MainViewModel) {
    val quickBar by vm.settings.quickBar.collectAsState()
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PowerButton(vm)
                BrandBadge()
            }
            BandRow(vm)
            RadioDisplay(vm, Modifier.fillMaxWidth().aspectRatio(1.4f))
            Keypad(vm, Modifier.fillMaxWidth().aspectRatio(1.45f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                BassKnob(vm)
                TrebleKnob(vm)
                TuningKnob(vm)
                FineTuningKnob(vm)
                VolumeKnob(vm)
            }
            Spacer(Modifier.height(4.dp))
        }
        if (quickBar) QuickBar(vm, Modifier.fillMaxWidth())
    }
}

@Composable
private fun CompactLandscapeRadio(vm: MainViewModel) {
    Row(Modifier.fillMaxSize().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.width(62.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
            PowerButton(vm)
            BassKnob(vm)
            TrebleKnob(vm)
        }
        Column(Modifier.weight(1.15f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BandRow(vm)
            RadioDisplay(vm, Modifier.fillMaxWidth().weight(1f))
        }
        Keypad(vm, Modifier.weight(1f).fillMaxHeight())
        Column(Modifier.width(62.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
            TuningKnob(vm)
            FineTuningKnob(vm)
            VolumeKnob(vm)
        }
    }
}

@Composable
private fun TabletLandscapeRadio(vm: MainViewModel, wide: Boolean) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxSize()
            .padding(12.dp)
            .clip(shape)
            .background(BodyColor)
            .border(2.dp, BodyEdge, shape)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.width(70.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
            BassKnob(vm, 62.dp)
            TrebleKnob(vm, 62.dp)
        }
        Speaker(vm, Modifier.weight(if (wide) 1f else 0.6f).fillMaxHeight())
        Column(Modifier.weight(1.7f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BandRow(vm)
            RadioDisplay(vm, Modifier.fillMaxWidth().weight(1f))
            Keypad(vm, Modifier.fillMaxWidth().weight(1.15f))
        }
        Column(Modifier.width(70.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
            TuningKnob(vm, 62.dp)
            FineTuningKnob(vm, 62.dp)
            VolumeKnob(vm, 62.dp)
        }
    }
}

// --- Parts ------------------------------------------------------------------------------------

@Composable
private fun BrandBadge() {
    Box(
        Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(RedBadge)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text("GLOBAL RADIO", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}

@Composable
private fun PowerButton(vm: MainViewModel) {
    Box(
        Modifier
            .size(width = 30.dp, height = 40.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (vm.standby) Color(0xFF4A1414) else RedBadge)
            .clickable { vm.power() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.PowerSettingsNew, contentDescription = "Power / standby", tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

/** Speaker grille with the transport controls on it (tablet layout). */
@Composable
private fun Speaker(vm: MainViewModel, modifier: Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF101113)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val step = 9.dp.toPx()
            var y = step / 2
            while (y < size.height) {
                var x = step / 2
                while (x < size.width) {
                    drawCircle(Color(0xFF26272B), radius = 1.6f, center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }
        QuickBar(vm, Modifier.padding(12.dp), floating = true)
        Box(Modifier.align(Alignment.BottomStart).padding(10.dp)) { BrandBadge() }
        Box(Modifier.align(Alignment.TopStart).padding(10.dp)) { PowerButton(vm) }
    }
}

@Composable
private fun BandRow(vm: MainViewModel) {
    val source by vm.source.collectAsState()
    data class Band(val label: String, val caption: String, val active: Boolean, val onClick: () -> Unit, val onLong: (() -> Unit)? = null)
    val bands = listOf(
        Band("FM", "Music", source == Source.FM, vm.gate { vm.selectSource(Source.FM) }),
        Band("MW", "News", source == Source.MW, vm.gate { vm.selectSource(Source.MW) }),
        Band("SW", "World", source == Source.SW, vm.gate { vm.selectSource(Source.SW) }),
        Band("BT", "Output", false, vm.gate { vm.openPanel(Panel.Bluetooth) }),
        Band("TF", "Records", source == Source.REC, vm.gate { vm.selectSource(Source.REC) }),
        Band("SSB", "Tone", false, vm.gate { vm.openPanel(Panel.Tone) }),
        Band("MENU", "More", false, vm.gate { vm.openPanel(Panel.Menu) }, vm.gate { vm.openPanel(Panel.Guide) }),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        bands.forEach { b ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                DeviceKey(
                    Modifier.fillMaxWidth().height(30.dp),
                    label = b.label,
                    active = b.active,
                    compact = true,
                    onLongClick = b.onLong,
                    onClick = b.onClick,
                )
                Text(b.caption, color = Color(0xFF7C8087), fontSize = 8.sp, maxLines = 1)
            }
        }
    }
}

/** The 7 × 5 key matrix, laid out exactly like the LC100 keypad. */
@Composable
private fun Keypad(vm: MainViewModel, modifier: Modifier = Modifier) {
    val player by vm.player.collectAsState()
    val rec by vm.recorder.collectAsState()
    val muted by vm.muted.collectAsState()
    val favIds by vm.favoriteIds.collectAsState()
    val gap = 4.dp

    BoxWithConstraints(modifier) {
        val cw = (maxWidth - gap * 6) / 7
        val ch = (maxHeight - gap * 4) / 5
        val compact = ch < 34.dp

        @Composable
        fun Cell(col: Int, row: Int, colSpan: Int = 1, rowSpan: Int = 1, content: @Composable (Modifier) -> Unit) {
            content(
                Modifier
                    .offset(x = (cw + gap) * col, y = (ch + gap) * row)
                    .size(cw * colSpan + gap * (colSpan - 1), ch * rowSpan + gap * (rowSpan - 1)),
            )
        }

        // Left columns
        Cell(0, 0, rowSpan = 2) { m -> DeviceKey(m, label = "OK", compact = compact, onClick = vm.gate { vm.ok() }) }
        Cell(0, 2) { m ->
            DeviceKey(
                m,
                icon = if (rec.recording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                caption = "REC",
                compact = compact,
                tint = Color(0xFFFF5252),
                active = rec.recording,
                onClick = vm.gate { vm.toggleRecording() },
            )
        }
        Cell(0, 3) { m -> DeviceKey(m, icon = Icons.Filled.Settings, caption = "SETUP", compact = compact, onClick = vm.gate { vm.openPanel(Panel.Settings) }) }
        Cell(0, 4) { m -> DeviceKey(m, icon = Icons.Filled.Alarm, caption = "ALARM", compact = compact, active = vm.alarm.enabled, onClick = vm.gate { vm.openPanel(Panel.Alarm) }) }

        Cell(1, 1) { m -> DeviceKey(m, icon = Icons.Filled.Search, caption = "SEARCH", compact = compact, onClick = vm.gate { vm.openPanel(Panel.Search) }) }
        Cell(1, 2) { m -> DeviceKey(m, icon = Icons.Filled.Podcasts, caption = "PODCAST", compact = compact, onClick = vm.gate { vm.selectSource(Source.POD) }) }
        Cell(1, 3) { m -> DeviceKey(m, icon = Icons.Filled.MusicNote, caption = "GENRE", compact = compact, onClick = vm.gate { vm.openPanel(Panel.Genre) }) }
        Cell(1, 4) { m -> DeviceKey(m, icon = Icons.Filled.Radio, caption = "iRadio", compact = compact, onClick = vm.gate { vm.selectSource(Source.NET) }) }

        // Transport row
        Cell(1, 0, colSpan = 2) { m ->
            DeviceKey(
                m,
                icon = Icons.Filled.SkipPrevious,
                caption = "PREV",
                compact = compact,
                onLongClick = vm.gate { vm.step(-10) },
                onClick = vm.gate { vm.step(-1) },
            )
        }
        Cell(3, 0) { m ->
            DeviceKey(
                m,
                icon = if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                caption = if (muted) "MUTED" else "PLAY",
                compact = compact,
                active = player.isPlaying,
                onLongClick = vm.gate { vm.toggleMute() },
                onClick = vm.gate { vm.togglePlay() },
            )
        }
        Cell(4, 0, colSpan = 2) { m ->
            DeviceKey(
                m,
                icon = Icons.Filled.SkipNext,
                caption = "NEXT",
                compact = compact,
                onLongClick = vm.gate { vm.step(10) },
                onClick = vm.gate { vm.step(1) },
            )
        }

        // Number pad
        for (i in 0 until 9) {
            val n = i + 1
            Cell(2 + i % 3, 1 + i / 3) { m ->
                DeviceKey(
                    m,
                    label = "$n",
                    compact = compact,
                    onLongClick = vm.gate { vm.savePreset(n) },
                    onClick = vm.gate { vm.digit('0' + n) },
                )
            }
        }
        val st = player.station
        val fav = st != null && st.id in favIds
        Cell(2, 4) { m ->
            DeviceKey(
                m,
                icon = if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                caption = "FAV",
                compact = compact,
                tint = if (fav) Color(0xFFFF5C7A) else null,
                onClick = vm.gate { vm.toggleFavoriteCurrent() },
                onLongClick = vm.gate { vm.selectSource(Source.FAV) },
            )
        }
        Cell(3, 4) { m ->
            DeviceKey(
                m,
                label = "0",
                compact = compact,
                onLongClick = vm.gate { vm.savePreset(10) },
                onClick = vm.gate { vm.digit('0') },
            )
        }
        Cell(4, 4) { m ->
            DeviceKey(
                m,
                label = if (vm.vfMode) "VF" else "VM",
                caption = "VF/VM",
                compact = compact,
                active = !vm.vfMode,
                onClick = vm.gate { vm.toggleVfMode() },
            )
        }

        // Right columns
        Cell(5, 1) { m -> DeviceKey(m, icon = Icons.Filled.FormatListNumbered, caption = "LIST", compact = compact, onClick = vm.gate { vm.openPanel(Panel.Stations) }) }
        Cell(5, 2) { m -> DeviceKey(m, icon = Icons.Filled.Language, caption = "COUNTRY", compact = compact, onClick = vm.gate { vm.openPanel(Panel.Country) }) }
        Cell(5, 3) { m -> DeviceKey(m, icon = Icons.Filled.History, caption = "HISTORY", compact = compact, onClick = vm.gate { vm.selectSource(Source.HISTORY) }) }
        Cell(5, 4) { m ->
            DeviceKey(
                m,
                icon = if (vm.locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                caption = "LOCK",
                compact = compact,
                active = vm.locked,
                onClick = { if (vm.locked) vm.say("Long-press to unlock") else vm.toggleLock() },
                onLongClick = { vm.toggleLock() },
            )
        }

        Cell(6, 0, rowSpan = 2) { m -> DeviceKey(m, label = "C", compact = compact, onClick = vm.gate { vm.clear() }) }
        Cell(6, 2) { m -> DeviceKey(m, icon = Icons.Filled.NearMe, caption = "NEAR", round = true, compact = compact, onClick = vm.gate { vm.nearMe() }) }
        Cell(6, 3) { m -> DeviceKey(m, icon = Icons.Filled.Shuffle, caption = "RANDOM", round = true, compact = compact, onClick = vm.gate { vm.randomStation() }) }
        Cell(6, 4) { m ->
            DeviceKey(
                m,
                icon = Icons.Filled.VolumeOff,
                caption = "MUTE",
                round = true,
                compact = compact,
                active = muted,
                onClick = vm.gate { vm.toggleMute() },
            )
        }
    }
}

// --- Knobs ------------------------------------------------------------------------------------

@Composable
private fun LabeledKnob(label: String, content: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        content()
        Text(label, color = Color(0xFF8C9096), fontSize = 8.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

private const val SWEEP = 135f

@Composable
private fun BassKnob(vm: MainViewModel, size: Dp = 56.dp) {
    val fx by vm.effects.collectAsState()
    LabeledKnob("BASS") {
        Knob(
            knobSize = size,
            rotation = fx.bass * SWEEP,
            enabled = !vm.locked && !vm.standby,
            onDelta = { d -> vm.setBass((vm.effects.value.bass + d / (2 * SWEEP)).coerceIn(-1f, 1f)) },
        )
    }
}

@Composable
private fun TrebleKnob(vm: MainViewModel, size: Dp = 56.dp) {
    val fx by vm.effects.collectAsState()
    LabeledKnob("TREBLE") {
        Knob(
            knobSize = size,
            rotation = fx.treble * SWEEP,
            enabled = !vm.locked && !vm.standby,
            onDelta = { d -> vm.setTreble((vm.effects.value.treble + d / (2 * SWEEP)).coerceIn(-1f, 1f)) },
        )
    }
}

@Composable
private fun VolumeKnob(vm: MainViewModel, size: Dp = 56.dp) {
    val volume by vm.volume.collectAsState()
    LabeledKnob("VOLUME") {
        Knob(
            knobSize = size,
            rotation = (volume * 2f - 1f) * SWEEP,
            enabled = !vm.standby,
            onDelta = { d -> vm.nudgeVolume(d / (2 * SWEEP)) },
        )
    }
}

@Composable
private fun TuningKnob(vm: MainViewModel, size: Dp = 56.dp) {
    LabeledKnob("TUNING") {
        Knob(
            knobSize = size,
            enabled = !vm.locked && !vm.standby,
            onSteps = { steps -> vm.tune(steps * 5) },
        )
    }
}

@Composable
private fun FineTuningKnob(vm: MainViewModel, size: Dp = 56.dp) {
    LabeledKnob("FINE TUNING") {
        Knob(
            knobSize = size,
            enabled = !vm.locked && !vm.standby,
            onSteps = { steps -> vm.tune(steps, seekSeconds = 15) },
        )
    }
}

// --- Quick controls -----------------------------------------------------------------------------

/** Big, always-reachable buttons: list, previous, play/pause, next, favourite, search. */
@Composable
private fun QuickBar(vm: MainViewModel, modifier: Modifier = Modifier, floating: Boolean = false) {
    val player by vm.player.collectAsState()
    val favIds by vm.favoriteIds.collectAsState()
    val st = player.station
    val fav = st != null && st.id in favIds

    Surface(
        modifier = modifier,
        color = if (floating) Color(0xCC16171A) else Color(0xFF16171A),
        shape = if (floating) RoundedCornerShape(32.dp) else RoundedCornerShape(0.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = vm.gate { vm.openPanel(Panel.Stations) }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.FormatListNumbered, "Station list", tint = Color.White)
            }
            IconButton(onClick = vm.gate { vm.step(-1) }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.SkipPrevious, "Previous station", tint = Color.White, modifier = Modifier.size(30.dp))
            }
            Box(
                Modifier
                    .size(58.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Color(0xFF7CFFB2))
                    .clickable(onClick = vm.gate { vm.togglePlay() }),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (player.isPlaying) "Pause" else "Play",
                    tint = Color.Black,
                    modifier = Modifier.size(34.dp),
                )
            }
            IconButton(onClick = vm.gate { vm.step(1) }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.SkipNext, "Next station", tint = Color.White, modifier = Modifier.size(30.dp))
            }
            IconButton(onClick = vm.gate { vm.toggleFavoriteCurrent() }, modifier = Modifier.size(52.dp)) {
                Icon(
                    if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    "Favourite",
                    tint = if (fav) Color(0xFFFF5C7A) else Color.White,
                )
            }
            IconButton(onClick = vm.gate { vm.openPanel(Panel.Search) }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.Search, "Search", tint = Color.White)
            }
        }
    }
}
