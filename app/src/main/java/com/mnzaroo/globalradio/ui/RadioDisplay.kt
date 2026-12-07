package com.mnzaroo.globalradio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.SignalWifiOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnzaroo.globalradio.NetType
import com.mnzaroo.globalradio.readDeviceStatus
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val LcdBorder = Color(0xFF2B2C30)
private val LcdDim = Color(0xFF9AA0A6)
private val LcdGreen = Color(0xFF39D353)
private val LcdAccent = Color(0xFF7CFFB2)

private val chipSources = listOf(Source.FM, Source.MW, Source.SW, Source.NET, Source.FAV, Source.POD, Source.REC)

private fun clock(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = total % 3600 / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** The 3.5" LCD: status icons, clock, signal bar, station / song, band chips and a memory line. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RadioDisplay(vm: MainViewModel, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val player by vm.player.collectAsState()
    val source by vm.source.collectAsState()
    val list by vm.list.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val favIds by vm.favoriteIds.collectAsState()
    val rec by vm.recorder.collectAsState()
    val sleepMs by vm.sleepRemainingMs.collectAsState()
    val volume by vm.volume.collectAsState()
    val muted by vm.muted.collectAsState()

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var status by remember { mutableStateOf(readDeviceStatus(ctx)) }
    LaunchedEffect(Unit) {
        var n = 0
        while (true) {
            now = System.currentTimeMillis()
            if (n++ % 5 == 0) status = readDeviceStatus(ctx)
            delay(1000)
        }
    }
    val is24 = android.text.format.DateFormat.is24HourFormat(ctx)
    val timeText = remember(now / 1000 / 20, is24) {
        SimpleDateFormat(if (is24) "HH:mm" else "h:mm a", Locale.getDefault()).format(Date(now))
    }

    val pending = vm.tuneIndex?.let { list.getOrNull(it) }
    val st = pending ?: player.station
    val onDemand = pending == null && player.hasMedia && player.station == null
    val isFav = st != null && st.id in favIds
    val slot = st?.let { s -> favorites.firstOrNull { it.id == s.id }?.presetSlot }?.takeIf { it > 0 }
    val bufferFill = if (player.hasMedia) (player.bufferedMs / 15_000f).coerceIn(0f, 1f) else 0f

    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black)
            .border(2.dp, LcdBorder, RoundedCornerShape(10.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { vm.gated { vm.togglePlay() } },
                    onDoubleTap = { vm.gated { vm.openPanel(Panel.Stations) } },
                    onLongPress = { vm.gated { vm.toggleFavoriteCurrent() } },
                )
            }
            .pointerInput(Unit) {
                var acc = 0f
                detectHorizontalDragGestures(
                    onDragStart = { acc = 0f },
                    onDragEnd = {
                        if (acc > 120f) vm.gated { vm.step(-1) } else if (acc < -120f) vm.gated { vm.step(1) }
                    },
                ) { _, d -> acc += d }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, d -> vm.gated { vm.nudgeVolume(-d / 700f) } }
            },
    ) {
        val s = (maxWidth.value / 330f).coerceIn(0.65f, 1.7f)

        if (vm.standby) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(timeText, color = Color(0xFF55595E), fontSize = (46 * s).sp, fontWeight = FontWeight.Bold)
                Text("Standby", color = Color(0xFF55595E), fontSize = (12 * s).sp)
            }
            return@BoxWithConstraints
        }

        Column(Modifier.fillMaxSize().padding((8 * s).dp)) {
            // --- Status row -------------------------------------------------------------------
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((4 * s).dp)) {
                    Icon(
                        when (status.net) {
                            NetType.WIFI -> Icons.Filled.Wifi
                            NetType.CELLULAR -> Icons.Filled.SignalCellularAlt
                            NetType.NONE -> Icons.Filled.SignalWifiOff
                        },
                        contentDescription = "Network",
                        tint = Color.White,
                        modifier = Modifier.size((14 * s).dp),
                    )
                    if (vm.locked) Icon(Icons.Filled.Lock, "Locked", tint = LcdAccent, modifier = Modifier.size((13 * s).dp))
                    if (vm.alarm.enabled) Icon(Icons.Filled.Alarm, "Alarm set", tint = LcdAccent, modifier = Modifier.size((13 * s).dp))
                    if (sleepMs != null) {
                        Icon(Icons.Filled.Bedtime, "Sleep timer", tint = LcdAccent, modifier = Modifier.size((13 * s).dp))
                        Text(clock(sleepMs ?: 0), color = LcdAccent, fontSize = (9 * s).sp)
                    }
                    if (rec.recording) {
                        Icon(Icons.Filled.FiberManualRecord, "Recording", tint = Color(0xFFFF5252), modifier = Modifier.size((12 * s).dp))
                        Text(clock(rec.seconds * 1000), color = Color(0xFFFF5252), fontSize = (9 * s).sp)
                    }
                }
                Text(timeText, color = Color.White, fontSize = (13 * s).sp, fontWeight = FontWeight.Medium)
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    Text("${status.batteryPercent}%", color = Color.White, fontSize = (9 * s).sp)
                    Icon(
                        if (status.charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryFull,
                        contentDescription = "Battery",
                        tint = if (status.batteryPercent < 20 && !status.charging) Color(0xFFFF5252) else LcdGreen,
                        modifier = Modifier.size((15 * s).dp),
                    )
                }
            }

            // --- Main area --------------------------------------------------------------------
            Row(Modifier.weight(1f).fillMaxWidth().padding(vertical = (4 * s).dp), horizontalArrangement = Arrangement.spacedBy((8 * s).dp)) {
                // Signal / buffer meter
                Column(Modifier.width((26 * s).dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CellTower, null, tint = Color.White, modifier = Modifier.size((10 * s).dp))
                        Text("${(bufferFill * 100).roundToInt()}", color = Color.White, fontSize = (8 * s).sp)
                    }
                    Canvas(Modifier.weight(1f).width((12 * s).dp).padding(vertical = 2.dp)) {
                        val n = 14
                        val gap = 2f
                        val h = (size.height - gap * (n - 1)) / n
                        val filled = (bufferFill * n).roundToInt()
                        for (i in 0 until n) {
                            val on = i >= n - filled
                            drawRect(
                                color = if (on) LcdGreen else Color(0xFF26282B),
                                topLeft = Offset(0f, i * (h + gap)),
                                size = Size(size.width, h),
                            )
                        }
                    }
                    Text("SNR", color = LcdDim, fontSize = (7 * s).sp)
                }

                // Station / song
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                    Text(
                        if (onDemand) "ON DEMAND" else "${source.chip} · ${source.label}",
                        color = LcdDim,
                        fontSize = (10 * s).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val big = when {
                        vm.entry.isNotEmpty() -> (if (vm.vfMode) "No. " else "P") + vm.entry + "_"
                        onDemand -> player.title
                        st != null -> st.name
                        else -> "Global Radio"
                    }
                    Text(
                        big,
                        color = Color.White,
                        fontSize = (if (vm.entry.isNotEmpty()) 34 else 24).times(s).sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = (26 * s).sp,
                    )
                    val sub = when {
                        vm.message != null -> vm.message.orEmpty() to LcdAccent
                        player.error != null && pending == null -> player.error.orEmpty() to Color(0xFFFF6B6B)
                        pending != null -> "Tuning… release to play" to LcdAccent
                        player.isBuffering -> "Buffering…" to LcdDim
                        player.songTitle != null -> player.songTitle.orEmpty() to LcdAccent
                        st != null && player.hasMedia -> (if (player.isPlaying) "Live · ${st.subtitle}" else "Paused") to LcdDim
                        onDemand -> player.subtitle to LcdDim
                        else -> "Press OK or tap to choose a station" to LcdDim
                    }
                    Text(
                        sub.first,
                        color = sub.second,
                        fontSize = (11 * s).sp,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(),
                    )
                    if (onDemand && player.durationMs > 0) {
                        Spacer(Modifier.height((4 * s).dp))
                        LinearProgressIndicator(
                            progress = { (player.positionMs.toFloat() / player.durationMs).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(3.dp),
                            color = LcdAccent,
                            trackColor = Color(0xFF26282B),
                        )
                        Text(
                            "${clock(player.positionMs)} / ${clock(player.durationMs)}",
                            color = LcdDim,
                            fontSize = (9 * s).sp,
                        )
                    }
                }

                // Band chips + heart
                Column(
                    Modifier.width((40 * s).dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    chipSources.forEach { c ->
                        val on = source == c
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height((14 * s).dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (on) Color.White else Color(0xFF1A1B1E))
                                .border(1.dp, if (on) Color.White else Color(0xFF3A3C40), RoundedCornerShape(2.dp))
                                .clickable { vm.gated { vm.selectSource(c) } },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                c.chip,
                                color = if (on) Color.Black else Color(0xFF8C9096),
                                fontSize = (8 * s).sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    Icon(
                        if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favourite",
                        tint = if (isFav) Color(0xFFFF5C7A) else Color.White,
                        modifier = Modifier
                            .size((18 * s).dp)
                            .clickable { vm.gated { vm.toggleFavoriteCurrent() } },
                    )
                }
            }

            // --- Memory line ------------------------------------------------------------------
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                val small = (9 * s).sp
                Text("MEMO:${favorites.size}", color = Color.White, fontSize = small, maxLines = 1)
                Text("CH${slot ?: "--"}", color = Color.White, fontSize = small, maxLines = 1)
                Text(if (vm.vfMode) "VF" else "VM", color = LcdAccent, fontSize = small, fontWeight = FontWeight.Bold)
                Text(st?.quality?.ifBlank { null } ?: "PI:---", color = Color.White, fontSize = small, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (muted || volume == 0f) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                        contentDescription = "Volume",
                        tint = Color.White,
                        modifier = Modifier.size((11 * s).dp),
                    )
                    Text(if (muted) "MUTE" else "${(volume * 100).roundToInt()}", color = Color.White, fontSize = small)
                }
                Text(st?.countryCode?.ifBlank { null } ?: "ADDR", color = Color.White, fontSize = small, maxLines = 1)
            }
        }
    }
}
