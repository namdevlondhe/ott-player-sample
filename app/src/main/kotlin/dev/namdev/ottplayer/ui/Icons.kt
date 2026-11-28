package dev.namdev.ottplayer.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Player glyphs missing from material-icons-core, from the Material icon paths (24 dp grid). */
object PlayerIcons {
    val Pause = icon("Pause", "M6,19h4V5H6v14zM14,5v14h4V5h-4z")
    val Rewind = icon("Rewind", "M11,18V6l-8.5,6 8.5,6zM11.5,12l8.5,6V6l-8.5,6z")
    val Forward = icon("Forward", "M4,18l8.5,-6L4,6v12zM13,6v12l8.5,-6L13,6z")
    val Subtitles = icon(
        "Subtitles",
        "M20,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2zM4,12h4v2H4v-2z" +
            "M14,18H4v-2h10v2zM20,18h-4v-2h4v2zM20,14H10v-2h10v2z",
    )
    val PictureInPicture = icon(
        "PictureInPicture",
        "M19,11h-8v6h8v-6zM23,19V4.98C23,3.88 22.1,3 21,3H3c-1.1,0 -2,0.88 -2,1.98V19c0,1.1 0.9,2 2,2h18" +
            "c1.1,0 2,-0.9 2,-2zM21,19.02H3V4.97h18v14.05z",
    )
    val SkipToLive = icon("SkipToLive", "M6,18l8.5,-6L6,6v12zM16,6v12h2V6h-2z")

    private fun icon(name: String, path: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(path), fill = SolidColor(Color.White))
        .build()
}
