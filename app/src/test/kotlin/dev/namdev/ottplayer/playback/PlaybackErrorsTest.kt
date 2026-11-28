package dev.namdev.ottplayer.playback

import android.net.Uri
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import dev.namdev.ottplayer.core.ErrorKind
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlaybackErrorsTest {

    private fun error(code: Int, cause: Throwable? = null) = PlaybackException("test", cause, code)

    private fun http(status: Int) = error(
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        HttpDataSource.InvalidResponseCodeException(
            status,
            null,
            null,
            emptyMap(),
            DataSpec(Uri.parse("https://cdn.example/seg.m4s")),
            ByteArray(0),
        ),
    )

    @Test
    fun `error codes map to what the retry policy can act on`() {
        assertEquals(ErrorKind.Network, error(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED).kind())
        assertEquals(ErrorKind.BehindLiveWindow, error(PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW).kind())
        assertEquals(ErrorKind.DrmLicense, error(PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED).kind())
        assertEquals(ErrorKind.DrmUnsupported, error(PlaybackException.ERROR_CODE_DRM_PROVISIONING_FAILED).kind())
        assertEquals(ErrorKind.Decoder, error(PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES).kind())
        assertEquals(ErrorKind.Parsing, error(PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED).kind())
        assertEquals(ErrorKind.Unknown, error(PlaybackException.ERROR_CODE_UNSPECIFIED).kind())
    }

    @Test
    fun `a 5xx is retried like a network error, a 4xx is not`() {
        assertEquals(ErrorKind.Network, http(503).kind())
        assertEquals(ErrorKind.HttpClient, http(403).kind())
        assertEquals(ErrorKind.HttpClient, error(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS).kind())
    }
}
