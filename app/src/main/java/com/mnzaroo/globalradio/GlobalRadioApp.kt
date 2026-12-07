package com.mnzaroo.globalradio

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.mnzaroo.globalradio.data.AppDatabase
import com.mnzaroo.globalradio.data.PodcastApi
import com.mnzaroo.globalradio.data.RadioBrowserApi
import com.mnzaroo.globalradio.data.StationRepository
import com.mnzaroo.globalradio.playback.AudioEffects
import com.mnzaroo.globalradio.playback.PlayerConnection
import com.mnzaroo.globalradio.playback.SleepTimer
import com.mnzaroo.globalradio.playback.StreamRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class GlobalRadioApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        AudioEffects.init(this)
        container = AppContainer(this)
    }
}

/** Minimal manual dependency container. */
class AppContainer(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val database = Room.databaseBuilder(context, AppDatabase::class.java, "radio.db")
        .fallbackToDestructiveMigration()
        .build()

    val settings = AppSettings(context)
    val repo = StationRepository(RadioBrowserApi(client), database.stationDao())
    val podcasts = PodcastApi(client)
    val player = PlayerConnection(context, repo, scope)
    val sleep = SleepTimer(scope) { player.pause() }
    val recorder = StreamRecorder(context, client, scope)
}
