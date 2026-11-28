package dev.namdev.ottplayer.playback

import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import dev.namdev.ottplayer.stream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaItemsTest {

    @Test
    fun `the catalog format decides the source, not the URL`() {
        assertEquals(MimeTypes.APPLICATION_M3U8, stream("tears-hls").toMediaItem().localConfiguration!!.mimeType)
        assertEquals(MimeTypes.APPLICATION_MPD, stream("tears-dash").toMediaItem().localConfiguration!!.mimeType)
        assertNull(stream("screens-mp4").toMediaItem().localConfiguration!!.mimeType)
    }

    @Test
    fun `protected streams carry a Widevine configuration with their license server`() {
        val drm = stream("tears-dash-widevine").toMediaItem().localConfiguration!!.drmConfiguration!!
        assertEquals(C.WIDEVINE_UUID, drm.scheme)
        assertTrue(drm.licenseUri.toString().startsWith("https://proxy.uat.widevine.com/"))
        assertNull(stream("tears-dash").toMediaItem().localConfiguration!!.drmConfiguration)
    }

    @Test
    fun `live streams hold a target offset behind the edge`() {
        val live = stream("testcard-dash-live").toMediaItem().liveConfiguration
        assertEquals(LIVE_TARGET_OFFSET_MS, live.targetOffsetMs)
        assertTrue(live.minPlaybackSpeed < 1f && live.maxPlaybackSpeed > 1f)
        assertEquals(C.TIME_UNSET, stream("tears-dash").toMediaItem().liveConfiguration.targetOffsetMs)
    }
}
