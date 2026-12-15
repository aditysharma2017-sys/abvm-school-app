package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class AbvmExtendedColors(
    val heroGradientStart: Color,
    val heroGradientMid: Color,
    val heroGradientEnd: Color,
    val goldAccent: Color,
    val goldSoftContainer: Color,
    val onGoldSoftContainer: Color,
    val examBg: Color,
    val examText: Color,
    val holidayBg: Color,
    val holidayText: Color,
    val generalBg: Color,
    val generalText: Color,
    val cardBorder: Color,
    val liveGreen: Color
)

private val LightExtendedColors = AbvmExtendedColors(
    heroGradientStart = AbvmTealDark,
    heroGradientMid = AbvmTealPrimary,
    heroGradientEnd = AbvmTealLight,
    goldAccent = AbvmSaffronGold,
    goldSoftContainer = AbvmSaffronContainer,
    onGoldSoftContainer = AbvmOnSaffronContainer,
    examBg = ExamTagBgLight,
    examText = ExamTagTextLight,
    holidayBg = HolidayTagBgLight,
    holidayText = HolidayTagTextLight,
    generalBg = GeneralTagBgLight,
    generalText = GeneralTagTextLight,
    cardBorder = AbvmBorderSubtle,
    liveGreen = HolidayTagTextLight
)

private val DarkExtendedColors = AbvmExtendedColors(
    heroGradientStart = AbvmDarkBackground,
    heroGradientMid = AbvmTealDark,
    heroGradientEnd = AbvmTealPrimary,
    goldAccent = AbvmSaffronBright,
    goldSoftContainer = AbvmDarkSecondaryContainer,
    onGoldSoftContainer = AbvmDarkOnSecondaryContainer,
    examBg = ExamTagBgDark,
    examText = ExamTagTextDark,
    holidayBg = HolidayTagBgDark,
    holidayText = HolidayTagTextDark,
    generalBg = GeneralTagBgDark,
    generalText = GeneralTagTextDark,
    cardBorder = AbvmDarkBorder,
    liveGreen = HolidayTagTextDark
)

val LocalAbvmColors = staticCompositionLocalOf { LightExtendedColors }

private val AbvmLightColorScheme = lightColorScheme(
    primary = AbvmTealPrimary,
    onPrimary = Color.White,
    primaryContainer = AbvmTealContainer,
    onPrimaryContainer = AbvmOnTealContainer,
    secondary = AbvmSaffronGold,
    onSecondary = Color.White,
    secondaryContainer = AbvmSaffronContainer,
    onSecondaryContainer = AbvmOnSaffronContainer,
    tertiary = AbvmTealLight,
    onTertiary = Color.White,
    background = AbvmDashboardCanvas,
    onBackground = AbvmInkPrimary,
    surface = AbvmCardSurface,
    onSurface = AbvmInkPrimary,
    surfaceVariant = AbvmSurfaceVariant,
    onSurfaceVariant = AbvmInkSecondary,
    outline = AbvmBorderSubtle,
    outlineVariant = AbvmSurfaceVariant,
    error = AbvmErrorLight,
    onError = Color.White,
    errorContainer = AbvmErrorContainerLight
)

private val AbvmDarkColorScheme = darkColorScheme(
    primary = AbvmDarkPrimary,
    onPrimary = AbvmDarkOnPrimary,
    primaryContainer = AbvmDarkPrimaryContainer,
    onPrimaryContainer = AbvmDarkOnPrimaryContainer,
    secondary = AbvmDarkSecondary,
    onSecondary = AbvmDarkOnSecondary,
    secondaryContainer = AbvmDarkSecondaryContainer,
    onSecondaryContainer = AbvmDarkOnSecondaryContainer,
    tertiary = AbvmSaffronBright,
    onTertiary = AbvmDarkOnSecondary,
    background = AbvmDarkBackground,
    onBackground = AbvmDarkInkPrimary,
    surface = AbvmDarkSurface,
    onSurface = AbvmDarkInkPrimary,
    surfaceVariant = AbvmDarkSurfaceVariant,
    onSurfaceVariant = AbvmDarkInkSecondary,
    outline = AbvmDarkBorder,
    outlineVariant = AbvmDarkSurfaceVariant,
    error = AbvmErrorDark,
    onError = Color.Black,
    errorContainer = AbvmErrorContainerDark
)

val AbvmShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AbvmSchoolTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AbvmDarkColorScheme else AbvmLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalAbvmColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AbvmTypography,
            shapes = AbvmShapes,
            content = content
        )
    }
}
