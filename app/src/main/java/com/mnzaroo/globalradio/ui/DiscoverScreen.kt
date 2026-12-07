package com.mnzaroo.globalradio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun DiscoverScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val player by vm.player.collectAsState()
    val favoriteIds by vm.favoriteIds.collectAsState()
    var showCountries by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize()) {
        OutlinedTextField(
            value = vm.query,
            onValueChange = vm::onQuery,
            singleLine = true,
            placeholder = { Text("Search stations worldwide") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (vm.query.isNotEmpty()) {
                    IconButton(onClick = { vm.onQuery("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = vm.countryCode != null,
                    onClick = { showCountries = true },
                    label = { Text(vm.countryName ?: "All countries") },
                    leadingIcon = { Icon(Icons.Filled.Public, null, Modifier.size(18.dp)) },
                )
            }
            items(vm.tags.take(40), key = { it.name }) { t ->
                FilterChip(
                    selected = vm.tag == t.name,
                    onClick = { vm.onTag(t.name) },
                    label = { Text(t.name) },
                )
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                vm.loading && vm.results.isEmpty() -> CircularProgressIndicator()
                vm.error != null && vm.results.isEmpty() -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(32.dp),
                ) {
                    Text(vm.error.orEmpty(), textAlign = TextAlign.Center)
                    Button(onClick = vm::retry, modifier = Modifier.padding(top = 12.dp)) { Text("Retry") }
                }
                vm.results.isEmpty() -> Text("No stations found")
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(vm.results, key = { it.id }) { station ->
                        StationRow(
                            station = station,
                            current = player.station?.id == station.id,
                            favorite = station.id in favoriteIds,
                            onClick = { vm.play(vm.results, station) },
                            onFavorite = { vm.toggleFavorite(station) },
                        )
                    }
                }
            }
        }
    }

    if (showCountries) {
        CountryDialog(vm, onDismiss = { showCountries = false })
    }
}

@Composable
private fun CountryDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    var filter by remember { mutableStateOf("") }
    val shown = remember(vm.countries, filter) {
        vm.countries.filter { it.name.contains(filter, ignoreCase = true) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text("Choose a country") },
        text = {
            Column {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    singleLine = true,
                    placeholder = { Text("Filter") },
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    item {
                        ListItem(
                            headlineContent = { Text("All countries") },
                            modifier = Modifier.clickable {
                                vm.onCountry(null, null)
                                onDismiss()
                            },
                        )
                    }
                    items(shown, key = { it.code }) { c ->
                        ListItem(
                            headlineContent = { Text(c.name) },
                            supportingContent = { Text("${c.stationcount} stations") },
                            modifier = Modifier.clickable {
                                vm.onCountry(c.code, c.name)
                                onDismiss()
                            },
                        )
                    }
                }
            }
        },
    )
}
