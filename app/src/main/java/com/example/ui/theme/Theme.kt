package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightCampusColors = lightColorScheme(
    primary = DeepForestGreen,
    onPrimary = CampusOffWhite,
    primaryContainer = CampusLime,
    onPrimaryContainer = DeepForestGreen,
    secondary = CampusLimePressed,
    onSecondary = DeepForestGreen,
    secondaryContainer = CampusLimeContainer,
    onSecondaryContainer = DeepForestGreen,
    tertiary = WaterTeal,
    onTertiary = CampusSurface,
    tertiaryContainer = WaterTealContainer,
    onTertiaryContainer = DeepForestGreen,
    background = CampusOffWhite,
    onBackground = DeepForestGreen,
    surface = CampusSurface,
    onSurface = DeepForestGreen,
    surfaceVariant = CampusSurfaceTint,
    onSurfaceVariant = MutedSageGreen,
    surfaceContainerLowest = CampusSurface,
    surfaceContainerLow = CampusSurface,
    surfaceContainer = CampusSurfaceTint,
    surfaceContainerHigh = CampusSurfaceTint,
    surfaceContainerHighest = CampusOutline,
    outline = CampusOutline,
    outlineVariant = CampusOutlineStrong,
    error = ErrorCrimson,
    onError = CampusSurface,
    errorContainer = ErrorContainerLight,
    onErrorContainer = ErrorCrimson,
)

private val DarkCampusColors = darkColorScheme(
    primary = CampusLime,
    onPrimary = DeepForestGreen,
    primaryContainer = DeepForestGreenSoft,
    onPrimaryContainer = CampusLime,
    secondary = CampusLimePressed,
    onSecondary = DeepForestGreen,
    secondaryContainer = DarkCampusSurfaceTint,
    onSecondaryContainer = DarkOnSurface,
    tertiary = WaterTealContainer,
    onTertiary = DeepForestGreen,
    background = DarkCampusBackground,
    onBackground = DarkOnSurface,
    surface = DarkCampusSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkCampusSurfaceTint,
    onSurfaceVariant = DarkMutedText,
    outline = DarkCampusOutline,
    error = ErrorContainerLight,
    onError = ErrorCrimson,
)

val CampusFitShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CampusFitTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    // Always use the explicit CampusFit palette instead of dynamic color so the
    // requested off-white background, deep green text, and lime accents stay consistent.
    val colorScheme = if (darkTheme) DarkCampusColors else LightCampusColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CampusFitTypography,
        shapes = CampusFitShapes,
        content = content,
    )
}
