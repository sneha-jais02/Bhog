package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.BrandThemePreset

private fun marigoldsLight() = lightColorScheme(
    primary = MarigoldPrimary,
    onPrimary = MarigoldOnPrimary,
    primaryContainer = MarigoldPrimaryContainer,
    onPrimaryContainer = MarigoldOnPrimaryContainer,
    secondary = MaroonSecondary,
    onSecondary = MaroonOnSecondary,
    secondaryContainer = MaroonSecondaryContainer,
    onSecondaryContainer = MaroonOnSecondaryContainer,
    tertiary = Color(0xFFC98A1A),
    onTertiary = Color.White,
    background = CreamBackground,
    onBackground = WarmInk,
    surface = CreamSurface,
    onSurface = WarmInk,
    surfaceVariant = CreamSurfaceVariant,
    onSurfaceVariant = WarmInkMuted,
    outline = WarmOutline,
    outlineVariant = Color(0xFFE7D7C7),
    error = StatusSkipped,
    onError = Color.White,
    errorContainer = StatusSkippedContainer,
    onErrorContainer = Color(0xFF7F1D1D),
)

private fun tulsiLight() = lightColorScheme(
    primary = TulsiPrimary,
    onPrimary = Color.White,
    primaryContainer = TulsiPrimaryContainer,
    onPrimaryContainer = TulsiOnPrimaryContainer,
    secondary = TulsiSecondary,
    onSecondary = Color.White,
    secondaryContainer = TulsiSecondaryContainer,
    onSecondaryContainer = TulsiOnSecondaryContainer,
    tertiary = Color(0xFF7D5A2E),
    onTertiary = Color.White,
    background = TulsiBackground,
    onBackground = TulsiInk,
    surface = TulsiSurface,
    onSurface = TulsiInk,
    surfaceVariant = TulsiSurfaceVariant,
    onSurfaceVariant = TulsiInkMuted,
    outline = TulsiOutline,
    outlineVariant = Color(0xFFDFD8C8),
    error = StatusSkipped,
    onError = Color.White,
    errorContainer = StatusSkippedContainer,
    onErrorContainer = Color(0xFF7F1D1D),
)

private fun kesariLight() = lightColorScheme(
    primary = KesariPrimary,
    onPrimary = Color.White,
    primaryContainer = KesariPrimaryContainer,
    onPrimaryContainer = KesariOnPrimaryContainer,
    secondary = DeepBlueSecondary,
    onSecondary = Color.White,
    secondaryContainer = DeepBlueSecondaryContainer,
    onSecondaryContainer = DeepBlueOnSecondaryContainer,
    tertiary = Color(0xFFC98A1A),
    onTertiary = Color.White,
    background = KesariBackground,
    onBackground = KesariInk,
    surface = KesariSurface,
    onSurface = KesariInk,
    surfaceVariant = KesariSurfaceVariant,
    onSurfaceVariant = KesariInkMuted,
    outline = KesariOutline,
    outlineVariant = Color(0xFFE4D9CB),
    error = StatusSkipped,
    onError = Color.White,
    errorContainer = StatusSkippedContainer,
    onErrorContainer = Color(0xFF7F1D1D),
)

private fun darkScheme(preset: BrandThemePreset): ColorScheme = when (preset) {
    BrandThemePreset.MARIGOLD_MAROON -> darkColorScheme(
        primary = Color(0xFFFFB273),
        onPrimary = Color(0xFF4D2100),
        primaryContainer = Color(0xFF6B3204),
        onPrimaryContainer = MarigoldPrimaryContainer,
        secondary = Color(0xFFFFB1C5),
        onSecondary = Color(0xFF4A0D23),
        background = Color(0xFF1C1513),
        onBackground = Color(0xFFF6EBE3),
        surface = Color(0xFF241B18),
        onSurface = Color(0xFFF6EBE3),
        surfaceVariant = Color(0xFF3A2D28),
        onSurfaceVariant = Color(0xFFD6C3B8),
        outline = Color(0xFF6E5B52),
    )
    BrandThemePreset.TULSI_CREAM -> darkColorScheme(
        primary = Color(0xFF7CD99F),
        onPrimary = Color(0xFF00391D),
        primaryContainer = Color(0xFF195332),
        onPrimaryContainer = TulsiPrimaryContainer,
        secondary = Color(0xFFE9C95A),
        onSecondary = Color(0xFF3B2D00),
        background = Color(0xFF141916),
        onBackground = Color(0xFFE9EFEA),
        surface = Color(0xFF1B221E),
        onSurface = Color(0xFFE9EFEA),
        surfaceVariant = Color(0xFF2C3630),
        onSurfaceVariant = Color(0xFFBAC8BF),
        outline = Color(0xFF56655C),
    )
    BrandThemePreset.KESARI_BLUE -> darkColorScheme(
        primary = Color(0xFFFFBA70),
        onPrimary = Color(0xFF4B2600),
        primaryContainer = Color(0xFF6D3900),
        onPrimaryContainer = KesariPrimaryContainer,
        secondary = Color(0xFFAEC6F6),
        onSecondary = Color(0xFF0C2348),
        background = Color(0xFF14171D),
        onBackground = Color(0xFFECEEF3),
        surface = Color(0xFF1B1F27),
        onSurface = Color(0xFFECEEF3),
        surfaceVariant = Color(0xFF2D333F),
        onSurfaceVariant = Color(0xFFC2C8D4),
        outline = Color(0xFF5B6270),
    )
}

val BhogShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun BhogTheme(
    themePreset: BrandThemePreset = BrandThemePreset.MARIGOLD_MAROON,
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) {
        darkScheme(themePreset)
    } else {
        when (themePreset) {
            BrandThemePreset.MARIGOLD_MAROON -> marigoldsLight()
            BrandThemePreset.TULSI_CREAM -> tulsiLight()
            BrandThemePreset.KESARI_BLUE -> kesariLight()
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = BhogTypography,
        shapes = BhogShapes,
        content = content,
    )
}
