package dev.namdev.ottplayer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveWindowTest {

    // A five-minute DVR window whose live edge is three segments (6 s) behind the newest one.
    private fun at(positionMs: Long) = LiveWindow(windowDurationMs = 300_000, liveEdgeMs = 294_000, positionMs)

    @Test
    fun `near the edge is live, further back shows how far behind`() {
        assertEquals("LIVE", at(294_000).label)
        assertEquals("LIVE", at(290_000).label) // drift while buffering
        assertEquals("-1:23", at(294_000 - 83_000).label)
        assertFalse(at(200_000).atLiveEdge)
    }

    @Test
    fun `seeks stay inside the window`() {
        assertEquals(294_000, at(0).clamp(400_000))
        assertEquals(0, at(0).clamp(-5_000))
        assertEquals(1f, at(294_000).progress)
        assertEquals(0.5f, at(147_000).progress)
    }

    @Test
    fun `a short window is live only, a long one has DVR`() {
        assertFalse(LiveWindow(12_000, 6_000, 6_000).hasDvr)
        assertTrue(at(0).hasDvr)
    }

    @Test
    fun `times are formatted like a player`() {
        assertEquals("0:00", formatTime(-1))
        assertEquals("4:05", formatTime(245_900))
        assertEquals("1:02:03", formatTime(3_723_000))
    }
}
