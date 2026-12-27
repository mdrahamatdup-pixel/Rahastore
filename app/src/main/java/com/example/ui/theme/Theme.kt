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
    primary = BrandOrange,
    onPrimary = Color.White,
    primaryContainer = BrandPeachContainer,
    onPrimaryContainer = BrandPeachOnContainer,
    secondary = FlashAmber,
    onSecondary = Color(0xFF2B1700),
    secondaryContainer = FlashAmberContainer,
    onSecondaryContainer = FlashAmberOnContainer,
    tertiary = TrustTeal,
    onTertiary = Color.White,
    tertiaryContainer = TrustTealContainer,
    onTertiaryContainer = TrustTealOnContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = Color(0xFFEBEBF0),
    error = DealCrimson,
    onError = Color.White,
    errorContainer = DealCrimsonContainer,
    onErrorContainer = Color(0xFF6A001E),
)

private val DarkColorScheme = darkColorScheme(
    primary = BrandOrangeLight,
    onPrimary = Color(0xFF2A0C00),
    primaryContainer = DarkPeachContainer,
    onPrimaryContainer = DarkPeachOnContainer,
    secondary = FlashAmber,
    onSecondary = Color(0xFF2B1700),
    secondaryContainer = Color(0xFF3E2908),
    onSecondaryContainer = Color(0xFFFFE1B0),
    tertiary = Color(0xFF2DD4BF),
    onTertiary = Color(0xFF003832),
    tertiaryContainer = DarkTealContainer,
    onTertiaryContainer = DarkTealOnContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = Color(0xFF2A2A35),
    error = Color(0xFFFF6B8A),
    onError = Color(0xFF4C0014),
    errorContainer = Color(0xFF4A1322),
    onErrorContainer = Color(0xFFFFCCD7),
)

val RahastoreShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RahastoreTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = RahastoreShapes,
        content = content
    )
}
