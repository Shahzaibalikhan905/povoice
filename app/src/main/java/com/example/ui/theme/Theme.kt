package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ReVoiceDarkScheme = darkColorScheme(
    primary = PulseCoral,
    onPrimary = StudioTextPrimary,
    primaryContainer = PulseCoralDark,
    onPrimaryContainer = StudioTextPrimary,
    secondary = SyncCyan,
    onSecondary = VoidBlack,
    secondaryContainer = SyncCyanDark,
    onSecondaryContainer = StudioTextPrimary,
    tertiary = OriginalAmber,
    onTertiary = VoidBlack,
    background = VoidBlack,
    onBackground = StudioTextPrimary,
    surface = StudioSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioSurfaceVariant,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainer = StudioSurface,
    surfaceContainerHigh = StudioSurfaceVariant,
    surfaceContainerHighest = StudioCardElevated,
    outline = StudioOutline,
    outlineVariant = StudioOutline,
    error = StudioError,
    onError = StudioTextPrimary,
)

private val ReVoiceShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun ReVoiceTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ReVoiceDarkScheme,
        typography = AppTypography,
        shapes = ReVoiceShapes,
        content = content,
    )
}
