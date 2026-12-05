package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = RoyalBluePrimary,
    onPrimary = OnRoyalBlue,
    primaryContainer = RoyalBlueContainer,
    onPrimaryContainer = OnRoyalBlueContainer,
    secondary = SunnyGoldSecondary,
    onSecondary = OnSunnyGold,
    secondaryContainer = SunnyGoldContainer,
    onSecondaryContainer = OnSunnyGoldContainer,
    tertiary = EmeraldTertiary,
    onTertiary = OnEmerald,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = OnEmeraldContainer,
    error = BerryError,
    onError = OnBerryError,
    errorContainer = BerryErrorContainer,
    onErrorContainer = OnBerryErrorContainer,
    background = ParchmentBackground,
    onBackground = OnParchment,
    surface = ParchmentBackground,
    onSurface = OnParchment,
    surfaceVariant = MorningSkySurface,
    onSurfaceVariant = MutedInk,
    surfaceContainerLowest = SurfaceContainerLowest,
    surfaceContainerLow = SurfaceContainerLow,
    surfaceContainer = SurfaceContainer,
    surfaceContainerHigh = SurfaceContainerHigh,
    outline = OutlineSoft,
    outlineVariant = OutlineSubtle
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkRoyalPrimary,
    onPrimary = DarkOnRoyal,
    primaryContainer = DarkRoyalContainer,
    onPrimaryContainer = DarkOnRoyalContainer,
    secondary = DarkGoldSecondary,
    onSecondary = DarkOnGold,
    secondaryContainer = DarkGoldContainer,
    onSecondaryContainer = DarkOnGoldContainer,
    tertiary = DarkEmeraldTertiary,
    onTertiary = DarkOnEmerald,
    tertiaryContainer = DarkEmeraldContainer,
    onTertiaryContainer = DarkOnEmeraldContainer,
    error = BerryError,
    onError = OnBerryError,
    errorContainer = BerryErrorContainer,
    onErrorContainer = OnBerryErrorContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkBackground,
    onSurface = DarkOnBackground,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh
)

val StorybookShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun PrinceEnglishTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = StorybookShapes,
        content = content
    )
}
