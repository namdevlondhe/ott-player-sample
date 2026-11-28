package dev.namdev.ottplayer.core

enum class FormFactor { Phone, Tv }

/**
 * The highest resolution worth fetching. A phone screen on mobile data gains little from 1080p and the viewer pays
 * for every segment; a TV on Wi-Fi gets whatever the network allows. Adaptive bitrate still works below the cap.
 */
data class StreamingPolicy(
    val formFactor: FormFactor,
    val meteredNetwork: Boolean,
    val dataSaver: Boolean = false,
) {
    /** Max video height, or null for no cap. */
    val maxVideoHeight: Int?
        get() = when {
            dataSaver -> DATA_SAVER_HEIGHT
            meteredNetwork && formFactor == FormFactor.Phone -> METERED_PHONE_HEIGHT
            else -> null
        }

    /** TVs wait for more buffer before starting, phones start sooner: start-up time matters more on the go. */
    val minBufferBeforePlayMs: Int
        get() = if (formFactor == FormFactor.Tv) TV_START_BUFFER_MS else PHONE_START_BUFFER_MS

    companion object {
        const val DATA_SAVER_HEIGHT = 480
        const val METERED_PHONE_HEIGHT = 720
        const val TV_START_BUFFER_MS = 2_500
        const val PHONE_START_BUFFER_MS = 1_000
    }
}
