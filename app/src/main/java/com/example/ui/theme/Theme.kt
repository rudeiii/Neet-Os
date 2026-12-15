package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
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

enum class ThemePreference(val label: String) {
    LIGHT("Light Green"),
    DARK("Dark Green"),
    SYSTEM("System Default");

    companion object {
        fun fromString(value: String?): ThemePreference =
            entries.firstOrNull { it.name == value } ?: LIGHT
    }
}

val StudyLightColorScheme = lightColorScheme(
    primary = DeepForest,
    onPrimary = Color.White,
    primaryContainer = LightGreenSurface,
    onPrimaryContainer = DeepForest,
    secondary = PrimarySage,
    onSecondary = Color.White,
    secondaryContainer = SecondarySage.copy(alpha = 0.35f),
    onSecondaryContainer = DeepForest,
    tertiary = AccentTeal,
    onTertiary = Color.White,
    tertiaryContainer = AccentTeal.copy(alpha = 0.18f),
    onTertiaryContainer = LightPrimaryText,
    background = LightBackground,
    onBackground = LightPrimaryText,
    surface = LightCardSurface,
    onSurface = LightPrimaryText,
    surfaceVariant = LightGreenSurface,
    onSurfaceVariant = LightMutedText,
    surfaceContainerLowest = LightCardSurface,
    surfaceContainerLow = Color(0xFFF9FAF6),
    surfaceContainer = LightGreenSurface,
    surfaceContainerHigh = LightSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutline.copy(alpha = 0.6f),
    error = ErrorTerracotta,
    onError = Color.White,
    errorContainer = ErrorTerracotta.copy(alpha = 0.14f),
    onErrorContainer = Color(0xFF7D2E29)
)

val StudyDarkColorScheme = darkColorScheme(
    primary = DarkPrimarySage,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkPrimaryText,
    secondary = DarkSecondarySage,
    onSecondary = DarkOnPrimary,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkPrimaryText,
    tertiary = DarkAccentTeal,
    onTertiary = DarkOnPrimary,
    tertiaryContainer = DarkAccentTeal.copy(alpha = 0.22f),
    onTertiaryContainer = DarkPrimaryText,
    background = DarkBackground,
    onBackground = DarkPrimaryText,
    surface = DarkCardSurface,
    onSurface = DarkPrimaryText,
    surfaceVariant = DarkGreenSurface,
    onSurfaceVariant = DarkMutedText,
    surfaceContainerLowest = Color(0xFF0F1712),
    surfaceContainerLow = DarkCardSurface,
    surfaceContainer = DarkGreenSurface,
    surfaceContainerHigh = DarkSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutline.copy(alpha = 0.65f),
    error = DarkErrorTerracotta,
    onError = Color(0xFF2B110F),
    errorContainer = DarkErrorTerracotta.copy(alpha = 0.2f),
    onErrorContainer = Color(0xFFFFDAD6)
)

val StudyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun StudyTheme(
    themePreference: ThemePreference = ThemePreference.LIGHT,
    content: @Composable () -> Unit
) {
    val isDark = when (themePreference) {
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) StudyDarkColorScheme else StudyLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDark
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = StudyTypography,
        shapes = StudyShapes,
        content = content
    )
}
