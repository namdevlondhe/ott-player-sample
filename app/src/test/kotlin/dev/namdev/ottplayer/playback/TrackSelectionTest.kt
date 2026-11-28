package dev.namdev.ottplayer.playback

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import dev.namdev.ottplayer.core.FormFactor
import dev.namdev.ottplayer.core.StreamingPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TrackSelectionTest {

    private fun video(height: Int, bitrate: Int) = Format.Builder()
        .setSampleMimeType(MimeTypes.VIDEO_H264)
        .setWidth(height * 16 / 9)
        .setHeight(height)
        .setPeakBitrate(bitrate)
        .build()

    private fun audio(language: String, channels: Int) = Format.Builder()
        .setSampleMimeType(MimeTypes.AUDIO_AAC).setLanguage(language).setChannelCount(channels).build()

    private fun text(language: String, forced: Boolean = false) = Format.Builder()
        .setSampleMimeType(MimeTypes.TEXT_VTT).setLanguage(language)
        .setSelectionFlags(if (forced) C.SELECTION_FLAG_FORCED else 0).build()

    private fun group(formats: List<Format>, selected: Int?, adaptive: Boolean = false) = Tracks.Group(
        TrackGroup(*formats.toTypedArray()),
        adaptive,
        IntArray(formats.size) { C.FORMAT_HANDLED },
        BooleanArray(formats.size) { it == selected },
    )

    private val tracks = Tracks(
        listOf(
            group(
                listOf(video(360, 650_000), video(720, 2_600_000), video(1080, 5_200_000)),
                selected = 1,
                adaptive = true,
            ),
            group(listOf(audio("en", 2)), selected = 0),
            group(listOf(audio("de", 6)), selected = null),
            group(listOf(text("en")), selected = null),
            group(listOf(text("en", forced = true)), selected = 0),
        ),
    )
    private val defaults = TrackSelectionParameters.DEFAULT_WITHOUT_CONTEXT

    @Test
    fun `menus are built from the player's tracks, adaptive video shows as auto`() {
        val menus = tracks.menus(defaults)
        assertEquals(listOf("Auto", "1080p", "720p", "360p"), menus.video.map { it.label })
        assertNull(menus.selectedVideo)
        assertEquals(listOf("English", "German"), menus.audio.map { it.label })
        assertEquals("1:0", menus.selectedAudio)
        assertEquals(listOf("Off", "English"), menus.text.map { it.label })
        assertNull(menus.selectedText) // only the forced track plays
    }

    @Test
    fun `pinning a quality overrides adaptation, auto clears it`() {
        val pinned = defaults.select(tracks, C.TRACK_TYPE_VIDEO, "0:2")
        assertEquals(listOf(2), pinned.overrides.values.single().trackIndices)
        assertEquals("0:2", tracks.menus(pinned).selectedVideo)
        assertTrue(pinned.select(tracks, C.TRACK_TYPE_VIDEO, null).overrides.isEmpty())
    }

    @Test
    fun `subtitles off disables the text type, picking one enables it again`() {
        val off = defaults.select(tracks, C.TRACK_TYPE_TEXT, null)
        assertTrue(C.TRACK_TYPE_TEXT in off.disabledTrackTypes)
        val on = off.select(tracks, C.TRACK_TYPE_TEXT, "3:0")
        assertFalse(C.TRACK_TYPE_TEXT in on.disabledTrackTypes)
        assertEquals(1, on.overrides.size)
    }

    @Test
    fun `an ID from old tracks or of another type changes nothing`() {
        assertEquals(defaults, defaults.select(tracks, C.TRACK_TYPE_AUDIO, "0:1"))
        assertEquals(defaults, defaults.select(tracks, C.TRACK_TYPE_AUDIO, "9:0"))
    }

    @Test
    fun `the streaming policy becomes a max video size`() {
        assertEquals(720, defaults.capped(StreamingPolicy(FormFactor.Phone, meteredNetwork = true)).maxVideoHeight)
        val tv = StreamingPolicy(FormFactor.Tv, meteredNetwork = true)
        assertEquals(Int.MAX_VALUE, defaults.capped(tv).maxVideoHeight)
    }
}
