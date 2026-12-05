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

enum class AppearanceMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System");

    companion object {
        fun fromRaw(raw: String?): AppearanceMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

@Immutable
data class InnkeeperExtendedColors(
    val isDark: Boolean,
    val forestGreen: Color,
    val champagneGold: Color,
    val border: Color,
    val secondarySurface: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val alert: Color,
    val alertContainer: Color
)

val LocalInnkeeperColors = staticCompositionLocalOf {
    InnkeeperExtendedColors(
        isDark = false,
        forestGreen = ForestGreen,
        champagneGold = ChampagneGold,
        border = LightBorder,
        secondarySurface = LightSecondarySurface,
        success = SuccessGreen,
        successContainer = SuccessGreenContainerLight,
        warning = WarningAmber,
        warningContainer = WarningAmberContainerLight,
        alert = AlertRed,
        alertContainer = AlertRedContainerLight
    )
}

private val InnkeeperLightColorScheme = lightColorScheme(
    primary = LightPrimaryAction,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5E4DF),
    onPrimaryContainer = ForestGreen,
    secondary = ChampagneGoldDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E8D0),
    onSecondaryContainer = Color(0xFF473714),
    tertiary = SuccessGreen,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightPrimaryText,
    surface = LightPrimarySurface,
    onSurface = LightPrimaryText,
    surfaceVariant = LightSecondarySurface,
    onSurfaceVariant = LightSecondaryText,
    outline = LightBorder,
    outlineVariant = Color(0xFFD2D8D3),
    error = AlertRed,
    onError = Color.White,
    errorContainer = AlertRedContainerLight,
    onErrorContainer = Color(0xFF68221D)
)

private val InnkeeperDarkColorScheme = darkColorScheme(
    primary = DarkPrimaryAction,
    onPrimary = DarkBackground,
    primaryContainer = Color(0xFF284D43),
    onPrimaryContainer = ChampagneGold,
    secondary = ChampagneGold,
    onSecondary = DarkBackground,
    secondaryContainer = Color(0xFF3A3422),
    onSecondaryContainer = ChampagneGold,
    tertiary = Color(0xFF7BB89D),
    onTertiary = DarkBackground,
    background = DarkBackground,
    onBackground = DarkPrimaryText,
    surface = DarkPrimarySurface,
    onSurface = DarkPrimaryText,
    surfaceVariant = DarkSecondarySurface,
    onSurfaceVariant = DarkSecondaryText,
    outline = DarkBorder,
    outlineVariant = Color(0xFF2D433C),
    error = Color(0xFFE3837B),
    onError = Color(0xFF3E120F),
    errorContainer = AlertRedContainerDark,
    onErrorContainer = Color(0xFFFFD6D2)
)

val InnkeeperShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun InnkeeperTheme(
    appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (appearanceMode) {
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
        AppearanceMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) InnkeeperDarkColorScheme else InnkeeperLightColorScheme
    val extendedColors = if (useDark) {
        InnkeeperExtendedColors(
            isDark = true,
            forestGreen = ForestGreen,
            champagneGold = ChampagneGold,
            border = DarkBorder,
            secondarySurface = DarkSecondarySurface,
            success = Color(0xFF7BB89D),
            successContainer = SuccessGreenContainerDark,
            warning = Color(0xFFE6B566),
            warningContainer = WarningAmberContainerDark,
            alert = Color(0xFFE3837B),
            alertContainer = AlertRedContainerDark
        )
    } else {
        InnkeeperExtendedColors(
            isDark = false,
            forestGreen = ForestGreen,
            champagneGold = ChampagneGold,
            border = LightBorder,
            secondarySurface = LightSecondarySurface,
            success = SuccessGreen,
            successContainer = SuccessGreenContainerLight,
            warning = WarningAmber,
            warningContainer = WarningAmberContainerLight,
            alert = AlertRed,
            alertContainer = AlertRedContainerLight
        )
    }

    CompositionLocalProvider(LocalInnkeeperColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = InnkeeperTypography,
            shapes = InnkeeperShapes,
            content = content
        )
    }
}
