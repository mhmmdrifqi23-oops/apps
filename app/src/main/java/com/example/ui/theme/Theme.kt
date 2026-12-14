package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = DarkAmber,
    onPrimary = DarkOnAmber,
    primaryContainer = DarkAmberContainer,
    onPrimaryContainer = DarkOnAmberContainer,
    secondary = DarkSteel,
    onSecondary = DarkOnSteel,
    secondaryContainer = DarkSteelContainer,
    onSecondaryContainer = DarkOnSteelContainer,
    tertiary = DarkTeal,
    onTertiary = DarkOnTeal,
    tertiaryContainer = DarkTealContainer,
    onTertiaryContainer = DarkOnTealContainer,
    error = DarkAlertRed,
    onError = DarkOnAlertRed,
    errorContainer = DarkAlertRedContainer,
    onErrorContainer = DarkOnAlertRedContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

private val LightColorScheme = lightColorScheme(
    primary = WorkshopAmber,
    onPrimary = OnWorkshopAmber,
    primaryContainer = WorkshopAmberContainer,
    onPrimaryContainer = OnWorkshopAmberContainer,
    secondary = SteelSlate,
    onSecondary = OnSteelSlate,
    secondaryContainer = SteelSlateContainer,
    onSecondaryContainer = OnSteelSlateContainer,
    tertiary = SettledTeal,
    onTertiary = OnSettledTeal,
    tertiaryContainer = SettledTealContainer,
    onTertiaryContainer = OnSettledTealContainer,
    error = AlertRed,
    onError = OnAlertRed,
    errorContainer = AlertRedContainer,
    onErrorContainer = OnAlertRedContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

val KasKakiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun KasKakiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KasKakiTypography,
        shapes = KasKakiShapes,
        content = content
    )
}
