package dev.namdev.ottplayer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QoeTrackerTest {

    private val qoe = QoeTracker()

    /** Request at 0, buffer, first frame at 800 ms, playing from then on. */
    private fun started() = qoe.apply {
        onPlayRequested(0)
        onBufferingStarted(10)
        onFirstFrame(800)
        onBufferingEnded(800)
        onPlayingChanged(true, 800)
    }

    @Test
    fun `start-up time runs from the request to the first frame and is not a rebuffer`() {
        assertNull(qoe.report(0).startupMs)
        val report = started().report(5_800)
        assertEquals(800L, report.startupMs)
        assertEquals(0, report.rebufferCount)
        assertEquals(5_000, report.watchMs)
    }

    @Test
    fun `stalls count as rebuffers, seeks do not`() {
        started()
        qoe.onBufferingStarted(10_000); qoe.onBufferingEnded(12_000); qoe.onPlayingChanged(true, 12_000)
        qoe.onSeek(); qoe.onBufferingStarted(20_000); qoe.onBufferingEnded(21_000); qoe.onPlayingChanged(true, 21_000)
        val report = qoe.report(30_000)
        assertEquals(1, report.rebufferCount)
        assertEquals(2_000, report.rebufferMs)
        assertEquals(26_200, report.watchMs) // 0.8–10 s, 12–20 s, 21–30 s
        assertEquals(2_000.0 / 28_200, report.rebufferRatio, 1e-9)
    }

    @Test
    fun `an ongoing stall already shows in the report`() {
        started()
        qoe.onBufferingStarted(10_000)
        assertEquals(1, qoe.report(13_000).rebufferCount)
        assertEquals(3_000, qoe.report(13_000).rebufferMs)
    }

    @Test
    fun `pauses are not watch time`() {
        started()
        qoe.onPlayingChanged(false, 2_000)
        qoe.onPlayingChanged(true, 60_000)
        assertEquals(2_200, qoe.report(61_000).watchMs)
    }

    @Test
    fun `quality switches, bandwidth, dropped frames and errors are counted`() {
        started()
        qoe.onVideoFormat(480, 1_000_000)
        qoe.onVideoFormat(720, 2_400_000)
        qoe.onVideoFormat(720, 2_400_000)
        qoe.onVideoFormat(1080, 4_800_000)
        qoe.onBandwidthEstimate(9_000_000)
        qoe.onDroppedFrames(3); qoe.onDroppedFrames(2)
        qoe.onError()
        val report = qoe.report(1_000)
        assertEquals(2, report.qualitySwitches)
        assertEquals(1080, report.currentHeight)
        assertEquals(9_000_000L, report.bandwidthEstimate)
        assertEquals(5, report.droppedFrames)
        assertEquals(1, report.errors)
    }

    @Test
    fun `a new play request starts a new session`() {
        started()
        qoe.onError()
        qoe.onPlayRequested(100_000)
        assertNull(qoe.report(100_000).startupMs)
        assertEquals(0, qoe.report(100_000).errors)
    }
}
