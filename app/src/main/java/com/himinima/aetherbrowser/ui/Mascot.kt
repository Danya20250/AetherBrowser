package com.himinima.aetherbrowser.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class MascotMood { NORMAL, HAPPY, SAD, WOW, SLEEP, ANGRY }

val AetherBlue = Color(0xFF4E8CFF)
val AetherBlueDeep = Color(0xFF1E3D7A)
val AetherInk = Color(0xFF11141C)

@Composable
fun AetherMascot(
    size: Dp = 96.dp,
    mood: MascotMood = MascotMood.NORMAL,
    isActive: Boolean = false,
    accent: Color? = null,
    sunglasses: Boolean = false,
    showMouth: Boolean = true,
    showOrbits: Boolean = true,
    /** Принудительно серый маскот (например, на экране «Нет интернета») — цвет темы игнорируется. */
    forceGray: Boolean = false,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalIsDark.current
    val dotColor = if (forceGray) {
        if (isDark) Color(0xFFA8A8A8) else Color(0xFF8E8E8E)
    } else {
        accent ?: if (isDark) scheme.primary else scheme.onPrimaryContainer
    }
    val bodyTop = if (forceGray) {
        if (isDark) Color(0xFF4A4A4A) else Color(0xFFE2E2E2)
    } else {
        if (isDark) scheme.surfaceContainerHighest else scheme.primaryContainer
    }
    val bodyDeep = if (forceGray) {
        if (isDark) Color(0xFF333333) else Color(0xFFBDBDBD)
    } else {
        if (isDark) scheme.surfaceContainerLowest else scheme.primary.copy(alpha = 0.22f)
    }

    var lookX by remember { mutableFloatStateOf(0f) }
    var lookY by remember { mutableFloatStateOf(0f) }
    var blinking by remember { mutableStateOf(false) }

    if (mood == MascotMood.NORMAL || mood == MascotMood.HAPPY) {
        LaunchedEffect(mood) {
            while (true) {
                delay(Random.nextLong(1500L, 3600L))
                lookX = Random.nextFloat() * 2f - 1f
                lookY = (Random.nextFloat() * 2f - 1f) * 0.6f
                if (Random.nextFloat() < 0.4f) {
                    delay(Random.nextLong(300L, 800L))
                    lookX = 0f
                    lookY = 0f
                }
            }
        }
        LaunchedEffect(mood) {
            while (true) {
                delay(Random.nextLong(2000L, 5000L))
                blinking = true
                delay(120L)
                blinking = false
                if (Random.nextFloat() < 0.25f) {
                    delay(100L)
                    blinking = true
                    delay(100L)
                    blinking = false
                }
            }
        }
    } else {
        lookX = 0f
        lookY = if (mood == MascotMood.SAD) 0.45f else 0f
    }

    val ax by animateFloatAsState(lookX, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow), label = "lx")
    val ay by animateFloatAsState(lookY, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow), label = "ly")
    val eyeOpen by animateFloatAsState(
        if (blinking) 0.12f else 1f,
        tween(if (blinking) 70 else 130, easing = FastOutSlowInEasing),
        label = "blink"
    )

    val inf = rememberInfiniteTransition(label = "mascot")
    val ringRot by inf.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(if (isActive) 4200 else 14000, easing = LinearEasing)),
        label = "ring"
    )
    val orbitRot by inf.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(if (isActive) 3200 else 7600, easing = LinearEasing)),
        label = "orbit"
    )
    val breathe by inf.animateFloat(
        0.985f, 1.018f,
        infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe"
    )
    val hover by inf.animateFloat(
        -4f, 4f,
        infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "hover"
    )
    val handSwing by inf.animateFloat(
        -3.5f, 3.5f,
        infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "hands"
    )
    val tilt by animateFloatAsState(ax * 5.2f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow), label = "tilt")

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                translationY = hover
                scaleX = breathe
                scaleY = breathe
                rotationZ = tilt
            }
            .semantics { contentDescription = "Маскот Aether" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w / 2f, h / 2f)
        val outer = min(w, h) / 2f
        val sphere = outer * 0.74f

        val rayCount = 44
        for (i in 0 until rayCount) {
            val ang = (i * (360f / rayCount) + ringRot) * (PI / 180.0)
            val wave = 0.5f + 0.5f * sin(ang * 4.0).toFloat()
            for (layer in 0 until 3) {
                val r = sphere + outer * (0.07f + layer * 0.062f)
                val px = center.x + cos(ang).toFloat() * r
                val py = center.y + sin(ang).toFloat() * r
                val a = ((1f - layer * 0.28f) * (0.40f + 0.55f * wave)).coerceIn(0.12f, 0.9f)
                drawCircle(dotColor.copy(alpha = a), (outer * 0.017f).coerceAtLeast(1f), Offset(px, py))
            }
        }

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(bodyTop, bodyDeep),
                center = Offset(center.x - sphere * 0.25f, center.y - sphere * 0.25f),
                radius = sphere * 1.35f
            ),
            radius = sphere,
            center = center
        )
        drawCircle(
            color = dotColor.copy(alpha = 0.45f),
            radius = sphere,
            center = center,
            style = Stroke(width = (outer * 0.03f).coerceAtLeast(1.2f))
        )

        val handBall = (sphere * 0.11f).coerceAtLeast(3f)
        listOf(-1f, 1f).forEach { side ->
            val cx = center.x + side * sphere * 0.90f
            val cy = center.y + sphere * 0.18f + handSwing
            drawCircle(dotColor, handBall, Offset(cx, cy))
            drawCircle(Color.White.copy(alpha = 0.35f), handBall * 0.32f, Offset(cx - handBall * 0.3f, cy - handBall * 0.3f))
        }

        if (showOrbits) {
            val orbitBall = (outer * 0.047f).coerceAtLeast(2.2f)
            for (b in 0 until 4) {
                val ang = (orbitRot + b * 90f) * (PI / 180.0)
                val r = sphere + outer * 0.135f
                val bx = center.x + cos(ang).toFloat() * r
                val by = center.y + sin(ang).toFloat() * r
                drawCircle(dotColor.copy(alpha = 0.26f), orbitBall * 1.65f, Offset(bx, by))
                drawCircle(dotColor, orbitBall, Offset(bx, by))
                drawCircle(Color.White.copy(alpha = 0.72f), orbitBall * 0.34f, Offset(bx - orbitBall * 0.26f, by - orbitBall * 0.26f))
            }
        }

        val small = outer < 72f
        val cols = if (small) 5 else 6
        val rows = if (small) 7 else 8
        val eyeW = sphere * (if (small) 0.42f else 0.44f)
        val eyeH = sphere * (if (small) 0.64f else 0.58f) * eyeOpen
        val spacing = sphere * 0.30f
        val shiftX = ax * sphere * 0.14f
        val shiftY = ay * sphere * 0.12f
        val dotR = (min(eyeW / (cols - 1), eyeH / (rows - 1).coerceAtLeast(1)) * 0.40f).coerceAtLeast(0.9f)

        fun eye(cx: Float, cy: Float) {
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if ((r == 0 || r == rows - 1) && (c == 0 || c == cols - 1)) continue
                    val edge = r == 0 || r == rows - 1 || c == 0 || c == cols - 1
                    val nx = (c / (cols - 1f)) - 0.5f
                    val ny = (r / (rows - 1f)) - 0.5f
                    drawCircle(
                        dotColor.copy(alpha = if (edge) 0.62f else 1f),
                        dotR,
                        Offset(cx + nx * eyeW, cy + ny * eyeH)
                    )
                }
            }
        }

        val eyesY = center.y + shiftY
        val leftX = center.x - spacing + shiftX
        val rightX = center.x + spacing + shiftX
        val step = eyeW / (cols - 1).coerceAtLeast(1)

        fun pattern(rows_: List<String>, cx: Float, cy: Float) {
            val pc = rows_.maxOfOrNull { it.length } ?: 0
            rows_.forEachIndexed { r, row ->
                row.forEachIndexed { c, ch ->
                    if (ch != '1') return@forEachIndexed
                    drawCircle(
                        dotColor,
                        dotR,
                        Offset(cx + (c - (pc - 1) / 2f) * step, cy + (r - (rows_.size - 1) / 2f) * step)
                    )
                }
            }
        }

        if (sunglasses) {
            val lensW = sphere * 0.52f
            val lensH = sphere * 0.30f
            val bridgeW = (spacing * 2f - lensW).coerceAtLeast(dotR)
            val rim = Color(0xFFEDEDF2).copy(alpha = 0.75f)
            val lens = Color(0xFF0B0B0F)
            val rimWidth = (dotR * 0.55f).coerceAtLeast(1f)

            fun drawLens(cx: Float) {
                val topLeft = Offset(cx - lensW / 2f, eyesY - lensH / 2f)
                val size = androidx.compose.ui.geometry.Size(lensW, lensH)
                val corner = androidx.compose.ui.geometry.CornerRadius(lensH * 0.34f)
                drawRoundRect(color = lens, topLeft = topLeft, size = size, cornerRadius = corner)
                drawRoundRect(
                    color = rim,
                    topLeft = topLeft,
                    size = size,
                    cornerRadius = corner,
                    style = Stroke(width = rimWidth)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.30f),
                    topLeft = Offset(topLeft.x + lensW * 0.16f, topLeft.y + lensH * 0.22f),
                    size = androidx.compose.ui.geometry.Size(lensW * 0.26f, lensH * 0.20f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(lensH * 0.08f)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    topLeft = Offset(topLeft.x + lensW * 0.48f, topLeft.y + lensH * 0.34f),
                    size = androidx.compose.ui.geometry.Size(lensW * 0.16f, lensH * 0.16f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(lensH * 0.06f)
                )
            }

            drawLens(leftX)
            drawLens(rightX)

            // перемычка между линзами
            drawRoundRect(
                color = lens,
                topLeft = Offset(leftX + lensW / 2f, eyesY - lensH * 0.09f),
                size = androidx.compose.ui.geometry.Size(bridgeW, lensH * 0.18f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(lensH * 0.09f)
            )
            drawRoundRect(
                color = rim,
                topLeft = Offset(leftX + lensW / 2f, eyesY - lensH * 0.09f),
                size = androidx.compose.ui.geometry.Size(bridgeW, lensH * 0.18f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(lensH * 0.09f),
                style = Stroke(width = rimWidth * 0.7f)
            )

            // дужки к краям сферы
            val armW = sphere * 0.10f
            val armH = lensH * 0.20f
            drawRoundRect(
                color = lens,
                topLeft = Offset(leftX - lensW / 2f - armW, eyesY - armH / 2f),
                size = androidx.compose.ui.geometry.Size(armW, armH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(armH * 0.4f)
            )
            drawRoundRect(
                color = lens,
                topLeft = Offset(rightX + lensW / 2f, eyesY - armH / 2f),
                size = androidx.compose.ui.geometry.Size(armW, armH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(armH * 0.4f)
            )
        }

        fun mouthArc(cx: Float, cy: Float, width: Float, curve: Float) {
            val dots = 9
            for (i in 0 until dots) {
                val t = (i / (dots - 1f)) - 0.5f
                val x = cx + t * width
                val y = cy + curve * width * (t * t) * 4f
                drawCircle(dotColor.copy(alpha = 0.92f), dotR * 0.78f, Offset(x, y))
            }
        }

        fun mouthRing(cx: Float, cy: Float, r: Float) {
            val dots = 8
            for (i in 0 until dots) {
                val a = i * 2f * PI.toFloat() / dots
                drawCircle(
                    dotColor.copy(alpha = 0.92f),
                    dotR * 0.72f,
                    Offset(cx + cos(a) * r, cy + sin(a) * r)
                )
            }
        }

        // в инкогнито глаза скрыты — видны только очки
        if (!sunglasses) when (mood) {
            MascotMood.HAPPY -> {
                val arcEye = listOf("00100", "01010", "10001")
                pattern(arcEye, leftX, eyesY)
                pattern(arcEye, rightX, eyesY)
                if (showMouth) mouthArc(center.x, center.y + sphere * 0.52f, sphere * 0.34f, 0.10f)
            }
            MascotMood.SAD -> {
                // те же дуги, что у радости после перетаскивания, но перевёрнутые вниз
                val sadEye = listOf("10001", "01010", "00100")
                pattern(sadEye, leftX, eyesY)
                pattern(sadEye, rightX, eyesY)
                if (showMouth) mouthArc(center.x, center.y + sphere * 0.62f, sphere * 0.30f, -0.10f)
            }
            MascotMood.SLEEP -> {
                val closed = listOf("11111")
                pattern(closed, leftX, eyesY)
                pattern(closed, rightX, eyesY)
            }
            MascotMood.ANGRY -> {
                pattern(listOf("11000", "00100", "00011"), leftX, eyesY)
                pattern(listOf("00011", "00100", "11000"), rightX, eyesY)
            }
            MascotMood.WOW -> {
                eye(leftX, eyesY)
                eye(rightX, eyesY)
                if (showMouth) mouthRing(center.x, center.y + sphere * 0.62f, sphere * 0.06f)
            }
            MascotMood.NORMAL -> {
                eye(leftX, eyesY)
                eye(rightX, eyesY)
            }
        }
    }
}

object BlurUtils {

    fun blurSmall(source: Bitmap, radius: Int): Bitmap {
        val copy = source.copy(Bitmap.Config.ARGB_8888, true) ?: return source
        boxBlur(copy, radius.coerceIn(1, 6), 2)
        return copy
    }

    private fun boxBlur(bmp: Bitmap, radius: Int, passes: Int) {
        if (radius < 1) return
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val temp = IntArray(w * h)
        repeat(passes) {
            blurPass(pixels, temp, w, h, radius, true)
            blurPass(temp, pixels, w, h, radius, false)
        }
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    private fun blurPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val len = if (horizontal) w else h
        val outer = if (horizontal) h else w
        val div = r * 2 + 1
        for (o in 0 until outer) {
            var sumA = 0
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (i in -r..r) {
                val v = src[idx(o, i.coerceIn(0, len - 1), w, horizontal)]
                sumA += (v ushr 24) and 0xFF
                sumR += (v shr 16) and 0xFF
                sumG += (v shr 8) and 0xFF
                sumB += v and 0xFF
            }
            for (i in 0 until len) {
                dst[idx(o, i, w, horizontal)] = ((sumA / div) shl 24) or
                    ((sumR / div) shl 16) or
                    ((sumG / div) shl 8) or
                    (sumB / div)
                val add = src[idx(o, (i + r + 1).coerceAtMost(len - 1), w, horizontal)]
                val rem = src[idx(o, (i - r).coerceAtLeast(0), w, horizontal)]
                sumA += ((add ushr 24) and 0xFF) - ((rem ushr 24) and 0xFF)
                sumR += ((add shr 16) and 0xFF) - ((rem shr 16) and 0xFF)
                sumG += ((add shr 8) and 0xFF) - ((rem shr 8) and 0xFF)
                sumB += (add and 0xFF) - (rem and 0xFF)
            }
        }
    }

    private fun idx(outer: Int, i: Int, w: Int, horizontal: Boolean): Int =
        if (horizontal) outer * w + i else i * w + outer
}
