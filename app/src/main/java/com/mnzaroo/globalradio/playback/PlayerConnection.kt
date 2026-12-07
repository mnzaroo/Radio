package com.mnzaroo.globalradio.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.mnzaroo.globalradio.data.Episode
import com.mnzaroo.globalradio.data.Station
import com.mnzaroo.globalradio.data.StationRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayerUiState(
    /** Set for live radio stations; null for podcast episodes and recordings. */
    val station: Station? = null,
    /** Station name, episode title or recording name. */
    val title: String = "",
    /** Station country/genre, or the podcast name. */
    val subtitle: String = "",
    val artworkUrl: String = "",
    /** Current song / show as announced by the stream (ICY metadata). */
    val songTitle: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val error: String? = null,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val hasMedia: Boolean = false,
    /** True for live streams (no duration). */
    val isLive: Boolean = true,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val bufferedMs: Long = 0,
)

/** UI-side handle to the playback service (via a Media3 MediaController). */
class PlayerConnection(
    private val context: Context,
    private val repo: StationRepository,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var controller: MediaController? = null
    private var connecting = false
    private val pending = mutableListOf<MediaController.() -> Unit>()
    private val queue = HashMap<String, Station>()
    private var lastMarked: String? = null
    private var error: String? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (player.playbackState == Player.STATE_READY) error = null
            if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) error = null
            publish()
        }

        override fun onPlayerError(e: PlaybackException) {
            error = "Can't play this stream (${e.errorCodeName.removePrefix("ERROR_CODE_").lowercase()})"
            publish()
        }
    }

    init {
        // Progress / buffer level for the display.
        scope.launch {
            while (true) {
                delay(500)
                val c = controller ?: continue
                if (_state.value.hasMedia) {
                    _state.update {
                        it.copy(
                            positionMs = c.currentPosition.coerceAtLeast(0),
                            durationMs = c.duration.takeIf { d -> d != C.TIME_UNSET && d > 0 } ?: 0,
                            bufferedMs = c.totalBufferedDuration.coerceAtLeast(0),
                        )
                    }
                }
            }
        }
    }

    fun connect() {
        if (controller != null || connecting) return
        connecting = true
        val token = SessionToken(context, ComponentName(context, PlaybackServiceClass))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            connecting = false
            val c = runCatching { future.get() }.getOrNull() ?: return@addListener
            controller = c
            c.addListener(listener)
            publish()
            pending.forEach { it(c) }
            pending.clear()
        }, ContextCompat.getMainExecutor(context))
    }

    private fun withController(block: MediaController.() -> Unit) {
        val c = controller
        if (c != null) {
            c.block()
        } else {
            pending += block
            connect()
        }
    }

    fun play(list: List<Station>, index: Int, onStarted: (() -> Unit)? = null) {
        if (index !in list.indices) return
        list.forEach { queue[it.id] = it }
        val items = list.map { it.toMediaItem() }
        withController {
            error = null
            setMediaItems(items, index, C.TIME_UNSET)
            prepare()
            play()
            onStarted?.invoke()
        }
    }

    fun playEpisodes(episodes: List<Episode>, index: Int, podcastName: String) {
        if (index !in episodes.indices) return
        val items = episodes.map { e ->
            MediaItem.Builder()
                .setMediaId("ep:" + e.audioUrl)
                .setUri(e.audioUrl)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(e.title)
                        .setArtist(podcastName)
                        .setArtworkUri(e.artworkUrl.takeIf { it.startsWith("http") }?.toUri())
                        .setIsPlayable(true)
                        .build(),
                )
                .build()
        }
        withController {
            error = null
            setMediaItems(items, index, C.TIME_UNSET)
            prepare()
            play()
        }
    }

    fun playFile(uri: Uri, name: String) {
        val item = MediaItem.Builder()
            .setMediaId("file:$uri")
            .setUri(uri)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(name).setIsPlayable(true).build())
            .build()
        withController {
            error = null
            setMediaItem(item)
            prepare()
            play()
        }
    }

    fun togglePlay() = withController {
        if (isPlaying) pause() else {
            // A live stream that was paused should resume from "now", so re-prepare it.
            if (playbackState == Player.STATE_IDLE) prepare()
            if (isCurrentMediaItemLive) seekToDefaultPosition()
            play()
        }
    }

    fun pause() = withController { pause() }

    /** Stops playback and clears the queue (standby). */
    fun stopAndClear() = withController {
        stop()
        clearMediaItems()
    }

    fun next() = withController { seekToNextMediaItem() }

    fun previous() = withController { seekToPreviousMediaItem() }

    fun seekBy(deltaMs: Long) = withController {
        if (isCurrentMediaItemSeekable) {
            val target = (currentPosition + deltaMs).coerceAtLeast(0)
            seekTo(if (duration != C.TIME_UNSET) target.coerceAtMost(duration) else target)
        }
    }

    private fun publish() {
        val c = controller ?: return
        val item = c.currentMediaItem
        val station = item?.let { queue[it.mediaId] }
        val md = c.mediaMetadata
        val metaTitle = md.title?.toString()
        val song = metaTitle?.takeIf { station != null && it.isNotBlank() && it != station.name }

        _state.update {
            it.copy(
                station = station,
                title = station?.name ?: metaTitle.orEmpty(),
                subtitle = station?.subtitle ?: md.artist?.toString().orEmpty(),
                artworkUrl = station?.faviconUrl ?: md.artworkUri?.toString().orEmpty(),
                songTitle = song,
                isPlaying = c.isPlaying,
                isBuffering = c.playbackState == Player.STATE_BUFFERING,
                error = error,
                hasNext = c.hasNextMediaItem(),
                hasPrevious = c.hasPreviousMediaItem(),
                hasMedia = item != null,
                isLive = c.duration == C.TIME_UNSET || c.isCurrentMediaItemLive,
            )
        }

        if (station != null && station.id != lastMarked && c.playbackState != Player.STATE_IDLE) {
            lastMarked = station.id
            scope.launch { repo.markPlayed(station) }
        }
    }

    private fun Station.toMediaItem(): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setUri(streamUrl)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(name)
                    .setArtist(subtitle.ifBlank { null })
                    .setArtworkUri(faviconUrl.takeIf { it.startsWith("http") }?.toUri())
                    .setIsPlayable(true)
                    .build(),
            )
            .build()

    private companion object {
        val PlaybackServiceClass: Class<*> = PlaybackService::class.java
    }
}
