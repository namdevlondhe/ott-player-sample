package dev.namdev.ottplayer.playback

import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource
import dev.namdev.ottplayer.core.ErrorKind

/** Maps Media3's error codes onto what the retry policy can act on. */
fun PlaybackException.kind(): ErrorKind = when (errorCode) {
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
    PlaybackException.ERROR_CODE_TIMEOUT,
    -> ErrorKind.Network

    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> httpKind()

    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
    PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
    PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
    -> ErrorKind.HttpClient

    PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> ErrorKind.BehindLiveWindow

    PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED,
    PlaybackException.ERROR_CODE_DRM_LICENSE_EXPIRED,
    PlaybackException.ERROR_CODE_DRM_SYSTEM_ERROR,
    -> ErrorKind.DrmLicense

    PlaybackException.ERROR_CODE_DRM_SCHEME_UNSUPPORTED,
    PlaybackException.ERROR_CODE_DRM_PROVISIONING_FAILED,
    PlaybackException.ERROR_CODE_DRM_DEVICE_REVOKED,
    PlaybackException.ERROR_CODE_DRM_DISALLOWED_OPERATION,
    PlaybackException.ERROR_CODE_DRM_CONTENT_ERROR,
    PlaybackException.ERROR_CODE_DRM_UNSPECIFIED,
    -> ErrorKind.DrmUnsupported

    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
    PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
    -> ErrorKind.Decoder

    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
    PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
    -> ErrorKind.Parsing

    else -> ErrorKind.Unknown
}

/** A 5xx is the CDN or origin having a moment; a 4xx will not change by asking again. */
private fun PlaybackException.httpKind(): ErrorKind {
    val status = generateSequence(cause) { it.cause }
        .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
        .firstOrNull()?.responseCode
    return if (status != null && status >= SERVER_ERROR) ErrorKind.Network else ErrorKind.HttpClient
}

private const val SERVER_ERROR = 500
