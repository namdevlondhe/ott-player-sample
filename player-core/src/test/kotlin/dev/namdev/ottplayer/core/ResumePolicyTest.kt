package dev.namdev.ottplayer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumePolicyTest {

    private val vod = Stream("film", "Film", format = StreamFormat.Dash, uri = "https://x/a.mpd", poster = "p")
    private val live = vod.copy(id = "channel", live = true)
    private val policy = ResumePolicy(InMemoryResumeStore())

    @Test
    fun `a title continues where it was left`() {
        policy.onProgress(vod, 600_000, 3_600_000)
        assertEquals(600_000, policy.startPosition(vod))
        assertTrue(policy.hasProgress(vod))
    }

    @Test
    fun `the first seconds are not saved and the credits count as finished`() {
        policy.onProgress(vod, 5_000, 3_600_000)
        assertEquals(0, policy.startPosition(vod))
        policy.onProgress(vod, 1_800_000, 3_600_000)
        policy.onProgress(vod, 3_500_000, 3_600_000)
        assertEquals(0, policy.startPosition(vod))
        assertFalse(policy.hasProgress(vod))
    }

    @Test
    fun `live streams always start at the live edge`() {
        policy.onProgress(live, 120_000, 300_000)
        assertEquals(0, policy.startPosition(live))
    }
}
