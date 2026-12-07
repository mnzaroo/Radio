package com.mnzaroo.globalradio

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager

enum class NetType { WIFI, CELLULAR, NONE }

data class DeviceStatus(
    val batteryPercent: Int = 100,
    val charging: Boolean = false,
    val net: NetType = NetType.NONE,
)

fun readDeviceStatus(context: Context): DeviceStatus {
    val battery: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

    val cm = context.getSystemService(ConnectivityManager::class.java)
    val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
    val net = when {
        caps == null -> NetType.NONE
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetType.WIFI
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetType.CELLULAR
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetType.WIFI
        else -> NetType.NONE
    }
    return DeviceStatus(
        batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else 100,
        charging = charging,
        net = net,
    )
}

/** Name of a connected Bluetooth audio output, if any. */
fun bluetoothOutputName(context: Context): String? {
    val audio = context.getSystemService(AudioManager::class.java) ?: return null
    return audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        }
        ?.productName?.toString()
}
