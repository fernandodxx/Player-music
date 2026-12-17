package com.seuapp.player.playback

import android.os.Bundle

data class EqualizerBand(
    val index: Int,
    val centerFreqMilliHz: Int,
    val levelMb: Int,
) {
    val frequencyLabel: String
        get() {
            val hz = centerFreqMilliHz / 1000
            return if (hz >= 1000) {
                val khz = hz / 1000f
                if (khz % 1f == 0f) "${khz.toInt()} kHz" else String.format("%.1f kHz", khz)
            } else {
                "$hz Hz"
            }
        }
}

data class EqualizerState(
    val isAvailable: Boolean = false,
    val enabled: Boolean = false,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bands: List<EqualizerBand> = emptyList(),
    val presets: List<String> = emptyList(),
    val currentPresetIndex: Int = -1,
)

object PlaybackCommands {
    const val SET_SLEEP_TIMER = "com.seuapp.player.CMD_SET_SLEEP_TIMER"
    const val SET_EQ_ENABLED = "com.seuapp.player.CMD_SET_EQ_ENABLED"
    const val SET_EQ_BAND = "com.seuapp.player.CMD_SET_EQ_BAND"
    const val SET_EQ_PRESET = "com.seuapp.player.CMD_SET_EQ_PRESET"

    const val ARG_TIMER_MINUTES = "timer_minutes"
    const val ARG_EQ_ENABLED = "eq_enabled"
    const val ARG_EQ_BAND_INDEX = "eq_band_index"
    const val ARG_EQ_BAND_LEVEL = "eq_band_level"
    const val ARG_EQ_PRESET_INDEX = "eq_preset_index"

    const val EXTRA_SLEEP_TIMER_END_MS = "sleep_timer_end_ms"
    const val EXTRA_STATS_VERSION = "stats_version"
    const val EXTRA_EQ_AVAILABLE = "eq_available"
    const val EXTRA_EQ_ENABLED = "eq_enabled"
    const val EXTRA_EQ_MIN_MB = "eq_min_mb"
    const val EXTRA_EQ_MAX_MB = "eq_max_mb"
    const val EXTRA_EQ_BAND_FREQS = "eq_band_freqs"
    const val EXTRA_EQ_BAND_LEVELS = "eq_band_levels"
    const val EXTRA_EQ_PRESETS = "eq_presets"
    const val EXTRA_EQ_CURRENT_PRESET = "eq_current_preset"

    fun parseEqualizerState(extras: Bundle): EqualizerState {
        val available = extras.getBoolean(EXTRA_EQ_AVAILABLE, false)
        if (!available) return EqualizerState(isAvailable = false)

        val freqs = extras.getIntArray(EXTRA_EQ_BAND_FREQS) ?: IntArray(0)
        val levels = extras.getIntArray(EXTRA_EQ_BAND_LEVELS) ?: IntArray(0)
        val count = minOf(freqs.size, levels.size)
        val bands = List(count) { i ->
            EqualizerBand(
                index = i,
                centerFreqMilliHz = freqs[i],
                levelMb = levels[i],
            )
        }
        val presets = extras.getStringArray(EXTRA_EQ_PRESETS)?.toList() ?: emptyList()

        return EqualizerState(
            isAvailable = true,
            enabled = extras.getBoolean(EXTRA_EQ_ENABLED, false),
            minLevelMb = extras.getInt(EXTRA_EQ_MIN_MB, -1500),
            maxLevelMb = extras.getInt(EXTRA_EQ_MAX_MB, 1500),
            bands = bands,
            presets = presets,
            currentPresetIndex = extras.getInt(EXTRA_EQ_CURRENT_PRESET, -1),
        )
    }
}
