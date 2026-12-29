package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val NexoraLightColorScheme = lightColorScheme(
    primary = NexoraPurple,
    onPrimary = Color.White,
    primaryContainer = NexoraPurpleSoft,
    onPrimaryContainer = NexoraPurpleDark,
    secondary = NexoraBlue,
    onSecondary = Color.White,
    secondaryContainer = NexoraBlueSoft,
    onSecondaryContainer = Color(0xFF1D4ED8),
    tertiary = NexoraCyan,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightSurfaceElevated,
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE7EAF3),
    surfaceContainerHighest = Color(0xFFDDE1ED),
    outline = LightOutline,
    outlineVariant = LightOutlineSubtle,
    error = NexoraRose,
    onError = Color.White
)

private val NexoraDarkColorScheme = darkColorScheme(
    primary = Color(0xFF8B7CFF),
    onPrimary = Color(0xFF14103B),
    primaryContainer = NexoraPurpleContainerDark,
    onPrimaryContainer = Color(0xFFD6D0FF),
    secondary = Color(0xFF60A5FA),
    onSecondary = Color(0xFF0A204A),
    secondaryContainer = NexoraBlueContainerDark,
    onSecondaryContainer = Color(0xFFC9DFFF),
    tertiary = Color(0xFF22D3EE),
    onTertiary = Color(0xFF052A33),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = Color(0xFF07090E),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceElevated,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = Color(0xFF242A3E),
    outline = DarkOutline,
    outlineVariant = DarkOutlineSubtle,
    error = Color(0xFFFF7A7A),
    onError = Color(0xFF420007)
)

val NexoraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun NexoraTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) NexoraDarkColorScheme else NexoraLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NexoraTypography,
        shapes = NexoraShapes,
        content = content
    )
}
