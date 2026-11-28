package dev.namdev.ottplayer.core

/** Keys of a TV remote (and a phone's media keys), independent of Android key codes. */
enum class RemoteKey { Center, Up, Down, Left, Right, Back, PlayPause, Play, Pause, FastForward, Rewind }

sealed interface PlayerCommand {
    data object TogglePlay : PlayerCommand
    data object Play : PlayerCommand
    data object Pause : PlayerCommand
    data class SeekBy(val deltaMs: Long) : PlayerCommand
}

/**
 * Whether the player's controls are on screen, and what a remote key does with them. The rules of a TV player:
 *
 * - with the controls hidden, left/right seek straight away and bring up the seek bar; center, up and down only
 *   bring the controls up, so a key press never activates a button the viewer could not see;
 * - with the controls shown, the focus system moves between buttons, and back hides the controls;
 * - media keys always work;
 * - holding left/right seeks further the longer it is held;
 * - the controls hide themselves after a few seconds while playing, unless a menu is open.
 */
data class ControlsState(
    val visible: Boolean = true,
    val lastInteractionMs: Long = 0,
    val menuOpen: Boolean = false,
) {
    data class KeyResult(val state: ControlsState, val command: PlayerCommand?, val consumed: Boolean)

    fun onKey(key: RemoteKey, repeatCount: Int, nowMs: Long): KeyResult {
        val shown = copy(visible = true, lastInteractionMs = nowMs)
        val seek = seekStep(repeatCount)
        return when (key) {
            RemoteKey.PlayPause -> KeyResult(shown, PlayerCommand.TogglePlay, consumed = true)
            RemoteKey.Play -> KeyResult(shown, PlayerCommand.Play, consumed = true)
            RemoteKey.Pause -> KeyResult(shown, PlayerCommand.Pause, consumed = true)
            RemoteKey.FastForward -> KeyResult(shown, PlayerCommand.SeekBy(seek), consumed = true)
            RemoteKey.Rewind -> KeyResult(shown, PlayerCommand.SeekBy(-seek), consumed = true)
            RemoteKey.Back -> when {
                menuOpen -> KeyResult(shown.copy(menuOpen = false), null, consumed = true)
                visible -> KeyResult(copy(visible = false), null, consumed = true)
                else -> KeyResult(this, null, consumed = false)
            }
            RemoteKey.Left, RemoteKey.Right -> if (visible) {
                KeyResult(shown, null, consumed = false)
            } else {
                KeyResult(shown, PlayerCommand.SeekBy(if (key == RemoteKey.Left) -seek else seek), consumed = true)
            }
            RemoteKey.Center, RemoteKey.Up, RemoteKey.Down -> KeyResult(shown, null, consumed = !visible)
        }
    }

    /** A touch or any other interaction that should keep the controls up. */
    fun touched(nowMs: Long) = copy(visible = true, lastInteractionMs = nowMs)

    /** The state after [AUTO_HIDE_MS] without interaction: hidden while playing, unless a menu is open. */
    fun afterQuietPeriod(playing: Boolean): ControlsState =
        if (visible && playing && !menuOpen) copy(visible = false) else this

    companion object {
        const val AUTO_HIDE_MS = 5_000L

        /** 10 s per press; 30 s once a key has been held for a moment; a minute after that. */
        fun seekStep(repeatCount: Int): Long = when {
            repeatCount < HELD_REPEATS -> SHORT_SEEK_MS
            repeatCount < LONG_HELD_REPEATS -> MEDIUM_SEEK_MS
            else -> LONG_SEEK_MS
        }

        private const val HELD_REPEATS = 5
        private const val LONG_HELD_REPEATS = 15
        private const val SHORT_SEEK_MS = 10_000L
        private const val MEDIUM_SEEK_MS = 30_000L
        private const val LONG_SEEK_MS = 60_000L
    }
}
