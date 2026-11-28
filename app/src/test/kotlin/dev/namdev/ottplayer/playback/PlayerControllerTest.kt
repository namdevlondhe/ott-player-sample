package dev.namdev.ottplayer.playback

import android.content.Context
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.test.utils.TestExoPlayerBuilder
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import androidx.test.core.app.ApplicationProvider
import dev.namdev.ottplayer.core.ErrorKind
import dev.namdev.ottplayer.core.InMemoryResumeStore
import dev.namdev.ottplayer.core.ResumePolicy
import dev.namdev.ottplayer.core.RetryPolicy
import dev.namdev.ottplayer.core.Stream
import dev.namdev.ottplayer.stream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** A real ExoPlayer on Robolectric: fake media for the happy path, a refused connection for the network errors. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlayerControllerTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store = InMemoryResumeStore()
    private val controllers = mutableListOf<PlayerController>()

    private fun controller(
        sources: MediaSource.Factory = FakeSources(),
        retry: RetryPolicy = RetryPolicy(),
        mediaItem: (Stream) -> MediaItem = Stream::toMediaItem,
    ): PlayerController {
        val player: ExoPlayer = TestExoPlayerBuilder(context).setMediaSourceFactory(sources).build()
        return PlayerController(player, scope, ResumePolicy(store), retry, mediaItem = mediaItem)
            .also { controllers += it }
    }

    /** Media3 delivers onEvents through a message on the application looper; run it. */
    private fun settle() = shadowOf(Looper.getMainLooper()).idle()

    @After
    fun tearDown() {
        controllers.forEach { runCatching { it.release() } }
        scope.cancel()
    }

    @Test
    fun `opening a stream plays it and publishes position, duration and QoE`() {
        val controller = controller()
        controller.open(stream("tears-dash"))
        assertTrue(controller.state.value.buffering)

        TestPlayerRunHelper.runUntilPlaybackState(controller.player, Player.STATE_READY)
        settle()
        val state = controller.state.value
        assertTrue(state.isPlaying)
        assertFalse(state.buffering)
        assertTrue(state.durationMs > 0)
        assertNull(state.live)
        assertNotNull(state.qoe)
        assertEquals("tears-dash", state.stream!!.id)
    }

    @Test
    fun `seeks are kept inside the media, and pause saves the position for next time`() {
        val controller = controller()
        val film = stream("tears-dash")
        controller.open(film)
        TestPlayerRunHelper.runUntilPlaybackState(controller.player, Player.STATE_READY)
        settle()

        controller.dispatch(PlayerAction.SeekBy(-60_000))
        assertEquals(0, controller.player.currentPosition)
        controller.dispatch(PlayerAction.SeekTo(Long.MAX_VALUE))
        assertTrue(controller.player.currentPosition >= controller.player.duration - 1) // the player stops 1 ms short

        // Paused first, so the position stays exactly where the seek put it.
        controller.dispatch(PlayerAction.Pause)
        controller.dispatch(PlayerAction.SeekTo(controller.player.duration / 2))
        TestPlayerRunHelper.runUntilPendingCommandsAreFullyHandled(controller.player)
        settle()
        assertEquals(controller.player.duration / 2, ResumePolicy(store).startPosition(film))

        val again = controller()
        again.open(film)
        assertEquals(controller.player.duration / 2, again.player.currentPosition)
    }

    @Test
    fun `a live stream reports its DVR window, seeks inside it and goes back to live`() {
        val controller = controller(sources = FakeSources(liveWindowMs = 300_000))
        controller.open(stream("testcard-dash-live"))
        TestPlayerRunHelper.runUntilPlaybackState(controller.player, Player.STATE_READY)
        settle()

        val live = controller.state.value.live!!
        assertTrue(live.atLiveEdge)
        assertTrue(live.hasDvr)
        assertEquals(300_000, live.windowDurationMs)

        controller.dispatch(PlayerAction.SeekBy(-90_000))
        assertEquals(90_000.0, controller.state.value.live!!.behindLiveMs.toDouble(), 1_000.0)
        controller.dispatch(PlayerAction.SeekBy(10 * 60_000)) // past the edge: lands on the edge
        assertTrue(controller.state.value.live!!.atLiveEdge)

        controller.dispatch(PlayerAction.SeekTo(0))
        assertFalse(controller.state.value.live!!.atLiveEdge)
        controller.dispatch(PlayerAction.GoLive)
        assertTrue(controller.state.value.live!!.atLiveEdge)
    }

    @Test
    fun `a network error backs off and retries, then gives up with a message`() {
        // Nothing listens on port 9 of the loopback address, so every request is refused straight away.
        val refused = { s: Stream -> s.copy(uri = "http://127.0.0.1:9/stream.mp4").toMediaItem() }
        val controller = controller(
            sources = DefaultMediaSourceFactory(context),
            retry = RetryPolicy(maxNetworkAttempts = 1, baseDelayMs = 50, jitter = 0.0),
            mediaItem = refused,
        )
        controller.open(stream("screens-mp4"))

        TestPlayerRunHelper.runUntilError(controller.player)
        settle()
        val reconnecting = controller.state.value.reconnecting
        assertEquals(1, reconnecting?.attempt)
        assertEquals(50L, reconnecting?.delayMs)

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(60)) // the back-off, then prepare() again
        TestPlayerRunHelper.runUntilError(controller.player)
        settle()
        val error = controller.state.value.error!!
        assertEquals(ErrorKind.Network, error.kind)
        assertTrue(error.canRetry)
        assertEquals("ERROR_CODE_IO_NETWORK_CONNECTION_FAILED", error.code)
        assertNull(controller.state.value.reconnecting)
        assertEquals(2, controller.state.value.qoe!!.errors)
    }
}
