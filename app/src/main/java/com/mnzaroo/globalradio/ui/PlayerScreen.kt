package com.mnzaroo.globalradio.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private fun formatClock(ms: Long): String {
    val totalSec = ms / 1000
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}

/** Full "now playing" content. [onClose] is non-null when shown as a full-screen overlay. */
@Composable
fun PlayerContent(vm: MainViewModel, modifier: Modifier = Modifier, onClose: (() -> Unit)? = null) {
    val player by vm.player.collectAsState()
    val favoriteIds by vm.favoriteIds.collectAsState()
    val sleepMs by vm.sleepRemainingMs.collectAsState()
    val recorder by vm.recorder.collectAsState()
    val fx by vm.effects.collectAsState()
    var showSleep by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (onClose != null) {
            Row(Modifier.fillMaxWidth()) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Close player")
                }
            }
        } else {
            Spacer(Modifier.height(24.dp))
        }

        if (!player.hasMedia) {
            Spacer(Modifier.height(80.dp))
            Text("Pick a station to start listening", style = MaterialTheme.typography.titleMedium)
            return@Column
        }

        StationLogo(player.station?.faviconUrl.orEmpty(), size = 220.dp)
        Spacer(Modifier.height(20.dp))
        Text(
            player.title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
        player.station?.subtitle?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val status = when {
            player.error != null -> player.error
            player.isBuffering -> "Buffering…"
            player.songTitle != null -> player.songTitle
            player.isPlaying -> "Live"
            else -> "Paused"
        }
        Spacer(Modifier.height(8.dp))
        Text(
            status.orEmpty(),
            style = MaterialTheme.typography.titleMedium,
            color = if (player.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            IconButton(onClick = vm::previous, enabled = player.hasPrevious) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous station", modifier = Modifier.size(36.dp))
            }
            FilledIconButton(onClick = vm::togglePlay, modifier = Modifier.size(72.dp)) {
                Icon(
                    if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (player.isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(40.dp),
                )
            }
            IconButton(onClick = vm::next, enabled = player.hasNext) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Next station", modifier = Modifier.size(36.dp))
            }
        }

        val station = player.station
        if (station != null) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val fav = station.id in favoriteIds
                IconButton(onClick = { vm.toggleFavorite(station) }) {
                    Icon(
                        if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favourite",
                        tint = if (fav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = vm::toggleRecording) {
                    Icon(
                        if (recorder.recording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        if (recorder.recording) "  Stop ${formatClock(recorder.seconds * 1000)}" else "  Record",
                    )
                }
                TextButton(onClick = { showSleep = true }) {
                    Icon(Icons.Filled.Bedtime, contentDescription = null)
                    Text(sleepMs?.let { "  ${formatClock(it)}" } ?: "  Sleep")
                }
            }
        }

        recorder.message?.let { msg ->
            Text(
                msg,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.clickable { vm.dismissRecorderMessage() }.padding(top = 4.dp),
            )
        }

        Spacer(Modifier.height(20.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Tone", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = vm::resetEffects) { Text("Reset") }
                }
                Text("Bass", style = MaterialTheme.typography.labelLarge)
                Slider(value = fx.bass, onValueChange = vm::setBass, valueRange = -1f..1f)
                Text("Treble", style = MaterialTheme.typography.labelLarge)
                Slider(value = fx.treble, onValueChange = vm::setTreble, valueRange = -1f..1f)
            }
        }
    }

    if (showSleep) {
        AlertDialog(
            onDismissRequest = { showSleep = false },
            title = { Text("Sleep timer") },
            text = {
                Column {
                    listOf(15, 30, 45, 60, 90).forEach { minutes ->
                        ListItem(
                            headlineContent = { Text("$minutes minutes") },
                            modifier = Modifier.clickable {
                                vm.setSleepTimer(minutes)
                                showSleep = false
                            },
                        )
                    }
                    if (sleepMs != null) {
                        ListItem(
                            headlineContent = { Text("Turn off timer") },
                            modifier = Modifier.clickable {
                                vm.setSleepTimer(null)
                                showSleep = false
                            },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSleep = false }) { Text("Close") } },
        )
    }
}
