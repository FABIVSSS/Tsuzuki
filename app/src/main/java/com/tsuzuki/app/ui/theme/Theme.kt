package com.tsuzuki.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.tsuzuki.app.data.ThemeAccent
import com.tsuzuki.app.data.ThemeBackground
import com.tsuzuki.app.data.ThemeMode

fun ThemeAccent.swatchColor(): Color = Color(swatchHex)

private fun buildDarkScheme(
    accent: ThemeAccent,
    backgroundChoice: ThemeBackground,
    amoled: Boolean
): ColorScheme {
    val rawBg = Color(backgroundChoice.darkHex)
    val bg = when {
        amoled && (backgroundChoice == ThemeBackground.DEFAULT || backgroundChoice == ThemeBackground.PURE_BLACK) ->
            Color(0xFF000000)
        amoled -> lerp(Color(0xFF000000), rawBg, 0.80f)
        else -> rawBg
    }
    val lift = Color(0xFFFFFFFF)
    val isPureBlack = bg == Color(0xFF000000)
    val containerLowest = if (isPureBlack) Color(0xFF000000) else lerp(bg, Color.Black, 0.25f)
    val containerLow = lerp(bg, lift, if (isPureBlack) 0.05f else 0.055f)
    val container = lerp(bg, lift, if (isPureBlack) 0.085f else 0.095f)
    val containerHigh = lerp(bg, lift, if (isPureBlack) 0.13f else 0.145f)
    val containerHighest = lerp(bg, lift, if (isPureBlack) 0.175f else 0.195f)
    val surfaceVariant = lerp(bg, lift, 0.08f)
    val outline = lerp(bg, lift, 0.24f)
    val outlineVariant = lerp(bg, lift, 0.15f)

    val primary = Color(accent.swatchHex)
    val onPrimary = if (primary.luminance() > 0.45f) Color(0xFF141214) else Color.White
    val primaryContainer = lerp(containerHigh, primary, 0.28f)
    val onPrimaryContainer = lerp(primary, Color.White, 0.72f)
    val secondary = lerp(primary, Color(0xFF9BB6FF), 0.55f)
    val onSecondary = if (secondary.luminance() > 0.45f) Color(0xFF0E1320) else Color.White
    val secondaryContainer = lerp(containerHigh, secondary, 0.24f)
    val onSecondaryContainer = lerp(secondary, Color.White, 0.75f)
    val tertiary = Color(0xFFFFB74D)

    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = Color(0xFF261700),
        background = bg,
        onBackground = Color(0xFFF3F3F7),
        surface = bg,
        onSurface = Color(0xFFF3F3F7),
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = lerp(Color(0xFFA6A9B8), bg, 0.08f),
        surfaceContainerLowest = containerLowest,
        surfaceContainerLow = containerLow,
        surfaceContainer = container,
        surfaceContainerHigh = containerHigh,
        surfaceContainerHighest = containerHighest,
        outline = outline,
        outlineVariant = outlineVariant
    )
}

private fun buildLightScheme(
    accent: ThemeAccent,
    backgroundChoice: ThemeBackground
): ColorScheme {
    val bg = Color(backgroundChoice.lightHex)
    val shade = Color(0xFF1A1822)
    val containerLowest = lerp(bg, Color.White, 0.55f)
    val containerLow = lerp(bg, shade, 0.035f)
    val container = lerp(bg, shade, 0.065f)
    val containerHigh = lerp(bg, shade, 0.105f)
    val containerHighest = lerp(bg, shade, 0.145f)
    val surfaceVariant = lerp(bg, shade, 0.065f)
    val outline = lerp(bg, shade, 0.46f)
    val outlineVariant = lerp(bg, shade, 0.14f)

    val raw = Color(accent.swatchHex)
    val primary = lerp(raw, Color(0xFF1A1214), 0.24f)
    val onPrimary = Color.White
    val primaryContainer = lerp(raw, bg, 0.78f)
    val onPrimaryContainer = lerp(raw, Color(0xFF120C0E), 0.68f)
    val secondary = lerp(primary, Color(0xFF3E5BA9), 0.50f)
    val secondaryContainer = lerp(secondary, bg, 0.80f)
    val onSecondaryContainer = lerp(secondary, Color(0xFF0B1328), 0.65f)

    return lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = Color(0xFFD97706),
        onTertiary = Color.White,
        background = bg,
        onBackground = Color(0xFF16161B),
        surface = bg,
        onSurface = Color(0xFF16161B),
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = Color(0xFF565766),
        surfaceContainerLowest = containerLowest,
        surfaceContainerLow = containerLow,
        surfaceContainer = container,
        surfaceContainerHigh = containerHigh,
        surfaceContainerHighest = containerHighest,
        outline = outline,
        outlineVariant = outlineVariant
    )
}

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private val ExpressiveTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun TsuzukiTheme(
    themeMode: ThemeMode,
    themeAccent: ThemeAccent = ThemeAccent.CORAL,
    themeBackground: ThemeBackground = ThemeBackground.DEFAULT,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.AMOLED, ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.DYNAMIC -> systemDark
    }
    val colorScheme = when (themeMode) {
        ThemeMode.AMOLED -> buildDarkScheme(themeAccent, themeBackground, amoled = true)
        ThemeMode.DARK -> buildDarkScheme(themeAccent, themeBackground, amoled = false)
        ThemeMode.LIGHT -> buildLightScheme(themeAccent, themeBackground)
        ThemeMode.DYNAMIC -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            if (systemDark) buildDarkScheme(themeAccent, themeBackground, amoled = false)
            else buildLightScheme(themeAccent, themeBackground)
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = ExpressiveShapes,
        typography = ExpressiveTypography,
        content = content
    )
}
