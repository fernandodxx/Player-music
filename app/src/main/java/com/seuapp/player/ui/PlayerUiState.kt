package com.seuapp.player.ui

import com.seuapp.player.data.Track
import com.seuapp.player.playback.EqualizerState
import com.seuapp.player.playback.RepeatMode

enum class LibraryTab {
    ALL,
    FOLDERS,
    PLAYLISTS,
}

data class FolderItem(
    val path: String,
    val name: String,
    val trackCount: Int,
)

data class PlaylistItem(
    val id: String,
    val name: String,
    val trackCount: Int,
    val trackIds: Set<Long>,
)

data class PlayerUiState(
    val tracks: List<Track> = emptyList(),
    val visibleTracks: List<Track> = emptyList(),
    val folders: List<FolderItem> = emptyList(),
    val playlists: List<PlaylistItem> = emptyList(),
    val allPlaylists: List<PlaylistItem> = emptyList(),
    val selectedTab: LibraryTab = LibraryTab.ALL,
    val selectedFolder: String? = null,
    val selectedPlaylistId: String? = null,
    val selectedPlaylistName: String? = null,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val sleepTimerRemainingMs: Long = 0L,
    val equalizer: EqualizerState = EqualizerState(),
) {
    val progress: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}
