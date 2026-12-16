package com.mangaflow.app.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mangaflow.app.data.ThemeMode

private val AmoledDarkScheme = darkColorScheme(
    primary = Color(0xFFFF7A59),          // Warm MangaTime flame coral
    onPrimary = Color(0xFF1A0703),
    primaryContainer = Color(0xFF3E1C14),
    onPrimaryContainer = Color(0xFFFFDBD1),
    secondary = Color(0xFF9BB6FF),        // Soft Material 3 expressive slate-blue
    onSecondary = Color(0xFF0A1D42),
    secondaryContainer = Color(0xFF232B3D),
    onSecondaryContainer = Color(0xFFDCE5FF),
    tertiary = Color(0xFFFFB74D),
    onTertiary = Color(0xFF261700),
    background = Color(0xFF0A0A0D),       // True deep AMOLED background
    onBackground = Color(0xFFF3F3F7),
    surface = Color(0xFF0A0A0D),
    onSurface = Color(0xFFF3F3F7),
    surfaceVariant = Color(0xFF17181E),
    onSurfaceVariant = Color(0xFFA0A3B1),
    surfaceContainerLowest = Color(0xFF050507),
    surfaceContainerLow = Color(0xFF111217),
    surfaceContainer = Color(0xFF16181F),
    surfaceContainerHigh = Color(0xFF1E2029),
    surfaceContainerHighest = Color(0xFF272A35),
    outline = Color(0xFF353846),
    outlineVariant = Color(0xFF232530)
)

private val ExpressiveLightScheme = lightColorScheme(
    primary = Color(0xFFD94A29),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD2),
    onPrimaryContainer = Color(0xFF3E0A00),
    secondary = Color(0xFF3E5BA9),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE4FF),
    onSecondaryContainer = Color(0xFF00174B),
    background = Color(0xFFFAF9FC),
    onBackground = Color(0xFF16161B),
    surface = Color(0xFFFAF9FC),
    onSurface = Color(0xFF16161B),
    surfaceContainer = Color(0xFFF1EFF5),
    surfaceContainerHigh = Color(0xFFE8E6EE),
    outlineVariant = Color(0xFFDCD9E4)
)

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
fun MangaFlowTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when (themeMode) {
        ThemeMode.AMOLED -> AmoledDarkScheme
        ThemeMode.DYNAMIC -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dynamicDarkColorScheme(context)
        } else {
            AmoledDarkScheme
        }
        ThemeMode.LIGHT -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dynamicLightColorScheme(context)
        } else {
            ExpressiveLightScheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = ExpressiveShapes,
        typography = ExpressiveTypography,
        content = content
    )
}
