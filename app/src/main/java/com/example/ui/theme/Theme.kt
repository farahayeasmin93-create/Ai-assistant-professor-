package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JarvisDarkColorScheme = darkColorScheme(
    primary = CyanCore,
    onPrimary = ObsidianVoid,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = CyanCore,
    secondary = CobaltPulse,
    onSecondary = IceWhite,
    secondaryContainer = CobaltContainerDark,
    onSecondaryContainer = IceWhite,
    tertiary = EmeraldActive,
    onTertiary = ObsidianVoid,
    tertiaryContainer = EmeraldContainerDark,
    onTertiaryContainer = EmeraldActive,
    error = CrimsonOverride,
    onError = IceWhite,
    errorContainer = CrimsonContainerDark,
    onErrorContainer = CrimsonOverride,
    background = ObsidianVoid,
    onBackground = IceWhite,
    surface = SlateSurface,
    onSurface = IceWhite,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = MistGray,
    outline = SlateOutline,
    outlineVariant = SlateOutline.copy(alpha = 0.55f)
)

private val JarvisLightColorScheme = lightColorScheme(
    primary = CyanDeepLight,
    onPrimary = DaylightSurface,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = CyanDeepLight,
    secondary = CobaltDeepLight,
    onSecondary = DaylightSurface,
    secondaryContainer = CobaltContainerLight,
    onSecondaryContainer = CobaltDeepLight,
    tertiary = EmeraldDeepLight,
    onTertiary = DaylightSurface,
    error = CrimsonDeepLight,
    onError = DaylightSurface,
    background = DaylightCanvas,
    onBackground = InkDark,
    surface = DaylightSurface,
    onSurface = InkDark,
    surfaceVariant = DaylightElevated,
    onSurfaceVariant = SlateMutedLight,
    outline = DaylightOutline,
    outlineVariant = DaylightOutline.copy(alpha = 0.55f)
)

val JarvisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JarvisTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) JarvisDarkColorScheme else JarvisLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
