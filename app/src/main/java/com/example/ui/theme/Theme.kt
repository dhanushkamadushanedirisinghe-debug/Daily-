package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.settings.AppBackgroundTheme

private val MidnightStudioColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = OnElectricBlue,
    primaryContainer = ElectricBlueContainer,
    onPrimaryContainer = TextPrimary,
    secondary = AmberGlow,
    onSecondary = OnAmber,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberGlow,
    tertiary = CoralSpark,
    onTertiary = OnCoral,
    tertiaryContainer = CoralContainer,
    onTertiaryContainer = CoralSpark,
    background = StudioMidnight,
    onBackground = TextPrimary,
    surface = StudioMidnight,
    onSurface = TextPrimary,
    surfaceVariant = StudioSlate,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = StudioVoid,
    surfaceContainerLow = StudioNavy,
    surfaceContainer = StudioSlate,
    surfaceContainerHigh = StudioSlateHigh,
    surfaceContainerHighest = StudioSlateHighest,
    outline = StudioOutline,
    outlineVariant = StudioOutlineSubtle,
    error = StudioError,
    onError = OnStudioError,
    errorContainer = StudioErrorContainer,
    onErrorContainer = OnStudioErrorContainer
)

private val ObsidianOledColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF04142E),
    primaryContainer = Color(0xFF16243D),
    onPrimaryContainer = Color(0xFFF3F6FC),
    secondary = Color(0xFFFFC15E),
    onSecondary = Color(0xFF281700),
    secondaryContainer = Color(0xFF33220B),
    onSecondaryContainer = Color(0xFFFFD085),
    tertiary = Color(0xFFFF7A90),
    onTertiary = Color(0xFF2F050D),
    tertiaryContainer = Color(0xFF3A131C),
    onTertiaryContainer = Color(0xFFFF9AAD),
    background = Color(0xFF050507),
    onBackground = Color(0xFFF5F7FC),
    surface = Color(0xFF090A0E),
    onSurface = Color(0xFFF5F7FC),
    surfaceVariant = Color(0xFF161821),
    onSurfaceVariant = Color(0xFFB5BECE),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0D0F14),
    surfaceContainer = Color(0xFF141720),
    surfaceContainerHigh = Color(0xFF1C202C),
    surfaceContainerHighest = Color(0xFF252A3A),
    outline = Color(0xFF3B4358),
    outlineVariant = Color(0xFF222735),
    error = StudioError,
    onError = OnStudioError,
    errorContainer = StudioErrorContainer,
    onErrorContainer = OnStudioErrorContainer
)

private val SunsetPlumColorScheme = darkColorScheme(
    primary = Color(0xFFD0A9FF),
    onPrimary = Color(0xFF240B47),
    primaryContainer = Color(0xFF3D2263),
    onPrimaryContainer = Color(0xFFF8F0FF),
    secondary = Color(0xFFFFB27D),
    onSecondary = Color(0xFF2F1400),
    secondaryContainer = Color(0xFF4D2812),
    onSecondaryContainer = Color(0xFFFFC9A1),
    tertiary = Color(0xFFF48FB1),
    onTertiary = Color(0xFF35081B),
    tertiaryContainer = Color(0xFF521E34),
    onTertiaryContainer = Color(0xFFFFB4CC),
    background = Color(0xFF190E2B),
    onBackground = Color(0xFFF8F1FF),
    surface = Color(0xFF190E2B),
    onSurface = Color(0xFFF8F1FF),
    surfaceVariant = Color(0xFF2B1B45),
    onSurfaceVariant = Color(0xFFCBBAD9),
    surfaceContainerLowest = Color(0xFF11081E),
    surfaceContainerLow = Color(0xFF211436),
    surfaceContainer = Color(0xFF2A1B44),
    surfaceContainerHigh = Color(0xFF362456),
    surfaceContainerHighest = Color(0xFF442F6A),
    outline = Color(0xFF5B4380),
    outlineVariant = Color(0xFF3B2A59),
    error = StudioError,
    onError = OnStudioError,
    errorContainer = StudioErrorContainer,
    onErrorContainer = OnStudioErrorContainer
)

private val EmeraldForestColorScheme = darkColorScheme(
    primary = Color(0xFF64DFC8),
    onPrimary = Color(0xFF03231D),
    primaryContainer = Color(0xFF114038),
    onPrimaryContainer = Color(0xFFE6FFF9),
    secondary = Color(0xFFFFCC70),
    onSecondary = Color(0xFF2A1B00),
    secondaryContainer = Color(0xFF42300E),
    onSecondaryContainer = Color(0xFFFFDDA1),
    tertiary = Color(0xFF7EC8FF),
    onTertiary = Color(0xFF031F33),
    tertiaryContainer = Color(0xFF133852),
    onTertiaryContainer = Color(0xFFAEE0FF),
    background = Color(0xFF091D1B),
    onBackground = Color(0xFFEAFBF7),
    surface = Color(0xFF091D1B),
    onSurface = Color(0xFFEAFBF7),
    surfaceVariant = Color(0xFF13312E),
    onSurfaceVariant = Color(0xFFA8C9C3),
    surfaceContainerLowest = Color(0xFF051312),
    surfaceContainerLow = Color(0xFF0D2624),
    surfaceContainer = Color(0xFF13322F),
    surfaceContainerHigh = Color(0xFF1A413D),
    surfaceContainerHighest = Color(0xFF22524D),
    outline = Color(0xFF356B64),
    outlineVariant = Color(0xFF1F4742),
    error = StudioError,
    onError = OnStudioError,
    errorContainer = StudioErrorContainer,
    onErrorContainer = OnStudioErrorContainer
)

private val RoyalCrimsonColorScheme = darkColorScheme(
    primary = Color(0xFFFF8A80),
    onPrimary = Color(0xFF330608),
    primaryContainer = Color(0xFF561B23),
    onPrimaryContainer = Color(0xFFFFEDED),
    secondary = Color(0xFFFFC978),
    onSecondary = Color(0xFF2E1A00),
    secondaryContainer = Color(0xFF472C0D),
    onSecondaryContainer = Color(0xFFFFDCA3),
    tertiary = Color(0xFFB39DDB),
    onTertiary = Color(0xFF21103E),
    tertiaryContainer = Color(0xFF382259),
    onTertiaryContainer = Color(0xFFD5C4F7),
    background = Color(0xFF1F0C13),
    onBackground = Color(0xFFFFF0F2),
    surface = Color(0xFF1F0C13),
    onSurface = Color(0xFFFFF0F2),
    surfaceVariant = Color(0xFF341621),
    onSurfaceVariant = Color(0xFFDAB7C1),
    surfaceContainerLowest = Color(0xFF14070C),
    surfaceContainerLow = Color(0xFF281119),
    surfaceContainer = Color(0xFF341722),
    surfaceContainerHigh = Color(0xFF421F2D),
    surfaceContainerHighest = Color(0xFF522839),
    outline = Color(0xFF6B394B),
    outlineVariant = Color(0xFF462230),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF410002),
    errorContainer = Color(0xFF690005),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val SoftDaylightColorScheme = lightColorScheme(
    primary = Color(0xFF2A56D6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDAE4FF),
    onPrimaryContainer = Color(0xFF0A246A),
    secondary = Color(0xFFB86900),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE5C2),
    onSecondaryContainer = Color(0xFF3E2000),
    tertiary = Color(0xFFC0325A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8E3),
    onTertiaryContainer = Color(0xFF4A0A1E),
    background = Color(0xFFF3F6FD),
    onBackground = Color(0xFF10192D),
    surface = Color(0xFFF3F6FD),
    onSurface = Color(0xFF10192D),
    surfaceVariant = Color(0xFFE4EBF7),
    onSurfaceVariant = Color(0xFF465574),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFBFD),
    surfaceContainer = Color(0xFFEEF2FA),
    surfaceContainerHigh = Color(0xFFE3E9F5),
    surfaceContainerHighest = Color(0xFFD7E0F0),
    outline = Color(0xFF8C9BB8),
    outlineVariant = Color(0xFFCBD5E8),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

fun colorSchemeFor(theme: AppBackgroundTheme): ColorScheme = when (theme) {
    AppBackgroundTheme.MIDNIGHT_STUDIO -> MidnightStudioColorScheme
    AppBackgroundTheme.OBSIDIAN_OLED -> ObsidianOledColorScheme
    AppBackgroundTheme.SUNSET_PLUM -> SunsetPlumColorScheme
    AppBackgroundTheme.EMERALD_FOREST -> EmeraldForestColorScheme
    AppBackgroundTheme.ROYAL_CRIMSON -> RoyalCrimsonColorScheme
    AppBackgroundTheme.SOFT_DAYLIGHT -> SoftDaylightColorScheme
}

fun backgroundGradientFor(theme: AppBackgroundTheme): Brush = Brush.verticalGradient(
    colors = listOf(theme.swatchTop, theme.swatchBottom)
)

@Composable
fun TrendFactoryTheme(
    backgroundTheme: AppBackgroundTheme = AppBackgroundTheme.MIDNIGHT_STUDIO,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = colorSchemeFor(backgroundTheme),
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
