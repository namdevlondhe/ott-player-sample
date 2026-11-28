package dev.namdev.ottplayer.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A poster from assets, decoded off the main thread; a plain surface until it is ready. */
@Composable
fun Poster(name: String, modifier: Modifier = Modifier) {
    val loader = LocalPosters.current
    // key(): produceState would otherwise keep the previous poster for a moment when the name changes.
    key(name) {
        val image: ImageBitmap? by produceState(loader?.cached(name), loader) {
            if (value == null && loader != null) value = withContext(Dispatchers.IO) { loader.load(name) }
        }
        val current = image
        if (current == null) {
            Box(modifier.background(OttColors.SurfaceRaised))
        } else {
            Image(current, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
        }
    }
}
