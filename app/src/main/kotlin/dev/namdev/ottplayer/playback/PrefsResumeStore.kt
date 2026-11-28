package dev.namdev.ottplayer.playback

import android.content.Context
import dev.namdev.ottplayer.core.ResumeStore

/** "Continue watching" positions, kept across app restarts. */
class PrefsResumeStore(context: Context) : ResumeStore {
    private val prefs = context.getSharedPreferences("resume", Context.MODE_PRIVATE)

    override fun load(streamId: String): Long? =
        prefs.getLong(streamId, -1).takeIf { it >= 0 }

    override fun save(streamId: String, positionMs: Long) {
        prefs.edit().putLong(streamId, positionMs).apply()
    }

    override fun clear(streamId: String) {
        prefs.edit().remove(streamId).apply()
    }
}
