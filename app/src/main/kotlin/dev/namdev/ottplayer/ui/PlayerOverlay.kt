package dev.namdev.ottplayer.ui

import android.view.KeyEvent
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.namdev.ottplayer.core.ControlsState
import dev.namdev.ottplayer.core.FormFactor
import dev.namdev.ottplayer.core.PlayerCommand
import dev.namdev.ottplayer.core.RemoteKey
import dev.namdev.ottplayer.playback.PlayerAction

enum class PlayerMenu { Quality, Tracks }

/**
 * What is drawn over the video (controls, a menu, the stats) and what remote keys and back do to it. The rules
 * themselves live in [ControlsState]; this holds the Compose state and the Android key codes.
 */
@Stable
class PlayerOverlay(private val formFactor: FormFactor, private val now: () -> Long) {
    var controls by mutableStateOf(ControlsState(visible = true, lastInteractionMs = now()))
        private set
    var menu by mutableStateOf<PlayerMenu?>(null)
        private set
    var statsShown by mutableStateOf(false)
        private set

    fun openMenu(next: PlayerMenu?) {
        menu = next
        controls = controls.copy(visible = true, menuOpen = next != null, lastInteractionMs = now())
    }

    fun touched() {
        controls = controls.touched(now())
    }

    /** A tap on the picture: closes a menu, or shows/hides the controls. */
    fun tapped() {
        when {
            menu != null -> openMenu(null)
            controls.visible -> controls = controls.copy(visible = false)
            else -> touched()
        }
    }

    fun toggleStats() {
        touched()
        statsShown = !statsShown
    }

    fun afterQuietPeriod(playing: Boolean) {
        controls = controls.afterQuietPeriod(playing)
    }

    /** True when the key was used; the player command it maps to, if any, goes to [onCommand]. */
    fun onKey(keyCode: Int, repeatCount: Int, onCommand: (PlayerAction) -> Unit): Boolean {
        val key = remoteKey(keyCode) ?: return false
        // Inside a menu the arrows and center belong to the menu.
        if (menu != null && key !in MediaKeys) return false
        val result = controls.onKey(key, repeatCount, now())
        controls = result.state
        result.command?.let { onCommand(it.toAction()) }
        return result.consumed
    }

    /** Back closes a menu, then (on a TV) the controls; false means the player itself should close. */
    fun onBack(): Boolean {
        if (menu != null) {
            openMenu(null)
            return true
        }
        if (formFactor == FormFactor.Phone) return false
        val result = controls.onKey(RemoteKey.Back, 0, now())
        controls = result.state
        return result.consumed
    }

    private companion object {
        val MediaKeys = setOf(
            RemoteKey.PlayPause,
            RemoteKey.Play,
            RemoteKey.Pause,
            RemoteKey.FastForward,
            RemoteKey.Rewind,
        )

        /** Back is left to the back dispatcher: gesture navigation sends no key event. */
        fun remoteKey(code: Int): RemoteKey? = when (code) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> RemoteKey.Center
            KeyEvent.KEYCODE_DPAD_UP -> RemoteKey.Up
            KeyEvent.KEYCODE_DPAD_DOWN -> RemoteKey.Down
            KeyEvent.KEYCODE_DPAD_LEFT -> RemoteKey.Left
            KeyEvent.KEYCODE_DPAD_RIGHT -> RemoteKey.Right
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_SPACE -> RemoteKey.PlayPause
            KeyEvent.KEYCODE_MEDIA_PLAY -> RemoteKey.Play
            KeyEvent.KEYCODE_MEDIA_PAUSE -> RemoteKey.Pause
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> RemoteKey.FastForward
            KeyEvent.KEYCODE_MEDIA_REWIND -> RemoteKey.Rewind
            else -> null
        }

        fun PlayerCommand.toAction(): PlayerAction = when (this) {
            PlayerCommand.TogglePlay -> PlayerAction.TogglePlay
            PlayerCommand.Play -> PlayerAction.Play
            PlayerCommand.Pause -> PlayerAction.Pause
            is PlayerCommand.SeekBy -> PlayerAction.SeekBy(deltaMs)
        }
    }
}
