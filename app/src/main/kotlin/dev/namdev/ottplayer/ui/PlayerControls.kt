package dev.namdev.ottplayer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.namdev.ottplayer.core.FormFactor
import dev.namdev.ottplayer.core.LiveWindow
import dev.namdev.ottplayer.core.formatTime
import dev.namdev.ottplayer.playback.PlayerAction
import dev.namdev.ottplayer.playback.PlayerUiState

@Composable
internal fun ControlsOverlay(
    state: PlayerUiState,
    statsShown: Boolean,
    playFocus: FocusRequester,
    onAction: (PlayerAction) -> Unit,
    onBack: () -> Unit,
    onMenu: (PlayerMenu) -> Unit,
    onToggleStats: () -> Unit,
    onEnterPictureInPicture: (() -> Unit)?,
) {
    val dimens = LocalDimens.current
    val stream = state.stream ?: return
    // The cutout padding keeps the buttons clear of a camera hole in landscape.
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.9f), Color.Transparent)))
                .padding(horizontal = dimens.gutter, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            RoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
            Column(Modifier.weight(1f)) {
                Text(
                    stream.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = OttColors.OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stream.tags.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = OttColors.OnSurface.copy(alpha = 0.75f),
                )
            }
            onEnterPictureInPicture?.let { RoundButton(PlayerIcons.PictureInPicture, "Picture in picture", it) }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))))
                .padding(horizontal = dimens.gutter, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Timeline(state, onSeekTo = { onAction(PlayerAction.SeekTo(it)) })
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                RoundButton(PlayerIcons.Rewind, "Back 10 seconds", { onAction(PlayerAction.SeekBy(-SEEK_MS)) })
                RoundButton(
                    if (state.isPlaying) PlayerIcons.Pause else Icons.Filled.PlayArrow,
                    if (state.isPlaying) "Pause" else "Play",
                    { onAction(PlayerAction.TogglePlay) },
                    modifier = Modifier.focusRequester(playFocus),
                    primary = true,
                )
                RoundButton(PlayerIcons.Forward, "Forward 10 seconds", { onAction(PlayerAction.SeekBy(SEEK_MS)) })
                state.live?.takeIf { !it.atLiveEdge }?.let {
                    PillButton(
                        "Go live",
                        { onAction(PlayerAction.GoLive) },
                        icon = PlayerIcons.SkipToLive,
                        accent = OttColors.Live,
                    )
                }
                Spacer(Modifier.weight(1f))
                val tracks = state.tracks
                if (tracks.audio.size > 1 || tracks.text.isNotEmpty()) {
                    PillButton(
                        if (tracks.audio.size > 1) "Audio & subtitles" else "Subtitles",
                        { onMenu(PlayerMenu.Tracks) },
                        icon = PlayerIcons.Subtitles,
                    )
                }
                if (tracks.video.isNotEmpty()) {
                    PillButton(
                        "Quality · ${qualityLabel(state)}",
                        { onMenu(PlayerMenu.Quality) },
                        icon = Icons.Filled.Settings,
                    )
                }
                PillButton(if (statsShown) "Hide stats" else "Stats", onToggleStats, icon = Icons.Filled.Info)
            }
        }
    }
}

/** "Auto · 720p" while adapting, or the pinned rendition. */
internal fun qualityLabel(state: PlayerUiState): String {
    val pinned = state.tracks.video.firstOrNull { it.trackId != null && it.trackId == state.tracks.selectedVideo }
    return pinned?.label ?: ("Auto" + (state.playingHeight?.let { " · ${it}p" } ?: ""))
}

@Composable
private fun Timeline(state: PlayerUiState, onSeekTo: (Long) -> Unit) {
    val live = state.live
    val tabular = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (live != null) {
            LiveBadge(live)
            if (live.hasDvr) {
                SeekBar(
                    progress = live.progress,
                    buffered = live.progress,
                    onSeek = { onSeekTo((it * live.liveEdgeMs).toLong()) },
                    modifier = Modifier.weight(1f),
                )
                Text("DVR ${formatTime(live.windowDurationMs)}", style = tabular, color = OttColors.Muted)
            } else {
                Spacer(Modifier.weight(1f))
            }
        } else {
            val duration = state.durationMs.coerceAtLeast(1)
            Text(formatTime(state.positionMs), style = tabular, color = OttColors.OnSurface)
            SeekBar(
                progress = state.positionMs.toFloat() / duration,
                buffered = state.bufferedMs.toFloat() / duration,
                onSeek = { onSeekTo((it * duration).toLong()) },
                modifier = Modifier.weight(1f),
            )
            Text(formatTime(state.durationMs), style = tabular, color = OttColors.Muted)
        }
    }
}

@Composable
private fun LiveBadge(live: LiveWindow) {
    Row(
        Modifier
            .background(if (live.atLiveEdge) OttColors.Live else OttColors.SurfaceRaised, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .semantics { contentDescription = if (live.atLiveEdge) "At the live edge" else "Behind live" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(8.dp).background(Color.White, CircleShape))
        Text(
            live.label,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            color = Color.White,
        )
    }
}

/**
 * Touch: a slider to drag. TV: a bar to look at; the remote seeks with left/right while the controls are hidden,
 * which is how TV viewers expect to scrub.
 */
@Composable
private fun SeekBar(progress: Float, buffered: Float, onSeek: (Float) -> Unit, modifier: Modifier = Modifier) {
    if (LocalFormFactor.current == FormFactor.Phone) {
        var dragging by remember { mutableStateOf<Float?>(null) }
        Slider(
            value = dragging ?: progress.coerceIn(0f, 1f),
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let(onSeek)
                dragging = null
            },
            colors = SliderDefaults.colors(
                thumbColor = OttColors.Primary,
                activeTrackColor = OttColors.Primary,
                inactiveTrackColor = Color.White.copy(alpha = 0.25f),
            ),
            modifier = modifier.semantics { contentDescription = "Seek" },
        )
    } else {
        Canvas(modifier.height(6.dp).semantics { contentDescription = "Progress" }) {
            val radius = CornerRadius(size.height / 2)
            drawRoundRect(Color.White.copy(alpha = 0.2f), cornerRadius = radius)
            drawRoundRect(
                Color.White.copy(alpha = 0.4f),
                size = Size(size.width * buffered.coerceIn(0f, 1f), size.height),
                cornerRadius = radius,
            )
            drawRoundRect(
                OttColors.Primary,
                size = Size(size.width * progress.coerceIn(0f, 1f), size.height),
                cornerRadius = radius,
            )
        }
    }
}

private const val SEEK_MS = 10_000L
