package com.himinima.aetherbrowser

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.drag
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import java.util.Calendar
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.himinima.aetherbrowser.data.BookmarkStore
import com.himinima.aetherbrowser.data.SearchEngine
import com.himinima.aetherbrowser.data.Settings
import com.himinima.aetherbrowser.ui.*
import com.himinima.aetherbrowser.ui.hapticClickable

@Composable
fun HomeScreen(
    bookmarkVersion: Int,
    onOpenUrl: (String) -> Unit,
    incognito: Boolean = false
) {
    val bookmarks = remember(bookmarkVersion) { BookmarkStore.all() }
    val popularQueries = remember(Loc.current) {
        PopularQueries.today(Interests.parse(Settings.interests))
    }
    val nickname = remember { Settings.nickname }
    val myScheme = materialYouScheme()
    val scroll = rememberScrollState()
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val scale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.94f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow),
        label = "homeScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessLow),
        label = "homeAlpha"
    )

    Box(Modifier.fillMaxSize()) {
        // Outline-обои: повторяют композицию референса линиями в цветах системы/Material You
        OutlineWallpaper(
            scheme = myScheme ?: MaterialTheme.colorScheme,
            dark = LocalIsDark.current,
            modifier = Modifier.matchParentSize()
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(40.dp))

            Column(
                Modifier
                    .fillMaxWidth()
                    .scale(scale),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                var dragOffsetX by remember { mutableFloatStateOf(0f) }
                var dragOffsetY by remember { mutableFloatStateOf(0f) }
                var mascotMood by remember { mutableStateOf(MascotMood.NORMAL) }
                val density = LocalDensity.current

                val animatedDragX by animateFloatAsState(
                    targetValue = dragOffsetX,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
                    label = "mascotDragX"
                )
                val animatedDragY by animateFloatAsState(
                    targetValue = dragOffsetY,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
                    label = "mascotDragY"
                )

                LaunchedEffect(mascotMood) {
                    if (mascotMood == MascotMood.HAPPY) {
                        kotlinx.coroutines.delay(650)
                        mascotMood = MascotMood.NORMAL
                    }
                }

                Box(contentAlignment = Alignment.Center) {
                    // Material You — только для маскота на главной (и его свечения), остальной UI в палитре Claude
                    val mascotContent: @Composable () -> Unit = {
                        Box(
                            Modifier
                                .size(188.dp)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f * alpha),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Box(
                            Modifier
                                .size(158.dp)
                                .graphicsLayer {
                                    translationX = animatedDragX
                                    translationY = animatedDragY
                                }
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { mascotMood = MascotMood.WOW },
                                        onDragEnd = {
                                            dragOffsetX = 0f
                                            dragOffsetY = 0f
                                            mascotMood = MascotMood.HAPPY
                                        },
                                        onDragCancel = {
                                            dragOffsetX = 0f
                                            dragOffsetY = 0f
                                            mascotMood = MascotMood.NORMAL
                                        }
                                    ) { change, dragAmount ->
                                        change.consume()
                                        val maxDrag = with(density) { 90.dp.toPx() }
                                        dragOffsetX = (dragOffsetX + dragAmount.x * 0.7f).coerceIn(-maxDrag, maxDrag)
                                        dragOffsetY = (dragOffsetY + dragAmount.y * 0.7f).coerceIn(-maxDrag, maxDrag)
                                    }
                                }
                        ) {
                            AetherMascot(
                                size = 158.dp,
                                mood = mascotMood,
                                isActive = false,
                                sunglasses = incognito,
                                showMouth = false,
                                showOrbits = false
                            )
                        }
                    }
                    if (myScheme != null) {
                        MaterialTheme(colorScheme = myScheme) { mascotContent() }
                    } else {
                        mascotContent()
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = if (nickname.isBlank()) "Привет" else "Привет, $nickname",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.3).sp,
                    textAlign = TextAlign.Center
                )
                if (incognito) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.VisibilityOff,
                            null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Инкогнито",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (bookmarks.isNotEmpty() && Settings.homepageShowsBookmarks) {
                Spacer(Modifier.height(34.dp))
                SectionTitle("Закладки", Modifier.padding(start = 4.dp))
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(bookmarks.take(12)) { bm ->
                        Column(
                            Modifier
                                .width(72.dp)
                                .clickable { onOpenUrl(bm.url) },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                Modifier
                                    .size(56.dp)
                                    .liquidGlassSmall(RoundedCornerShape(18.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = bm.title.trim().firstOrNull()?.uppercaseChar()?.toString()
                                        ?: bm.url.removePrefix("https://").firstOrNull()?.uppercaseChar()?.toString()
                                        ?: "?",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = bm.title.ifBlank { bm.url },
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(130.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
        if (isSnowSeason()) {
            Snowfall(Modifier.fillMaxSize(), snowCount = 46)
        }
        PopularQueryStack(
            queries = popularQueries,
            onClick = { query -> onOpenUrl(query.url) },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 20.dp, bottom = 72.dp)
        )
    }
}

@Composable
private fun PopularQueryStack(
    queries: List<PopularQuery>,
    onClick: (PopularQuery) -> Unit,
    modifier: Modifier = Modifier
) {
    if (queries.isEmpty()) return
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(90)
        visible = true
    }
    val slideY = with(LocalDensity.current) { 26.dp.toPx() }
    val slideX = with(LocalDensity.current) { (-18).dp.toPx() }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        queries.forEachIndexed { index, query ->
            val progress by animateFloatAsState(
                targetValue = if (visible) 1f else 0f,
                animationSpec = tween(
                    durationMillis = 460,
                    delayMillis = index * 95,
                    easing = FastOutSlowInEasing
                ),
                label = "popularQuery$index"
            )
            Row(
                modifier = Modifier
                    .graphicsLayer {
                        alpha = progress
                        translationY = (1f - progress) * slideY
                        translationX = (1f - progress) * slideX
                        val s = 0.92f + 0.08f * progress
                        scaleX = s
                        scaleY = s
                    }
                    .widthIn(max = 250.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.86f))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.24f),
                        RoundedCornerShape(22.dp)
                    )
                    .hapticClickable(onClick = { onClick(query) })
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = interestIcon(query.topic),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = query.title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    lineHeight = 16.sp,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

fun isSnowSeason(today: Calendar = Calendar.getInstance()): Boolean {
    val m = today.get(Calendar.MONTH)
    val d = today.get(Calendar.DAY_OF_MONTH)
    return m == Calendar.DECEMBER || m == Calendar.JANUARY ||
        (m == Calendar.FEBRUARY && d <= 15)
}

private class Flake(
    val x: Float,
    val size: Float,
    val speed: Float,
    val drift: Float,
    val phase: Float,
    val alpha: Float
)

@Composable
fun Snowfall(modifier: Modifier = Modifier, snowCount: Int = 46) {
    val flakes = remember(snowCount) {
        List(snowCount) {
            Flake(
                x = kotlin.random.Random.nextFloat(),
                size = 1.6f + kotlin.random.Random.nextFloat() * 3.2f,
                speed = 0.045f + kotlin.random.Random.nextFloat() * 0.075f,
                drift = 0.012f + kotlin.random.Random.nextFloat() * 0.035f,
                phase = kotlin.random.Random.nextFloat() * 6.283f,
                alpha = 0.35f + kotlin.random.Random.nextFloat() * 0.5f
            )
        }
    }
    // Плавная модель сугроба: высота задаётся массивом глубин по ширине экрана.
    val depth = remember { FloatArray(96) }
    var touching by remember { mutableStateOf(false) }
    var pointerX by remember { mutableFloatStateOf(0.5f) }
    val transition = rememberInfiniteTransition(label = "snow")
    val time by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "snowTime"
    )
    val dark = LocalIsDark.current
    val white = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) Color(0xFF6E7A8A) else Color.White
    val snowLight = if (dark) Color(0xFFEAF2FF) else Color(0xFFFFFFFF)
    val snowShade = if (dark) Color(0xFFB9CCE4) else Color(0xFFD7E4F2)

    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs == 0L) lastNs = ns
                val dt = ((ns - lastNs).coerceIn(0L, 50_000_000L)) / 1_000_000_000f
                lastNs = ns
                val fill = kotlin.math.exp(-dt * 1.05f)
                val press = (dt * 20f).coerceAtMost(1f)
                val active = if (touching) pointerX else -1f
                for (i in depth.indices) {
                    depth[i] *= fill
                    if (active >= 0f) {
                        val xi = (i + 0.5f) / depth.size
                        val dx = (xi - active) / 0.105f
                        val target = 0.13f * kotlin.math.exp(-(dx * dx) * 1.7f)
                        if (target > depth[i]) {
                            depth[i] += (target - depth[i]) * press
                        }
                    }
                }
            }
        }
    }

    Box(modifier) {
        // Падающие снежинки.
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            flakes.forEach { f ->
                val fall = ((time * f.speed * 12f + f.phase / 6.283f) % 1f)
                val y = fall * h
                val sway = sin((time * 6.283f * 2f) + f.phase) * f.drift * w
                val x = ((f.x * w + sway) % w + w) % w
                drawCircle(
                    color = white.copy(alpha = (f.alpha * (1f - (fall * 0.35f))).coerceIn(0f, 0.85f),),
                    radius = f.size,
                    center = Offset(x, y)
                )
            }
        }

        // Сугроб у нижнего края: плавная впадина под пальцем, которая затем медленно затягивается.
        Canvas(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(160.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        touching = true
                        pointerX = (down.position.x / size.width).coerceIn(0f, 1f)
                        down.consume()
                        try {
                            drag(down.id) { change ->
                                pointerX = (change.position.x / size.width).coerceIn(0f, 1f)
                                change.consume()
                            }
                        } finally {
                            touching = false
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val n = depth.size

            fun depressionAt(x: Float): Float {
                val pos = ((x / w).coerceIn(0f, 1f)) * (n - 1)
                val i0 = kotlin.math.floor(pos).toInt().coerceIn(0, n - 1)
                val i1 = (i0 + 1).coerceAtMost(n - 1)
                val f = pos - i0
                return depth[i0] * (1f - f) + depth[i1] * f
            }

            fun surfaceY(x: Float): Float {
                val t = (x / w).coerceIn(0f, 1f)
                val base = h - 44.dp.toPx() -
                    14.dp.toPx() * (0.5f + 0.5f * sin(t * PI.toFloat() * 2.2f + 0.4f))
                val y = base + depressionAt(x) * h
                // Снег всегда остаётся слоем у нижнего края.
                return y.coerceAtMost(h - 18.dp.toPx())
            }

            val surface = Path().apply {
                moveTo(0f, h)
                val steps = 96
                lineTo(0f, surfaceY(0f))
                for (i in 1..steps) {
                    val x = w * i / steps
                    lineTo(x, surfaceY(x))
                }
                lineTo(w, h)
                close()
            }
            drawPath(
                path = surface,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        snowLight.copy(alpha = 0.96f),
                        snowShade.copy(alpha = 0.94f)
                    ),
                    startY = h * 0.35f,
                    endY = h
                )
            )
            val edge = Path().apply {
                val steps = 96
                moveTo(0f, surfaceY(0f))
                for (i in 1..steps) {
                    val x = w * i / steps
                    lineTo(x, surfaceY(x))
                }
            }
            drawPath(
                path = edge,
                color = snowLight.copy(alpha = 0.78f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 1.2.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            )
        }
    }
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

@Composable
private fun HomeTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(96.dp)
            .liquidGlass(shape = RoundedCornerShape(22.dp))
            .hapticClickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(8.dp))
        Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun AiModeButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(20.dp))
            .hapticClickable(onClick = onClick)
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Rounded.AutoAwesome,
                null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Режим ИИ",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    "Google с ответами ИИ",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
            Icon(
                Icons.Filled.ChevronRight,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HomeSearchBar(
    engine: SearchEngine,
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    focusTick: Int = 0,
    onVoice: () -> Unit = {},
    onFocused: () -> Unit = {}
) {
    val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(focusTick) {
        if (focusTick > 0) {
            runCatching { focusRequester.requestFocus() }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .liquidGlass(shape = RoundedCornerShape(29.dp))
            .padding(start = 6.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .padding(start = 8.dp)
                .size(34.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = engineInitial(engine),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = "Поиск в ${engine.title}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Go,
                    keyboardType = KeyboardType.Uri,
                    autoCorrect = false
                ),
                keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { state ->
                        if (state.isFocused) {
                            scope.launch {
                                kotlinx.coroutines.delay(260)
                                onFocused()
                            }
                        }
                    }
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                .hapticClickable(onClick = onVoice),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Mic,
                "Голосовой ввод",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .hapticClickable(onClick = onSubmit),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.ArrowForward,
                "Найти",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

private fun engineInitial(engine: SearchEngine): String = when (engine) {
    SearchEngine.GOOGLE -> "G"
    SearchEngine.DUCKDUCKGO -> "D"
    SearchEngine.YANDEX -> "Я"
    SearchEngine.STARTPAGE -> "S"
}

@Composable
fun NetworkErrorScreen(
    message: String,
    url: String,
    onRetry: () -> Unit,
    onProceedAnyway: (() -> Unit)? = null,
    onHome: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AetherMascot(
            size = 168.dp,
            mood = MascotMood.SAD,
            forceGray = true,
            showMouth = false,
            showOrbits = false
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Страница недоступна",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (message.equals("Нет интернета", ignoreCase = true))
                "Проверьте подключение и попробуйте снова"
            else message,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        if (url.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = url,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f),
                fontSize = 11.sp,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(26.dp))
        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier.height(48.dp)
        ) {
            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Попробовать снова", fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        if (onProceedAnyway != null) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onProceedAnyway,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier.height(46.dp)
            ) {
                Text("Всё равно остаться", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onHome) {
            Text(
                "На главную",
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                fontSize = 13.sp
            )
        }
    }
}
