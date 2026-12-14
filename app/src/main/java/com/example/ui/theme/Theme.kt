package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = DarkRosePrimary,
    onPrimary = DarkOnRosePrimary,
    primaryContainer = DarkRoseContainer,
    onPrimaryContainer = DarkOnRoseContainer,
    secondary = DarkBerrySecondary,
    onSecondary = DarkOnBerrySecondary,
    secondaryContainer = DarkBerryContainer,
    onSecondaryContainer = DarkOnBerryContainer,
    tertiary = DarkMintTertiary,
    onTertiary = DarkOnMintTertiary,
    tertiaryContainer = DarkMintContainer,
    onTertiaryContainer = DarkOnMintContainer,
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
    primary = RosePrimary,
    onPrimary = OnRosePrimary,
    primaryContainer = RosePrimaryContainer,
    onPrimaryContainer = OnRosePrimaryContainer,
    secondary = BerrySecondary,
    onSecondary = OnBerrySecondary,
    secondaryContainer = BerrySecondaryContainer,
    onSecondaryContainer = OnBerrySecondaryContainer,
    tertiary = MintTertiary,
    onTertiary = OnMintTertiary,
    tertiaryContainer = MintTertiaryContainer,
    onTertiaryContainer = OnMintTertiaryContainer,
    error = AlertRed,
    onError = OnAlertRed,
    errorContainer = AlertRedContainer,
    onErrorContainer = OnAlertRedContainer,
    background = PastelBackground,
    onBackground = PastelOnBackground,
    surface = CrispSurface,
    onSurface = CrispOnSurface,
    surfaceVariant = SoftPinkSurfaceVariant,
    onSurfaceVariant = SoftPinkOnSurfaceVariant,
    outline = SoftPinkOutline,
    outlineVariant = SoftPinkOutlineVariant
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
    darkTheme: Boolean = false,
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
