package dev.namdev.ottplayer.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** How a stream is packaged. Decides the media source the player builds. */
@Serializable
enum class StreamFormat {
    @SerialName("hls") Hls,
    @SerialName("dash") Dash,
    @SerialName("progressive") Progressive,
}

@Serializable
enum class DrmScheme {
    @SerialName("widevine") Widevine,
}

@Serializable
data class Drm(
    val scheme: DrmScheme = DrmScheme.Widevine,
    val licenseUri: String,
    /** Sent with every license request, e.g. an auth token issued by the backend. */
    val headers: Map<String, String> = emptyMap(),
    /** Ask for a new license on key rotation instead of keeping one session for the whole stream. */
    val multiSession: Boolean = false,
)

@Serializable
data class Stream(
    val id: String,
    val title: String,
    val description: String = "",
    val format: StreamFormat,
    val uri: String,
    val live: Boolean = false,
    val drm: Drm? = null,
    /** Poster key; the app turns it into an image. */
    val poster: String,
    /** Shown on the card, e.g. "DASH · H.264 · Widevine". */
    val tags: List<String> = emptyList(),
)

@Serializable
data class Row(val title: String, val streams: List<String>)

@Serializable
private data class CatalogJson(val rows: List<Row>, val streams: List<Stream>)

class CatalogException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)

/**
 * The streams the app offers, grouped into the rows of the home screen. Checked on load, so a typo in the
 * catalog fails at start-up with a clear message instead of as a playback error later.
 */
class Catalog(val rows: List<Row>, val streams: List<Stream>) {

    private val byId = streams.associateBy { it.id }

    init {
        check(byId.size == streams.size) { "Stream IDs must be unique" }
        streams.forEach(::validate)
        rows.forEach { row ->
            check(row.streams.isNotEmpty()) { "Row '${row.title}' is empty" }
            row.streams.forEach { check(it in byId) { "Row '${row.title}' refers to unknown stream '$it'" } }
        }
    }

    fun stream(id: String): Stream? = byId[id]

    fun row(row: Row): List<Stream> = row.streams.map(byId::getValue)

    private fun validate(stream: Stream) {
        check(stream.id.matches(ID)) { "Stream ID '${stream.id}' must be lowercase letters, digits and dashes" }
        check(stream.uri.startsWith("https://")) { "Stream '${stream.id}' must use https" }
        stream.drm?.let {
            check(stream.format != StreamFormat.Progressive) { "Stream '${stream.id}': DRM needs HLS or DASH" }
            check(it.licenseUri.startsWith("https://")) { "Stream '${stream.id}': the license server must use https" }
        }
        check(!stream.live || stream.format != StreamFormat.Progressive) {
            "Stream '${stream.id}': a progressive file cannot be live"
        }
    }

    private fun check(condition: Boolean, message: () -> String) {
        if (!condition) throw CatalogException(message())
    }

    companion object {
        private val ID = Regex("[a-z0-9]+(-[a-z0-9]+)*")
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): Catalog {
            val parsed = try {
                json.decodeFromString<CatalogJson>(text)
            } catch (e: SerializationException) {
                throw CatalogException("The catalog is not valid: ${e.message}", e)
            }
            return Catalog(parsed.rows, parsed.streams)
        }
    }
}
