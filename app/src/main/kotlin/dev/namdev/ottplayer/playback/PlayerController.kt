package dev.namdev.ottplayer.playback

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import dev.namdev.ottplayer.core.ErrorKind
import dev.namdev.ottplayer.core.LiveWindow
import dev.namdev.ottplayer.core.QoeReport
import dev.namdev.ottplayer.core.QoeTracker
import dev.namdev.ottplayer.core.ResumePolicy
import dev.namdev.ottplayer.core.RetryDecision
import dev.namdev.ottplayer.core.RetryPolicy
import dev.namdev.ottplayer.core.Stream
import dev.namdev.ottplayer.core.TrackMenu
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Everything the player screen draws. */
data class PlayerUiState(
    val stream: Stream? = null,
    val isPlaying: Boolean = false,
    val buffering: Boolean = false,
    val ended: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val bufferedMs: Long = 0,
    /** Set for live streams only. */
    val live: LiveWindow? = null,
    val tracks: TrackMenus = TrackMenus(),
    /** The rendition playing now, e.g. for "Auto · 720p". */
    val playingHeight: Int? = null,
    val reconnecting: RetryDecision.RetryAfter? = null,
    val error: PlayerError? = null,
    val qoe: QoeReport? = null,
)

data class PlayerError(val kind: ErrorKind, val message: String, val canRetry: Boolean, val code: String)

sealed interface PlayerAction {
    data object TogglePlay : PlayerAction
    data object Play : PlayerAction
    data object Pause : PlayerAction
    data class SeekBy(val deltaMs: Long) : PlayerAction
    data class SeekTo(val positionMs: Long) : PlayerAction
    data object GoLive : PlayerAction
    data class SelectVideo(val trackId: String?) : PlayerAction
    data class SelectAudio(val trackId: String) : PlayerAction
    data class SelectText(val trackId: String?) : PlayerAction
    data object Retry : PlayerAction
}

/**
 * Drives one [ExoPlayer] for the player screen: opens catalog streams, publishes [PlayerUiState], applies the
 * retry policy to errors, records QoE and saves the resume position. The UI only sends [PlayerAction]s.
 */
class PlayerController(
    val player: ExoPlayer,
    private val scope: CoroutineScope,
    private val resume: ResumePolicy,
    private val retry: RetryPolicy = RetryPolicy(),
    private val clock: () -> Long = android.os.SystemClock::elapsedRealtime,
    private val mediaItem: (Stream) -> MediaItem = Stream::toMediaItem,
) {
    private val qoe = QoeTracker()
    private val mutableState = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = mutableState

    private var ticker: Job? = null
    private var pendingRetry: Job? = null
    private var lastSavedMs = 0L

    private val listener = object : Player.Listener, AnalyticsListener {
        override fun onEvents(player: Player, events: Player.Events) = publish()

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> qoe.onBufferingStarted(clock())
                Player.STATE_READY, Player.STATE_ENDED -> qoe.onBufferingEnded(clock())
            }
            if (playbackState == Player.STATE_ENDED) saveProgress(force = true)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            qoe.onPlayingChanged(isPlaying, clock())
            if (isPlaying) {
                retry.onRecovered()
                startTicker()
            } else {
                saveProgress(force = true)
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) qoe.onSeek()
        }

        override fun onPlayerError(error: PlaybackException) = handle(error)

        override fun onRenderedFirstFrame(eventTime: AnalyticsListener.EventTime, output: Any, renderTimeMs: Long) =
            qoe.onFirstFrame(clock())

        override fun onVideoInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?,
        ) = qoe.onVideoFormat(TrackMenu.resolutionClass(format.width, format.height), format.bitrate)

        override fun onBandwidthEstimate(
            eventTime: AnalyticsListener.EventTime,
            totalLoadTimeMs: Int,
            totalBytesLoaded: Long,
            bitrateEstimate: Long,
        ) = qoe.onBandwidthEstimate(bitrateEstimate)

        override fun onDroppedVideoFrames(eventTime: AnalyticsListener.EventTime, droppedFrames: Int, elapsedMs: Long) =
            qoe.onDroppedFrames(droppedFrames)
    }

    init {
        player.addListener(listener)
        player.addAnalyticsListener(listener)
    }

    fun open(stream: Stream) {
        pendingRetry?.cancel()
        retry.onRecovered()
        qoe.onPlayRequested(clock())
        mutableState.value = PlayerUiState(stream = stream, buffering = true)
        val start = resume.startPosition(stream)
        if (stream.live || start == 0L) {
            player.setMediaItem(mediaItem(stream))
        } else {
            player.setMediaItem(mediaItem(stream), start)
        }
        player.prepare()
        player.playWhenReady = true
    }

    fun dispatch(action: PlayerAction) {
        when (action) {
            PlayerAction.TogglePlay -> if (player.isPlaying) player.pause() else play()
            PlayerAction.Play -> play()
            PlayerAction.Pause -> player.pause()
            is PlayerAction.SeekBy -> seekTo(player.currentPosition + action.deltaMs)
            is PlayerAction.SeekTo -> seekTo(action.positionMs)
            PlayerAction.GoLive -> player.seekToDefaultPosition()
            is PlayerAction.SelectVideo -> select(C.TRACK_TYPE_VIDEO, action.trackId)
            is PlayerAction.SelectAudio -> select(C.TRACK_TYPE_AUDIO, action.trackId)
            is PlayerAction.SelectText -> select(C.TRACK_TYPE_TEXT, action.trackId)
            PlayerAction.Retry -> {
                retry.onRecovered()
                prepareAgain()
            }
        }
        publish()
    }

    fun release() {
        saveProgress(force = true)
        ticker?.cancel()
        pendingRetry?.cancel()
        player.removeListener(listener)
        player.removeAnalyticsListener(listener)
        player.release()
    }

    private fun play() {
        if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
        player.play()
    }

    private fun seekTo(targetMs: Long) {
        val live = liveWindow()
        val clamped = when {
            live != null -> live.clamp(targetMs)
            player.duration != C.TIME_UNSET -> targetMs.coerceIn(0, player.duration)
            else -> targetMs.coerceAtLeast(0)
        }
        player.seekTo(clamped)
    }

    private fun select(type: Int, trackId: String?) {
        player.trackSelectionParameters = player.trackSelectionParameters.select(player.currentTracks, type, trackId)
    }

    private fun handle(error: PlaybackException) {
        qoe.onError()
        val kind = error.kind()
        when (val decision = retry.onError(kind)) {
            is RetryDecision.RetryAfter -> {
                mutableState.value = mutableState.value.copy(reconnecting = decision, error = null)
                pendingRetry?.cancel()
                pendingRetry = scope.launch {
                    delay(decision.delayMs)
                    prepareAgain()
                }
            }
            RetryDecision.SeekToLiveEdge -> {
                player.seekToDefaultPosition()
                player.prepare()
            }
            is RetryDecision.Fail -> mutableState.value = mutableState.value.copy(
                reconnecting = null,
                error = PlayerError(kind, decision.message, decision.canRetry, error.errorCodeName),
            )
        }
    }

    /** Media3 keeps the media item and position after an error; preparing again resumes from there. */
    private fun prepareAgain() {
        mutableState.value = mutableState.value.copy(error = null, reconnecting = null)
        player.prepare()
        player.playWhenReady = true
    }

    private fun liveWindow(): LiveWindow? {
        if (!player.isCurrentMediaItemLive) return null
        val window = player.currentTimeline.takeUnless { it.isEmpty }
            ?.getWindow(player.currentMediaItemIndex, Timeline.Window()) ?: return null
        val duration = window.durationMs.takeIf { it != C.TIME_UNSET } ?: return null
        val edge = window.defaultPositionMs.takeIf { it != C.TIME_UNSET } ?: duration
        return LiveWindow(duration, edge.coerceIn(0, duration), player.currentPosition)
    }

    private fun publish() {
        val stream = mutableState.value.stream ?: return
        val tracks: Tracks = player.currentTracks
        val duration = player.duration.takeIf { it != C.TIME_UNSET } ?: 0
        mutableState.value = mutableState.value.copy(
            stream = stream,
            isPlaying = player.isPlaying,
            buffering = player.playbackState == Player.STATE_BUFFERING,
            ended = player.playbackState == Player.STATE_ENDED,
            positionMs = player.currentPosition,
            durationMs = duration,
            bufferedMs = player.bufferedPosition,
            live = liveWindow(),
            tracks = tracks.menus(player.trackSelectionParameters),
            playingHeight = player.videoFormat?.let { TrackMenu.resolutionClass(it.width, it.height) },
            qoe = qoe.report(clock()),
        )
        saveProgress(force = false)
    }

    /** The position only changes through events when seeking; poll it while playing. */
    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive && player.isPlaying) {
                delay(POSITION_POLL_MS)
                publish()
            }
        }
    }

    private fun saveProgress(force: Boolean) {
        val stream = mutableState.value.stream ?: return
        val position = player.currentPosition
        if (!force && kotlin.math.abs(position - lastSavedMs) < SAVE_EVERY_MS) return
        lastSavedMs = position
        val duration = player.duration.takeIf { it != C.TIME_UNSET } ?: return
        resume.onProgress(stream, position, duration)
    }

    companion object {
        private const val POSITION_POLL_MS = 500L
        private const val SAVE_EVERY_MS = 5_000L
    }
}
