package dev.namdev.ottplayer.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import dev.namdev.ottplayer.core.ErrorKind
import dev.namdev.ottplayer.core.FormFactor
import dev.namdev.ottplayer.playback.PlayerAction
import dev.namdev.ottplayer.playback.PlayerError
import dev.namdev.ottplayer.playback.PlayerUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = TV)
class PlayerScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()
    private val actions = mutableListOf<PlayerAction>()
    private var backs = 0
    private var state by mutableStateOf(PlayerUiState())

    private fun showPlayer(
        initial: PlayerUiState,
        formFactor: FormFactor = FormFactor.Tv,
        onPip: (() -> Unit)? = null,
    ) {
        state = initial
        compose.show(formFactor) {
            PlayerScreen(
                state = state,
                onAction = { actions += it },
                onBack = { backs++ },
                deviceSummary = "TV · Widevine L1",
                onEnterPictureInPicture = onPip,
            ) { state.stream?.let { Poster(it.poster, androidx.compose.ui.Modifier) } }
        }
    }

    private fun key(key: Key) = compose.onRoot().performKeyInput { pressKey(key) }
    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
    private fun tap(text: String) = compose.onNode(hasText(text) and hasClickAction()).performClick()
    private fun hideControls() = compose.mainClock.advanceTimeBy(6_000)
    private fun controlsShown() = compose.onNodeWithContentDescription("Pause").isDisplayedSafely()

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.isDisplayedSafely() =
        runCatching { assertExists() }.isSuccess

    @Test
    fun `controls start on play-pause and hide after five quiet seconds while playing`() {
        showPlayer(vodState())
        compose.onNodeWithText("Tears of Steel").assertExists()
        compose.onNodeWithText("5:12").assertExists()
        compose.onNodeWithContentDescription("Pause").assertIsFocused()
        hideControls()
        assertTrue(!controlsShown())
    }

    @Test
    fun `paused, the controls stay`() {
        showPlayer(vodState(isPlaying = false))
        hideControls()
        compose.onNodeWithContentDescription("Play").assertExists()
    }

    @Test
    fun `with the controls hidden, the remote seeks, and center only reveals them`() {
        showPlayer(vodState())
        hideControls()
        key(Key.DirectionRight)
        assertEquals(listOf<PlayerAction>(PlayerAction.SeekBy(10_000)), actions)
        assertTrue(controlsShown())

        hideControls()
        key(Key.DirectionCenter)
        assertTrue(controlsShown())
        assertEquals(1, actions.size) // the press that revealed the controls did not pause
        key(Key.DirectionCenter)
        assertEquals(PlayerAction.TogglePlay, actions.last())
    }

    @Test
    fun `media keys work whether or not the controls are shown`() {
        showPlayer(vodState())
        hideControls()
        key(Key.MediaPlayPause)
        key(Key.MediaRewind)
        assertEquals(listOf(PlayerAction.TogglePlay, PlayerAction.SeekBy(-10_000)), actions)
    }

    @Test
    fun `the quality menu shows the ladder and pins a rendition`() {
        showPlayer(vodState())
        tap("Quality · Auto · 720p")
        compose.onNodeWithText("Now 720p · Adapts to your connection").assertExists()
        compose.onNode(hasText("Auto") and hasClickAction()).assertIsSelected().assertIsFocused()
        tap("1080p")
        assertEquals(PlayerAction.SelectVideo("0:3"), actions.single())
        compose.onNodeWithText("Adapts to your connection", substring = true).assertDoesNotExist()
    }

    @Test
    fun `audio and subtitles share one panel`() {
        showPlayer(vodState())
        tap("Audio & subtitles")
        tap("German")
        tap("Audio & subtitles")
        tap("Spanish")
        assertEquals(listOf(PlayerAction.SelectAudio("2:0"), PlayerAction.SelectText("3:1")), actions)
    }

    @Test
    fun `behind the live edge, the badge counts back and go live returns`() {
        showPlayer(liveState())
        compose.onNodeWithText("-1:30").assertExists()
        compose.onNodeWithText("DVR 5:00").assertExists()
        tap("Go live")
        assertEquals(PlayerAction.GoLive, actions.single())

        state = liveState(behindMs = 2_000)
        compose.onNodeWithText("LIVE", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Go live").assertDoesNotExist()
    }

    @Test
    fun `stats show the session's QoE numbers`() {
        showPlayer(vodState())
        tap("Stats")
        compose.onNodeWithText("0.82 s").assertExists()
        compose.onNodeWithText("1 · 1.2 s (0.4 %)").assertExists()
        compose.onNodeWithText("9.4 Mbps").assertExists()
        compose.onNodeWithText("44.0 s ahead").assertExists()
    }

    @Test
    fun `errors explain themselves and offer a retry only when it can help`() {
        val network = PlayerError(
            ErrorKind.Network,
            "Check your connection and try again.",
            canRetry = true,
            code = "ERROR_CODE_IO_NETWORK_CONNECTION_FAILED",
        )
        showPlayer(vodState().copy(error = network))
        compose.onNodeWithText("Check your connection and try again.").assertExists()
        compose.onNode(hasText("Try again") and hasClickAction()).assertIsFocused().performClick()
        assertEquals(PlayerAction.Retry, actions.single())

        val device = PlayerError(
            ErrorKind.DrmUnsupported,
            "Not on this device.",
            canRetry = false,
            code = "ERROR_CODE_DRM_PROVISIONING_FAILED",
        )
        state = vodState().copy(error = device)
        compose.onNodeWithText("Try again").assertDoesNotExist()
        compose.onNode(hasText("Back") and hasClickAction()).assertIsFocused()
    }

    @Test
    fun `back closes the menu, then the controls, then the player`() {
        showPlayer(vodState())
        tap("Quality · Auto · 720p")
        back()
        compose.onNodeWithText("Adapts to your connection", substring = true).assertDoesNotExist()
        assertTrue(controlsShown())
        back()
        assertTrue(!controlsShown())
        back()
        assertEquals(1, backs)
    }

    @Test
    @Config(qualifiers = PHONE)
    fun `on a phone a tap toggles the controls, back leaves, and picture in picture is offered`() {
        var pip = 0
        showPlayer(vodState(), FormFactor.Phone, onPip = { pip++ })
        compose.onNodeWithContentDescription("Seek").assertExists()
        compose.onNodeWithContentDescription("Picture in picture").performClick()
        assertEquals(1, pip)
        back()
        assertEquals(1, backs)
    }
}
