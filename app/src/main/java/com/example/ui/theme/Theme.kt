package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.model.AppFontSize

private val AbmsDarkColorScheme = darkColorScheme(
    primary = AbmsGold,
    onPrimary = AbmsNavyDeep,
    primaryContainer = AbmsNavyElevated,
    onPrimaryContainer = AbmsGoldSoft,
    secondary = AbmsGoldMuted,
    onSecondary = AbmsNavyDeep,
    background = AbmsNavy,
    onBackground = Color(0xFFF1F5F9),
    surface = AbmsNavySurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = AbmsNavyElevated,
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = AbmsDarkBorder,
    error = AbmsAlertRed,
    onError = Color.White
)

private val AbmsLightColorScheme = lightColorScheme(
    primary = AbmsNavy,
    onPrimary = AbmsGold,
    primaryContainer = AbmsGoldSoft,
    onPrimaryContainer = AbmsNavyDeep,
    secondary = AbmsGoldMuted,
    onSecondary = Color.White,
    background = AbmsLightBg,
    onBackground = AbmsNavy,
    surface = AbmsLightSurface,
    onSurface = AbmsNavy,
    surfaceVariant = AbmsLightSurfaceAlt,
    onSurfaceVariant = Color(0xFF334155),
    outline = AbmsLightBorder,
    error = AbmsAlertRed,
    onError = Color.White
)

@Composable
fun AbmsTheme(
    darkTheme: Boolean = true,
    fontSize: AppFontSize = AppFontSize.MEDIUM,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AbmsDarkColorScheme else AbmsLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = abmsTypography(fontSize),
        content = content
    )
}
