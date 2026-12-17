package com.seuapp.player.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.seuapp.player.data.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class RepeatMode {
    OFF,
    ALL,
    ONE;

    fun next(): RepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }

    fun toPlayerMode(): Int = when (this) {
        OFF -> Player.REPEAT_MODE_OFF
        ALL -> Player.REPEAT_MODE_ALL
        ONE -> Player.REPEAT_MODE_ONE
    }

    companion object {
        fun fromPlayerMode(mode: Int): RepeatMode = when (mode) {
            Player.REPEAT_MODE_ALL -> ALL
            Player.REPEAT_MODE_ONE -> ONE
            else -> OFF
        }
    }
}

data class PlaybackSnapshot(
    val isConnected: Boolean = false,
    val hasActiveQueue: Boolean = false,
    val currentTrackId: Long? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val sleepTimerRemainingMs: Long = 0L,
    val statsVersion: Long = 0L,
    val equalizer: EqualizerState = EqualizerState(),
)

@OptIn(UnstableApi::class)
class PlaybackController(
    context: Context,
    private val scope: CoroutineScope,
) {

    private val appContext = context.applicationContext

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var sleepTimerTickerJob: Job? = null
    private var sleepTimerEndEpochMs: Long = 0L
    private var pendingAction: ((MediaController) -> Unit)? = null

    private val _snapshot = MutableStateFlow(PlaybackSnapshot())
    val snapshot: StateFlow<PlaybackSnapshot> = _snapshot.asStateFlow()

    private val controllerListener = object : MediaController.Listener {
        override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
            applySessionExtras(extras)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncState()
            if (isPlaying) startProgressUpdates() else stopProgressUpdates()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncState()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncState()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            syncState()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            syncState()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            syncState()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            syncState()
        }
    }

    fun connect() {
        if (controllerFuture != null) return

        val sessionToken = SessionToken(
            appContext,
            ComponentName(appContext, PlaybackService::class.java),
        )
        val future = MediaController.Builder(appContext, sessionToken)
            .setListener(controllerListener)
            .buildAsync()
        controllerFuture = future

        future.addListener(
            {
                val controller = runCatching { future.get() }.getOrNull() ?: return@addListener
                mediaController = controller
                controller.addListener(playerListener)
                applySessionExtras(controller.sessionExtras)
                syncState()
                if (controller.isPlaying) {
                    startProgressUpdates()
                }
                pendingAction?.let { action ->
                    pendingAction = null
                    action(controller)
                }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    fun playQueue(tracks: List<Track>, startIndex: Int) {
        if (tracks.isEmpty() || startIndex !in tracks.indices) return
        executeWhenConnected { controller ->
            controller.setMediaItems(tracks.toMediaItems(), startIndex, 0L)
            controller.prepare()
            controller.play()
            syncState()
        }
    }

    fun restoreQueue(
        tracks: List<Track>,
        startIndex: Int,
        positionMs: Long,
        shuffleEnabled: Boolean,
        repeatMode: RepeatMode,
    ) {
        if (tracks.isEmpty() || startIndex !in tracks.indices) return
        executeWhenConnected { controller ->
            if (controller.mediaItemCount > 0) return@executeWhenConnected
            controller.shuffleModeEnabled = shuffleEnabled
            controller.repeatMode = repeatMode.toPlayerMode()
            controller.setMediaItems(tracks.toMediaItems(), startIndex, positionMs.coerceAtLeast(0L))
            controller.prepare()
            syncState()
        }
    }

    fun applyModesIfEmpty(shuffleEnabled: Boolean, repeatMode: RepeatMode) {
        executeWhenConnected { controller ->
            if (controller.mediaItemCount == 0) {
                controller.shuffleModeEnabled = shuffleEnabled
                controller.repeatMode = repeatMode.toPlayerMode()
                syncState()
            }
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekTo(0L)
            }
            controller.play()
        }
    }

    fun skipToNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        }
    }

    fun skipToPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > RESTART_TRACK_THRESHOLD_MS) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else {
            controller.seekTo(0L)
        }
        syncState()
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        controller.seekTo(clamped)
        _snapshot.update { it.copy(positionMs = clamped) }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
        syncState()
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val nextMode = RepeatMode.fromPlayerMode(controller.repeatMode).next()
        controller.repeatMode = nextMode.toPlayerMode()
        syncState()
    }

    fun setSleepTimer(minutes: Int) {
        val args = Bundle().apply {
            putInt(PlaybackCommands.ARG_TIMER_MINUTES, minutes)
        }
        sendCustomCommand(PlaybackCommands.SET_SLEEP_TIMER, args)
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        val args = Bundle().apply {
            putBoolean(PlaybackCommands.ARG_EQ_ENABLED, enabled)
        }
        sendCustomCommand(PlaybackCommands.SET_EQ_ENABLED, args)
    }

    fun setEqualizerBandLevel(bandIndex: Int, levelMb: Int) {
        val args = Bundle().apply {
            putInt(PlaybackCommands.ARG_EQ_BAND_INDEX, bandIndex)
            putInt(PlaybackCommands.ARG_EQ_BAND_LEVEL, levelMb)
        }
        sendCustomCommand(PlaybackCommands.SET_EQ_BAND, args)
    }

    fun selectEqualizerPreset(presetIndex: Int) {
        val args = Bundle().apply {
            putInt(PlaybackCommands.ARG_EQ_PRESET_INDEX, presetIndex)
        }
        sendCustomCommand(PlaybackCommands.SET_EQ_PRESET, args)
    }

    fun release() {
        stopProgressUpdates()
        stopSleepTimerTicker()
        pendingAction = null
        mediaController?.removeListener(playerListener)
        mediaController = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
    }

    private fun sendCustomCommand(action: String, args: Bundle) {
        executeWhenConnected { controller ->
            controller.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args)
        }
    }

    private fun applySessionExtras(extras: Bundle) {
        val endMs = extras.getLong(PlaybackCommands.EXTRA_SLEEP_TIMER_END_MS, 0L)
        val statsVersion = extras.getLong(PlaybackCommands.EXTRA_STATS_VERSION, 0L)
        val eqState = PlaybackCommands.parseEqualizerState(extras)

        sleepTimerEndEpochMs = endMs
        val remaining = (endMs - System.currentTimeMillis()).coerceAtLeast(0L)

        _snapshot.update { state ->
            state.copy(
                sleepTimerRemainingMs = remaining,
                statsVersion = statsVersion,
                equalizer = eqState,
            )
        }

        if (remaining > 0L) {
            startSleepTimerTicker()
        } else {
            stopSleepTimerTicker()
        }
    }

    private fun startSleepTimerTicker() {
        if (sleepTimerTickerJob?.isActive == true) return
        sleepTimerTickerJob = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                val remaining = (sleepTimerEndEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
                _snapshot.update { it.copy(sleepTimerRemainingMs = remaining) }
                if (remaining <= 0L) break
                delay(1_000L)
            }
        }
    }

    private fun stopSleepTimerTicker() {
        sleepTimerTickerJob?.cancel()
        sleepTimerTickerJob = null
    }

    private fun executeWhenConnected(action: (MediaController) -> Unit) {
        val controller = mediaController
        if (controller == null) {
            pendingAction = action
            connect()
        } else {
            action(controller)
        }
    }

    private fun List<Track>.toMediaItems(): List<MediaItem> = map { track ->
        MediaItem.Builder()
            .setMediaId(track.id.toString())
            .setUri(track.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setArtworkUri(track.albumArtUri)
                    .build(),
            )
            .build()
    }

    private fun syncState() {
        val controller = mediaController ?: return
        val duration = controller.duration.takeIf { it > 0L } ?: 0L
        val position = controller.currentPosition.coerceAtLeast(0L)
        _snapshot.update { state ->
            state.copy(
                isConnected = true,
                hasActiveQueue = controller.mediaItemCount > 0,
                currentTrackId = controller.currentMediaItem?.mediaId?.toLongOrNull(),
                isPlaying = controller.isPlaying,
                positionMs = if (duration > 0L) position.coerceAtMost(duration) else position,
                durationMs = duration,
                hasNext = controller.hasNextMediaItem(),
                hasPrevious = controller.hasPreviousMediaItem(),
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = RepeatMode.fromPlayerMode(controller.repeatMode),
            )
        }
    }

    private fun startProgressUpdates() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                val controller = mediaController ?: break
                val duration = controller.duration.takeIf { it > 0L } ?: _snapshot.value.durationMs
                val position = controller.currentPosition.coerceAtLeast(0L)
                _snapshot.update { state ->
                    state.copy(
                        positionMs = if (duration > 0L) position.coerceAtMost(duration) else position,
                        durationMs = duration,
                    )
                }
                delay(PROGRESS_POLL_INTERVAL_MS)
            }
        }
    }

    private fun stopProgressUpdates() {
        progressJob?.cancel()
        progressJob = null
    }

    private companion object {
        const val PROGRESS_POLL_INTERVAL_MS = 300L
        const val RESTART_TRACK_THRESHOLD_MS = 3_000L
    }
}
