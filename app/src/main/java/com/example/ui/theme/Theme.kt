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
data class CommerceExtendedColors(
    val cardBorder: Color,
    val cardElevated: Color,
    val mutedText: Color,
    val warning: Color,
    val info: Color,
    val emeraldGlow: Color,
    val deepTint: Color
)

val LocalCommerceColors = staticCompositionLocalOf {
    CommerceExtendedColors(
        cardBorder = EmeraldBorder,
        cardElevated = EmeraldCardElevated,
        mutedText = SageMutedText,
        warning = AmberWarning,
        info = SkyInfo,
        emeraldGlow = EmeraldGlow,
        deepTint = EmeraldDeep
    )
}

private val CommerceDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = CharcoalOnAccent,
    primaryContainer = EmeraldDeep,
    onPrimaryContainer = EmeraldGlow,
    secondary = EmeraldSecondary,
    onSecondary = CharcoalOnAccent,
    secondaryContainer = EmeraldCardElevated,
    onSecondaryContainer = IvoryText,
    tertiary = SkyInfo,
    onTertiary = CharcoalOnAccent,
    background = ObsidianBg,
    onBackground = IvoryText,
    surface = ForestSurface,
    onSurface = IvoryText,
    surfaceVariant = EmeraldCard,
    onSurfaceVariant = SageMutedText,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ForestSurface,
    surfaceContainer = EmeraldCard,
    surfaceContainerHigh = EmeraldCardElevated,
    outline = EmeraldBorder,
    outlineVariant = EmeraldBorder,
    error = CoralError,
    onError = CharcoalOnAccent
)

private val CommerceLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2F5E5),
    onPrimaryContainer = Color(0xFF04301D),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightCard,
    onSecondaryContainer = LightText,
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    background = LightBg,
    onBackground = LightText,
    surface = LightSurface,
    onSurface = LightText,
    surfaceVariant = LightCard,
    onSurfaceVariant = LightMutedText,
    surfaceContainerLowest = LightBg,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightCard,
    surfaceContainerHigh = Color(0xFFDFECE5),
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = Color(0xFFDC2626),
    onError = Color.White
)

private val CommerceShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CommerceAiTheme(
    themeMode: String = "DARK",
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode.uppercase()) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    }

    val colorScheme = if (useDark) CommerceDarkColorScheme else CommerceLightColorScheme
    val extendedColors = if (useDark) {
        CommerceExtendedColors(
            cardBorder = EmeraldBorder,
            cardElevated = EmeraldCardElevated,
            mutedText = SageMutedText,
            warning = AmberWarning,
            info = SkyInfo,
            emeraldGlow = EmeraldGlow,
            deepTint = EmeraldDeep
        )
    } else {
        CommerceExtendedColors(
            cardBorder = LightBorder,
            cardElevated = LightSurface,
            mutedText = LightMutedText,
            warning = Color(0xFFD97706),
            info = Color(0xFF0284C7),
            emeraldGlow = LightPrimary,
            deepTint = Color(0xFFD2F5E5)
        )
    }

    CompositionLocalProvider(LocalCommerceColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CommerceTypography,
            shapes = CommerceShapes,
            content = content
        )
    }
}
