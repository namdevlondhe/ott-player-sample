package dev.namdev.ottplayer.core

import java.util.Locale

/** The player-agnostic description of one track; the app builds these from the player's track groups. */
sealed interface TrackInfo {
    /** Stable within one playback: "group:index". */
    val id: String
    val supported: Boolean
}

data class VideoTrack(
    override val id: String,
    val width: Int,
    val height: Int,
    val bitrate: Int,
    val codecs: String? = null,
    override val supported: Boolean = true,
) : TrackInfo

data class AudioTrack(
    override val id: String,
    val language: String?,
    val label: String? = null,
    val channels: Int = 2,
    override val supported: Boolean = true,
) : TrackInfo

data class TextTrack(
    override val id: String,
    val language: String?,
    val label: String? = null,
    val forced: Boolean = false,
    override val supported: Boolean = true,
) : TrackInfo

/** One line of a track menu. A null [trackId] is "Auto" for video and "Off" for subtitles. */
data class TrackOption(val trackId: String?, val label: String, val detail: String? = null)

/**
 * Builds the quality, audio and subtitle menus. Rules a viewer would expect: highest quality first, one line per
 * resolution unless two renditions share it, languages written out, unsupported tracks and forced subtitles hidden
 * (forced subtitles are shown by the player on its own, not chosen).
 */
object TrackMenu {

    fun video(tracks: List<VideoTrack>): List<TrackOption> {
        val usable = tracks.filter { it.supported && it.height > 0 }
            .sortedWith(compareByDescending<VideoTrack> { it.bitrate }.thenByDescending { it.height })
        val classes = usable.groupingBy { resolutionClass(it.width, it.height) }.eachCount()
        val options = usable.map {
            val resolution = resolutionClass(it.width, it.height)
            val shared = classes.getValue(resolution) > 1
            TrackOption(
                trackId = it.id,
                label = if (shared) "${resolution}p · ${bitrateLabel(it.bitrate)}" else "${resolution}p",
                detail = if (shared) codecLabel(it.codecs) else bitrateLabel(it.bitrate),
            )
        }
        return listOf(TrackOption(null, "Auto", "Adapts to your connection")) + options
    }

    fun audio(tracks: List<AudioTrack>): List<TrackOption> =
        tracks.filter { it.supported }
            .map { TrackOption(it.id, it.label ?: languageName(it.language), channelLabel(it.channels)) }
            .distinctBy { it.label to it.detail }

    fun text(tracks: List<TextTrack>): List<TrackOption> =
        listOf(TrackOption(null, "Off")) +
            tracks.filter { it.supported && !it.forced }
                .map { TrackOption(it.id, it.label ?: languageName(it.language)) }
                .distinctBy { it.label }

    /**
     * The resolution a viewer knows a rendition by. Wide films are letterboxed (1920 x 800 is "1080p", not "800p"),
     * so the height a 16:9 frame of the same width would have counts too, snapped to the nearest standard class.
     */
    fun resolutionClass(width: Int, height: Int): Int {
        val effective = maxOf(height, width * WIDESCREEN_HEIGHT / WIDESCREEN_WIDTH)
        return ResolutionClasses.minBy { kotlin.math.abs(it - effective) }
    }

    fun bitrateLabel(bitsPerSecond: Int): String = when {
        bitsPerSecond <= 0 -> "unknown bitrate"
        bitsPerSecond < MEGA -> "${bitsPerSecond / KILO} kbps"
        else -> "%.1f Mbps".format(Locale.ROOT, bitsPerSecond.toDouble() / MEGA)
    }

    fun languageName(code: String?): String {
        if (code.isNullOrBlank() || code == "und") return "Unknown language"
        val name = Locale.forLanguageTag(code).getDisplayName(Locale.ENGLISH)
        return name.ifBlank { code }
    }

    private fun channelLabel(channels: Int): String = when (channels) {
        1 -> "Mono"
        2 -> "Stereo"
        SURROUND_5_1 -> "5.1"
        SURROUND_7_1 -> "7.1"
        else -> "$channels channels"
    }

    private val ResolutionClasses = listOf(144, 240, 360, 480, 720, 1080, 1440, 2160, 4320)
    private const val WIDESCREEN_WIDTH = 16
    private const val WIDESCREEN_HEIGHT = 9
    private const val KILO = 1_000
    private const val MEGA = 1_000_000
    private const val SURROUND_5_1 = 6
    private const val SURROUND_7_1 = 8

    private fun codecLabel(codecs: String?): String? = when {
        codecs == null -> null
        codecs.startsWith("avc1") -> "H.264"
        codecs.startsWith("hvc1") || codecs.startsWith("hev1") -> "HEVC"
        codecs.startsWith("vp09") || codecs.startsWith("vp9") -> "VP9"
        codecs.startsWith("av01") -> "AV1"
        else -> codecs
    }
}
