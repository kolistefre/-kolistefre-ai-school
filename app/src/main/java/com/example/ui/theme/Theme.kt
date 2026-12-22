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

private val LightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = IndigoContainer,
    onPrimaryContainer = OnIndigoContainer,
    secondary = AmberAccent,
    onSecondary = Color.White,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = OnAmberContainer,
    tertiary = EmeraldSuccess,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = OnEmeraldContainer,
    background = SurfaceLight,
    onBackground = InkPrimary,
    surface = CardSurfaceLight,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = InkSecondary,
    outline = OutlineLight,
    error = CoralAlert,
    errorContainer = CoralContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = IndigoPrimaryDark,
    onPrimary = IndigoDeep,
    primaryContainer = IndigoContainerDark,
    onPrimaryContainer = Color(0xFFE5F8D6),
    secondary = AmberAccentDark,
    onSecondary = Color(0xFF111D05),
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = Color(0xFFECFCCB),
    tertiary = EmeraldDark,
    onTertiary = Color(0xFF03230E),
    tertiaryContainer = Color(0xFF114021),
    onTertiaryContainer = Color(0xFFDCFCE7),
    background = SurfaceDark,
    onBackground = InkLight,
    surface = CardSurfaceDark,
    onSurface = InkLight,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = InkMutedDark,
    outline = OutlineDark,
    error = Color(0xFFFB7185),
    errorContainer = Color(0xFF881337)
)

val VidyaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VidyaWallahTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VidyaTypography,
        shapes = VidyaShapes,
        content = content
    )
}
