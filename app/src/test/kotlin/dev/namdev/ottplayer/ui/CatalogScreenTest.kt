package dev.namdev.ottplayer.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import dev.namdev.ottplayer.core.FormFactor
import dev.namdev.ottplayer.core.Stream
import dev.namdev.ottplayer.testCatalog
import org.junit.Assert.assertEquals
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
class CatalogScreenTest {

    @get:Rule
    val compose = createComposeRule()
    private val played = mutableListOf<Stream>()

    private fun showCatalog(formFactor: FormFactor, continueLabel: (Stream) -> String? = { null }) =
        compose.show(formFactor) {
            CatalogScreen(testCatalog, "Widevine L3", onPlay = { played += it }, continueLabel = continueLabel)
        }

    private fun key(key: Key) = compose.onRoot().performKeyInput { pressKey(key) }

    @Test
    @Config(qualifiers = PHONE_PORTRAIT)
    fun `on a phone the hero plays the first title and cards are tapped`() {
        showCatalog(FormFactor.Phone)
        compose.onNode(hasText("Play") and hasClickAction()).performClick()
        compose.onNodeWithContentDescription("Tears of Steel (HLS)").performClick()
        assertEquals(listOf("tears-dash", "tears-hls"), played.map { it.id })
    }

    @Test
    fun `on a TV the first card has focus and the hero follows the D-pad`() {
        showCatalog(FormFactor.Tv)
        compose.onNodeWithContentDescription("Tears of Steel").assertIsFocused()

        key(Key.DirectionRight)
        compose.onNodeWithContentDescription("Tears of Steel (HLS)").assertIsFocused()
        compose.onNodeWithText("The same film as HLS", substring = true).assertExists()

        key(Key.DirectionDown) // the card below, in the live row
        compose.onNodeWithContentDescription("Live Test Channel").assertIsFocused()
        compose.onNodeWithText("A 24/7 live HLS test channel", substring = true).assertExists()
        key(Key.DirectionCenter)
        assertEquals("akamai-hls-live", played.single().id)
    }

    @Test
    fun `titles with progress offer to continue`() {
        showCatalog(FormFactor.Phone) { if (it.id == "tears-dash") "Continue from 5:12" else null }
        compose.onNode(hasText("Continue") and hasClickAction()).assertExists()
        // On the hero and on the card.
        compose.onAllNodesWithText("Continue from 5:12", useUnmergedTree = true).assertCountEquals(2)
    }
}
