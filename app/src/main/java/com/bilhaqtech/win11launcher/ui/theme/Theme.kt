package com.bilhaqtech.win11launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Windows 11 dark look: fixed accent instead of Material You colours, so dialogs and menus match the desktop. */
private val Win11Colors = darkColorScheme(
    primary = Color(0xFF4CC2FF),
    onPrimary = Color(0xFF0B1220),
    secondary = Color(0xFF9AA8C0),
    background = Color(0xFF1C2233),
    surface = Color(0xFF263048),
    onSurface = Color.White,
    surfaceContainer = Color(0xFF263048),
)

@Composable
fun Win11Theme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Win11Colors, content = content)
}
