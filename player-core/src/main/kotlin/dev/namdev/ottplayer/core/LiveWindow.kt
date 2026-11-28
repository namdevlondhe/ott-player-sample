package dev.namdev.ottplayer.core

/**
 * Where the viewer is inside a live stream's seekable window (the DVR window).
 *
 * Positions are relative to the window start, as the player reports them: the window runs from 0 to
 * [windowDurationMs], and [liveEdgeMs] is where the player starts by default, a few segments behind the newest one.
 */
data class LiveWindow(
    val windowDurationMs: Long,
    val liveEdgeMs: Long,
    val positionMs: Long,
    val toleranceMs: Long = DEFAULT_TOLERANCE_MS,
) {
    init {
        require(windowDurationMs >= 0 && liveEdgeMs in 0..windowDurationMs) { "Live edge outside the window" }
    }

    val behindLiveMs: Long get() = (liveEdgeMs - positionMs).coerceAtLeast(0)

    /** Close enough to the edge to call it live; a little drift while buffering must not flip the badge. */
    val atLiveEdge: Boolean get() = behindLiveMs <= toleranceMs

    /** A window of a few segments only lets the player stay near the edge; anything longer can be scrubbed. */
    val hasDvr: Boolean get() = liveEdgeMs >= MIN_DVR_MS

    val label: String get() = if (atLiveEdge) "LIVE" else "-" + formatTime(behindLiveMs)

    /** 0..1 along the seek bar, which ends at the live edge. */
    val progress: Float get() = if (liveEdgeMs == 0L) 1f else (positionMs.toFloat() / liveEdgeMs).coerceIn(0f, 1f)

    /** A seek target kept inside the window; seeking past the edge only lands on the edge. */
    fun clamp(targetMs: Long): Long = targetMs.coerceIn(0, liveEdgeMs)

    companion object {
        const val DEFAULT_TOLERANCE_MS = 5_000L
        const val MIN_DVR_MS = 30_000L
    }
}

private const val MS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3_600L

/** "4:05", "1:02:03". */
fun formatTime(ms: Long): String {
    val total = ms.coerceAtLeast(0) / MS_PER_SECOND
    val hours = total / SECONDS_PER_HOUR
    val minutes = total % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val seconds = total % SECONDS_PER_MINUTE
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}
