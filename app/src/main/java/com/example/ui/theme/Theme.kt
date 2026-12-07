package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ZenviocoBrightCommercialScheme = lightColorScheme(
    primary = RoyalBluePrimary,
    onPrimary = RoyalBlueOnPrimary,
    primaryContainer = RoyalBlueContainer,
    onPrimaryContainer = RoyalBlueOnContainer,
    secondary = EmeraldAccentLight,
    onSecondary = EmeraldOnLight,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = EmeraldOnContainerLight,
    tertiary = OrangeAccentLight,
    onTertiary = OrangeOnLight,
    tertiaryContainer = OrangeContainerLight,
    onTertiaryContainer = OrangeOnContainerLight,
    background = BrightCanvas,
    onBackground = InkPrimary,
    surface = BrightSurface,
    onSurface = InkPrimary,
    surfaceVariant = BrightSurfaceElevated,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = BrightSurface,
    surfaceContainerLow = BrightCanvas,
    surfaceContainer = BrightSurface,
    surfaceContainerHigh = BrightSurfaceElevated,
    surfaceContainerHighest = BrightOutline,
    outline = BrightOutline,
    outlineVariant = BrightDivider,
    error = ErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val ZenviocoDarkSlateScheme = darkColorScheme(
    primary = RoyalBlueDark,
    onPrimary = RoyalBlueOnDark,
    primaryContainer = RoyalBlueContainerDark,
    onPrimaryContainer = RoyalBlueOnContainerDark,
    secondary = EmeraldPrimary,
    onSecondary = EmeraldOnPrimary,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = EmeraldOnContainer,
    tertiary = TerracottaSecondary,
    onTertiary = TerracottaOnSecondary,
    tertiaryContainer = TerracottaContainer,
    onTertiaryContainer = TerracottaOnContainer,
    background = SlateCanvas,
    onBackground = SnowInk,
    surface = SlateSurface,
    onSurface = SnowInk,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = CoolMutedSlate,
    surfaceContainerLowest = SlateCanvas,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = SlateSurfaceElevated,
    surfaceContainerHighest = SlateCardOutline,
    outline = SlateCardOutline,
    outlineVariant = SlateDivider,
    error = ErrorRed,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

val ZenviocoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ZenviocoTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) ZenviocoDarkSlateScheme else ZenviocoBrightCommercialScheme
    MaterialTheme(
        colorScheme = scheme,
        typography = ZenviocoTypography,
        shapes = ZenviocoShapes,
        content = content
    )
}
