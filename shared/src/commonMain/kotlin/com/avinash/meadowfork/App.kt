package com.avinash.meadowfork

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.avinash.meadowfork.ui.LessonScreen

private val MeadowColors = lightColorScheme().copy(
    primary = Color(0xFF2E7D4F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EFC9),
    onPrimaryContainer = Color(0xFF103A1F),
    secondary = Color(0xFFB7791F),
    secondaryContainer = Color(0xFFF7E3C1),
    onSecondaryContainer = Color(0xFF3D2A07),
    surface = Color(0xFFFCFBF6),
    surfaceContainerLow = Color(0xFFF4F2EA),
    onSurfaceVariant = Color(0xFF55605A),
)

@Composable
fun App() {
    MaterialTheme(colorScheme = MeadowColors) {
        LessonScreen()
    }
}
