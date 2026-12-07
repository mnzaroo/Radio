package com.mnzaroo.globalradio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private data class Destination(val label: String, val icon: ImageVector)

private val destinations = listOf(
    Destination("Discover", Icons.Filled.Explore),
    Destination("Library", Icons.Filled.LibraryMusic),
    Destination("Recordings", Icons.Filled.FiberManualRecord),
)

/**
 * Adaptive layout:
 *  - phone (<600dp):  bottom navigation + mini player, full-screen player overlay
 *  - tablet (>=600dp): navigation rail
 *  - large tablet / landscape (>=840dp): permanent "now playing" pane on the right
 */
@Composable
fun GlobalRadioRoot(vm: MainViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    val player by vm.player.collectAsState()

    val widthDp = LocalConfiguration.current.screenWidthDp
    val useRail = widthDp >= 600
    val sidePlayer = widthDp >= 840

    BackHandler(enabled = showPlayer && !sidePlayer) { showPlayer = false }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            bottomBar = {
                Column {
                    if (!sidePlayer && player.hasMedia) {
                        MiniPlayer(vm, onOpen = { showPlayer = true })
                    }
                    if (!useRail) {
                        NavigationBar {
                            destinations.forEachIndexed { i, d ->
                                NavigationBarItem(
                                    selected = tab == i,
                                    onClick = { tab = i },
                                    icon = { Icon(d.icon, contentDescription = null) },
                                    label = { Text(d.label) },
                                )
                            }
                        }
                    }
                }
            },
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                if (useRail) {
                    NavigationRail {
                        destinations.forEachIndexed { i, d ->
                            NavigationRailItem(
                                selected = tab == i,
                                onClick = { tab = i },
                                icon = { Icon(d.icon, contentDescription = null) },
                                label = { Text(d.label) },
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    when (tab) {
                        0 -> DiscoverScreen(vm, Modifier.statusBarsPadding())
                        1 -> LibraryScreen(vm, Modifier.statusBarsPadding())
                        else -> RecordingsScreen(vm, Modifier.statusBarsPadding())
                    }
                }
                if (sidePlayer) {
                    VerticalDivider()
                    PlayerContent(
                        vm,
                        Modifier
                            .weight(0.8f)
                            .fillMaxHeight()
                            .statusBarsPadding(),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showPlayer && !sidePlayer,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            Surface(Modifier.fillMaxSize()) {
                PlayerContent(
                    vm,
                    Modifier.fillMaxSize().statusBarsPadding(),
                    onClose = { showPlayer = false },
                )
            }
        }
    }
}

@Composable
private fun MiniPlayer(vm: MainViewModel, onOpen: () -> Unit) {
    val player by vm.player.collectAsState()
    Surface(tonalElevation = 3.dp) {
        ListItem(
            modifier = Modifier.clickable(onClick = onOpen),
            leadingContent = { StationLogo(player.station?.faviconUrl.orEmpty(), 44.dp) },
            headlineContent = { Text(player.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            supportingContent = {
                Text(
                    when {
                        player.error != null -> player.error.orEmpty()
                        player.isBuffering -> "Buffering…"
                        else -> player.songTitle ?: if (player.isPlaying) "Live" else "Paused"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.primary,
                )
            },
            trailingContent = {
                IconButton(onClick = vm::togglePlay) {
                    Icon(
                        if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (player.isPlaying) "Pause" else "Play",
                    )
                }
            },
            colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        )
    }
}
