package com.himinima.aetherbrowser.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.himinima.aetherbrowser.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Текущее состояние воспроизведения медиа на открытой странице. */
data class MediaState(
    val title: String = "",
    val artist: String = "",
    val art: String = "",
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val playing: Boolean = false,
    val canPrev: Boolean = false,
    val canNext: Boolean = false,
    val pageUrl: String = ""
)

/**
 * Эффект «волшебной лампы»: круг света, вырастающий из кнопки новой вкладки
 * и заливающий шапку, затем уходящий вверх.
 */
@Composable
fun MagicLampOverlay(
    origin: IntOffset,
    playKey: Int,
    onFinished: () -> Unit
) {
    val progress = remember(playKey) { Animatable(0f) }
    LaunchedEffect(playKey) {
        if (playKey <= 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
        onFinished()
    }
    if (playKey <= 0 || progress.value >= 0.999f) return
    val p = progress.value
    val radius = with(LocalDensity.current) { 260.dp.toPx() } * p
    Canvas(Modifier.fillMaxSize()) {
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color(0xFFFFF6C2).copy(alpha = (1f - p) * 0.90f),
                0.45f to Color(0xFFFFD25C).copy(alpha = (1f - p) * 0.55f),
                1.0f to Color.Transparent
            ),
            radius = radius,
            center = Offset(origin.x.toFloat(), origin.y.toFloat())
        )
    }
}

/**
 * Мини-плеер в шапке браузера: обложка слева, три кнопки справа
 * (назад / пауза-плей / следующая), внизу вейв-прогрессбар песни.
 */
@Composable
fun MiniPlayerBar(
    state: MediaState,
    onPrev: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val bg = claudeButtonBg()
    val scope = rememberCoroutineScope()
    val swipeX = remember { Animatable(0f) }
    var widthPx by remember { mutableIntStateOf(0) }
    val backSpring = spring<Float>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)

    // локальная экстраполяция позиции между обновлениями из страницы
    var positionMs by remember(state.positionMs) { mutableLongStateOf(state.positionMs) }
    LaunchedEffect(state.playing, state.positionMs, state.durationMs) {
        while (state.playing) {
            delay(250)
            positionMs += 250
            if (state.durationMs > 0) positionMs = positionMs.coerceAtMost(state.durationMs)
        }
    }
    val progress = if (state.durationMs > 0) {
        (positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { widthPx = it.width }
            .offset { IntOffset(swipeX.value.roundToInt(), 0) }
            .pointerInput(state.title) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val maxX = (if (widthPx > 0) widthPx.toFloat() else 1000f) + 200f
                        scope.launch { swipeX.snapTo((swipeX.value + dragAmount).coerceIn(0f, maxX)) }
                    },
                    onDragEnd = {
                        val w = if (widthPx > 0) widthPx.toFloat() else 1000f
                        val threshold = if (widthPx > 0) widthPx * 0.28f else 140f
                        if (swipeX.value > threshold) {
                            // карточка уезжает за правый край экрана целиком, без затухания
                            scope.launch {
                                swipeX.animateTo(w + 120f, tween(200, easing = FastOutSlowInEasing))
                                onDismiss()
                            }
                        } else {
                            scope.launch { swipeX.animateTo(0f, backSpring) }
                        }
                    },
                    onDragCancel = { scope.launch { swipeX.animateTo(0f, backSpring) } }
                )
            }
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AlbumArt(artUrl = state.art, title = state.title, size = 42.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = state.title.ifBlank { "Аудио" },
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (state.artist.isNotBlank()) {
                    Text(
                        text = state.artist,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            PlayerButton(
                icon = Icons.Rounded.SkipPrevious,
                description = "Предыдущая",
                enabled = state.canPrev,
                onClick = onPrev
            )
            PlayerButton(
                icon = if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                description = if (state.playing) "Пауза" else "Играть",
                size = 40.dp,
                onClick = onToggle
            )
            PlayerButton(
                icon = Icons.Rounded.SkipNext,
                description = "Следующая",
                enabled = state.canNext,
                onClick = onNext
            )
        }
        Spacer(Modifier.height(6.dp))
        SongWaveProgress(
            progress = progress,
            playing = state.playing,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        )
    }
}

@Composable
private fun PlayerButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    size: Dp = 36.dp,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .hapticClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
            modifier = Modifier.size(size * 0.58f)
        )
    }
}

/** Обложка песни: грузится по ссылке artwork, пока грузится/нет — иконка ноты. */
@Composable
private fun AlbumArt(artUrl: String, title: String, size: Dp) {
    var bmp by remember(artUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(artUrl) {
        bmp = if (artUrl.isBlank()) null else withContext(Dispatchers.IO) {
            runCatching {
                val conn = (java.net.URL(artUrl).openConnection() as java.net.HttpURLConnection)
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.instanceFollowRedirects = true
                conn.setRequestProperty("User-Agent", "Mozilla/5.0")
                conn.inputStream.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
    }
    val shape = RoundedCornerShape(size / 3.2f)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            Image(
                bitmap = b.asImageBitmap(),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Rounded.MusicNote,
                null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.5f)
            )
        }
    }
}

/**
 * Волновой прогрессбар песни в духе Material 3 Expressive (LinearWavyProgressIndicator):
 * толстая активная волна с закруглёнными концами, плоский трек с зазором и точкой-стопом.
 * На паузе волна выравнивается (амплитуда гасится в ноль) и движение останавливается.
 */
@Composable
fun SongWaveProgress(
    progress: Float,
    playing: Boolean = true,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val p = progress.coerceIn(0f, 1f)
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)

    // фаза волны: пока играет — бежит, на паузе замирает
    val phase = remember { Animatable(0f) }
    LaunchedEffect(playing) {
        if (playing) {
            phase.snapTo(0f)
            while (true) {
                phase.animateTo(1f, tween(1200, easing = LinearEasing))
                phase.snapTo(0f)
            }
        }
    }
    // амплитуда: играет — полная волна, пауза — ровная полоса
    val amplitude by animateFloatAsState(
        targetValue = if (playing) 1f else 0f,
        animationSpec = tween(280, easing = FastOutSlowInEasing),
        label = "songWaveAmplitude"
    )

    Canvas(modifier.fillMaxWidth().height(20.dp)) {
        val w = size.width
        val cy = size.height / 2f
        val strokeW = 4.dp.toPx()
        val gap = 4.dp.toPx()
        val stopR = 2.dp.toPx()
        val waveLen = 26.dp.toPx()
        val maxAmp = 4.5.dp.toPx() * amplitude
        val activeW = (w * p).coerceIn(0f, w)
        val stopX = w - stopR

        // плоский трек (продолжение после активной волны, с зазором) + точка-стоп
        val trackStart = if (activeW > 0f) (activeW + gap).coerceAtMost(stopX) else 0f
        val trackEnd = (stopX - gap).coerceAtLeast(trackStart)
        if (trackEnd > trackStart) {
            drawLine(
                color = trackColor,
                start = Offset(trackStart, cy),
                end = Offset(trackEnd, cy),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
        drawCircle(color = trackColor, radius = stopR, center = Offset(stopX, cy))

        // активная часть: волнистая линия с закруглёнными концами
        if (activeW > strokeW && p > 0.002f) {
            val path = Path()
            val steps = (activeW / 2f).toInt().coerceIn(24, 480)
            for (i in 0..steps) {
                val x = activeW * i / steps
                val y = cy + sin((x / waveLen) * 2f * PI.toFloat() - phase.value * 2f * PI.toFloat()) * maxAmp
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
            )
        }
    }
}
