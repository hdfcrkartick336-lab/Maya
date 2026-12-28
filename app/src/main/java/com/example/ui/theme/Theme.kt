package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MayaLightColorScheme = lightColorScheme(
    primary = IndigoPrimaryLight,
    onPrimary = IndigoOnPrimaryLight,
    primaryContainer = IndigoContainerLight,
    onPrimaryContainer = IndigoOnContainerLight,
    secondary = AltaSecondaryLight,
    onSecondary = AltaOnSecondaryLight,
    secondaryContainer = AltaContainerLight,
    onSecondaryContainer = AltaOnContainerLight,
    tertiary = MarigoldTertiaryLight,
    onTertiary = MarigoldOnTertiaryLight,
    tertiaryContainer = MarigoldContainerLight,
    onTertiaryContainer = MarigoldOnContainerLight,
    background = IvoryBackgroundLight,
    onBackground = EspressoOnBackgroundLight,
    surface = WarmSurfaceLight,
    onSurface = EspressoOnBackgroundLight,
    surfaceVariant = WarmSurfaceVariantLight,
    onSurfaceVariant = WarmOnSurfaceVariantLight,
    surfaceContainerLowest = SurfaceLowestLight,
    surfaceContainerLow = SurfaceLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceHighLight,
    surfaceContainerHighest = SurfaceHighestLight,
    outline = WarmOutlineLight,
    outlineVariant = WarmOutlineVariantLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val MayaDarkColorScheme = darkColorScheme(
    primary = IndigoPrimaryDark,
    onPrimary = IndigoOnPrimaryDark,
    primaryContainer = IndigoContainerDark,
    onPrimaryContainer = IndigoOnContainerDark,
    secondary = AltaSecondaryDark,
    onSecondary = AltaOnSecondaryDark,
    secondaryContainer = AltaContainerDark,
    onSecondaryContainer = AltaOnContainerDark,
    tertiary = MarigoldTertiaryDark,
    onTertiary = MarigoldOnTertiaryDark,
    tertiaryContainer = MarigoldContainerDark,
    onTertiaryContainer = MarigoldOnContainerDark,
    background = DuskBackgroundDark,
    onBackground = CreamOnBackgroundDark,
    surface = DuskSurfaceDark,
    onSurface = CreamOnBackgroundDark,
    surfaceVariant = DuskSurfaceVariantDark,
    onSurfaceVariant = DuskOnSurfaceVariantDark,
    surfaceContainerLowest = SurfaceLowestDark,
    surfaceContainerLow = SurfaceLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceHighDark,
    surfaceContainerHighest = SurfaceHighestDark,
    outline = DuskOutlineDark,
    outlineVariant = DuskOutlineVariantDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

val MayaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun MayaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MayaDarkColorScheme else MayaLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = MayaShapes,
        content = content
    )
}
