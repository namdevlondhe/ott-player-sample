package dev.namdev.ottplayer.core

import dev.namdev.ottplayer.core.RetryDecision.Fail
import dev.namdev.ottplayer.core.RetryDecision.RetryAfter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RetryPolicyTest {

    @Test
    fun `network errors back off exponentially up to a cap, then fail`() {
        val policy = RetryPolicy(maxNetworkAttempts = 6, jitter = 0.0)
        val delays = List(6) { (policy.onError(ErrorKind.Network) as RetryAfter).delayMs }
        assertEquals(listOf(1_000L, 2_000, 4_000, 8_000, 16_000, 16_000), delays)
        assertTrue((policy.onError(ErrorKind.Network) as Fail).canRetry)
    }

    @Test
    fun `jitter spreads clients around the nominal delay`() {
        val delays = List(200) {
            (RetryPolicy(random = Random(it)).onError(ErrorKind.Network) as RetryAfter).delayMs
        }
        assertTrue(delays.all { it in 800..1_200 })
        assertTrue(delays.distinct().size > 50)
    }

    @Test
    fun `recovery resets the back-off`() {
        val policy = RetryPolicy(jitter = 0.0)
        repeat(3) { policy.onError(ErrorKind.Network) }
        policy.onRecovered()
        assertEquals(RetryAfter(1_000, 1), policy.onError(ErrorKind.Network))
    }

    @Test
    fun `falling behind a live window jumps to the live edge, every time`() {
        val policy = RetryPolicy()
        repeat(10) { assertEquals(RetryDecision.SeekToLiveEdge, policy.onError(ErrorKind.BehindLiveWindow)) }
    }

    @Test
    fun `a license failure is retried once`() {
        val policy = RetryPolicy()
        assertTrue(policy.onError(ErrorKind.DrmLicense) is RetryAfter)
        assertTrue(policy.onError(ErrorKind.DrmLicense) is Fail)
    }

    @Test
    fun `device limits are final, so no retry button is offered`() {
        val policy = RetryPolicy()
        assertFalse((policy.onError(ErrorKind.DrmUnsupported) as Fail).canRetry)
        assertFalse((policy.onError(ErrorKind.Decoder) as Fail).canRetry)
        assertTrue((policy.onError(ErrorKind.HttpClient) as Fail).canRetry)
    }
}
