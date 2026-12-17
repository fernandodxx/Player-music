package com.seuapp.player.playback

import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.Equalizer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.seuapp.player.MainActivity
import com.seuapp.player.data.PlayStatsRepository
import com.seuapp.player.data.PlaybackPreferences
import com.seuapp.player.data.SavedPlaybackState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var exoPlayer: ExoPlayer
    private lateinit var playbackPreferences: PlaybackPreferences
    private lateinit var playStatsRepository: PlayStatsRepository

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var sleepTimerJob: Job? = null
    private var sleepTimerEndEpochMs: Long = 0L

    private var playTrackerJob: Job? = null
    private var trackedTrackId: Long? = null
    private var countedTrackId: Long? = null
    private var accumulatedListenMs: Long = 0L
    private var statsVersion: Long = 0L

    private var equalizer: Equalizer? = null
    private var attachedAudioSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var currentPresetIndex: Int = -1
    private var savedEqState: SavedPlaybackState? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                startPlayTracker()
            } else {
                stopPlayTracker()
                persistCurrentState()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val newTrackId = mediaItem?.mediaId?.toLongOrNull()
            if (newTrackId != trackedTrackId || reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) {
                trackedTrackId = newTrackId
                countedTrackId = null
                accumulatedListenMs = 0L
            }
            persistCurrentState()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            persistModes()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            persistModes()
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            attachEqualizer(audioSessionId)
        }
    }

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(PlaybackCommands.SET_SLEEP_TIMER, Bundle.EMPTY))
                .add(SessionCommand(PlaybackCommands.SET_EQ_ENABLED, Bundle.EMPTY))
                .add(SessionCommand(PlaybackCommands.SET_EQ_BAND, Bundle.EMPTY))
                .add(SessionCommand(PlaybackCommands.SET_EQ_PRESET, Bundle.EMPTY))
                .build()

            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .setSessionExtras(buildSessionExtras())
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                PlaybackCommands.SET_SLEEP_TIMER -> {
                    val minutes = args.getInt(PlaybackCommands.ARG_TIMER_MINUTES, 0)
                    handleSleepTimerCommand(minutes)
                }

                PlaybackCommands.SET_EQ_ENABLED -> {
                    val enabled = args.getBoolean(PlaybackCommands.ARG_EQ_ENABLED, false)
                    handleEqEnabledCommand(enabled)
                }

                PlaybackCommands.SET_EQ_BAND -> {
                    val bandIndex = args.getInt(PlaybackCommands.ARG_EQ_BAND_INDEX, -1)
                    val levelMb = args.getInt(PlaybackCommands.ARG_EQ_BAND_LEVEL, 0)
                    handleEqBandCommand(bandIndex, levelMb)
                }

                PlaybackCommands.SET_EQ_PRESET -> {
                    val presetIndex = args.getInt(PlaybackCommands.ARG_EQ_PRESET_INDEX, -1)
                    handleEqPresetCommand(presetIndex)
                }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    override fun onCreate() {
        super.onCreate()
        playbackPreferences = PlaybackPreferences(this)
        playStatsRepository = PlayStatsRepository(this)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        exoPlayer.addListener(playerListener)

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionActivityPendingIntent)
            .setCallback(sessionCallback)
            .build()

        serviceScope.launch {
            val saved = playbackPreferences.read()
            mainHandler.post {
                savedEqState = saved
                attachEqualizer(exoPlayer.audioSessionId)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        persistCurrentState()
        val player = mediaSession?.player
        if (player == null ||
            !player.playWhenReady ||
            player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        stopPlayTracker()
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerEndEpochMs = 0L

        val player = mediaSession?.player
        val trackId = player?.currentMediaItem?.mediaId?.toLongOrNull()
        val positionMs = player?.currentPosition?.coerceAtLeast(0L) ?: 0L
        if (trackId != null) {
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(300L) {
                    playbackPreferences.savePosition(trackId, positionMs)
                }
            }
        }

        releaseEqualizer()
        mediaSession?.run {
            this.player.removeListener(playerListener)
            this.player.release()
            release()
        }
        mediaSession = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleSleepTimerCommand(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null

        if (minutes <= 0) {
            sleepTimerEndEpochMs = 0L
            publishSessionExtras()
            return
        }

        val durationMs = minutes * 60_000L
        sleepTimerEndEpochMs = System.currentTimeMillis() + durationMs
        publishSessionExtras()

        sleepTimerJob = serviceScope.launch {
            delay(durationMs)
            mainHandler.post {
                mediaSession?.player?.pause()
                sleepTimerEndEpochMs = 0L
                publishSessionExtras()
            }
        }
    }

    private fun attachEqualizer(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) return
        if (equalizer != null && attachedAudioSessionId == audioSessionId) {
            publishSessionExtras()
            return
        }

        releaseEqualizer()

        val eq = runCatching { Equalizer(0, audioSessionId) }.getOrNull() ?: run {
            publishSessionExtras()
            return
        }

        equalizer = eq
        attachedAudioSessionId = audioSessionId

        val saved = savedEqState
        if (saved != null) {
            runCatching {
                val bandCount = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                if (saved.eqPresetIndex in 0 until eq.numberOfPresets.toInt()) {
                    eq.usePreset(saved.eqPresetIndex.toShort())
                    currentPresetIndex = saved.eqPresetIndex
                } else if (saved.eqBandLevels.size == bandCount) {
                    saved.eqBandLevels.forEachIndexed { index, level ->
                        eq.setBandLevel(index.toShort(), level.coerceIn(minMb, maxMb).toShort())
                    }
                    currentPresetIndex = -1
                } else {
                    currentPresetIndex = runCatching { eq.currentPreset.toInt() }.getOrDefault(-1)
                }
                eq.enabled = saved.eqEnabled
            }
        } else {
            currentPresetIndex = runCatching { eq.currentPreset.toInt() }.getOrDefault(-1)
        }

        publishSessionExtras()
    }

    private fun handleEqEnabledCommand(enabled: Boolean) {
        if (equalizer == null) {
            attachEqualizer(exoPlayer.audioSessionId)
        }
        val eq = equalizer ?: return
        runCatching { eq.enabled = enabled }
        persistEqualizerState(eq)
        publishSessionExtras()
    }

    private fun handleEqBandCommand(bandIndex: Int, levelMb: Int) {
        val eq = equalizer ?: return
        runCatching {
            val count = eq.numberOfBands.toInt()
            if (bandIndex !in 0 until count) return
            val range = eq.bandLevelRange
            val clamped = levelMb.coerceIn(range[0].toInt(), range[1].toInt())
            eq.setBandLevel(bandIndex.toShort(), clamped.toShort())
            currentPresetIndex = -1
        }
        persistEqualizerState(eq)
        publishSessionExtras()
    }

    private fun handleEqPresetCommand(presetIndex: Int) {
        val eq = equalizer ?: return
        runCatching {
            val count = eq.numberOfPresets.toInt()
            if (presetIndex !in 0 until count) return
            eq.usePreset(presetIndex.toShort())
            currentPresetIndex = presetIndex
        }
        persistEqualizerState(eq)
        publishSessionExtras()
    }

    private fun persistEqualizerState(eq: Equalizer) {
        val enabled = runCatching { eq.enabled }.getOrDefault(false)
        val bandLevels = runCatching {
            List(eq.numberOfBands.toInt()) { i -> eq.getBandLevel(i.toShort()).toInt() }
        }.getOrDefault(emptyList())
        val preset = currentPresetIndex
        savedEqState = (savedEqState ?: SavedPlaybackState()).copy(
            eqEnabled = enabled,
            eqPresetIndex = preset,
            eqBandLevels = bandLevels,
        )
        serviceScope.launch {
            playbackPreferences.saveEqualizer(enabled, preset, bandLevels)
        }
    }

    private fun releaseEqualizer() {
        runCatching { equalizer?.release() }
        equalizer = null
        attachedAudioSessionId = C.AUDIO_SESSION_ID_UNSET
    }

    private fun buildSessionExtras(): Bundle {
        val bundle = Bundle().apply {
            putLong(PlaybackCommands.EXTRA_SLEEP_TIMER_END_MS, sleepTimerEndEpochMs)
            putLong(PlaybackCommands.EXTRA_STATS_VERSION, statsVersion)
        }

        val eq = equalizer
        if (eq == null) {
            bundle.putBoolean(PlaybackCommands.EXTRA_EQ_AVAILABLE, false)
            return bundle
        }

        runCatching {
            val bandCount = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val freqs = IntArray(bandCount) { i -> eq.getCenterFreq(i.toShort()) }
            val levels = IntArray(bandCount) { i -> eq.getBandLevel(i.toShort()).toInt() }
            val presetCount = eq.numberOfPresets.toInt()
            val presets = Array(presetCount) { i -> eq.getPresetName(i.toShort()) }

            bundle.putBoolean(PlaybackCommands.EXTRA_EQ_AVAILABLE, true)
            bundle.putBoolean(PlaybackCommands.EXTRA_EQ_ENABLED, eq.enabled)
            bundle.putInt(PlaybackCommands.EXTRA_EQ_MIN_MB, range[0].toInt())
            bundle.putInt(PlaybackCommands.EXTRA_EQ_MAX_MB, range[1].toInt())
            bundle.putIntArray(PlaybackCommands.EXTRA_EQ_BAND_FREQS, freqs)
            bundle.putIntArray(PlaybackCommands.EXTRA_EQ_BAND_LEVELS, levels)
            bundle.putStringArray(PlaybackCommands.EXTRA_EQ_PRESETS, presets)
            bundle.putInt(PlaybackCommands.EXTRA_EQ_CURRENT_PRESET, currentPresetIndex)
        }.onFailure {
            bundle.putBoolean(PlaybackCommands.EXTRA_EQ_AVAILABLE, false)
        }

        return bundle
    }

    private fun startPlayTracker() {
        if (playTrackerJob?.isActive == true) return
        val currentId = exoPlayer.currentMediaItem?.mediaId?.toLongOrNull()
        if (currentId != trackedTrackId) {
            trackedTrackId = currentId
            countedTrackId = null
            accumulatedListenMs = 0L
        }

        playTrackerJob = serviceScope.launch {
            while (isActive) {
                delay(1_000L)
                mainHandler.post {
                    val player = mediaSession?.player ?: return@post
                    if (!player.isPlaying) return@post
                    val trackId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return@post
                    if (trackId != trackedTrackId) {
                        trackedTrackId = trackId
                        countedTrackId = null
                        accumulatedListenMs = 0L
                    }
                    if (trackId == countedTrackId) return@post

                    accumulatedListenMs += 1_000L
                    val durationMs = player.duration.takeIf { it > 0L } ?: 60_000L
                    val thresholdMs = minOf(
                        30_000L,
                        (durationMs / 2L).coerceAtLeast(5_000L),
                    )
                    if (accumulatedListenMs >= thresholdMs) {
                        countedTrackId = trackId
                        serviceScope.launch {
                            playStatsRepository.recordPlay(trackId)
                            mainHandler.post {
                                statsVersion += 1L
                                publishSessionExtras()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun stopPlayTracker() {
        playTrackerJob?.cancel()
        playTrackerJob = null
    }

    private fun publishSessionExtras() {
        mediaSession?.setSessionExtras(buildSessionExtras())
    }

    private fun persistCurrentState() {
        val player = mediaSession?.player ?: return
        val trackId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        serviceScope.launch {
            playbackPreferences.savePosition(trackId, positionMs)
        }
    }

    private fun persistModes() {
        val player = mediaSession?.player ?: return
        val shuffle = player.shuffleModeEnabled
        val repeat = player.repeatMode
        serviceScope.launch {
            playbackPreferences.savePlaybackModes(shuffle, repeat)
        }
    }
}
