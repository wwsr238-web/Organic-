package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class Tier1ExtendedColors(
    val gradientPrimary: Brush,
    val gradientSurface: Brush,
    val gradientAccentGlow: Brush,
    val verifiedGreen: Color,
    val cautionAmber: Color,
    val borderStroke: Color,
    val elevatedCard: Color,
    val cyanAccent: Color,
    val violetAccent: Color
)

val LocalTier1Colors = staticCompositionLocalOf {
    Tier1ExtendedColors(
        gradientPrimary = Brush.linearGradient(listOf(ElectricViolet, CobaltBlue)),
        gradientSurface = Brush.verticalGradient(listOf(CardSlateSurface, MidnightSurface)),
        gradientAccentGlow = Brush.linearGradient(listOf(DeepIndigoViolet, SkyBlueCyan)),
        verifiedGreen = VerifiedEmerald,
        cautionAmber = AmberCaution,
        borderStroke = GlassBorder,
        elevatedCard = ElevatedCardSurface,
        cyanAccent = SkyBlueCyan,
        violetAccent = ElectricViolet
    )
}

private val Tier1DarkColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = Color.White,
    primaryContainer = DeepIndigoViolet,
    onPrimaryContainer = SoftLavender,
    secondary = SkyBlueCyan,
    onSecondary = Color(0xFF041424),
    secondaryContainer = DeepCobalt,
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = CobaltBlue,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF172554),
    onTertiaryContainer = Color(0xFFBFDBFE),
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = MidnightSurface,
    onSurface = TextPrimary,
    surfaceVariant = CardSlateSurface,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    outlineVariant = Color(0xFF1E2447),
    error = RoseAlert,
    onError = Color.White,
    errorContainer = Color(0xFF4C0519),
    onErrorContainer = Color(0xFFFFE4E6)
)

val Tier1Shapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun Tier1ReachTheme(
    content: @Composable () -> Unit
) {
    val extendedColors = Tier1ExtendedColors(
        gradientPrimary = Brush.horizontalGradient(listOf(ElectricViolet, CobaltBlue, SkyBlueCyan)),
        gradientSurface = Brush.verticalGradient(listOf(CardSlateSurface, MidnightSurface)),
        gradientAccentGlow = Brush.horizontalGradient(listOf(DeepIndigoViolet, ElectricViolet, SkyBlueCyan)),
        verifiedGreen = VerifiedEmerald,
        cautionAmber = AmberCaution,
        borderStroke = GlassBorder,
        elevatedCard = ElevatedCardSurface,
        cyanAccent = SkyBlueCyan,
        violetAccent = ElectricViolet
    )

    CompositionLocalProvider(LocalTier1Colors provides extendedColors) {
        MaterialTheme(
            colorScheme = Tier1DarkColorScheme,
            typography = Tier1Typography,
            shapes = Tier1Shapes,
            content = content
        )
    }
}
