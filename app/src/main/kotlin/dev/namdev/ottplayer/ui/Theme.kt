package dev.namdev.ottplayer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.namdev.ottplayer.catalog.PosterLoader
import dev.namdev.ottplayer.core.FormFactor

object OttColors {
    val Background = Color(0xFF0D0F13)
    val Surface = Color(0xFF171A21)
    val SurfaceRaised = Color(0xFF242833)
    val Primary = Color(0xFFF2B544)
    val OnPrimary = Color(0xFF1A1300)
    val OnSurface = Color(0xFFEDEFF3)
    val Muted = Color(0xFF9BA2AF)
    val Live = Color(0xFFE5484D)
    val Focus = Color(0xFFFFFFFF)
    val Scrim = Color(0xCC000000)
}

/** Sizes per form factor: a TV is read from three metres away, a phone from thirty centimetres. */
@Immutable
data class OttDimens(
    val gutter: Dp,
    val cardWidth: Dp,
    val cardSpacing: Dp,
    val heroHeight: Dp,
    val iconButton: Dp,
    val title: TextUnit,
    val body: TextUnit,
    val focusBorder: Dp,
    val focusScale: Float,
) {
    companion object {
        val Phone = OttDimens(16.dp, 200.dp, 12.dp, 220.dp, 48.dp, 22.sp, 14.sp, 2.dp, 1f)
        val Tv = OttDimens(48.dp, 240.dp, 20.dp, 230.dp, 56.dp, 30.sp, 16.sp, 3.dp, 1.08f)
    }
}

val LocalFormFactor = staticCompositionLocalOf { FormFactor.Phone }
val LocalDimens = staticCompositionLocalOf { OttDimens.Phone }
val LocalPosters = staticCompositionLocalOf<PosterLoader?> { null }

@Composable
fun OttTheme(formFactor: FormFactor, posters: PosterLoader?, content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = OttColors.Primary,
        onPrimary = OttColors.OnPrimary,
        background = OttColors.Background,
        onBackground = OttColors.OnSurface,
        surface = OttColors.Surface,
        onSurface = OttColors.OnSurface,
        surfaceVariant = OttColors.SurfaceRaised,
        onSurfaceVariant = OttColors.Muted,
        error = OttColors.Live,
    )
    val base = Typography()
    val typography = base.copy(
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    )
    CompositionLocalProvider(
        LocalFormFactor provides formFactor,
        LocalDimens provides if (formFactor == FormFactor.Tv) OttDimens.Tv else OttDimens.Phone,
        LocalPosters provides posters,
    ) {
        MaterialTheme(colorScheme = colors, typography = typography, content = content)
    }
}
