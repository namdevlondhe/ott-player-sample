package dev.namdev.ottplayer.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsPlaylistParser
import dev.namdev.ottplayer.core.AudioTrack
import dev.namdev.ottplayer.core.TextTrack
import dev.namdev.ottplayer.core.TrackMenu
import dev.namdev.ottplayer.core.VideoTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real manifests through Media3's own parsers into the app's menus: the formats the player will report. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ManifestParsingTest {

    private fun resource(name: String) = javaClass.getResourceAsStream("/manifests/$name")!!

    @Test
    fun `an HLS multivariant playlist gives a ladder, audio languages and subtitles`() {
        val playlist = HlsPlaylistParser().parse(Uri.parse("https://cdn.example/master.m3u8"), resource("master.m3u8"))
            as HlsMultivariantPlaylist

        val video = playlist.variants.mapIndexed { i, v ->
            VideoTrack("v:$i", v.format.width, v.format.height, v.format.bitrate, v.format.codecs)
        }
        assertEquals(
            listOf("Auto", "1080p · 5.2 Mbps", "1080p · 4.1 Mbps", "720p", "360p"),
            TrackMenu.video(video).map { it.label },
        )
        assertEquals(listOf("H.264", "HEVC"), TrackMenu.video(video).drop(1).take(2).map { it.detail })

        val audio = playlist.audios.mapIndexed { i, a ->
            AudioTrack("a:$i", a.format.language, channels = a.format.channelCount)
        }
        assertEquals(
            listOf("English" to "Stereo", "German" to "5.1"),
            TrackMenu.audio(audio).map { it.label to it.detail },
        )

        val text = playlist.subtitles.mapIndexed { i, s ->
            TextTrack("t:$i", s.format.language, forced = s.format.selectionFlags and C.SELECTION_FLAG_FORCED != 0)
        }
        assertEquals(listOf("Off", "English"), TrackMenu.text(text).map { it.label })
    }

    @Test
    fun `a DASH live manifest has a DVR window and Widevine protection`() {
        val manifest = DashManifestParser().parse(Uri.parse("https://cdn.example/live.mpd"), resource("live.mpd"))
        assertTrue(manifest.dynamic)
        assertEquals(300_000, manifest.timeShiftBufferDepthMs)

        val videoSet = manifest.getPeriod(0).adaptationSets.first { it.type == C.TRACK_TYPE_VIDEO }
        val formats = videoSet.representations.map { it.format }
        assertTrue(formats.all { format -> format.drmInitData!!.get(0).matches(C.WIDEVINE_UUID) })
        val ladder = TrackMenu.video(
            formats.mapIndexed { i, f -> VideoTrack("v:$i", f.width, f.height, f.bitrate, f.codecs) },
        )
        assertEquals(listOf("Auto", "1080p", "720p", "480p"), ladder.map { it.label })
        assertEquals("5.6 Mbps", ladder[1].detail)
    }
}
