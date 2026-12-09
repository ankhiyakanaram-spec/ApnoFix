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

private val LightColors = lightColorScheme(
    primary = ApnoCobalt,
    onPrimary = Color.White,
    primaryContainer = ApnoCobaltContainer,
    onPrimaryContainer = ApnoOnCobaltContainer,
    secondary = ApnoAmberDeep,
    onSecondary = Color.White,
    secondaryContainer = ApnoAmberContainer,
    onSecondaryContainer = ApnoOnAmberContainer,
    tertiary = ApnoWaterBlue,
    onTertiary = Color.White,
    tertiaryContainer = ApnoWaterContainer,
    onTertiaryContainer = ApnoOnCobaltContainer,
    background = ApnoCanvas,
    onBackground = ApnoInk,
    surface = ApnoSurface,
    onSurface = ApnoInk,
    surfaceVariant = ApnoSurfaceVariant,
    onSurfaceVariant = ApnoSlate,
    outline = ApnoOutline
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FA6FF),
    onPrimary = Color(0xFF002469),
    primaryContainer = ApnoCobaltDark,
    onPrimaryContainer = ApnoCobaltContainer,
    secondary = ApnoAmber,
    onSecondary = Color(0xFF2B1700),
    secondaryContainer = Color(0xFF5A3700),
    onSecondaryContainer = ApnoAmberContainer,
    tertiary = Color(0xFF8AB4FF),
    onTertiary = Color(0xFF002A6B),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF334155)
)

val ApnoFixShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ApnoFixTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ApnoFixTypography,
        shapes = ApnoFixShapes,
        content = content
    )
}
