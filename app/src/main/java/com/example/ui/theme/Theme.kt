package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val BondhuDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFF031926),
    primaryContainer = Color(0xFF132E5C),
    onPrimaryContainer = Color(0xFFD6F5FF),
    secondary = VividViolet,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF281F54),
    onSecondaryContainer = Color(0xFFE9DFFF),
    tertiary = RoyalBlue,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF172C5E),
    onTertiaryContainer = Color(0xFFDCE7FF),
    background = MidnightBase,
    onBackground = TextOnDark,
    surface = MidnightSurface,
    onSurface = TextOnDark,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = TextMutedOnDark,
    surfaceContainerLowest = MidnightBase,
    surfaceContainerLow = MidnightDeep,
    surfaceContainer = MidnightSurface,
    surfaceContainerHigh = MidnightSurfaceVariant,
    surfaceContainerHighest = MidnightElevated,
    outline = MidnightBorder,
    outlineVariant = Color(0xFF1C2950),
    error = ErrorRose,
    onError = Color(0xFFFFFFFF),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFD9E0)
)

private val BondhuLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = LightSecondary,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = LightTertiary,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCFFAFE),
    onTertiaryContainer = Color(0xFF164E63),
    background = LightBackground,
    onBackground = TextOnLight,
    surface = LightSurface,
    onSurface = TextOnLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextMutedOnLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFF),
    surfaceContainer = Color(0xFFF1F5FB),
    surfaceContainerHigh = Color(0xFFE8EEF8),
    surfaceContainerHighest = Color(0xFFDCE5F4),
    outline = LightBorder,
    outlineVariant = Color(0xFFE2E8F0),
    error = ErrorRose,
    onError = Color(0xFFFFFFFF),
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF881337)
)

val BondhuShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

enum class ThemeMode(val id: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromId(raw: String?): ThemeMode =
            entries.firstOrNull { it.id == raw } ?: DARK
    }
}

@Composable
fun BondhuAITheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) BondhuDarkColorScheme else BondhuLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = BondhuTypography,
        shapes = BondhuShapes,
        content = content
    )
}
