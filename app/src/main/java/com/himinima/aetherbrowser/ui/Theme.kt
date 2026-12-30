package com.himinima.aetherbrowser.ui

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Палитра в духе Claude: тёплый кремовый фон, белые поверхности, терракотовый акцент
private val FallbackDark = darkColorScheme(
    primary = Color(0xFFF2F1EC),
    onPrimary = Color(0xFF1F1F1E),
    primaryContainer = Color(0xFF3A3936),
    onPrimaryContainer = Color(0xFFFAF9F5),
    secondary = Color(0xFFB8B5AD),
    background = Color(0xFF262624),
    onBackground = Color(0xFFFAF9F5),
    surface = Color(0xFF30302E),
    onSurface = Color(0xFFFAF9F5),
    surfaceVariant = Color(0xFF3A3936),
    onSurfaceVariant = Color(0xFFB8B5AD),
    outline = Color(0xFF4A4946),
    error = Color(0xFFF07A7A)
)

private val FallbackLight = lightColorScheme(
    primary = Color(0xFF1F1E1D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEFEDE6),
    onPrimaryContainer = Color(0xFF1F1E1D),
    background = Color(0xFFFAF9F5),
    onBackground = Color(0xFF1F1E1D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1F1E1D),
    surfaceVariant = Color(0xFFEFEDE6),
    onSurfaceVariant = Color(0xFF6E6A63),
    outline = Color(0xFFD6D3CA),
    error = Color(0xFFC64545)
)

// Фоны и элементы в стиле Claude
@Composable
fun claudeChromeBg(): Color = if (LocalIsDark.current) Color(0xFF1F1F1E) else Color(0xFFF5F4EF)

@Composable
fun claudeContentBg(): Color = if (LocalIsDark.current) Color(0xFF262624) else Color.White

@Composable
fun claudeButtonBg(): Color = if (LocalIsDark.current) Color(0xFF30302E) else Color.White

@Composable
fun claudePanelBg(alpha: Float = 1f): Color =
    (if (LocalIsDark.current) Color(0xFF262624) else Color(0xFFF7F6F2)).copy(alpha = alpha)

@Composable
fun claudeCardBg(): Color = if (LocalIsDark.current) Color(0xFF30302E) else Color.White

/** Динамическая палитра Material You (только для маскота на главной). */
@Composable
fun materialYouScheme(): ColorScheme? {
    if (Build.VERSION.SDK_INT < 31) return null
    val context = LocalContext.current
    val dark = LocalIsDark.current
    return runCatching {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }.getOrNull()
}

private val LocalAppFont = staticCompositionLocalOf<FontFamily> { FontFamily.Default }

val LocalIsDark = staticCompositionLocalOf { true }

@Composable
fun chromeFill(alpha: Float = 0.55f): Color {
    return if (LocalIsDark.current) Color.Black.copy(alpha = alpha)
    else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
}

@Composable
fun chromeText(alpha: Float = 1f): Color {
    return if (LocalIsDark.current) Color.White.copy(alpha = alpha)
    else MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
}

@Composable
fun chromeBorder(alpha: Float = 0.12f): Color {
    return if (LocalIsDark.current) Color.White.copy(alpha = alpha)
    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
}

@Composable
fun chromeScrim(): Color =
    if (LocalIsDark.current) Color.Black.copy(alpha = 0.35f)
    else MaterialTheme.colorScheme.background.copy(alpha = 0.55f)

internal object AetherAppContextHolder {
    @Volatile
    var context: Context? = null
}

// Шрифт всего приложения — системный (как в системе пользователя)
internal val AetherFontFamily: FontFamily = FontFamily.Default

@Composable
fun AetherTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    val context = LocalContext.current
    AetherAppContextHolder.context = context.applicationContext

    val scheme: ColorScheme = if (dark) FallbackDark else FallbackLight

    val family = FontFamily.Default
    val base = Typography()
    val typo = Typography(
        displayLarge = base.displayLarge.copy(fontFamily = family, fontWeight = FontWeight.Normal),
        displayMedium = base.displayMedium.copy(fontFamily = family, fontWeight = FontWeight.Normal),
        displaySmall = base.displaySmall.copy(fontFamily = family, fontWeight = FontWeight.Normal),
        headlineLarge = base.headlineLarge.copy(fontFamily = family, fontWeight = FontWeight.Normal),
        headlineMedium = base.headlineMedium.copy(fontFamily = family, fontWeight = FontWeight.Normal),
        headlineSmall = base.headlineSmall.copy(fontFamily = family, fontWeight = FontWeight.Normal),
        titleLarge = base.titleLarge.copy(fontFamily = family, fontWeight = FontWeight.Normal),
        titleMedium = base.titleMedium.copy(fontFamily = family, fontWeight = FontWeight.Normal),
        titleSmall = base.titleSmall.copy(fontFamily = family, fontWeight = FontWeight.Normal),
        bodyLarge = base.bodyLarge.copy(fontFamily = family),
        bodyMedium = base.bodyMedium.copy(fontFamily = family),
        bodySmall = base.bodySmall.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family, fontWeight = FontWeight.Normal),
        labelMedium = base.labelMedium.copy(fontFamily = family),
        labelSmall = base.labelSmall.copy(fontFamily = family)
    )
    CompositionLocalProvider(
        LocalAppFont provides family,
        LocalIsDark provides dark
    ) {
        MaterialTheme(colorScheme = scheme, typography = typo, content = content)
    }
}

@Composable
fun contentColorForBackground(): Color = MaterialTheme.colorScheme.onBackground

val CaptionStyle = TextStyle(fontSize = 12.sp, letterSpacing = 0.2.sp)
