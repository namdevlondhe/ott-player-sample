package dev.namdev.ottplayer.playback

import androidx.media3.common.AdPlaybackState
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.test.utils.ExoPlayerTestRunner
import androidx.media3.test.utils.FakeMediaSource
import androidx.media3.test.utils.FakeTimeline
import com.google.common.collect.ImmutableList

/**
 * Fake media of a chosen length. With [liveWindowMs] set, the media is a live stream whose seekable window is that
 * long and whose default position sits [LIVE_TARGET_OFFSET_MS] behind its end, like a DVR window.
 */
class FakeSources(
    private val durationMs: Long = 120_000,
    private val liveWindowMs: Long? = null,
) : MediaSource.Factory {

    override fun setDrmSessionManagerProvider(provider: DrmSessionManagerProvider) = this
    override fun setLoadErrorHandlingPolicy(policy: LoadErrorHandlingPolicy) = this
    override fun getSupportedTypes() = intArrayOf(C.CONTENT_TYPE_OTHER)

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val live = liveWindowMs
        val window = if (live == null) {
            FakeTimeline.TimelineWindowDefinition(1, mediaItem.mediaId, true, false, durationMs * 1_000)
        } else {
            FakeTimeline.TimelineWindowDefinition(
                1,
                mediaItem.mediaId,
                true,
                true,
                true,
                false,
                live * 1_000,
                (live - LIVE_TARGET_OFFSET_MS) * 1_000,
                0,
                ImmutableList.of(AdPlaybackState.NONE),
                mediaItem,
            )
        }
        return FakeMediaSource(FakeTimeline(window), ExoPlayerTestRunner.VIDEO_FORMAT, ExoPlayerTestRunner.AUDIO_FORMAT)
    }
}
