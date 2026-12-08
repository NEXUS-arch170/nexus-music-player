package com.nexus.music.desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.music.desktop.AppModel
import com.nexus.music.desktop.audio.RepeatMode

enum class Screen(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    LIBRARY("Library", Icons.Filled.LibraryMusic),
    SEARCH("Search", Icons.Filled.Search),
    DOWNLOADS("Downloads", Icons.Filled.Download),
    SETTINGS("Settings", Icons.Filled.Settings),
}

/** Obsidian base with two soft glows, mirroring the ambient bloom in the app icon. */
private fun Modifier.appBackground(): Modifier = drawBehind {
    drawRect(Brush.verticalGradient(listOf(InkSoft, Ink)))
    drawRect(
        Brush.radialGradient(
            colors = listOf(Cyan.copy(alpha = 0.11f), Color.Transparent),
            center = Offset(size.width * 0.06f, size.height * 0.94f),
            radius = size.minDimension * 0.9f,
        ),
    )
    drawRect(
        Brush.radialGradient(
            colors = listOf(Violet.copy(alpha = 0.12f), Color.Transparent),
            center = Offset(size.width * 0.94f, size.height * 0.04f),
            radius = size.minDimension * 0.85f,
        ),
    )
}

@Composable
fun App(model: AppModel) {
    var screen by remember { mutableStateOf(Screen.HOME) }
    var fullScreen by remember { mutableStateOf(false) }
    val status by model.status.collectAsState()

    if (fullScreen) {
        FullPlayer(model) { fullScreen = false }
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .appBackground(),
    ) {
        Row(Modifier.weight(1f)) {
            Sidebar(screen) { screen = it }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                when (screen) {
                    Screen.HOME -> HomeView(model) { screen = it }
                    Screen.LIBRARY -> LibraryView(model)
                    Screen.SEARCH -> SearchView(model)
                    Screen.DOWNLOADS -> DownloadsView(model)
                    Screen.SETTINGS -> SettingsView(model)
                }

                StatusToast(
                    message = status,
                    onDismiss = model::clearStatus,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(20.dp),
                )
            }
        }
        PlayerBar(model) { fullScreen = true }
    }
}

/**
 * Kept as its own composable on purpose: inside the content Box this sits in, both
 * BoxScope and RowScope are implicit and AnimatedVisibility binds to the wrong overload.
 */
@Composable
private fun StatusToast(message: String?, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Box(
            Modifier
                .glass(corner = 12.dp, strong = true)
                .clickable(onClick = onDismiss)
                .padding(horizontal = 18.dp, vertical = 11.dp),
        ) {
            Text(
                message.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = TextHigh,
            )
        }
    }
}

@Composable
private fun Sidebar(current: Screen, onSelect: (Screen) -> Unit) {
    Column(
        Modifier
            .width(214.dp)
            .fillMaxHeight()
            .background(Color.Black.copy(alpha = 0.28f))
            .drawBehind {
                drawRect(
                    color = Hairline,
                    topLeft = Offset(size.width - 1f, 0f),
                    size = androidx.compose.ui.geometry.Size(1f, size.height),
                )
            }
            .padding(vertical = 22.dp),
    ) {
        Row(
            Modifier.padding(start = 24.dp, bottom = 26.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(AccentBrush),
            )
            Text(
                "NEXUS",
                style = TextStyle(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp,
                    brush = AccentBrush,
                ),
                modifier = Modifier.padding(start = 10.dp),
            )
        }

        Screen.entries.forEach { screen ->
            NavItem(screen, screen == current) { onSelect(screen) }
        }

        Spacer(Modifier.weight(1f))
        Text(
            "Offline first · YouTube enabled",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(start = 24.dp, end = 16.dp),
        )
    }
}

@Composable
private fun NavItem(screen: Screen, selected: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(
                when {
                    selected -> Cyan.copy(alpha = 0.10f)
                    hovered -> Color.White.copy(alpha = 0.05f)
                    else -> Color.Transparent
                },
            )
            .hoverable(interaction)
            .clickable(onClick = onClick)
            .padding(start = 9.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(18.dp)
                .clip(CircleShape)
                .background(if (selected) AccentBrush else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))),
        )
        Icon(
            screen.icon,
            contentDescription = screen.label,
            tint = if (selected) Cyan else TextMid,
            modifier = Modifier
                .padding(start = 11.dp)
                .size(19.dp),
        )
        Text(
            screen.label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) TextHigh else TextMid,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

@Composable
private fun PlayerBar(model: AppModel, onExpand: () -> Unit) {
    val state by model.player.state.collectAsState()
    val library by model.library.collectAsState()

    val current = state.current
    val isFavorite = current != null && library.favorites.contains(current.id)

    Column(
        Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.42f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Hairline),
        )

        state.error?.let { message ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Coral.copy(alpha = 0.10f))
                    .padding(horizontal = 24.dp, vertical = 7.dp),
            ) {
                Text(message, style = MaterialTheme.typography.bodySmall, color = Coral)
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .height(92.dp)
                .padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left: what is playing
            Row(
                Modifier
                    .width(290.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = current != null, onClick = onExpand)
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Artwork(current?.artworkUri, 56.dp, 11.dp, elevation = 8.dp)
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 13.dp),
                ) {
                    Text(
                        current?.title ?: "Nothing playing",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (current == null) TextLow else TextHigh,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        when {
                            state.preparing -> "Fetching ${state.fetchPercent}%" +
                                if (state.fetchTotalBytes > 0) {
                                    "  ·  ${formatBytes(state.fetchTotalBytes)}"
                                } else {
                                    ""
                                }
                            current != null -> current.artist
                            else -> "Pick something from your library"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.preparing) Cyan else TextMid,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconToggle(
                    icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    description = "Favourite",
                    active = isFavorite,
                    activeTint = Coral,
                    enabled = current != null,
                ) { current?.let(model::toggleFavorite) }
            }

            // Centre: transport and progress
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconToggle(Icons.Filled.Shuffle, "Shuffle", state.shuffle, Cyan, size = 17.dp) {
                        model.player.toggleShuffle()
                    }
                    IconToggle(Icons.Filled.SkipPrevious, "Previous", false, Cyan, size = 23.dp) {
                        model.player.previous()
                    }

                    PlayButton(
                        playing = state.playing,
                        busy = state.preparing,
                        onClick = model.player::togglePlayPause,
                    )

                    IconToggle(Icons.Filled.SkipNext, "Next", false, Cyan, size = 23.dp) {
                        model.player.next()
                    }
                    IconToggle(
                        icon = if (state.repeat == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                        description = "Repeat",
                        active = state.repeat != RepeatMode.OFF,
                        activeTint = Cyan,
                        size = 17.dp,
                    ) { model.player.cycleRepeat() }
                }

                Row(
                    Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        formatDuration(state.positionMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextLow,
                        modifier = Modifier.width(44.dp),
                    )
                    GradientSeekBar(
                        progress = state.progress,
                        onSeek = model.player::seekToFraction,
                        enabled = current != null,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        formatDuration(state.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextLow,
                        modifier = Modifier.padding(start = 10.dp).width(44.dp),
                    )
                }
            }

            // Right: video and volume
            Row(
                Modifier.width(190.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                current?.videoId?.let { videoId ->
                    IconToggle(Icons.Filled.Videocam, "Watch video", false, Cyan) {
                        model.watchVideo(videoId, current.title)
                    }
                }
                Icon(
                    Icons.Filled.VolumeUp,
                    contentDescription = null,
                    tint = TextLow,
                    modifier = Modifier
                        .padding(start = 6.dp, end = 10.dp)
                        .size(17.dp),
                )
                GradientSeekBar(
                    progress = state.volume.toFloat(),
                    onSeek = { model.setVolume(it.toDouble()) },
                    brush = Brush.linearGradient(listOf(TextMid, TextHigh)),
                    modifier = Modifier.width(86.dp),
                )
            }
        }
    }
}

@Composable
private fun PlayButton(playing: Boolean, busy: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Box(
        Modifier
            .padding(horizontal = 4.dp)
            .size(if (hovered) 46.dp else 44.dp)
            .clip(CircleShape)
            .background(AccentBrush)
            .hoverable(interaction)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = Color(0xFF04222A),
            )
        } else {
            Icon(
                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (playing) "Pause" else "Play",
                tint = Color(0xFF04222A),
                modifier = Modifier.size(25.dp),
            )
        }
    }
}

@Composable
private fun IconToggle(
    icon: ImageVector,
    description: String,
    active: Boolean,
    activeTint: Color,
    enabled: Boolean = true,
    size: androidx.compose.ui.unit.Dp = 19.dp,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Box(
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (hovered && enabled) Color.White.copy(alpha = 0.07f) else Color.Transparent)
            .hoverable(interaction)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = when {
                !enabled -> TextLow.copy(alpha = 0.5f)
                active -> activeTint
                hovered -> TextHigh
                else -> TextMid
            },
            modifier = Modifier.size(size),
        )
    }
}
