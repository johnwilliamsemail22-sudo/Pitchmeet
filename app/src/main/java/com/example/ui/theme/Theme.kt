package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PitchMeetDarkColorScheme = darkColorScheme(
    primary = CoachEmerald,
    onPrimary = ObsidianBg,
    primaryContainer = CoachEmeraldContainer,
    onPrimaryContainer = CoachEmerald,
    secondary = MeetBlue,
    onSecondary = ObsidianBg,
    secondaryContainer = MeetBlueContainer,
    onSecondaryContainer = MeetBlue,
    tertiary = CoachAmber,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    outline = ObsidianSurfaceBorder,
    outlineVariant = ObsidianSurfaceBorder.copy(alpha = 0.6f),
    error = EndCallRed,
    onError = TextPrimary,
    errorContainer = EndCallRedDark.copy(alpha = 0.35f),
    onErrorContainer = TextPrimary,
)

private val PitchMeetShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun PitchMeetTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = PitchMeetDarkColorScheme,
        typography = PitchMeetTypography,
        shapes = PitchMeetShapes,
        content = content,
    )
}
