package dev.namdev.ottplayer.playback

import androidx.media3.common.C
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import dev.namdev.ottplayer.core.AudioTrack
import dev.namdev.ottplayer.core.TextTrack
import dev.namdev.ottplayer.core.TrackMenu
import dev.namdev.ottplayer.core.TrackOption
import dev.namdev.ottplayer.core.VideoTrack

/** The three menus of the player, with what is selected now. A null selection is "Auto" (video) or "Off" (text). */
data class TrackMenus(
    val video: List<TrackOption> = emptyList(),
    val selectedVideo: String? = null,
    val audio: List<TrackOption> = emptyList(),
    val selectedAudio: String? = null,
    val text: List<TrackOption> = emptyList(),
    val selectedText: String? = null,
)

/** Track IDs are "groupIndex:trackIndex" within one [Tracks]; they are rebuilt whenever the tracks change. */
private fun id(group: Int, track: Int) = "$group:$track"

private inline fun Tracks.forEachTrack(type: Int, block: (groupIndex: Int, group: Tracks.Group, track: Int) -> Unit) {
    groups.forEachIndexed { index, group ->
        if (group.type == type) for (track in 0 until group.length) block(index, group, track)
    }
}

fun Tracks.menus(parameters: TrackSelectionParameters): TrackMenus {
    val video = mutableListOf<VideoTrack>()
    val audio = mutableListOf<AudioTrack>()
    val text = mutableListOf<TextTrack>()
    var pinnedVideo: String? = null
    var selectedAudio: String? = null
    var selectedText: String? = null

    forEachTrack(C.TRACK_TYPE_VIDEO) { g, group, t ->
        val format = group.getTrackFormat(t)
        val supported = group.isTrackSupported(t)
        video += VideoTrack(id(g, t), format.width, format.height, format.bitrate, format.codecs, supported)
        val override = parameters.overrides[group.mediaTrackGroup]
        if (override != null && override.trackIndices == listOf(t)) pinnedVideo = id(g, t)
    }
    forEachTrack(C.TRACK_TYPE_AUDIO) { g, group, t ->
        val format = group.getTrackFormat(t)
        audio += AudioTrack(id(g, t), format.language, format.label, format.channelCount, group.isTrackSupported(t))
        if (group.isTrackSelected(t) && selectedAudio == null) selectedAudio = id(g, t)
    }
    forEachTrack(C.TRACK_TYPE_TEXT) { g, group, t ->
        val format = group.getTrackFormat(t)
        val forced = format.selectionFlags and C.SELECTION_FLAG_FORCED != 0
        text += TextTrack(id(g, t), format.language, format.label, forced, group.isTrackSupported(t))
        if (group.isTrackSelected(t) && !forced) selectedText = id(g, t)
    }

    val audioOptions = TrackMenu.audio(audio)
    return TrackMenus(
        video = if (video.size > 1) TrackMenu.video(video) else emptyList(),
        selectedVideo = pinnedVideo,
        audio = audioOptions,
        // Audio options are de-duplicated by name; show the line of the selected rendition's twin.
        selectedAudio = selectedAudio?.let { selected -> sameOption(audio, selected, audioOptions) },
        text = if (text.any { !it.forced }) TrackMenu.text(text) else emptyList(),
        selectedText = selectedText,
    )
}

private fun sameOption(tracks: List<AudioTrack>, selected: String, options: List<TrackOption>): String? {
    val label = TrackMenu.audio(tracks.filter { it.id == selected }).firstOrNull() ?: return null
    return options.firstOrNull { it.label == label.label && it.detail == label.detail }?.trackId
}

/** The parameters after picking [trackId] of [type]; null means "Auto" for video and "Off" for text. */
fun TrackSelectionParameters.select(tracks: Tracks, type: Int, trackId: String?): TrackSelectionParameters {
    val builder = buildUpon()
    if (trackId == null) {
        builder.clearOverridesOfType(type)
        if (type == C.TRACK_TYPE_TEXT) builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        return builder.build()
    }
    val (groupIndex, trackIndex) = trackId.split(":").map(String::toInt)
    val group = tracks.groups.getOrNull(groupIndex)?.takeIf { it.type == type }
    return group?.let {
        builder
            .setTrackTypeDisabled(type, false)
            .setOverrideForType(TrackSelectionOverride(it.mediaTrackGroup, trackIndex))
            .build()
    } ?: this
}
