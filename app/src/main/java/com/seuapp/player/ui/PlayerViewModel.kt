package com.seuapp.player.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seuapp.player.data.AudioRepository
import com.seuapp.player.data.PlaybackPreferences
import com.seuapp.player.data.Playlist
import com.seuapp.player.data.PlaylistRepository
import com.seuapp.player.data.Track
import com.seuapp.player.playback.PlaybackController
import com.seuapp.player.playback.RepeatMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.Normalizer

private data class LibraryFilterState(
    val selectedTab: LibraryTab = LibraryTab.ALL,
    val selectedFolder: String? = null,
    val selectedPlaylistId: String? = null,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
)

private data class LibraryDataBundle(
    val tracks: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
)

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val audioRepository = AudioRepository(application)
    private val playlistRepository = PlaylistRepository(application)
    private val playbackPreferences = PlaybackPreferences(application)
    private val playbackController = PlaybackController(application, viewModelScope)

    private val tracks = MutableStateFlow<List<Track>>(emptyList())
    private val playlists = MutableStateFlow<List<Playlist>>(emptyList())
    private val isLoading = MutableStateFlow(false)
    private val isRefreshing = MutableStateFlow(false)
    private val filterState = MutableStateFlow(LibraryFilterState())

    private var libraryInitialized = false
    private var stateRestored = false
    private var observerJob: Job? = null

    private val libraryData = combine(
        tracks,
        playlists,
        isLoading,
        isRefreshing,
    ) { trackList, playlistList, loading, refreshing ->
        LibraryDataBundle(
            tracks = trackList,
            playlists = playlistList,
            isLoading = loading,
            isRefreshing = refreshing,
        )
    }

    val uiState: StateFlow<PlayerUiState> = combine(
        libraryData,
        playbackController.snapshot,
        filterState,
    ) { data, playback, filter ->
        val trackList = data.tracks
        val tracksById = trackList.associateBy { it.id }
        val normalizedQuery = normalizeForSearch(filter.searchQuery.trim())

        val validSelectedFolder = filter.selectedFolder?.takeIf { folder ->
            trackList.any { it.folder == folder }
        }
        val selectedPlaylist = filter.selectedPlaylistId?.let { id ->
            data.playlists.firstOrNull { it.id == id }
        }

        val allFolders = trackList
            .groupBy { it.folder }
            .map { (path, folderTracks) ->
                FolderItem(
                    path = path,
                    name = path.substringAfterLast('/'),
                    trackCount = folderTracks.size,
                )
            }
            .sortedBy { it.path.lowercase() }

        val filteredFolders = if (normalizedQuery.isEmpty()) {
            allFolders
        } else {
            allFolders.filter { folder ->
                normalizeForSearch(folder.path).contains(normalizedQuery)
            }
        }

        val allPlaylistItems = data.playlists.map { playlist ->
            val existingIds = playlist.trackIds.filter { it in tracksById }
            PlaylistItem(
                id = playlist.id,
                name = playlist.name,
                trackCount = existingIds.size,
                trackIds = existingIds.toSet(),
            )
        }

        val filteredPlaylists = if (normalizedQuery.isEmpty()) {
            allPlaylistItems
        } else {
            allPlaylistItems.filter { item ->
                normalizeForSearch(item.name).contains(normalizedQuery)
            }
        }

        val scopedTracks = when {
            filter.selectedTab == LibraryTab.FOLDERS && validSelectedFolder != null -> {
                trackList.filter { it.folder == validSelectedFolder }
            }

            filter.selectedTab == LibraryTab.PLAYLISTS && selectedPlaylist != null -> {
                selectedPlaylist.trackIds.mapNotNull { tracksById[it] }
            }

            else -> trackList
        }

        val visibleTracks = if (normalizedQuery.isEmpty()) {
            scopedTracks
        } else {
            scopedTracks.filter { track ->
                normalizeForSearch(track.title).contains(normalizedQuery) ||
                    normalizeForSearch(track.artist).contains(normalizedQuery)
            }
        }

        val currentTrack = playback.currentTrackId?.let { id -> tracksById[id] }
        val duration = when {
            playback.durationMs > 0L -> playback.durationMs
            currentTrack != null -> currentTrack.duration
            else -> 0L
        }

        PlayerUiState(
            tracks = trackList,
            visibleTracks = visibleTracks,
            folders = filteredFolders,
            playlists = filteredPlaylists,
            allPlaylists = allPlaylistItems,
            selectedTab = filter.selectedTab,
            selectedFolder = validSelectedFolder,
            selectedPlaylistId = selectedPlaylist?.id,
            selectedPlaylistName = selectedPlaylist?.name,
            searchQuery = filter.searchQuery,
            isSearchActive = filter.isSearchActive,
            currentTrack = currentTrack,
            isPlaying = playback.isPlaying,
            positionMs = playback.positionMs.coerceIn(0L, duration.coerceAtLeast(0L)),
            durationMs = duration,
            isLoading = data.isLoading,
            isRefreshing = data.isRefreshing,
            hasNext = playback.hasNext,
            hasPrevious = playback.hasPrevious,
            shuffleEnabled = playback.shuffleEnabled,
            repeatMode = playback.repeatMode,
            sleepTimerRemainingMs = playback.sleepTimerRemainingMs,
            equalizer = playback.equalizer,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PlayerUiState(),
    )

    init {
        playbackController.connect()
        startPeriodicPositionPersistence()
        viewModelScope.launch {
            playlists.value = playlistRepository.loadPlaylists()
        }
    }

    fun onPermissionGranted() {
        if (libraryInitialized) return
        libraryInitialized = true
        viewModelScope.launch {
            isLoading.value = true
            val loadedTracks = audioRepository.loadTracks()
            tracks.value = loadedTracks
            isLoading.value = false
            restoreLastPlaybackIfNeeded(loadedTracks)
        }
        startObservingMediaStore()
    }

    fun refreshLibrary() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            audioRepository.clearMissingArtworkCache()
            tracks.value = audioRepository.loadTracks()
            playlists.value = playlistRepository.loadPlaylists()
            isRefreshing.value = false
        }
    }

    fun selectTab(tab: LibraryTab) {
        filterState.value = filterState.value.copy(
            selectedTab = tab,
            selectedFolder = if (tab == LibraryTab.FOLDERS) filterState.value.selectedFolder else null,
            selectedPlaylistId = if (tab == LibraryTab.PLAYLISTS) filterState.value.selectedPlaylistId else null,
            searchQuery = "",
            isSearchActive = false,
        )
    }

    fun openFolder(folderPath: String) {
        filterState.value = filterState.value.copy(
            selectedTab = LibraryTab.FOLDERS,
            selectedFolder = folderPath,
            searchQuery = "",
            isSearchActive = false,
        )
    }

    fun closeFolder() {
        filterState.value = filterState.value.copy(
            selectedFolder = null,
            searchQuery = "",
            isSearchActive = false,
        )
    }

    fun openPlaylist(playlistId: String) {
        filterState.value = filterState.value.copy(
            selectedTab = LibraryTab.PLAYLISTS,
            selectedPlaylistId = playlistId,
            searchQuery = "",
            isSearchActive = false,
        )
    }

    fun closePlaylist() {
        filterState.value = filterState.value.copy(
            selectedPlaylistId = null,
            searchQuery = "",
            isSearchActive = false,
        )
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            playlists.value = playlistRepository.createPlaylist(name)
        }
    }

    fun createPlaylistAndAddTrack(name: String, trackId: Long) {
        viewModelScope.launch {
            val beforeIds = playlists.value.map { it.id }.toSet()
            val afterCreate = playlistRepository.createPlaylist(name)
            val created = afterCreate.firstOrNull { it.id !in beforeIds }
            playlists.value = if (created != null) {
                playlistRepository.addTrackToPlaylist(created.id, trackId)
            } else {
                afterCreate
            }
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            playlists.value = playlistRepository.deletePlaylist(playlistId)
            if (filterState.value.selectedPlaylistId == playlistId) {
                filterState.value = filterState.value.copy(selectedPlaylistId = null)
            }
        }
    }

    fun addTrackToPlaylist(playlistId: String, trackId: Long) {
        viewModelScope.launch {
            playlists.value = playlistRepository.addTrackToPlaylist(playlistId, trackId)
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: Long) {
        viewModelScope.launch {
            playlists.value = playlistRepository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun setSearchActive(active: Boolean) {
        filterState.value = filterState.value.copy(
            isSearchActive = active,
            searchQuery = if (active) filterState.value.searchQuery else "",
        )
    }

    fun onSearchQueryChange(query: String) {
        filterState.value = filterState.value.copy(searchQuery = query)
    }

    fun onTrackClick(track: Track) {
        val currentFilter = filterState.value
        val queueSource = when {
            currentFilter.selectedTab == LibraryTab.FOLDERS && currentFilter.selectedFolder != null -> {
                tracks.value.filter { it.folder == currentFilter.selectedFolder }
            }

            currentFilter.selectedTab == LibraryTab.PLAYLISTS && currentFilter.selectedPlaylistId != null -> {
                val tracksById = tracks.value.associateBy { it.id }
                val playlist = playlists.value.firstOrNull { it.id == currentFilter.selectedPlaylistId }
                playlist?.trackIds?.mapNotNull { tracksById[it] } ?: tracks.value
            }

            else -> tracks.value
        }
        val index = queueSource.indexOfFirst { it.id == track.id }
        if (index >= 0) {
            playbackController.playQueue(queueSource, index)
        }
    }

    fun togglePlayPause() = playbackController.togglePlayPause()

    fun skipToNext() = playbackController.skipToNext()

    fun skipToPrevious() = playbackController.skipToPrevious()

    fun seekTo(positionMs: Long) {
        playbackController.seekTo(positionMs)
        val trackId = playbackController.snapshot.value.currentTrackId ?: return
        viewModelScope.launch {
            playbackPreferences.savePosition(trackId, positionMs)
        }
    }

    fun toggleShuffle() = playbackController.toggleShuffle()

    fun cycleRepeatMode() = playbackController.cycleRepeatMode()

    fun setSleepTimer(minutes: Int) = playbackController.setSleepTimer(minutes)

    fun setEqualizerEnabled(enabled: Boolean) = playbackController.setEqualizerEnabled(enabled)

    fun setEqualizerBandLevel(bandIndex: Int, levelMb: Int) {
        playbackController.setEqualizerBandLevel(bandIndex, levelMb)
    }

    fun selectEqualizerPreset(presetIndex: Int) {
        playbackController.selectEqualizerPreset(presetIndex)
    }

    fun getCachedArtwork(track: Track, sizePx: Int): Bitmap? {
        return audioRepository.getCachedThumbnail(track, sizePx)
    }

    suspend fun loadArtwork(track: Track, sizePx: Int): Bitmap? {
        return audioRepository.loadThumbnail(track, sizePx)
    }

    private suspend fun restoreLastPlaybackIfNeeded(loadedTracks: List<Track>) {
        if (stateRestored) return
        stateRestored = true

        val saved = playbackPreferences.read()
        val repeatMode = RepeatMode.fromPlayerMode(saved.repeatMode)
        val savedTrackIndex = saved.trackId?.let { id ->
            loadedTracks.indexOfFirst { it.id == id }
        } ?: -1

        if (savedTrackIndex >= 0) {
            playbackController.restoreQueue(
                tracks = loadedTracks,
                startIndex = savedTrackIndex,
                positionMs = saved.positionMs,
                shuffleEnabled = saved.shuffleEnabled,
                repeatMode = repeatMode,
            )
        } else {
            playbackController.applyModesIfEmpty(
                shuffleEnabled = saved.shuffleEnabled,
                repeatMode = repeatMode,
            )
        }
    }

    private fun startPeriodicPositionPersistence() {
        viewModelScope.launch {
            playbackController.snapshot
                .map { it.isPlaying }
                .distinctUntilChanged()
                .collectLatest { playing ->
                    if (!playing) return@collectLatest
                    while (isActive) {
                        delay(POSITION_SAVE_INTERVAL_MS)
                        val snap = playbackController.snapshot.value
                        val trackId = snap.currentTrackId ?: continue
                        playbackPreferences.savePosition(trackId, snap.positionMs)
                    }
                }
        }
    }

    private fun startObservingMediaStore() {
        if (observerJob != null) return
        observerJob = viewModelScope.launch {
            audioRepository.observeAudioChanges().collectLatest {
                delay(MEDIA_STORE_DEBOUNCE_MS)
                audioRepository.clearMissingArtworkCache()
                tracks.value = audioRepository.loadTracks()
            }
        }
    }

    override fun onCleared() {
        observerJob?.cancel()
        playbackController.release()
        super.onCleared()
    }

    private companion object {
        const val MEDIA_STORE_DEBOUNCE_MS = 500L
        const val POSITION_SAVE_INTERVAL_MS = 5_000L
        val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

        fun normalizeForSearch(input: String): String {
            if (input.isEmpty()) return ""
            return Normalizer.normalize(input, Normalizer.Form.NFD)
                .replace(DIACRITICS_REGEX, "")
                .lowercase()
        }
    }
}
