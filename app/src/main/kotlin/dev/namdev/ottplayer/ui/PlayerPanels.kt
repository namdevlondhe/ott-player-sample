package dev.namdev.ottplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.namdev.ottplayer.core.RetryDecision
import dev.namdev.ottplayer.core.TrackMenu
import dev.namdev.ottplayer.core.TrackOption
import dev.namdev.ottplayer.playback.PlayerAction
import dev.namdev.ottplayer.playback.PlayerError
import dev.namdev.ottplayer.playback.PlayerUiState
import dev.namdev.ottplayer.playback.TrackMenus
import java.util.Locale

/** The side panel for quality, or for audio and subtitles. Focus starts on the current choice. */
@Composable
internal fun TrackPanel(
    menu: PlayerMenu,
    tracks: TrackMenus,
    playingHeight: Int?,
    onSelect: (PlayerAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = remember { FocusRequester() }
    Column(
        modifier
            .fillMaxHeight()
            .width(360.dp)
            .background(OttColors.Surface)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when (menu) {
            PlayerMenu.Quality -> {
                PanelTitle("Quality")
                tracks.video.forEach { option ->
                    val selected = option.trackId == tracks.selectedVideo
                    val detail = if (option.trackId == null && playingHeight != null) {
                        "Now ${playingHeight}p · ${option.detail}"
                    } else {
                        option.detail
                    }
                    OptionRow(option.copy(detail = detail), selected, current) {
                        onSelect(PlayerAction.SelectVideo(option.trackId))
                    }
                }
            }
            PlayerMenu.Tracks -> {
                if (tracks.audio.size > 1) {
                    PanelTitle("Audio")
                    tracks.audio.forEach { option ->
                        OptionRow(option, option.trackId == tracks.selectedAudio, current) {
                            onSelect(PlayerAction.SelectAudio(option.trackId!!))
                        }
                    }
                    Spacer(Modifier.size(12.dp))
                }
                if (tracks.text.isNotEmpty()) {
                    PanelTitle("Subtitles")
                    tracks.text.forEach { option ->
                        // With audio listed first, the focus goes to the selected audio track.
                        val focusHere = tracks.audio.size <= 1
                        OptionRow(option, option.trackId == tracks.selectedText, current.takeIf { focusHere }) {
                            onSelect(PlayerAction.SelectText(option.trackId))
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(menu) { runCatching { current.requestFocus() } }
}

@Composable
private fun PanelTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = OttColors.Muted,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
private fun OptionRow(option: TrackOption, selected: Boolean, focus: FocusRequester?, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (selected && focus != null) Modifier.focusRequester(focus) else Modifier)
            .background(if (focused) OttColors.Focus else Color.Transparent, RoundedCornerShape(8.dp))
            .semantics { this.selected = selected }
            .pressable(interaction, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val color = if (focused) OttColors.OnPrimary else OttColors.OnSurface
        Icon(
            Icons.Filled.Check,
            contentDescription = null,
            tint = if (selected) (if (focused) OttColors.OnPrimary else OttColors.Primary) else Color.Transparent,
            modifier = Modifier.size(20.dp),
        )
        Column {
            Text(option.label, color = color, style = MaterialTheme.typography.bodyLarge)
            option.detail?.let {
                Text(it, color = if (focused) color else OttColors.Muted, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** "Stats for nerds": what the player is doing and the session's QoE numbers. */
@Composable
internal fun StatsPanel(state: PlayerUiState, deviceSummary: String, modifier: Modifier = Modifier) {
    val stream = state.stream ?: return
    val qoe = state.qoe
    val lines = buildList {
        add("Stream" to "${stream.format.name.uppercase()} · ${stream.id}")
        qoe?.currentHeight?.let { add("Video" to "${it}p · ${TrackMenu.bitrateLabel(qoe.currentBitrate ?: 0)}") }
        qoe?.bandwidthEstimate?.let { add("Bandwidth" to TrackMenu.bitrateLabel(it.toInt())) }
        val ahead = (state.bufferedMs - state.positionMs).coerceAtLeast(0) / 1_000.0
        add("Buffer" to "%.1f s ahead".format(Locale.ROOT, ahead))
        state.live?.let { add("Live" to "${it.label} · window ${it.windowDurationMs / 1_000} s") }
        qoe?.let {
            add("Start-up" to (it.startupMs?.let { ms -> "%.2f s".format(Locale.ROOT, ms / 1_000.0) } ?: "…"))
            add(
                "Rebuffers" to "%d · %.1f s (%.1f %%)".format(
                    Locale.ROOT,
                    it.rebufferCount,
                    it.rebufferMs / 1_000.0,
                    it.rebufferRatio * 100,
                ),
            )
            add("Switches" to it.qualitySwitches.toString())
            add("Dropped" to "${it.droppedFrames} frames")
            add("Errors" to it.errors.toString())
        }
        if (stream.drm != null) add("DRM" to "${stream.drm!!.scheme.name} · $deviceSummary")
    }
    Column(
        modifier
            .padding(16.dp)
            .widthIn(max = 420.dp)
            .background(OttColors.Scrim, RoundedCornerShape(8.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        lines.forEach { (name, value) ->
            Row {
                Text(
                    name,
                    color = OttColors.Muted,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.width(112.dp),
                )
                Text(value, color = OttColors.OnSurface, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
internal fun ReconnectBanner(retry: RetryDecision.RetryAfter, modifier: Modifier = Modifier) {
    Text(
        "Connection lost · retrying in ${(retry.delayMs + 999) / 1_000} s (attempt ${retry.attempt})",
        color = OttColors.OnSurface,
        style = MaterialTheme.typography.labelLarge,
        modifier = modifier
            .padding(top = 24.dp)
            .background(OttColors.SurfaceRaised, RoundedCornerShape(50))
            .padding(horizontal = 18.dp, vertical = 10.dp),
    )
}

@Composable
internal fun ErrorPanel(error: PlayerError, onRetry: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val first = remember { FocusRequester() }
    Column(
        modifier
            .widthIn(max = 520.dp)
            .background(OttColors.Surface, RoundedCornerShape(16.dp))
            .padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = OttColors.Live)
            Text("Can't play this title", style = MaterialTheme.typography.titleLarge, color = OttColors.OnSurface)
        }
        Text(error.message, style = MaterialTheme.typography.bodyLarge, color = OttColors.OnSurface)
        Text(
            "${error.code} · ${error.kind.name}",
            style = MaterialTheme.typography.labelMedium,
            fontFamily = FontFamily.Monospace,
            color = OttColors.Muted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
            if (error.canRetry) {
                PillButton(
                    "Try again",
                    onRetry,
                    Modifier.focusRequester(first),
                    icon = Icons.Filled.Refresh,
                    accent = OttColors.Primary.copy(alpha = 0.3f),
                )
            }
            PillButton(
                "Back",
                onBack,
                if (error.canRetry) Modifier else Modifier.focusRequester(first),
                icon = Icons.AutoMirrored.Filled.ArrowBack,
            )
        }
    }
    LaunchedEffect(error) { runCatching { first.requestFocus() } }
}
