package com.nexus.music.desktop.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.music.core.model.Song
import com.nexus.music.desktop.NexusEnv
import com.nexus.music.desktop.isDesktopPlayable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Minimal image loader: no Coil on desktop, and artwork comes from both disk and HTTP. */
object ImageCache {
    private val cache = ConcurrentHashMap<String, ImageBitmap>()
    private val failed = ConcurrentHashMap.newKeySet<String>()

    suspend fun load(source: String): ImageBitmap? = withContext(Dispatchers.IO) {
        cache[source]?.let { return@withContext it }
        if (source in failed) return@withContext null

        val bytes = runCatching {
            if (source.startsWith("http")) {
                NexusEnv.client.newCall(Request.Builder().url(source).build()).execute().use {
                    if (it.isSuccessful) it.body?.bytes() else null
                }
            } else {
                val path = Path.of(source)
                if (Files.exists(path)) Files.readAllBytes(path) else null
            }
        }.getOrNull()

        if (bytes == null || bytes.isEmpty()) {
            failed.add(source)
            return@withContext null
        }

        runCatching { org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap() }
            .onSuccess { cache[source] = it }
            .onFailure { failed.add(source) }
            .getOrNull()
    }
}

/** Translucent card surface with a hairline edge, used for every raised block. */
fun Modifier.glass(corner: Dp = 16.dp, strong: Boolean = false): Modifier = this
    .clip(RoundedCornerShape(corner))
    .background(if (strong) PanelHigh else Panel.copy(alpha = 0.72f))
    .border(1.dp, Hairline, RoundedCornerShape(corner))

@Composable
fun Artwork(
    source: String?,
    size: Dp,
    corner: Dp = 10.dp,
    elevation: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    var bitmap by remember(source) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(source) {
        bitmap = source?.takeIf { it.isNotBlank() }?.let { ImageCache.load(it) }
    }

    val shape = RoundedCornerShape(corner)
    Box(
        modifier
            .size(size)
            .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape) else Modifier)
            .clip(shape)
            .background(Brush.linearGradient(listOf(PanelHigh, Panel))),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                Icons.Filled.MusicNote,
                contentDescription = null,
                tint = TextLow,
                modifier = Modifier.size(size / 2.6f),
            )
        }
    }
}

/** Three bars that breathe, marking the row that is actually sounding. */
@Composable
fun EqualizerBars(color: Color = Cyan, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "eq")
    val durations = listOf(520, 360, 440)
    val bars = durations.mapIndexed { index, duration ->
        transition.animateFloat(
            initialValue = if (index == 1) 0.95f else 0.3f,
            targetValue = if (index == 1) 0.35f else 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(duration, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "bar$index",
        )
    }
    Row(
        modifier.height(14.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
    ) {
        bars.forEach { bar ->
            Box(
                Modifier
                    .width(3.dp)
                    .fillMaxHeight(bar.value)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color),
            )
        }
    }
}

/**
 * A seek bar built by hand rather than with Material's Slider: the thumb only appears on
 * hover, the fill carries the brand gradient, and the track thickens as you approach it.
 */
@Composable
fun GradientSeekBar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    brush: Brush = AccentBrush,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var dragFraction by remember { mutableStateOf<Float?>(null) }

    val shown = (dragFraction ?: progress).coerceIn(0f, 1f)
    val active = (hovered || dragFraction != null) && enabled
    val trackHeight by animateDpAsState(if (active) 6.dp else 4.dp, label = "track")

    Box(
        modifier
            .height(18.dp)
            .hoverable(interaction)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    onSeek((offset.x / size.width).coerceIn(0f, 1f))
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragEnd = {
                        dragFraction?.let(onSeek)
                        dragFraction = null
                    },
                    onDragCancel = { dragFraction = null },
                ) { change, _ ->
                    dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.07f)),
        )
        if (shown > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(shown)
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(brush),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (active) {
                    Box(
                        Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                    )
                }
            }
        }
    }
}

/**
 * One track. Hover turns the artwork into a play button and reveals the row actions,
 * which keeps the resting state quiet instead of a wall of icons.
 */
@Composable
fun TrackRow(
    song: Song,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    nowPlaying: Boolean = false,
    isFavorite: Boolean = false,
    actions: @Composable (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val playable = song.isDesktopPlayable()
    val actionAlpha by animateFloatAsState(if (hovered) 1f else 0f, label = "actions")

    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (hovered) Color.White.copy(alpha = 0.045f) else Color.Transparent)
            .hoverable(interaction)
            .clickable(enabled = playable, onClick = onPlay)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Artwork(song.artworkUri, 46.dp, 9.dp)
            if (hovered && playable) {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "Play",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
        ) {
            Text(
                song.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (nowPlaying) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    nowPlaying -> Cyan
                    !playable -> TextLow
                    else -> TextHigh
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (playable) {
                    listOfNotNull(song.artist.takeIf { it.isNotBlank() }, song.album)
                        .joinToString("  ·  ")
                } else {
                    "${song.artist}  ·  format not supported"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (playable) TextMid else Coral.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (nowPlaying) {
            EqualizerBars(modifier = Modifier.padding(end = 14.dp))
        }

        actions?.let {
            Row(
                Modifier.alpha(if (isFavorite) 1f else actionAlpha),
                verticalAlignment = Alignment.CenterVertically,
            ) { it() }
        }

        Text(
            formatDuration(song.durationMs),
            style = MaterialTheme.typography.labelMedium,
            color = TextLow,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

/** Square card used for the horizontal shelves on Home. */
@Composable
fun MediaCard(
    title: String,
    subtitle: String,
    artwork: String?,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val lift by animateDpAsState(if (hovered) 10.dp else 2.dp, label = "lift")

    Column(
        modifier
            .width(158.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (hovered) Color.White.copy(alpha = 0.05f) else Color.Transparent)
            .hoverable(interaction)
            .clickable(onClick = onPlay)
            .padding(10.dp),
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Artwork(artwork, 138.dp, 12.dp, elevation = lift)
            if (hovered) {
                Box(
                    Modifier
                        .padding(8.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(AccentBrush),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "Play",
                        tint = Color(0xFF04222A),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextMid,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    brush: Brush = AccentBrush,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        modifier
            .clip(CircleShape)
            .background(brush)
            .alpha(if (!enabled) 0.4f else if (hovered) 0.88f else 1f)
            .hoverable(interaction)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 11.dp),
    ) {
        Text(
            text,
            style = TextStyle(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF04222A),
            ),
        )
    }
}

@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        modifier
            .clip(CircleShape)
            .background(if (hovered) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .border(1.dp, if (hovered) HairlineBright else Hairline, CircleShape)
            .hoverable(interaction)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 11.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) TextHigh else TextLow,
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier.padding(start = 24.dp, top = 26.dp, bottom = 10.dp),
    )
}

@Composable
fun EmptyState(title: String, detail: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 40.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, Hairline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.MusicNote,
                contentDescription = null,
                tint = TextLow,
                modifier = Modifier.size(26.dp),
            )
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            detail,
            style = MaterialTheme.typography.bodySmall,
            color = TextMid,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

fun formatBytes(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes < 1024 * 1024 -> "%d KB".format(bytes / 1024)
    else -> "%.1f MB".format(bytes / 1024.0 / 1024.0)
}

fun formatDuration(millis: Long): String {
    if (millis <= 0) return "--:--"
    val seconds = TimeUnit.MILLISECONDS.toSeconds(millis)
    val minutes = seconds / 60
    val hours = minutes / 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes % 60, seconds % 60)
    } else {
        "%d:%02d".format(minutes, seconds % 60)
    }
}

/**
 * Progress as a travelling sine wave over the played portion and a flat line over the
 * rest. Decorative, but it reads as sound in a way a plain bar does not. The wave only
 * travels while audio is actually playing, so it doubles as a state indicator.
 */
@Composable
fun WaveSeekBar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    playing: Boolean = false,
    waveColor: Color = Color.White,
    trackColor: Color = Color.White.copy(alpha = 0.22f),
) {
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val shown = (dragFraction ?: progress).coerceIn(0f, 1f)

    val transition = rememberInfiniteTransition(label = "wave")
    val travelling by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
        label = "phase",
    )
    val phase = if (playing) travelling else 0f

    Canvas(
        modifier
            .height(34.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onSeek((offset.x / size.width).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        dragFraction?.let(onSeek)
                        dragFraction = null
                    },
                    onDragCancel = { dragFraction = null },
                ) { change, _ ->
                    dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                }
            },
    ) {
        val midY = size.height / 2f
        val played = size.width * shown
        val amplitude = 3.5.dp.toPx()
        val waveLength = 17.dp.toPx()
        val stroke = 2.dp.toPx()

        if (played > 1f) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, midY)
                var x = 0f
                while (x <= played) {
                    val y = midY + amplitude *
                        kotlin.math.sin((x / waveLength) * 2f * Math.PI.toFloat() + phase)
                    lineTo(x, y)
                    x += 2f
                }
            }
            drawPath(path, waveColor, style = Stroke(width = stroke, cap = StrokeCap.Round))
        }

        drawLine(
            color = trackColor,
            start = Offset(played, midY),
            end = Offset(size.width, midY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawCircle(waveColor, radius = 4.5.dp.toPx(), center = Offset(played, midY))
    }
}

/**
 * Average of the most colourful pixels in the artwork, used to tint the player.
 *
 * Grey and near-black pixels are skipped: cover art is often mostly background, and
 * averaging everything just yields mud.
 */
suspend fun dominantColorOf(bitmap: ImageBitmap, fallback: Color = Cyan): Color =
    withContext(Dispatchers.Default) {
        runCatching {
            val pixels = bitmap.toPixelMap()
            val stepX = maxOf(1, pixels.width / 36)
            val stepY = maxOf(1, pixels.height / 36)

            var r = 0.0
            var g = 0.0
            var b = 0.0
            var counted = 0

            var y = 0
            while (y < pixels.height) {
                var x = 0
                while (x < pixels.width) {
                    val pixel = pixels[x, y]
                    val max = maxOf(pixel.red, pixel.green, pixel.blue)
                    val min = minOf(pixel.red, pixel.green, pixel.blue)
                    val saturation = if (max <= 0f) 0f else (max - min) / max
                    if (saturation > 0.32f && max in 0.22f..0.97f) {
                        r += pixel.red
                        g += pixel.green
                        b += pixel.blue
                        counted++
                    }
                    x += stepX
                }
                y += stepY
            }

            if (counted < 12) return@runCatching fallback

            // Lift it so it still reads as an accent against a near-black background.
            val scale = 1.18f
            Color(
                red = ((r / counted) * scale).coerceIn(0.0, 1.0).toFloat(),
                green = ((g / counted) * scale).coerceIn(0.0, 1.0).toFloat(),
                blue = ((b / counted) * scale).coerceIn(0.0, 1.0).toFloat(),
            )
        }.getOrDefault(fallback)
    }

/** Accent for the given artwork, recomputed whenever the source changes. */
@Composable
fun rememberAccent(source: String?, fallback: Color = Cyan): Color {
    var accent by remember(source) { mutableStateOf(fallback) }
    LaunchedEffect(source) {
        val bitmap = source?.takeIf { it.isNotBlank() }?.let { ImageCache.load(it) }
        accent = bitmap?.let { dominantColorOf(it, fallback) } ?: fallback
    }
    return accent
}

/** One vertical equaliser band: drag the knob, or anywhere on the column. */
@Composable
fun EqBandSlider(
    label: String,
    gain: Double,
    minGain: Double,
    maxGain: Double,
    onChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val columnHeight = 116.dp
    val knob = 14.dp
    val fraction = ((gain - minGain) / (maxGain - minGain)).toFloat().coerceIn(0f, 1f)

    Column(
        modifier.width(34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .width(34.dp)
                .height(columnHeight)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val f = 1f - (offset.y / size.height).coerceIn(0f, 1f)
                        onChange(minGain + f * (maxGain - minGain))
                    }
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, _ ->
                        val f = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                        onChange(minGain + f * (maxGain - minGain))
                    }
                },
        ) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .width(4.dp)
                    .height(columnHeight)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
            )
            // Fill runs from the centre line, so cut and boost read differently.
            val centreFraction = ((0.0 - minGain) / (maxGain - minGain)).toFloat()
            val top = minOf(fraction, centreFraction)
            val span = kotlin.math.abs(fraction - centreFraction)
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = -(columnHeight * top))
                    .width(4.dp)
                    .height(columnHeight * span)
                    .clip(RoundedCornerShape(2.dp))
                    .background(AccentBrush),
            )
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (columnHeight - knob) * (1f - fraction))
                    .size(knob)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = TextLow,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            if (gain > 0) "+${gain.toInt()}" else gain.toInt().toString(),
            style = MaterialTheme.typography.labelSmall,
            color = if (kotlin.math.abs(gain) < 0.5) TextLow else Cyan,
        )
    }
}
