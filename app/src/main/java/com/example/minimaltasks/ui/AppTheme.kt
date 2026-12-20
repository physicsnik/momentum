package com.example.minimaltasks.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.minimaltasks.model.AppSettings
import com.example.minimaltasks.model.ThemeMode

@Composable
fun AppTheme(
    settings: AppSettings,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.OLED -> true
    }

    val primaryColor = Color(settings.accentColor.primaryHex)

    val colorScheme = if (isDark) {
        if (settings.themeMode == ThemeMode.OLED) {
            darkColorScheme(
                primary = primaryColor,
                background = Color.Black,
                surface = Color.Black,
                surfaceContainerLow = Color(0xFF121212),
                surfaceContainer = Color(0xFF1C1C1C),
                surfaceVariant = Color(0xFF262626),
                onBackground = Color.White,
                onSurface = Color.White
            )
        } else {
            darkColorScheme(
                primary = primaryColor
            )
        }
    } else {
        lightColorScheme(
            primary = primaryColor
        )
    }

    val adaptiveTypography = getAdaptiveTypography()

    MaterialTheme(
        colorScheme = colorScheme,
        typography = adaptiveTypography,
        content = content
    )
}
