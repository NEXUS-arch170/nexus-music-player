package com.nexus.music.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.music.desktop.AppModel
import com.nexus.music.desktop.audio.PlaybackController
import com.nexus.music.desktop.audio.RepeatMode
import com.nexus.music.lyrics.Lyrics
import kotlin.math.abs

/**
 * The whole-window player: artwork on the left, the queue on the right, transport across
 * the bottom.
 *
 * The right panel shows the queue rather than lyrics because Nexus has no lyrics source,
 * and an empty lyrics pane would be worse than a useful one.
 */
@Composable
fun FullPlayer(model: AppModel, onCollapse: () -> Unit) {
    val state by model.player.state.collectAsState()
    val library by model.library.collectAsState()
    val current = state.current
    val isFavorite = current != null && library.favorites.contains(current.id)
    val accent = rememberAccent(current?.artworkUri)

    Box(Modifier.fillMaxSize().background(Ink)) {
        ArtBackdrop(current?.artworkUri)

        Column(Modifier.fillMaxSize().padding(horizontal = 34.dp, vertical = 22.dp)) {
            // Top bar
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIcon(Icons.Filled.KeyboardArrowDown, "Close", onClick = onCollapse)
                Text(
                    "NEXUS",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextLow,
                    fontWeight = FontWeight.Bold,
                )
            }

            Row(
                Modifier.weight(1f).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left: the record
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Artwork(
                        current?.artworkUri,
                        size = 330.dp,
                        corner = 18.dp,
                        elevation = 26.dp,
                    )
                    Text(
                        current?.title ?: "Nothing playing",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 26.dp).width(330.dp),
                    )
                    Text(
                        current?.artist.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMid,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp).width(330.dp),
                    )
                    if (state.preparing) {
                        Row(
                            Modifier.padding(top = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = accent,
                            )
                            Text(
                                "Fetching ${state.fetchPercent}%" +
                                    if (state.fetchTotalBytes > 0) {
                                        "  ·  ${formatBytes(state.fetchTotalBytes)}"
                                    } else {
                                        ""
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = accent,
                                modifier = Modifier.padding(start = 10.dp),
                            )
                        }
                    }
                }

                SidePanel(
                    model = model,
                    state = state,
                    accent = accent,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }

            // Progress
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    formatDuration(state.positionMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMid,
                    modifier = Modifier.width(52.dp),
                )
                WaveSeekBar(
                    progress = state.progress,
                    onSeek = model.player::seekToFraction,
                    playing = state.playing,
                    waveColor = accent,
                    modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                )
                Text(
                    formatDuration(state.durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMid,
                    modifier = Modifier.width(52.dp),
                    textAlign = TextAlign.End,
                )
            }

            // Transport
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIcon(
                    if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    "Favourite",
                    tint = if (isFavorite) Coral else TextMid,
                    enabled = current != null,
                ) { current?.let(model::toggleFavorite) }

                RoundIcon(
                    Icons.Filled.Shuffle,
                    "Shuffle",
                    tint = if (state.shuffle) Cyan else TextMid,
                ) { model.player.toggleShuffle() }

                RoundIcon(Icons.Filled.SkipPrevious, "Previous", size = 26.dp) {
                    model.player.previous()
                }

                BigPlayButton(
                    playing = state.playing,
                    busy = state.preparing,
                    onClick = model.player::togglePlayPause,
                )

                RoundIcon(Icons.Filled.SkipNext, "Next", size = 26.dp) { model.player.next() }

                RoundIcon(
                    if (state.repeat == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    "Repeat",
                    tint = if (state.repeat != RepeatMode.OFF) Cyan else TextMid,
                ) { model.player.cycleRepeat() }

                current?.videoId?.let { videoId ->
                    RoundIcon(Icons.Filled.Videocam, "Watch video") {
                        model.watchVideo(videoId, current.title)
                    }
                }

                Spacer(Modifier.width(18.dp))
                Icon(
                    Icons.Filled.VolumeUp,
                    contentDescription = null,
                    tint = TextLow,
                    modifier = Modifier.size(17.dp),
                )
                GradientSeekBar(
                    progress = state.volume.toFloat(),
                    onSeek = { model.setVolume(it.toDouble()) },
                    brush = Brush.linearGradient(listOf(TextMid, TextHigh)),
                    modifier = Modifier.width(96.dp).padding(start = 10.dp),
                )
            }
        }
    }
}

/** Tinted wash of the current artwork, so the screen takes on the colour of the record. */
@Composable
private fun ArtBackdrop(source: String?) {
    var bitmap by remember(source) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(source) {
        bitmap = source?.takeIf { it.isNotBlank() }?.let { ImageCache.load(it) }
    }

    Box(Modifier.fillMaxSize()) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(0.16f),
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Ink.copy(alpha = 0.70f), Ink.copy(alpha = 0.94f), Ink),
                ),
            ),
        )
    }
}

/** Lyrics when we have them, the queue otherwise, with a chip to switch. */
@Composable
private fun SidePanel(
    model: AppModel,
    state: PlaybackController.State,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val lyrics by model.lyrics.collectAsState()
    val loading by model.lyricsLoading.collectAsState()
    var showQueue by remember { mutableStateOf(false) }

    val available = lyrics?.isEmpty == false

    Box(modifier) {
        when {
            showQueue || (!available && !loading) ->
                QueuePanel(model, state.index, Modifier.fillMaxSize())

            loading -> Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = accent)
                Text(
                    "Looking for lyrics…",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextLow,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }

            else -> LyricsPanel(
                lyrics = lyrics!!,
                positionMs = state.positionMs,
                accent = accent,
                onSeek = model.player::seekTo,
            )
        }

        if (available) {
            PanelChip(
                text = if (showQueue) "Lyrics" else "Queue",
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
            ) { showQueue = !showQueue }

            if (!showQueue && lyrics?.synced == true) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        "Synced",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricsPanel(
    lyrics: Lyrics,
    positionMs: Long,
    accent: Color,
    onSeek: (Long) -> Unit,
) {
    val listState = rememberLazyListState()
    val active = lyrics.activeIndexAt(positionMs)

    LaunchedEffect(active) {
        if (active >= 0) {
            runCatching { listState.animateScrollToItem(maxOf(0, active - 3)) }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
    ) {
        itemsIndexed(lyrics.lines) { index, line ->
            val isActive = lyrics.synced && index == active
            val distance = abs(index - active)
            val fade = when {
                isActive -> 1f
                !lyrics.synced -> 0.78f
                distance == 1 -> 0.5f
                distance == 2 -> 0.32f
                else -> 0.19f
            }
            val interaction = remember { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()

            Text(
                // Instrumental gaps come through as empty lines; hold the space.
                line.text.ifBlank { "♪" },
                style = MaterialTheme.typography.titleMedium,
                fontSize = if (isActive) 22.sp else 18.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    isActive -> TextHigh
                    hovered -> TextHigh.copy(alpha = 0.8f)
                    else -> TextHigh.copy(alpha = fade)
                },
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .hoverable(interaction)
                    .clickable(enabled = lyrics.synced) { onSeek(line.timeMs) }
                    .padding(horizontal = 26.dp, vertical = 9.dp),
            )
        }
    }
}

@Composable
private fun PanelChip(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (hovered) 0.12f else 0.06f))
            .hoverable(interaction)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = TextMid)
    }
}

@Composable
private fun QueuePanel(model: AppModel, currentIndex: Int, modifier: Modifier = Modifier) {
    val state by model.player.state.collectAsState()
    val listState = rememberLazyListState()

    LaunchedEffect(currentIndex) {
        if (currentIndex >= 0 && state.queue.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(maxOf(0, currentIndex - 2)) }
        }
    }

    if (state.queue.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text("The queue is empty", style = MaterialTheme.typography.bodySmall, color = TextLow)
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
    ) {
        itemsIndexed(state.queue) { index, song ->
            val distance = abs(index - currentIndex)
            val isCurrent = index == currentIndex
            // Fade with distance, the way a lyric sheet does.
            val fade = when {
                isCurrent -> 1f
                distance == 1 -> 0.55f
                distance == 2 -> 0.34f
                else -> 0.2f
            }
            val interaction = remember { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()

            Text(
                song.title,
                style = MaterialTheme.typography.titleMedium,
                fontSize = if (isCurrent) 21.sp else 17.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                color = if (isCurrent) TextHigh else TextHigh.copy(alpha = if (hovered) 0.85f else fade),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .hoverable(interaction)
                    .clickable { model.player.skipTo(index) }
                    .padding(horizontal = 26.dp, vertical = 11.dp),
            )
        }
    }
}

@Composable
private fun BigPlayButton(playing: Boolean, busy: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Box(
        Modifier
            .padding(horizontal = 14.dp)
            .size(if (hovered) 64.dp else 60.dp)
            .clip(CircleShape)
            .background(Color.White)
            .hoverable(interaction)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            CircularProgressIndicator(
                Modifier.size(24.dp),
                strokeWidth = 2.5.dp,
                color = Ink,
            )
        } else {
            Icon(
                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (playing) "Pause" else "Play",
                tint = Ink,
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

@Composable
private fun RoundIcon(
    icon: ImageVector,
    description: String,
    tint: Color = TextMid,
    size: Dp = 21.dp,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (hovered && enabled) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .hoverable(interaction)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (!enabled) TextLow.copy(alpha = 0.4f) else if (hovered) TextHigh else tint,
            modifier = Modifier.size(size),
        )
    }
}
