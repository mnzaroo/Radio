package com.mnzaroo.globalradio

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Simple persisted UI settings. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _brightness = MutableStateFlow(prefs.getFloat("brightness", -1f))
    /** Window brightness 0.05..1, or -1 for the system setting. */
    val brightness: StateFlow<Float> = _brightness.asStateFlow()

    private val _keepScreenOn = MutableStateFlow(prefs.getBoolean("keepScreenOn", true))
    val keepScreenOn: StateFlow<Boolean> = _keepScreenOn.asStateFlow()

    private val _keyBacklight = MutableStateFlow(prefs.getBoolean("keyBacklight", true))
    val keyBacklight: StateFlow<Boolean> = _keyBacklight.asStateFlow()

    private val _haptics = MutableStateFlow(prefs.getBoolean("haptics", true))
    val haptics: StateFlow<Boolean> = _haptics.asStateFlow()

    private val _quickBar = MutableStateFlow(prefs.getBoolean("quickBar", true))
    val quickBar: StateFlow<Boolean> = _quickBar.asStateFlow()

    fun setBrightness(value: Float) {
        _brightness.value = value
        prefs.edit().putFloat("brightness", value).apply()
    }

    fun setKeepScreenOn(value: Boolean) {
        _keepScreenOn.value = value
        prefs.edit().putBoolean("keepScreenOn", value).apply()
    }

    fun setKeyBacklight(value: Boolean) {
        _keyBacklight.value = value
        prefs.edit().putBoolean("keyBacklight", value).apply()
    }

    fun setHaptics(value: Boolean) {
        _haptics.value = value
        prefs.edit().putBoolean("haptics", value).apply()
    }

    fun setQuickBar(value: Boolean) {
        _quickBar.value = value
        prefs.edit().putBoolean("quickBar", value).apply()
    }
}
