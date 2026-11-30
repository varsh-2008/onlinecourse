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
    primary = RoyalBlue,
    onPrimary = PureWhite,
    primaryContainer = SkyContainer,
    onPrimaryContainer = RoyalBlueDeep,
    secondary = IndigoAccent,
    onSecondary = PureWhite,
    secondaryContainer = IndigoContainer,
    onSecondaryContainer = RoyalBlueDeep,
    tertiary = EmeraldSuccess,
    onTertiary = PureWhite,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = SlateInk,
    background = SoftCanvas,
    onBackground = SlateInk,
    surface = PureWhite,
    onSurface = SlateInk,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = SlateSecondary,
    outline = SlateBorder,
    outlineVariant = SkyBorder,
    error = CrimsonError,
    onError = PureWhite,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonError
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkRoyalBlue,
    onPrimary = DarkBackground,
    primaryContainer = DarkRoyalContainer,
    onPrimaryContainer = SkyContainer,
    secondary = IndigoAccent,
    onSecondary = PureWhite,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkOnSurface,
    tertiary = EmeraldSuccess,
    onTertiary = PureWhite,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = ColorTokens.DarkOutline,
    error = CrimsonError,
    onError = PureWhite
)

private object ColorTokens {
    val DarkOutline = androidx.compose.ui.graphics.Color(0xFF334155)
}

val CourseHubShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CourseHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CourseHubTypography,
        shapes = CourseHubShapes,
        content = content
    )
}
