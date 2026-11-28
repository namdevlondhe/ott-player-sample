package dev.namdev.ottplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.namdev.ottplayer.core.Catalog
import dev.namdev.ottplayer.core.FormFactor
import dev.namdev.ottplayer.core.Stream

/**
 * Home screen: a hero for the focused title and one row per catalog row. On a TV the D-pad moves between cards
 * and the hero follows focus; on a phone the hero shows the first title and cards are tapped.
 */
@Composable
fun CatalogScreen(
    catalog: Catalog,
    deviceSummary: String,
    onPlay: (Stream) -> Unit,
    modifier: Modifier = Modifier,
    continueLabel: (Stream) -> String? = { null },
) {
    val dimens = LocalDimens.current
    val tv = LocalFormFactor.current == FormFactor.Tv
    var heroId by rememberSaveable { mutableStateOf(catalog.rows.first().streams.first()) }
    val hero = catalog.stream(heroId) ?: catalog.streams.first()
    // The first card takes focus once; coming back from the player must not jump focus to the top again.
    var initialFocusDone by rememberSaveable { mutableStateOf(!tv) }

    LazyColumn(
        modifier.fillMaxSize().background(OttColors.Background),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(dimens.cardSpacing),
    ) {
        item { Hero(hero, deviceSummary, continueLabel(hero), onPlay = { onPlay(hero) }, showPlay = !tv) }
        itemsIndexed(catalog.rows, key = { _, row -> row.title }) { rowIndex, row ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    row.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = OttColors.OnSurface,
                    modifier = Modifier.padding(horizontal = dimens.gutter),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = dimens.gutter, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(dimens.cardSpacing),
                ) {
                    items(catalog.row(row), key = { "${row.title}/${it.id}" }) { stream ->
                        val first = rowIndex == 0 && stream.id == row.streams.first()
                        PosterCard(
                            stream = stream,
                            continueLabel = continueLabel(stream),
                            onClick = { onPlay(stream) },
                            onFocused = { heroId = stream.id },
                            requestFocus = first && !initialFocusDone,
                            onFocusRequested = { initialFocusDone = true },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Hero(stream: Stream, deviceSummary: String, continueLabel: String?, onPlay: () -> Unit, showPlay: Boolean) {
    val dimens = LocalDimens.current
    // At least heroHeight, taller when the text needs it; drawn behind the status bar, with the text below it.
    Box(Modifier.fillMaxWidth().heightIn(min = dimens.heroHeight)) {
        Poster(stream.poster, Modifier.matchParentSize())
        Box(
            Modifier.matchParentSize().background(
                Brush.horizontalGradient(0f to OttColors.Background, 0.75f to Color.Transparent),
            ),
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0.5f to Color.Transparent, 1f to OttColors.Background),
            ),
        )
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = dimens.gutter, vertical = 20.dp)
                .fillMaxWidth(if (LocalFormFactor.current == FormFactor.Tv) 0.6f else 0.8f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "OTT Player · $deviceSummary",
                style = MaterialTheme.typography.labelLarge,
                color = OttColors.Primary,
            )
            Text(
                stream.title,
                fontSize = dimens.title,
                style = MaterialTheme.typography.headlineMedium,
                color = OttColors.OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stream.description,
                fontSize = dimens.body,
                color = OttColors.Muted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Tags(stream, continueLabel)
            if (showPlay) {
                PillButton(
                    if (continueLabel != null) "Continue" else "Play",
                    onPlay,
                    icon = Icons.Filled.PlayArrow,
                    accent = OttColors.Primary.copy(alpha = 0.3f),
                )
            }
        }
    }
}

@Composable
private fun Tags(stream: Stream, continueLabel: String?) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (stream.live) Badge("LIVE", OttColors.Live)
        stream.tags.forEach { Badge(it, Color.White.copy(alpha = 0.14f)) }
        continueLabel?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = OttColors.Primary) }
    }
}

@Composable
fun Badge(text: String, background: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = OttColors.OnSurface,
        modifier = Modifier
            .background(background, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun PosterCard(
    stream: Stream,
    continueLabel: String?,
    onClick: () -> Unit,
    onFocused: () -> Unit,
    requestFocus: Boolean,
    onFocusRequested: () -> Unit,
) {
    val dimens = LocalDimens.current
    val interaction = remember { MutableInteractionSource() }
    val focus = remember { FocusRequester() }
    // Requested from the card itself: a lazy row composes its items after the screen's own effects run.
    if (requestFocus) {
        LaunchedEffect(Unit) {
            runCatching { focus.requestFocus() }
            onFocusRequested()
        }
    }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier
            .focusRequester(focus)
            .width(dimens.cardWidth)
            .scale(if (focused) dimens.focusScale else 1f)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .semantics { contentDescription = stream.title }
            .pressable(interaction, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(shape)
                .focusBorder(focused, shape, dimens.focusBorder),
        ) {
            Poster(stream.poster, Modifier.fillMaxSize())
            Row(
                Modifier.align(Alignment.TopStart).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (stream.live) Badge("LIVE", OttColors.Live)
                if (stream.drm != null) {
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = "Protected",
                        tint = OttColors.OnSurface,
                        modifier = Modifier
                            .background(OttColors.Scrim, RoundedCornerShape(4.dp))
                            .padding(3.dp)
                            .width(14.dp),
                    )
                }
            }
        }
        Text(
            stream.title,
            style = MaterialTheme.typography.labelLarge,
            color = if (focused) OttColors.OnSurface else OttColors.Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            continueLabel ?: stream.tags.joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = if (continueLabel != null) OttColors.Primary else OttColors.Muted,
            maxLines = 1,
        )
    }
}
