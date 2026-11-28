package dev.namdev.ottplayer.core

/** Where to continue a title from. Live streams always start at the live edge. */
interface ResumeStore {
    fun load(streamId: String): Long?
    fun save(streamId: String, positionMs: Long)
    fun clear(streamId: String)
}

class InMemoryResumeStore : ResumeStore {
    private val positions = mutableMapOf<String, Long>()
    override fun load(streamId: String) = positions[streamId]
    override fun save(streamId: String, positionMs: Long) {
        positions[streamId] = positionMs
    }
    override fun clear(streamId: String) {
        positions.remove(streamId)
    }
}

/**
 * "Continue watching" rules: the first seconds are not worth remembering, and a title watched into the credits
 * counts as finished, so it starts from the beginning next time.
 */
class ResumePolicy(private val store: ResumeStore) {

    fun startPosition(stream: Stream): Long =
        if (stream.live) 0 else store.load(stream.id) ?: 0

    fun hasProgress(stream: Stream): Boolean = !stream.live && (store.load(stream.id) ?: 0) > 0

    fun onProgress(stream: Stream, positionMs: Long, durationMs: Long) {
        if (stream.live || durationMs <= 0) return
        when {
            positionMs >= durationMs * FINISHED_PERCENT / PERCENT -> store.clear(stream.id)
            positionMs >= MIN_POSITION_MS -> store.save(stream.id, positionMs)
        }
    }

    companion object {
        const val MIN_POSITION_MS = 10_000L
        const val FINISHED_PERCENT = 95
        private const val PERCENT = 100
    }
}
