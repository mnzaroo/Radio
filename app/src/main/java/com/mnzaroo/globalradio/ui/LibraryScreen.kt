package com.mnzaroo.globalradio.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mnzaroo.globalradio.data.Station

private val tabs = listOf("Favourites", "My stations", "Recent")

@Composable
fun LibraryScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    val player by vm.player.collectAsState()
    val favoriteIds by vm.favoriteIds.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val custom by vm.customStations.collectAsState()
    val recents by vm.recents.collectAsState()

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = tab) {
                tabs.forEachIndexed { i, title ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(title) })
                }
            }
            val list: List<Station> = when (tab) {
                0 -> favorites
                1 -> custom
                else -> recents
            }
            if (list.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        when (tab) {
                            0 -> "Tap the heart on any station to keep it here."
                            1 -> "Add your own internet radio stream with the + button."
                            else -> "Stations you play will show up here."
                        },
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(list, key = { it.id }) { station ->
                        Column {
                            StationRow(
                                station = station,
                                current = player.station?.id == station.id,
                                favorite = station.id in favoriteIds,
                                onClick = { vm.play(list, station) },
                                onFavorite = { vm.toggleFavorite(station) },
                            )
                            if (tab == 1) {
                                TextButton(
                                    onClick = { vm.deleteCustomStation(station) },
                                    modifier = Modifier.padding(start = 8.dp),
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = null)
                                    Text("  Remove")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (tab == 1) {
            FloatingActionButton(
                onClick = { showAdd = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add station")
            }
        }
    }

    if (showAdd) {
        AddStationDialog(
            onDismiss = { showAdd = false },
            onAdd = { name, url, country ->
                vm.addCustomStation(name, url, country)
                showAdd = false
            },
        )
    }
}

@Composable
private fun AddStationDialog(onDismiss: () -> Unit, onAdd: (String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    val valid = name.isNotBlank() && (url.startsWith("http://") || url.startsWith("https://"))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add your own station") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Station name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Stream URL (http/https)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                OutlinedTextField(
                    value = country,
                    onValueChange = { country = it },
                    label = { Text("Country (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(name, url, country) }, enabled = valid) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun RecordingsScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val recordings by vm.recordings.collectAsState()
    Box(modifier.fillMaxSize()) {
        if (recordings.isEmpty()) {
            Text(
                "No recordings yet.\nOpen a playing station and tap Record.",
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
            )
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(recordings, key = { it.uri.toString() }) { rec ->
                    ListItem(
                        modifier = Modifier.fillMaxWidth().clickable { vm.playRecording(rec) },
                        headlineContent = { Text(rec.name, maxLines = 2) },
                        supportingContent = { Text("%.1f MB".format(rec.sizeBytes / 1_048_576.0)) },
                        trailingContent = {
                            IconButton(onClick = { vm.deleteRecording(rec) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete recording")
                            }
                        },
                    )
                }
            }
        }
    }
}
