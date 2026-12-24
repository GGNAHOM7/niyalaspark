package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val NiyalaDarkColorScheme = darkColorScheme(
    primary = VioletPrimary,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = VioletContainerDark,
    onPrimaryContainer = VioletSoft,
    secondary = EmberAccent,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = EmberContainerDark,
    onSecondaryContainer = EmberSoft,
    tertiary = IndigoSecondary,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = IndigoContainerDark,
    onTertiaryContainer = Color(0xFFC7D2FE),
    background = NavyCanvas,
    onBackground = InkLight,
    surface = NavySurface,
    onSurface = InkLight,
    surfaceVariant = NavySurfaceHigh,
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = NavyAbyss,
    surfaceContainerLow = NavyCanvas,
    surfaceContainer = NavySurface,
    surfaceContainerHigh = NavySurfaceHigh,
    surfaceContainerHighest = NavySurfaceHighest,
    outline = NavyBorder,
    outlineVariant = Color(0xFF1F284D),
    error = ErrorRose,
    onError = Color(0xFF2B0611),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFD5DC)
)

private val NiyalaLightColorScheme = lightColorScheme(
    primary = LightVioletPrimary,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = LightVioletContainer,
    onPrimaryContainer = Color(0xFF340C7B),
    secondary = LightEmberAccent,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = LightEmberContainer,
    onSecondaryContainer = Color(0xFF7C2D12),
    tertiary = LightIndigoSecondary,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = LightIndigoContainer,
    onTertiaryContainer = Color(0xFF1E1B4B),
    background = LightCanvas,
    onBackground = InkDark,
    surface = LightSurface,
    onSurface = InkDark,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = InkMutedLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = LightCanvas,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHighest,
    outline = LightBorder,
    outlineVariant = Color(0xFFE5E7F3),
    error = LightError,
    onError = Color(0xFFFFFFFF),
    errorContainer = LightErrorContainer,
    onErrorContainer = Color(0xFF5D0A1D)
)

private val NiyalaObsidianGoldColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = Color(0xFF1F1604),
    primaryContainer = GoldContainer,
    onPrimaryContainer = GoldSoft,
    secondary = WarmChampagne,
    onSecondary = Color(0xFF230E03),
    secondaryContainer = ChampagneContainer,
    onSecondaryContainer = EmberSoft,
    tertiary = VioletPrimary,
    onTertiary = Color.White,
    tertiaryContainer = VioletContainerDark,
    onTertiaryContainer = VioletSoft,
    background = ObsidianCanvas,
    onBackground = Color(0xFFFBF7EE),
    surface = ObsidianSurface,
    onSurface = Color(0xFFFBF7EE),
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = Color(0xFFCBBFA8),
    surfaceContainerLowest = ObsidianAbyss,
    surfaceContainerLow = ObsidianCanvas,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF332B20),
    error = ErrorRose,
    onError = Color(0xFF2B0611),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFD5DC)
)

private val NiyalaAuroraEmberColorScheme = darkColorScheme(
    primary = AuroraMagenta,
    onPrimary = Color(0xFF210427),
    primaryContainer = AuroraContainer,
    onPrimaryContainer = AuroraSoft,
    secondary = AuroraCoral,
    onSecondary = Color(0xFF260904),
    secondaryContainer = AuroraCoralContainer,
    onSecondaryContainer = Color(0xFFFFC9BC),
    tertiary = VioletPrimary,
    onTertiary = Color.White,
    tertiaryContainer = VioletContainerDark,
    onTertiaryContainer = VioletSoft,
    background = AuroraCanvas,
    onBackground = Color(0xFFFAF2FF),
    surface = AuroraSurface,
    onSurface = Color(0xFFFAF2FF),
    surfaceVariant = AuroraSurfaceHigh,
    onSurfaceVariant = Color(0xFFCBB5DE),
    surfaceContainerLowest = AuroraAbyss,
    surfaceContainerLow = AuroraCanvas,
    surfaceContainer = AuroraSurface,
    surfaceContainerHigh = AuroraSurfaceHigh,
    surfaceContainerHighest = AuroraSurfaceHighest,
    outline = AuroraBorder,
    outlineVariant = Color(0xFF381F54),
    error = ErrorRose,
    onError = Color(0xFF2B0611),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFD5DC)
)

val NiyalaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NiyalaSparkTheme(
    darkTheme: Boolean = true,
    themeMode: String = if (darkTheme) "DARK" else "LIGHT",
    content: @Composable () -> Unit
) {
    val isLight = themeMode == "LIGHT"
    val colorScheme = when (themeMode) {
        "LIGHT" -> NiyalaLightColorScheme
        "OBSIDIAN_GOLD" -> NiyalaObsidianGoldColorScheme
        "AURORA_EMBER" -> NiyalaAuroraEmberColorScheme
        else -> NiyalaDarkColorScheme
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(isLight) {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = isLight
                    isAppearanceLightNavigationBars = isLight
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NiyalaTypography,
        shapes = NiyalaShapes,
        content = content
    )
}
