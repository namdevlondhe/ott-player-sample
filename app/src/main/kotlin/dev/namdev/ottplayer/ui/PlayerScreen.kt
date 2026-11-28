package dev.namdev.ottplayer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dev.namdev.ottplayer.core.ControlsState
import dev.namdev.ottplayer.playback.PlayerAction
import dev.namdev.ottplayer.playback.PlayerUiState
import kotlinx.coroutines.delay

/**
 * The full-screen player. [surface] draws the video (a `PlayerView` in the app, a poster in tests); everything on
 * top of it is Compose and works with touch and with a TV remote.
 */
@Composable
fun PlayerScreen(
    state: PlayerUiState,
    onAction: (PlayerAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    deviceSummary: String = "",
    inPictureInPicture: Boolean = false,
    onEnterPictureInPicture: (() -> Unit)? = null,
    now: () -> Long = { System.nanoTime() / 1_000_000 },
    surface: @Composable () -> Unit,
) {
    val formFactor = LocalFormFactor.current
    val overlay = remember(formFactor) { PlayerOverlay(formFactor, now) }
    val controls = overlay.controls
    val menu = overlay.menu
    val error = state.error
    val rootFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }

    ControlsEffects(overlay, state, inPictureInPicture, rootFocus, playFocus)

    BackHandler { if (!overlay.onBack()) onBack() }

    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                event.type == KeyEventType.KeyDown &&
                    overlay.onKey(event.key.nativeKeyCode, event.nativeKeyEvent.repeatCount, onAction)
            }
            .focusRequester(rootFocus)
            .focusable()
            .pointerInput(overlay) { detectTapGestures { overlay.tapped() } },
    ) {
        surface()

        if (state.buffering && error == null) {
            CircularProgressIndicator(
                color = OttColors.Primary,
                modifier = Modifier.align(Alignment.Center).size(56.dp),
            )
        }

        AnimatedVisibility(
            visible = controls.visible && !inPictureInPicture && error == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            ControlsOverlay(
                state = state,
                statsShown = overlay.statsShown,
                playFocus = playFocus,
                onAction = {
                    overlay.touched()
                    onAction(it)
                },
                onBack = onBack,
                onMenu = overlay::openMenu,
                onToggleStats = overlay::toggleStats,
                onEnterPictureInPicture = onEnterPictureInPicture,
            )
        }

        state.reconnecting?.let { ReconnectBanner(it, Modifier.align(Alignment.TopCenter)) }

        if (overlay.statsShown && !inPictureInPicture) {
            StatsPanel(state, deviceSummary, Modifier.align(Alignment.TopEnd))
        }

        menu?.let {
            TrackPanel(
                menu = it,
                tracks = state.tracks,
                playingHeight = state.playingHeight,
                onSelect = { action ->
                    onAction(action)
                    overlay.openMenu(null)
                },
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }

        error?.let {
            ErrorPanel(
                it,
                onRetry = { onAction(PlayerAction.Retry) },
                onBack = onBack,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

/**
 * Hides quiet controls while playing, and keeps focus where the remote expects it: on play/pause when the controls
 * appear, on the screen itself when they hide, so keys still arrive.
 */
@Composable
private fun ControlsEffects(
    overlay: PlayerOverlay,
    state: PlayerUiState,
    inPictureInPicture: Boolean,
    rootFocus: FocusRequester,
    playFocus: FocusRequester,
) {
    val controls = overlay.controls
    LaunchedEffect(controls.visible, controls.lastInteractionMs, controls.menuOpen, state.isPlaying) {
        if (!controls.visible) return@LaunchedEffect
        delay(ControlsState.AUTO_HIDE_MS)
        overlay.afterQuietPeriod(state.isPlaying)
    }
    val noError = state.error == null
    LaunchedEffect(controls.visible, overlay.menu, noError) {
        if (overlay.menu != null || !noError) return@LaunchedEffect
        val target = if (controls.visible && !inPictureInPicture) playFocus else rootFocus
        runCatching { target.requestFocus() }
    }
}
