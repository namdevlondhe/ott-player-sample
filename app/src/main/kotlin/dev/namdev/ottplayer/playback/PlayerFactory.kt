package dev.namdev.ottplayer.playback

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DefaultDrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import dev.namdev.ottplayer.core.StreamingPolicy

/** The one place the player is configured: network stack, DRM, buffering, audio focus and the quality cap. */
object PlayerFactory {

    private const val USER_AGENT = "OttPlayerSample/0.1 (Media3 1.5.1)"
    private const val TIMEOUT_MS = 8_000
    private const val SEEK_INCREMENT_MS = 10_000L

    fun create(context: Context, policy: StreamingPolicy): ExoPlayer {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(USER_AGENT)
            .setConnectTimeoutMs(TIMEOUT_MS)
            .setReadTimeoutMs(TIMEOUT_MS)
            .setAllowCrossProtocolRedirects(true)
        // License requests go through the same HTTP stack as segments: same user agent, timeouts and redirects.
        val drm = DefaultDrmSessionManagerProvider().apply { setDrmHttpDataSourceFactory(http) }
        val sources = DefaultMediaSourceFactory(DefaultDataSource.Factory(context, http))
            .setDrmSessionManagerProvider(drm)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                DefaultLoadControl.DEFAULT_MIN_BUFFER_MS,
                DefaultLoadControl.DEFAULT_MAX_BUFFER_MS,
                policy.minBufferBeforePlayMs,
                policy.minBufferBeforePlayMs * 2,
            )
            .build()

        val audio = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(sources)
            .setLoadControl(loadControl)
            .setAudioAttributes(audio, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
            .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
            .build()
            .apply { trackSelectionParameters = trackSelectionParameters.capped(policy) }
    }
}

fun androidx.media3.common.TrackSelectionParameters.capped(policy: StreamingPolicy) =
    buildUpon().apply {
        val height = policy.maxVideoHeight
        if (height == null) clearVideoSizeConstraints() else setMaxVideoSize(Int.MAX_VALUE, height)
    }.build()
