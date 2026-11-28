package dev.namdev.ottplayer.core

import kotlin.math.min
import kotlin.random.Random

/** Playback failures grouped by what the app can do about them. The app maps the player's error codes here. */
enum class ErrorKind {
    /** No connection, a timeout or a 5xx: usually goes away. */
    Network,

    /** A 4xx for the manifest or a segment: retrying sends the same request again. */
    HttpClient,

    /** Paused or stalled too long on a live stream; the position fell out of the DVR window. */
    BehindLiveWindow,

    /** The license server refused or did not answer. */
    DrmLicense,

    /** The device could not be provisioned, or does not support the scheme or the security level asked for. */
    DrmUnsupported,

    /** No decoder for the codec or resolution, or the decoder failed. */
    Decoder,

    /** The manifest or the container could not be parsed. */
    Parsing,

    Unknown,
}

sealed interface RetryDecision {
    data class RetryAfter(val delayMs: Long, val attempt: Int) : RetryDecision
    data object SeekToLiveEdge : RetryDecision
    data class Fail(val message: String, val canRetry: Boolean) : RetryDecision
}

/**
 * Decides what happens after a playback error. Network errors back off exponentially with jitter, so a CDN
 * outage is not followed by every client retrying at the same second; a live stream that fell behind its window
 * jumps back to the live edge; the rest fail with a message the viewer can act on.
 *
 * Call [onRecovered] once playback is running again, so the next outage starts from a short delay.
 */
class RetryPolicy(
    private val maxNetworkAttempts: Int = 5,
    private val baseDelayMs: Long = 1_000,
    private val maxDelayMs: Long = 16_000,
    private val jitter: Double = 0.2,
    private val random: Random = Random.Default,
) {
    private var networkAttempts = 0
    private var licenseAttempts = 0

    fun onError(kind: ErrorKind): RetryDecision = when (kind) {
        ErrorKind.Network -> network()
        ErrorKind.BehindLiveWindow -> RetryDecision.SeekToLiveEdge
        ErrorKind.DrmLicense -> license()
        ErrorKind.HttpClient -> RetryDecision.Fail("The stream is not available.", canRetry = true)
        ErrorKind.DrmUnsupported -> RetryDecision.Fail(
            "This device cannot play protected content at the quality required.",
            canRetry = false,
        )
        ErrorKind.Decoder -> RetryDecision.Fail("This device cannot decode the stream.", canRetry = false)
        ErrorKind.Parsing -> RetryDecision.Fail("The stream is damaged.", canRetry = true)
        ErrorKind.Unknown -> RetryDecision.Fail("Playback failed.", canRetry = true)
    }

    fun onRecovered() {
        networkAttempts = 0
        licenseAttempts = 0
    }

    private fun network(): RetryDecision {
        if (networkAttempts >= maxNetworkAttempts) {
            return RetryDecision.Fail("Check your connection and try again.", canRetry = true)
        }
        val exponential = min(maxDelayMs, baseDelayMs shl networkAttempts)
        val spread = (exponential * jitter).toLong()
        val delay = if (spread == 0L) exponential else exponential + random.nextLong(-spread, spread + 1)
        networkAttempts++
        return RetryDecision.RetryAfter(delay.coerceAtLeast(0), networkAttempts)
    }

    /** License servers drop the odd request; one retry, then give up so the viewer is not left waiting. */
    private fun license(): RetryDecision {
        if (licenseAttempts >= 1) {
            return RetryDecision.Fail("The license for this title could not be obtained.", canRetry = true)
        }
        licenseAttempts++
        return RetryDecision.RetryAfter(baseDelayMs, licenseAttempts)
    }
}
