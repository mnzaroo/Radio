package com.mnzaroo.globalradio.playback

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.mnzaroo.globalradio.data.RadioBrowserApi
import com.mnzaroo.globalradio.data.Station
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RecorderState(
    val recording: Boolean = false,
    val stationName: String = "",
    val seconds: Long = 0,
    val bytes: Long = 0,
    val message: String? = null,
)

data class Recording(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val addedEpochSec: Long,
)

/**
 * Records a station by saving the raw stream bytes to Music/GlobalRadio (via MediaStore, so no
 * storage permission is needed and the files show up in any music/file app).
 * Works for direct MP3 / AAC / Ogg streams; HLS (.m3u8) streams are not supported.
 */
class StreamRecorder(
    private val context: Context,
    private val client: OkHttpClient,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(RecorderState())
    val state: StateFlow<RecorderState> = _state.asStateFlow()

    private val _recordings = MutableStateFlow<List<Recording>>(emptyList())
    val recordings: StateFlow<List<Recording>> = _recordings.asStateFlow()

    private var job: Job? = null

    fun toggle(station: Station) {
        if (job?.isActive == true) stop() else start(station)
    }

    fun stop() {
        job?.cancel()
    }

    private fun start(station: Station) {
        job = scope.launch {
            _state.value = RecorderState(recording = true, stationName = station.name)
            var message: String? = "Recording saved to Music/GlobalRadio"
            try {
                withContext(Dispatchers.IO) { record(station) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = e.message ?: "Recording failed"
            } finally {
                _state.value = RecorderState(message = message)
                withContext(NonCancellable + Dispatchers.IO) {
                    _recordings.value = loadRecordings()
                }
            }
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    fun refresh() {
        scope.launch { _recordings.value = withContext(Dispatchers.IO) { loadRecordings() } }
    }

    fun delete(recording: Recording) {
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.delete(recording.uri, null, null) }
            }
            _recordings.value = withContext(Dispatchers.IO) { loadRecordings() }
        }
    }

    private suspend fun record(station: Station) {
        val request = Request.Builder()
            .url(station.streamUrl)
            .header("User-Agent", RadioBrowserApi.USER_AGENT)
            .build()
        val call = client.newCall(request)
        val job = currentCoroutineContext()[Job]!!
        val handle = job.invokeOnCompletion { call.cancel() }
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) throw IOException("Server returned ${response.code}")
                val type = response.header("Content-Type").orEmpty().lowercase()
                if ("mpegurl" in type || "scpls" in type) {
                    throw IOException("This stream type can't be recorded")
                }
                val (ext, mime) = when {
                    "aac" in type -> "aac" to "audio/aac"
                    "ogg" in type || "opus" in type -> "ogg" to "audio/ogg"
                    else -> "mp3" to "audio/mpeg"
                }
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val safeName = station.name.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifBlank { "radio" }

                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "$safeName $stamp.$ext")
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_PATH)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IOException("Can't create the recording file")
                try {
                    resolver.openOutputStream(uri)!!.use { out ->
                        val source = response.body!!.byteStream()
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        val startedAt = System.currentTimeMillis()
                        var lastUi = 0L
                        while (true) {
                            val n = source.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            total += n
                            val now = System.currentTimeMillis()
                            if (now - lastUi > 1000) {
                                lastUi = now
                                _state.value = _state.value.copy(
                                    seconds = (now - startedAt) / 1000,
                                    bytes = total,
                                )
                            }
                        }
                    }
                } finally {
                    val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    resolver.update(uri, done, null, null)
                }
            }
        } catch (e: IOException) {
            // A cancelled call surfaces as an IOException: that is a normal "stop", not an error.
            if (!job.isActive) return
            throw e
        } finally {
            handle.dispose()
        }
    }

    private fun loadRecordings(): List<Recording> {
        val list = mutableListOf<Recording>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
        )
        try {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?",
                arrayOf("$RELATIVE_PATH%"),
                "${MediaStore.Audio.Media.DATE_ADDED} DESC",
            )?.use { c ->
                while (c.moveToNext()) {
                    list += Recording(
                        uri = ContentUris.withAppendedId(collection, c.getLong(0)),
                        name = c.getString(1) ?: "recording",
                        sizeBytes = c.getLong(2),
                        addedEpochSec = c.getLong(3),
                    )
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    private companion object {
        const val RELATIVE_PATH = "Music/GlobalRadio"
    }
}
