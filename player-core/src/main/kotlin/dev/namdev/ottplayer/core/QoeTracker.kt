package dev.namdev.ottplayer.core

/** Quality of experience for one playback, the numbers an OTT backend collects per session. */
data class QoeReport(
    /** From the play request to the first rendered frame; null until then. */
    val startupMs: Long?,
    val rebufferCount: Int,
    val rebufferMs: Long,
    val watchMs: Long,
    val qualitySwitches: Int,
    val currentHeight: Int?,
    val currentBitrate: Int?,
    val bandwidthEstimate: Long?,
    val droppedFrames: Int,
    val errors: Int,
) {
    /** Share of the session spent stalled: rebuffering / (watching + rebuffering). */
    val rebufferRatio: Double
        get() = if (watchMs + rebufferMs == 0L) 0.0 else rebufferMs.toDouble() / (watchMs + rebufferMs)
}

/**
 * Turns player events into a [QoeReport]. Times come from the caller's clock, so the rules are testable:
 *
 * - buffering before the first frame is start-up, not a rebuffer;
 * - buffering right after a seek is what the viewer asked for, not a stall;
 * - watch time counts only while playing, not while paused or stalled.
 */
@Suppress("TooManyFunctions") // one function per player event, by design
class QoeTracker {
    private var requestedAt: Long? = null
    private var startupMs: Long? = null
    private var bufferingSince: Long? = null
    private var bufferingCounts = false
    private var pendingSeek = false
    private var playingSince: Long? = null
    private var rebufferCount = 0
    private var rebufferMs = 0L
    private var watchMs = 0L
    private var switches = 0
    private var height: Int? = null
    private var bitrate: Int? = null
    private var bandwidth: Long? = null
    private var dropped = 0
    private var errors = 0

    fun onPlayRequested(nowMs: Long) {
        reset()
        requestedAt = nowMs
    }

    fun onFirstFrame(nowMs: Long) {
        val requested = requestedAt ?: return
        if (startupMs == null) startupMs = nowMs - requested
    }

    fun onSeek() {
        pendingSeek = true
    }

    fun onBufferingStarted(nowMs: Long) {
        if (bufferingSince != null) return
        stopWatching(nowMs)
        bufferingSince = nowMs
        // Decided when the stall starts: the first frame can arrive before start-up buffering ends.
        bufferingCounts = startupMs != null && !pendingSeek
        pendingSeek = false
    }

    fun onBufferingEnded(nowMs: Long) {
        val since = bufferingSince ?: return
        bufferingSince = null
        if (bufferingCounts) {
            rebufferCount++
            rebufferMs += nowMs - since
        }
    }

    fun onPlayingChanged(playing: Boolean, nowMs: Long) {
        if (playing) {
            if (playingSince == null) playingSince = nowMs
            pendingSeek = false
        } else {
            stopWatching(nowMs)
        }
    }

    fun onVideoFormat(height: Int, bitrate: Int) {
        if (this.height != null && (this.height != height || this.bitrate != bitrate)) switches++
        this.height = height
        this.bitrate = bitrate
    }

    fun onBandwidthEstimate(bitsPerSecond: Long) {
        bandwidth = bitsPerSecond
    }

    fun onDroppedFrames(count: Int) {
        dropped += count
    }

    fun onError() {
        errors++
    }

    fun report(nowMs: Long): QoeReport {
        val ongoingWatch = playingSince?.let { nowMs - it } ?: 0
        val ongoingStall = bufferingSince?.takeIf { bufferingCounts }?.let { nowMs - it } ?: 0
        return QoeReport(
            startupMs = startupMs,
            rebufferCount = rebufferCount + if (ongoingStall > 0) 1 else 0,
            rebufferMs = rebufferMs + ongoingStall,
            watchMs = watchMs + ongoingWatch,
            qualitySwitches = switches,
            currentHeight = height,
            currentBitrate = bitrate,
            bandwidthEstimate = bandwidth,
            droppedFrames = dropped,
            errors = errors,
        )
    }

    private fun stopWatching(nowMs: Long) {
        playingSince?.let { watchMs += nowMs - it }
        playingSince = null
    }

    private fun reset() {
        requestedAt = null
        startupMs = null
        bufferingSince = null
        bufferingCounts = false
        pendingSeek = false
        playingSince = null
        rebufferCount = 0
        rebufferMs = 0
        watchMs = 0
        switches = 0
        height = null
        bitrate = null
        bandwidth = null
        dropped = 0
        errors = 0
    }
}
