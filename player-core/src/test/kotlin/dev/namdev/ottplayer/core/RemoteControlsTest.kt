package dev.namdev.ottplayer.core

import dev.namdev.ottplayer.core.PlayerCommand.SeekBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteControlsTest {

    private val hidden = ControlsState(visible = false)
    private val shown = ControlsState(visible = true)

    @Test
    fun `with the controls hidden, left and right seek and show the seek bar`() {
        val result = hidden.onKey(RemoteKey.Right, repeatCount = 0, nowMs = 100)
        assertEquals(SeekBy(10_000), result.command)
        assertTrue(result.consumed)
        assertTrue(result.state.visible)
        assertEquals(SeekBy(-10_000), hidden.onKey(RemoteKey.Left, 0, 0).command)
    }

    @Test
    fun `center only reveals hidden controls, it does not press an invisible button`() {
        val result = hidden.onKey(RemoteKey.Center, 0, 0)
        assertNull(result.command)
        assertTrue(result.consumed)
        assertTrue(result.state.visible)
        assertFalse(shown.onKey(RemoteKey.Center, 0, 0).consumed) // now the focused button gets it
    }

    @Test
    fun `with the controls shown, arrows move focus`() {
        val result = shown.onKey(RemoteKey.Left, 0, 50)
        assertNull(result.command)
        assertFalse(result.consumed)
        assertEquals(50, result.state.lastInteractionMs)
    }

    @Test
    fun `back closes a menu, then the controls, then leaves the player`() {
        val menu = shown.copy(menuOpen = true).onKey(RemoteKey.Back, 0, 0)
        assertFalse(menu.state.menuOpen)
        assertTrue(menu.state.visible)
        val controls = menu.state.onKey(RemoteKey.Back, 0, 0)
        assertFalse(controls.state.visible)
        assertTrue(controls.consumed)
        assertFalse(controls.state.onKey(RemoteKey.Back, 0, 0).consumed)
    }

    @Test
    fun `media keys always act, and holding a key seeks further`() {
        assertEquals(PlayerCommand.TogglePlay, shown.onKey(RemoteKey.PlayPause, 0, 0).command)
        assertEquals(PlayerCommand.Pause, hidden.onKey(RemoteKey.Pause, 0, 0).command)
        assertEquals(SeekBy(30_000), shown.onKey(RemoteKey.FastForward, 5, 0).command)
        assertEquals(SeekBy(-60_000), hidden.onKey(RemoteKey.Left, 20, 0).command)
    }

    @Test
    fun `quiet controls hide while playing, not while paused or in a menu`() {
        assertFalse(shown.afterQuietPeriod(playing = true).visible)
        assertTrue(shown.afterQuietPeriod(playing = false).visible)
        assertTrue(shown.copy(menuOpen = true).afterQuietPeriod(playing = true).visible)
    }
}
