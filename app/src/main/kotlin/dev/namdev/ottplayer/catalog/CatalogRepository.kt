package dev.namdev.ottplayer.catalog

import android.content.Context
import dev.namdev.ottplayer.core.Catalog

/**
 * The catalog ships in assets so the sample runs without a backend. A real app fetches the same JSON from its
 * content API; [Catalog.parse] validates it either way.
 */
object CatalogRepository {
    fun load(context: Context): Catalog =
        context.assets.open("catalog.json").bufferedReader().use { Catalog.parse(it.readText()) }
}
