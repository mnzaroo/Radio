package com.mnzaroo.globalradio.playback

import android.content.Context
import android.content.SharedPreferences
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class EffectSettings(
    /** -1f (cut) .. 1f (boost) */
    val bass: Float = 0f,
    /** -1f (cut) .. 1f (boost) */
    val treble: Float = 0f,
)

/**
 * Bass / treble control built on the system Equalizer and BassBoost effects.
 * Lives in the app process so both the service (which owns the audio session) and the UI can use it.
 */
object AudioEffects {
    private var prefs: SharedPreferences? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    private val _settings = MutableStateFlow(EffectSettings())
    val settings: StateFlow<EffectSettings> = _settings.asStateFlow()

    fun init(context: Context) {
        val p = context.getSharedPreferences("effects", Context.MODE_PRIVATE)
        prefs = p
        _settings.value = EffectSettings(p.getFloat("bass", 0f), p.getFloat("treble", 0f))
    }

    fun attach(audioSessionId: Int) {
        release()
        if (audioSessionId == 0 || audioSessionId == -1) return
        equalizer = try {
            Equalizer(0, audioSessionId).also { it.enabled = true }
        } catch (_: Exception) {
            null
        }
        bassBoost = try {
            BassBoost(0, audioSessionId).also { it.enabled = true }
        } catch (_: Exception) {
            null
        }
        apply()
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
    }

    fun setBass(value: Float) {
        _settings.update { it.copy(bass = value) }
        save()
        apply()
    }

    fun setTreble(value: Float) {
        _settings.update { it.copy(treble = value) }
        save()
        apply()
    }

    fun reset() {
        _settings.value = EffectSettings()
        save()
        apply()
    }

    private fun save() {
        val s = _settings.value
        prefs?.edit()?.putFloat("bass", s.bass)?.putFloat("treble", s.treble)?.apply()
    }

    private fun apply() {
        val s = _settings.value
        equalizer?.let { eq ->
            try {
                val range = eq.bandLevelRange
                val min = range[0].toInt()
                val max = range[1].toInt()
                for (band in 0 until eq.numberOfBands) {
                    val hz = eq.getCenterFreq(band.toShort()) / 1000
                    val weight = when {
                        hz <= 250 -> s.bass
                        hz >= 4000 -> s.treble
                        else -> 0f
                    }
                    val level = if (weight >= 0) weight * max else -weight * min
                    eq.setBandLevel(band.toShort(), level.toInt().coerceIn(min, max).toShort())
                }
            } catch (_: Exception) {
            }
        }
        bassBoost?.let { bb ->
            try {
                if (bb.strengthSupported) {
                    bb.setStrength((maxOf(s.bass, 0f) * 800).toInt().toShort())
                }
            } catch (_: Exception) {
            }
        }
    }
}
