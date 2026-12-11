package com.bootscreen.quotameter.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF315C54),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF52645F),
    background = Color(0xFFF8F9F7),
    surface = Color(0xFFF8F9F7),
    surfaceVariant = Color(0xFFE6EBE7)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9BC9BA),
    onPrimary = Color(0xFF17372F),
    secondary = Color(0xFFB7CCC4),
    background = Color(0xFF111715),
    surface = Color(0xFF111715),
    surfaceVariant = Color(0xFF29332F)
)

@Composable
fun QuotaMeterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
