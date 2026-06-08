package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AppColorScheme =
  darkColorScheme(
    primary = DeepForestGreen,
    onPrimary = WarmCream,
    secondary = MutedPine,
    onSecondary = WarmCream,
    tertiary = GlowingAmber,
    onTertiary = DeepForestGreen,
    background = DarkWood,
    onBackground = WarmCream,
    surface = MutedPine,
    onSurface = WarmCream,
    onSurfaceVariant = MossyGrey
  )

@Composable
fun MyApplicationTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(colorScheme = AppColorScheme, typography = Typography, content = content)
}
