package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.model.AppFontSize

private val AbmsFixedColorScheme = darkColorScheme(
    primary = AbmsGold,
    onPrimary = AbmsBlackText,
    primaryContainer = AbmsNavySurface,
    onPrimaryContainer = AbmsGold,
    secondary = AbmsGold,
    onSecondary = AbmsBlackText,
    background = AbmsNavy,
    onBackground = Color(0xFFF8FAFC),
    surface = AbmsNavySurface,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = AbmsNavySurface,
    onSurfaceVariant = Color(0xFFCBD5E1),
    surfaceContainerHigh = AbmsNavySurface,
    surfaceContainer = AbmsNavySurface,
    outline = AbmsDarkBorder,
    error = AbmsAlertRed,
    onError = Color.White
)

@Composable
fun AbmsTheme(
    darkTheme: Boolean = true,
    fontSize: AppFontSize = AppFontSize.MEDIUM,
    content: @Composable () -> Unit
) {
    val colorScheme = AbmsFixedColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = abmsTypography(fontSize),
        content = content
    )
}
