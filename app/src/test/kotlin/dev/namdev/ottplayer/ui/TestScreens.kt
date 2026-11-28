package dev.namdev.ottplayer.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.test.core.app.ApplicationProvider
import dev.namdev.ottplayer.catalog.PosterLoader
import dev.namdev.ottplayer.core.FormFactor
import dev.namdev.ottplayer.core.LiveWindow
import dev.namdev.ottplayer.core.QoeReport
import dev.namdev.ottplayer.core.TrackMenu
import dev.namdev.ottplayer.core.TrackOption
import dev.namdev.ottplayer.core.VideoTrack
import dev.namdev.ottplayer.playback.PlayerUiState
import dev.namdev.ottplayer.playback.TrackMenus
import dev.namdev.ottplayer.stream
import dev.namdev.ottplayer.testCatalog

/** A 1080p TV at the density the GIF is rendered at, and a phone in landscape (how video is watched). */
const val TV = "w960dp-h540dp-land-mdpi"
const val PHONE = "w800dp-h360dp-land-mdpi"
const val PHONE_PORTRAIT = "w360dp-h740dp-port-mdpi"

private val posters: PosterLoader by lazy {
    PosterLoader(ApplicationProvider.getApplicationContext<Context>().assets).apply {
        preload(testCatalog.streams.map { it.poster })
    }
}

/** Shows [content] in the app theme, with every poster decoded up front so each frame is complete. */
fun ComposeContentTestRule.show(formFactor: FormFactor, content: @Composable () -> Unit) {
    setContent { OttTheme(formFactor, posters, content) }
    waitForIdle()
}

val ladder = TrackMenu.video(
    listOf(
        VideoTrack("0:0", 426, 240, 300_000),
        VideoTrack("0:1", 854, 480, 1_100_000),
        VideoTrack("0:2", 1280, 720, 2_400_000),
        VideoTrack("0:3", 1920, 1080, 4_800_000),
    ),
)

val sampleQoe = QoeReport(
    startupMs = 820,
    rebufferCount = 1,
    rebufferMs = 1_200,
    watchMs = 312_000,
    qualitySwitches = 3,
    currentHeight = 720,
    currentBitrate = 2_400_000,
    bandwidthEstimate = 9_400_000,
    droppedFrames = 4,
    errors = 0,
)

fun vodState(isPlaying: Boolean = true) = PlayerUiState(
    stream = stream("tears-dash"),
    isPlaying = isPlaying,
    positionMs = 312_000,
    durationMs = 734_000,
    bufferedMs = 356_000,
    tracks = TrackMenus(
        video = ladder,
        audio = listOf(TrackOption("1:0", "English", "Stereo"), TrackOption("2:0", "German", "5.1")),
        selectedAudio = "1:0",
        text = listOf(TrackOption(null, "Off"), TrackOption("3:0", "English"), TrackOption("3:1", "Spanish")),
    ),
    playingHeight = 720,
    qoe = sampleQoe,
)

/** Live, 1:30 behind the edge of a five-minute DVR window. */
fun liveState(behindMs: Long = 90_000) = PlayerUiState(
    stream = stream("testcard-dash-live"),
    isPlaying = true,
    live = LiveWindow(windowDurationMs = 300_000, liveEdgeMs = 292_000, positionMs = 292_000 - behindMs),
    tracks = TrackMenus(video = ladder),
    playingHeight = 480,
    qoe = sampleQoe.copy(currentHeight = 480, currentBitrate = 1_100_000),
)
