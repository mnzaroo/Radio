package com.mnzaroo.globalradio.playback

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.mnzaroo.globalradio.GlobalRadioApp
import com.mnzaroo.globalradio.MainActivity
import com.mnzaroo.globalradio.data.Station
import java.util.Calendar

data class AlarmConfig(
    val enabled: Boolean = false,
    val hour: Int = 7,
    val minute: Int = 0,
    val repeatDaily: Boolean = true,
    /** Stop playback this many minutes after the alarm fires (0 = keep playing). */
    val stopAfterMin: Int = 0,
    val stationId: String = "",
    val stationName: String = "",
    val streamUrl: String = "",
    val faviconUrl: String = "",
) {
    val hasStation: Boolean get() = streamUrl.isNotBlank()
    val timeText: String get() = "%02d:%02d".format(hour, minute)
}

class AlarmStore(context: Context) {
    private val prefs = context.getSharedPreferences("alarm", Context.MODE_PRIVATE)

    fun load() = AlarmConfig(
        enabled = prefs.getBoolean("enabled", false),
        hour = prefs.getInt("hour", 7),
        minute = prefs.getInt("minute", 0),
        repeatDaily = prefs.getBoolean("repeat", true),
        stopAfterMin = prefs.getInt("stopAfter", 0),
        stationId = prefs.getString("stationId", "").orEmpty(),
        stationName = prefs.getString("stationName", "").orEmpty(),
        streamUrl = prefs.getString("streamUrl", "").orEmpty(),
        faviconUrl = prefs.getString("favicon", "").orEmpty(),
    )

    fun save(c: AlarmConfig) {
        prefs.edit()
            .putBoolean("enabled", c.enabled)
            .putInt("hour", c.hour)
            .putInt("minute", c.minute)
            .putBoolean("repeat", c.repeatDaily)
            .putInt("stopAfter", c.stopAfterMin)
            .putString("stationId", c.stationId)
            .putString("stationName", c.stationName)
            .putString("streamUrl", c.streamUrl)
            .putString("favicon", c.faviconUrl)
            .apply()
    }
}

object AlarmScheduler {
    const val ACTION_ALARM = "com.mnzaroo.globalradio.ALARM"

    private fun nextTrigger(hour: Int, minute: Int): Long {
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        return c.timeInMillis
    }

    private fun alarmIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            1,
            Intent(context, AlarmReceiver::class.java).setAction(ACTION_ALARM),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun schedule(context: Context, config: AlarmConfig) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val show = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        // setAlarmClock needs no special permission and is allowed to start playback in the background.
        manager.setAlarmClock(
            AlarmManager.AlarmClockInfo(nextTrigger(config.hour, config.minute), show),
            alarmIntent(context),
        )
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(context))
    }
}

/** Fires at the alarm time and starts the chosen station. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmScheduler.ACTION_ALARM) return
        val store = AlarmStore(context)
        val config = store.load()
        if (!config.enabled || !config.hasStation) return

        val pending = goAsync()
        val finish = { runCatching { pending.finish() } }
        Handler(Looper.getMainLooper()).postDelayed({ finish() }, 10_000)

        val container = (context.applicationContext as GlobalRadioApp).container
        val station = Station(
            id = config.stationId.ifBlank { "alarm" },
            name = config.stationName,
            streamUrl = config.streamUrl,
            faviconUrl = config.faviconUrl,
        )
        container.player.play(listOf(station), 0) { finish() }
        if (config.stopAfterMin > 0) container.sleep.start(config.stopAfterMin)

        if (config.repeatDaily) {
            AlarmScheduler.schedule(context, config)
        } else {
            store.save(config.copy(enabled = false))
        }
    }
}

/** Re-arms the alarm after the device restarts. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val config = AlarmStore(context).load()
        if (config.enabled) AlarmScheduler.schedule(context, config)
    }
}
