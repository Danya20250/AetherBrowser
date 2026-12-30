package com.himinima.aetherbrowser.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.shadow.Shadow

/**
 * Общий backdrop приложения: то, что лежит под плашками (обои на главной или снимок сайта).
 */
val LocalGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** На главной фон за шторками пустой, поэтому там шторки рисуются плотными (без прозрачности). */
val LocalSolidSheets = staticCompositionLocalOf { false }

/**
 * Нейтральное матовое стекло: размытие фона + чистая светлая (или тёмная) подложка.
 * Без цветных блендов, без бликов по кромке и без преломления.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    blurRadius: Dp = 22.dp,
    fill: Color? = null,
    shadow: Shadow? = Shadow(
        radius = 12.dp,
        offset = DpOffset(0.dp, 4.dp),
        color = Color.Black.copy(alpha = 0.10f)
    )
): Modifier {
    val dark = LocalIsDark.current
    val backdrop = LocalGlassBackdrop.current
    val resolvedFill = fill ?: if (dark) Color(0xFF1A1B20).copy(alpha = 0.68f) else Color.White.copy(alpha = 0.66f)
    val fill = resolvedFill
    val line = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)

    if (backdrop == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return this.clip(shape).background(fill).border(1.dp, line, shape)
    }

    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            blur(blurRadius.toPx())
        },
        highlight = null,
        shadow = { shadow },
        onDrawSurface = { drawRect(fill) }
    ).border(1.dp, line, shape)
}

/** Компактный вариант для мелких элементов: чипы, иконки, плитки. */
@Composable
fun Modifier.liquidGlassSmall(
    shape: Shape,
    blurRadius: Dp = 14.dp
): Modifier = liquidGlass(
    shape = shape,
    blurRadius = blurRadius,
    shadow = Shadow(
        radius = 8.dp,
        offset = DpOffset(0.dp, 2.dp),
        color = Color.Black.copy(alpha = 0.08f)
    )
)
