package com.seuapp.player.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.playbackDataStore by preferencesDataStore(name = "playback_prefs")

data class SavedPlaybackState(
    val trackId: Long? = null,
    val positionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = 0,
    val eqEnabled: Boolean = false,
    val eqPresetIndex: Int = -1,
    val eqBandLevels: List<Int> = emptyList(),
)

class PlaybackPreferences(context: Context) {

    private val dataStore = context.applicationContext.playbackDataStore

    suspend fun read(): SavedPlaybackState {
        val prefs = dataStore.data.first()
        val bandLevels = prefs[KEY_EQ_BAND_LEVELS]
            ?.split(',')
            ?.mapNotNull { it.toIntOrNull() }
            ?: emptyList()

        return SavedPlaybackState(
            trackId = prefs[KEY_LAST_TRACK_ID],
            positionMs = (prefs[KEY_LAST_POSITION_MS] ?: 0L).coerceAtLeast(0L),
            shuffleEnabled = prefs[KEY_SHUFFLE_ENABLED] ?: false,
            repeatMode = prefs[KEY_REPEAT_MODE] ?: 0,
            eqEnabled = prefs[KEY_EQ_ENABLED] ?: false,
            eqPresetIndex = prefs[KEY_EQ_PRESET_INDEX] ?: -1,
            eqBandLevels = bandLevels,
        )
    }

    suspend fun savePosition(trackId: Long, positionMs: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_TRACK_ID] = trackId
            prefs[KEY_LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun savePlaybackModes(shuffleEnabled: Boolean, repeatMode: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_SHUFFLE_ENABLED] = shuffleEnabled
            prefs[KEY_REPEAT_MODE] = repeatMode
        }
    }

    suspend fun saveEqualizer(enabled: Boolean, presetIndex: Int, bandLevels: List<Int>) {
        dataStore.edit { prefs ->
            prefs[KEY_EQ_ENABLED] = enabled
            prefs[KEY_EQ_PRESET_INDEX] = presetIndex
            prefs[KEY_EQ_BAND_LEVELS] = bandLevels.joinToString(",")
        }
    }

    private companion object {
        val KEY_LAST_TRACK_ID = longPreferencesKey("last_track_id")
        val KEY_LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val KEY_SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val KEY_REPEAT_MODE = intPreferencesKey("repeat_mode")
        val KEY_EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val KEY_EQ_PRESET_INDEX = intPreferencesKey("eq_preset_index")
        val KEY_EQ_BAND_LEVELS = stringPreferencesKey("eq_band_levels")
    }
}
