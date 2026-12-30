package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.preferences.ThemeMode

private val QaamuusDarkScheme = darkColorScheme(
    primary = AmberGold,
    onPrimary = Color(0xFF1F1400),
    primaryContainer = AmberGoldDark,
    onPrimaryContainer = AmberGoldOnContainer,
    secondary = TealAccent,
    onSecondary = Color(0xFF00201E),
    secondaryContainer = TealContainer,
    onSecondaryContainer = TealOnContainer,
    tertiary = IvoryText,
    background = ObsidianBg,
    onBackground = IvoryText,
    surface = ObsidianSurface,
    onSurface = IvoryText,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurfaceLow,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    outline = SubtleOutline,
    outlineVariant = SubtleOutline,
    error = ErrorCoral,
    errorContainer = ErrorCoralContainer,
    onErrorContainer = Color(0xFFFFDADA)
)

private val QaamuusLightScheme = lightColorScheme(
    primary = DeepAmber,
    onPrimary = Color.White,
    primaryContainer = DeepAmberContainer,
    onPrimaryContainer = DeepAmberOnContainer,
    secondary = DeepTeal,
    onSecondary = Color.White,
    secondaryContainer = DeepTealContainer,
    onSecondaryContainer = DeepTealOnContainer,
    background = ParchmentBg,
    onBackground = InkText,
    surface = ParchmentSurface,
    onSurface = InkText,
    surfaceVariant = ParchmentSurfaceVariant,
    onSurfaceVariant = InkMuted,
    surfaceContainerLow = ParchmentSurface,
    surfaceContainer = ParchmentSurfaceVariant,
    surfaceContainerHigh = ParchmentSurfaceHigh,
    outline = ParchmentOutline,
    outlineVariant = ParchmentOutline
)

private val QaamuusShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun QaamuusTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    MaterialTheme(
        colorScheme = if (useDark) QaamuusDarkScheme else QaamuusLightScheme,
        typography = QaamuusTypography,
        shapes = QaamuusShapes,
        content = content
    )
}
