package dev.namdev.ottplayer

import dev.namdev.ottplayer.core.Catalog
import java.io.File

/** The app's real catalog, read from the source tree (Robolectric runs tests from the module directory). */
val testCatalog: Catalog by lazy { Catalog.parse(File("src/main/assets/catalog.json").readText()) }

fun stream(id: String) = testCatalog.stream(id)!!
