package dev.namdev.ottplayer.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackMenuTest {

    @Test
    fun `quality menu starts with auto, highest first, one line per resolution`() {
        val menu = TrackMenu.video(
            listOf(
                VideoTrack("0:0", 426, 240, 300_000),
                VideoTrack("0:2", 1920, 1080, 4_800_000),
                VideoTrack("0:1", 1280, 720, 2_400_000),
                VideoTrack("0:3", 3840, 2160, 16_000_000, supported = false),
            ),
        )
        assertEquals(listOf("Auto", "1080p", "720p", "240p"), menu.map { it.label })
        assertEquals(listOf(null, "0:2", "0:1", "0:0"), menu.map { it.trackId })
        assertEquals("4.8 Mbps", menu[1].detail)
        assertEquals("300 kbps", menu[3].detail)
    }

    @Test
    fun `wide films are labelled by resolution class, not by their letterboxed height`() {
        val menu = TrackMenu.video(
            listOf(
                VideoTrack("a", 1920, 800, 8_000_000),
                VideoTrack("b", 1280, 534, 4_000_000),
                VideoTrack("c", 854, 356, 1_800_000),
                VideoTrack("d", 320, 134, 400_000),
            ),
        )
        assertEquals(listOf("Auto", "1080p", "720p", "480p", "144p"), menu.map { it.label })
        assertEquals(1080, TrackMenu.resolutionClass(1920, 1080))
        assertEquals(1080, TrackMenu.resolutionClass(1440, 1080)) // 4:3 keeps its height
    }

    @Test
    fun `renditions that share a resolution are told apart by bitrate and codec`() {
        val menu = TrackMenu.video(
            listOf(
                VideoTrack("a", 1920, 1080, 5_000_000, "hvc1.2.4.L123"),
                VideoTrack("b", 1920, 1080, 7_500_000, "avc1.640028"),
            ),
        )
        assertEquals(listOf("Auto", "1080p · 7.5 Mbps", "1080p · 5.0 Mbps"), menu.map { it.label })
        assertEquals(listOf("H.264", "HEVC"), menu.drop(1).map { it.detail })
    }

    @Test
    fun `audio tracks are named by language and channel layout`() {
        val menu = TrackMenu.audio(
            listOf(
                AudioTrack("1:0", "en", channels = 6),
                AudioTrack("1:1", "en", channels = 6), // the same rendition at another bitrate
                AudioTrack("1:2", "es-MX", channels = 2),
                AudioTrack("1:3", "fr", label = "Français (description)", channels = 2),
                AudioTrack("1:4", null, channels = 1),
            ),
        )
        assertEquals(
            listOf(
                "English" to "5.1",
                "Spanish (Mexico)" to "Stereo",
                "Français (description)" to "Stereo",
                "Unknown language" to "Mono",
            ),
            menu.map { it.label to it.detail },
        )
    }

    @Test
    fun `subtitles start with off and leave out forced tracks`() {
        val menu = TrackMenu.text(
            listOf(TextTrack("2:0", "en"), TextTrack("2:1", "en", forced = true), TextTrack("2:2", "de")),
        )
        assertEquals(listOf("Off", "English", "German"), menu.map { it.label })
    }
}
