package com.himinima.aetherbrowser.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp

/**
 * Обои главной страницы: мягкий пейзаж из референса, переведённый в чистый outline.
 * Только плавные градиентные контуры, без пересекающихся «лишних» линий.
 * Цвета берутся из Material You / текущей темы и меняются со светлой и тёмной темой.
 */
@Composable
fun OutlineWallpaper(
    scheme: ColorScheme,
    dark: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val base = if (dark) scheme.surface else scheme.background
        val primary = scheme.primary
        val secondary = scheme.secondary
        val tertiary = scheme.tertiary

        // Мягкий системный градиент фона.
        drawRect(
            brush = Brush.verticalGradient(
                0f to mix(base, primary, if (dark) 0.28f else 0.17f),
                0.32f to mix(base, primary, if (dark) 0.16f else 0.10f),
                0.56f to mix(base, tertiary, if (dark) 0.10f else 0.11f),
                0.80f to mix(base, secondary, if (dark) 0.09f else 0.10f),
                1f to mix(base, primary, if (dark) 0.09f else 0.07f)
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = if (dark) 0.28f else 0.16f),
                    Color.Transparent
                ),
                center = Offset(w * 0.12f, h * 0.04f),
                radius = w * 1.05f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    tertiary.copy(alpha = if (dark) 0.18f else 0.13f),
                    Color.Transparent
                ),
                center = Offset(w * 0.95f, h * 0.38f),
                radius = w * 0.85f
            )
        )

        fun lineBrush(a: Color, b: Color, c: Color, alpha: Float): Brush =
            Brush.linearGradient(
                colors = listOf(
                    a.copy(alpha = alpha),
                    b.copy(alpha = alpha * 0.92f),
                    c.copy(alpha = alpha * 0.72f)
                ),
                start = Offset(0f, h * 0.20f),
                end = Offset(w, h * 0.82f)
            )

        // Лёгкие полосы в верхней части — отражение градиента исходных обоев.
        val topAlpha = if (dark) 0.20f else 0.14f
        for (i in 0 until 4) {
            val t = i / 3f
            val y = h * (0.07f + 0.24f * t)
            val path = Path().apply {
                moveTo(-w * 0.04f, y + h * 0.012f)
                cubicTo(
                    w * 0.28f, y - h * 0.018f,
                    w * 0.62f, y + h * 0.016f,
                    w * 1.04f, y - h * 0.010f
                )
            }
            drawPath(
                path = path,
                brush = lineBrush(primary, tertiary, primary, topAlpha * (1f - 0.28f * t)),
                style = Stroke(
                    width = (1.15f - 0.35f * t).dp.toPx(),
                    cap = StrokeCap.Round
                )
            )
        }

        // Главный холм: один чистый силуэт и спокойные параллельные контуры внутри.
        fun hillCurve(dy: Float): Path = Path().apply {
            moveTo(-w * 0.04f, h * 0.480f + dy)
            cubicTo(
                w * 0.12f, h * 0.425f + dy,
                w * 0.22f, h * 0.392f + dy,
                w * 0.32f, h * 0.405f + dy
            )
            cubicTo(
                w * 0.49f, h * 0.428f + dy,
                w * 0.72f, h * 0.492f + dy,
                w * 1.04f, h * 0.555f + dy
            )
        }

        val hillSurface = Path().apply {
            moveTo(-w * 0.04f, h * 0.480f)
            cubicTo(
                w * 0.12f, h * 0.425f,
                w * 0.22f, h * 0.392f,
                w * 0.32f, h * 0.405f
            )
            cubicTo(
                w * 0.49f, h * 0.428f,
                w * 0.72f, h * 0.492f,
                w * 1.04f, h * 0.555f
            )
            lineTo(w * 1.04f, h * 1.06f)
            lineTo(-w * 0.04f, h * 1.06f)
            close()
        }

        drawPath(
            path = hillSurface,
            brush = Brush.verticalGradient(
                0.38f to primary.copy(alpha = if (dark) 0.17f else 0.10f),
                0.72f to tertiary.copy(alpha = if (dark) 0.10f else 0.07f),
                1f to Color.Transparent
            )
        )

        clipPath(hillSurface) {
            for (i in 1 until 11) {
                val dy = i * h * 0.036f
                val fade = 1f - i / 15f
                drawPath(
                    path = hillCurve(dy),
                    brush = lineBrush(
                        primary,
                        tertiary,
                        secondary,
                        (if (dark) 0.44f else 0.34f) * fade
                    ),
                    style = Stroke(
                        width = (1.25f - 0.35f * (i / 10f)).dp.toPx(),
                        cap = StrokeCap.Round
                    )
                )
            }
        }

        // Гребень холма — заметно толще внутренних контуров.
        drawPath(
            path = hillCurve(0f),
            brush = lineBrush(primary, tertiary, secondary, if (dark) 0.96f else 0.86f),
            style = Stroke(
                width = 3.2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        // Нижняя передняя волна.
        fun bottomCurve(dy: Float): Path = Path().apply {
            moveTo(-w * 0.04f, h * 0.855f + dy)
            cubicTo(
                w * 0.28f, h * 0.825f + dy,
                w * 0.62f, h * 0.800f + dy,
                w * 1.04f, h * 0.775f + dy
            )
        }

        val bottomSurface = Path().apply {
            moveTo(-w * 0.04f, h * 0.855f)
            cubicTo(
                w * 0.28f, h * 0.825f,
                w * 0.62f, h * 0.800f,
                w * 1.04f, h * 0.775f
            )
            lineTo(w * 1.04f, h * 1.06f)
            lineTo(-w * 0.04f, h * 1.06f)
            close()
        }

        drawPath(
            path = bottomSurface,
            brush = Brush.verticalGradient(
                0.76f to tertiary.copy(alpha = if (dark) 0.11f else 0.08f),
                1f to secondary.copy(alpha = if (dark) 0.14f else 0.09f)
            )
        )

        clipPath(bottomSurface) {
            for (i in 1 until 5) {
                val dy = i * h * 0.029f
                drawPath(
                    path = bottomCurve(dy),
                    brush = lineBrush(secondary, tertiary, primary, if (dark) 0.38f else 0.28f),
                    style = Stroke(
                        width = 1.15.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                )
            }
        }

        drawPath(
            path = bottomCurve(0f),
            brush = lineBrush(tertiary, secondary, primary, if (dark) 0.86f else 0.74f),
            style = Stroke(
                width = 2.8.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

private fun mix(a: Color, b: Color, t: Float): Color {
    val x = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * x,
        green = a.green + (b.green - a.green) * x,
        blue = a.blue + (b.blue - a.blue) * x,
        alpha = a.alpha + (b.alpha - a.alpha) * x
    )
}
