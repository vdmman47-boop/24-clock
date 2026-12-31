package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = AntiqueGold,
    onPrimary = Color(0xFF1A1407),
    primaryContainer = AntiqueGoldSoft,
    onPrimaryContainer = Color(0xFFF5DFAF),
    secondary = PersianTurquoise,
    onSecondary = Color(0xFF04221F),
    secondaryContainer = Color(0xFF123330),
    onSecondaryContainer = Color(0xFF99F6E4),
    tertiary = CrimsonHand,
    onTertiary = Color.White,
    tertiaryContainer = CrimsonContainer,
    onTertiaryContainer = Color(0xFFFFB4AB),
    background = ObsidianBg,
    onBackground = WarmIvoryText,
    surface = ObsidianSurface,
    onSurface = WarmIvoryText,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = MutedSlateText,
    surfaceContainerLow = Color(0xFF101621),
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1F2736)
)

private val LightColorScheme = lightColorScheme(
    primary = RoyalBrass,
    onPrimary = Color.White,
    primaryContainer = RoyalBrassSoft,
    onPrimaryContainer = Color(0xFF3E2C07),
    secondary = Color(0xFF0F766E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF083B37),
    tertiary = CrimsonLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDAD6),
    onTertiaryContainer = Color(0xFF410002),
    background = ParchmentBg,
    onBackground = ParchmentInk,
    surface = ParchmentSurface,
    onSurface = ParchmentInk,
    surfaceVariant = ParchmentSurfaceHigh,
    onSurfaceVariant = ParchmentMuted,
    surfaceContainerLow = Color(0xFFFAF7F2),
    surfaceContainer = ParchmentSurface,
    surfaceContainerHigh = ParchmentSurfaceHigh,
    surfaceContainerHighest = ParchmentSurfaceHighest,
    outline = LightOutline,
    outlineVariant = Color(0xFFE7DFD0)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun Saat24Theme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
