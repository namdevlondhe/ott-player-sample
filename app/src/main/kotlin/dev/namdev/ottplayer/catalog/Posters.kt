package dev.namdev.ottplayer.catalog

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** Decodes the posters bundled in assets/posters; decoded images are kept so scrolling back is instant. */
class PosterLoader(private val assets: AssetManager) {
    private val cache = LruCache<String, ImageBitmap>(CACHE_SIZE)

    fun cached(key: String): ImageBitmap? = cache.get(key)

    /** Blocking; call off the main thread. */
    fun load(key: String): ImageBitmap? = cached(key) ?: runCatching {
        assets.open("posters/$key.png").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
    }.getOrNull()?.also { cache.put(key, it) }

    fun preload(keys: Iterable<String>) = keys.forEach(::load)

    private companion object {
        const val CACHE_SIZE = 32
    }
}
