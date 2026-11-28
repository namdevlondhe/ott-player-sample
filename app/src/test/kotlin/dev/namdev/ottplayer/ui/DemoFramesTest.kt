package dev.namdev.ottplayer.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.github.takahirom.roborazzi.captureRoboImage
import dev.namdev.ottplayer.core.ErrorKind
import dev.namdev.ottplayer.core.FormFactor
import dev.namdev.ottplayer.core.RetryDecision
import dev.namdev.ottplayer.playback.PlayerError
import dev.namdev.ottplayer.playback.PlayerUiState
import dev.namdev.ottplayer.stream
import dev.namdev.ottplayer.testCatalog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A scripted tour on a TV, rendered one frame per step on the JVM. `./gradlew :app:recordRoborazziDebug` writes the
 * frames; `scripts/make_demo_gif.py` turns them into docs/demo.gif. The poster stands in for the video picture,
 * which needs a real decoder. A plain test run checks the tour still works.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class DemoFramesTest {

    @get:Rule
    val compose = createComposeRule()
    private var frame = 0
    private var player by mutableStateOf<PlayerUiState?>(null)

    private fun capture() {
        compose.waitForIdle()
        frame++
        compose.onRoot().captureRoboImage("build/demo-frames/frame-%02d.png".format(frame))
    }

    private fun key(key: Key) = compose.onRoot().performKeyInput { pressKey(key) }
    private fun tap(text: String) = compose.onNode(hasText(text) and hasClickAction()).performClick()

    private fun showApp(formFactor: FormFactor) = compose.show(formFactor) {
        val state = player
        if (state == null) {
            CatalogScreen(testCatalog, "Widevine L1 · HDCP v2.2", onPlay = {})
        } else {
            key(state.stream?.id) {
                PlayerScreen(state, onAction = {}, onBack = {}, deviceSummary = "TV · Widevine L1") {
                    state.stream?.let { Poster(it.poster, Modifier.fillMaxSize()) }
                }
            }
        }
    }

    @Test
    @Config(qualifiers = TV)
    fun tour() {
        showApp(FormFactor.Tv)
        capture() // home: the first card has focus, the hero shows it
        key(Key.DirectionRight); capture() // the hero follows the D-pad
        key(Key.DirectionLeft); key(Key.DirectionDown); capture() // live row
        key(Key.DirectionDown); capture() // protected row

        player = vodState(); capture() // VOD with controls; focus on pause
        tap("Quality · Auto · 720p"); capture() // the ladder from the manifest
        tap("Auto")
        tap("Audio & subtitles"); capture() // audio languages and subtitles
        tap("Off")
        tap("Stats"); compose.mainClock.advanceTimeBy(6_000); capture() // stats for nerds, controls hidden

        player = liveState(); capture() // 1:30 behind the live edge of a 5-minute DVR window
        player = liveState().copy(reconnecting = RetryDecision.RetryAfter(4_000, 3), isPlaying = false); capture()
        player = PlayerUiState(
            stream = stream("tears-dash-widevine-hevc"),
            error = PlayerError(
                ErrorKind.DrmUnsupported,
                "This device cannot play protected content at the quality required.",
                canRetry = false,
                code = "ERROR_CODE_DRM_DISALLOWED_OPERATION",
            ),
        )
        capture() // a device limit: no retry button, a clear reason
    }

    @Test
    @Config(qualifiers = TV)
    fun tvScreenshot() {
        player = vodState()
        showApp(FormFactor.Tv)
        compose.onRoot().captureRoboImage("../docs/screenshot-tv-player.png")
    }

    @Test
    @Config(qualifiers = PHONE_PORTRAIT)
    fun phoneCatalog() {
        showApp(FormFactor.Phone)
        compose.onRoot().captureRoboImage("../docs/screenshot-phone-home.png")
    }

    @Test
    @Config(qualifiers = PHONE)
    fun phonePlayer() {
        player = liveState()
        showApp(FormFactor.Phone)
        compose.onRoot().captureRoboImage("../docs/screenshot-phone-live.png")
    }
}
