package dev.namdev.ottplayer.playback

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import dev.namdev.ottplayer.core.DrmScheme
import dev.namdev.ottplayer.core.Stream
import dev.namdev.ottplayer.core.StreamFormat

/**
 * A catalog entry as a Media3 [MediaItem]. The MIME type is set explicitly, so the player picks the HLS or DASH
 * source from the catalog instead of guessing from the URL (manifests behind tokens rarely end in .m3u8).
 */
fun Stream.toMediaItem(): MediaItem {
    val builder = MediaItem.Builder()
        .setMediaId(id)
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setDescription(description)
                .setMediaType(if (live) MediaMetadata.MEDIA_TYPE_VIDEO else MediaMetadata.MEDIA_TYPE_MOVIE)
                .build(),
        )
    when (format) {
        StreamFormat.Hls -> builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        StreamFormat.Dash -> builder.setMimeType(MimeTypes.APPLICATION_MPD)
        StreamFormat.Progressive -> Unit
    }
    drm?.let {
        val uuid = when (it.scheme) {
            DrmScheme.Widevine -> C.WIDEVINE_UUID
        }
        builder.setDrmConfiguration(
            MediaItem.DrmConfiguration.Builder(uuid)
                .setLicenseUri(it.licenseUri)
                .setLicenseRequestHeaders(it.headers)
                .setMultiSession(it.multiSession)
                .build(),
        )
    }
    if (live) {
        // Stay a little behind the edge and let the player speed up or slow down slightly to hold that offset.
        builder.setLiveConfiguration(
            MediaItem.LiveConfiguration.Builder()
                .setTargetOffsetMs(LIVE_TARGET_OFFSET_MS)
                .setMinPlaybackSpeed(LIVE_MIN_SPEED)
                .setMaxPlaybackSpeed(LIVE_MAX_SPEED)
                .build(),
        )
    }
    return builder.build()
}

const val LIVE_TARGET_OFFSET_MS = 8_000L
private const val LIVE_MIN_SPEED = 0.97f
private const val LIVE_MAX_SPEED = 1.03f
