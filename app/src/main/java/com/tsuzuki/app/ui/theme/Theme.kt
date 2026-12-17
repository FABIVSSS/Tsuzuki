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
import com.tsuzuki.app.data.ThemeMode

fun ThemeAccent.swatchColor(): Color = Color(swatchHex)

private fun buildDarkScheme(accent: ThemeAccent, amoled: Boolean): ColorScheme {
    val primary = Color(accent.swatchHex)
    val onPrimary = if (primary.luminance() > 0.45f) Color(0xFF141214) else Color.White
    val primaryContainer = lerp(Color(if (amoled) 0xFF101014 else 0xFF1A1B20), primary, 0.28f)
    val onPrimaryContainer = lerp(primary, Color.White, 0.72f)
    val secondary = lerp(primary, Color(0xFF9BB6FF), 0.55f)
    val onSecondary = if (secondary.luminance() > 0.45f) Color(0xFF0E1320) else Color.White
    val secondaryContainer = lerp(Color(if (amoled) 0xFF14161D else 0xFF1E222B), secondary, 0.24f)
    val onSecondaryContainer = lerp(secondary, Color.White, 0.75f)
    val tertiary = Color(0xFFFFB74D)

    return if (amoled) {
        darkColorScheme(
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
            background = Color(0xFF000000),
            onBackground = Color(0xFFF3F3F7),
            surface = Color(0xFF000000),
            onSurface = Color(0xFFF3F3F7),
            surfaceVariant = Color(0xFF14151A),
            onSurfaceVariant = Color(0xFFA0A3B1),
            surfaceContainerLowest = Color(0xFF000000),
            surfaceContainerLow = Color(0xFF0C0D11),
            surfaceContainer = Color(0xFF13151B),
            surfaceContainerHigh = Color(0xFF1C1E26),
            surfaceContainerHighest = Color(0xFF252833),
            outline = Color(0xFF353846),
            outlineVariant = Color(0xFF232530)
        )
    } else {
        darkColorScheme(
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
            background = Color(0xFF141418),
            onBackground = Color(0xFFF2F2F7),
            surface = Color(0xFF141418),
            onSurface = Color(0xFFF2F2F7),
            surfaceVariant = Color(0xFF22232B),
            onSurfaceVariant = Color(0xFFABAEC0),
            surfaceContainerLowest = Color(0xFF0F0F13),
            surfaceContainerLow = Color(0xFF1A1B20),
            surfaceContainer = Color(0xFF20222A),
            surfaceContainerHigh = Color(0xFF292B35),
            surfaceContainerHighest = Color(0xFF323542),
            outline = Color(0xFF454858),
            outlineVariant = Color(0xFF2E303E)
        )
    }
}

private fun buildLightScheme(accent: ThemeAccent): ColorScheme {
    val raw = Color(accent.swatchHex)
    val primary = lerp(raw, Color(0xFF1A1214), 0.24f)
    val onPrimary = Color.White
    val primaryContainer = lerp(raw, Color.White, 0.78f)
    val onPrimaryContainer = lerp(raw, Color(0xFF120C0E), 0.68f)
    val secondary = lerp(primary, Color(0xFF3E5BA9), 0.50f)
    val secondaryContainer = lerp(secondary, Color.White, 0.80f)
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
        background = Color(0xFFFAF9FC),
        onBackground = Color(0xFF16161B),
        surface = Color(0xFFFAF9FC),
        onSurface = Color(0xFF16161B),
        surfaceVariant = Color(0xFFECEAEF),
        onSurfaceVariant = Color(0xFF565766),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF5F3F8),
        surfaceContainer = Color(0xFFF0EEF4),
        surfaceContainerHigh = Color(0xFFE7E4EE),
        surfaceContainerHighest = Color(0xFFDFDCE7),
        outline = Color(0xFF7B7C8C),
        outlineVariant = Color(0xFFD8D5E2)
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
        ThemeMode.AMOLED -> buildDarkScheme(themeAccent, amoled = true)
        ThemeMode.DARK -> buildDarkScheme(themeAccent, amoled = false)
        ThemeMode.LIGHT -> buildLightScheme(themeAccent)
        ThemeMode.DYNAMIC -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            if (systemDark) buildDarkScheme(themeAccent, amoled = false) else buildLightScheme(themeAccent)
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
