package com.avinash.meadowfork.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.avinash.meadowfork.ecology.DietKind

object Tone {
    val Ink = Color(0xFF12241B)
    val Moss = Color(0xFF1E3A2B)
    val Leaf = Color(0xFF2F7D4F)
    val Fern = Color(0xFF58B07A)
    val Sand = Color(0xFFF8F3E3)
    val Dune = Color(0xFFEDE3C8)
    val Sun = Color(0xFFF2A541)
    val Clay = Color(0xFFC8553D)
    val Error = Color(0xFF9F2D20)
    val Sky = Color(0xFF5FAFD8)
    val Glass = Color(0xD912241B)
    val GlassSoft = Color(0x9912241B)
    val Line = Color(0x33FFFFFF)
    val Muted = Color(0xFF5C695F)

    val species = mapOf(
        "lion" to Color(0xFFD99A2B),
        "elephant" to Color(0xFF7D8590),
        "zebra" to Color(0xFF2B2B2B),
        "gazelle" to Color(0xFFC97B4A),
        "wolf" to Color(0xFF5B6B7A),
        "deer" to Color(0xFF9A6A42),
        "rabbit" to Color(0xFFB79C84),
        "fox" to Color(0xFFD8672A),
        "sheep" to Color(0xFFBFC7C2),
    )

    fun of(speciesId: String): Color = species[speciesId] ?: Leaf

    fun of(diet: DietKind): Color = when (diet) {
        DietKind.Herbivore -> Leaf
        DietKind.Carnivore -> Clay
        DietKind.Omnivore -> Sun
    }
}

internal fun readableTagForeground(background: Color): Color {
    val luminance = background.luminance()
    return listOf(Tone.Ink, Color.White, Color.Black).first { foreground ->
        val foregroundLuminance = foreground.luminance()
        (maxOf(luminance, foregroundLuminance) + 0.05f) /
            (minOf(luminance, foregroundLuminance) + 0.05f) >= 4.5f
    }
}

private val MeadowColors = lightColorScheme().copy(
    primary = Tone.Leaf,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EFC9),
    onPrimaryContainer = Tone.Ink,
    secondary = Tone.Sun,
    onSecondary = Tone.Ink,
    secondaryContainer = Color(0xFFF7E3C1),
    onSecondaryContainer = Color(0xFF3D2A07),
    tertiary = Tone.Clay,
    error = Tone.Error,
    background = Tone.Sand,
    onBackground = Tone.Ink,
    surface = Tone.Sand,
    onSurface = Tone.Ink,
    surfaceVariant = Tone.Dune,
    onSurfaceVariant = Tone.Muted,
    surfaceContainerLow = Color(0xFFF4EEDB),
    surfaceContainer = Color(0xFFF1EAD4),
    surfaceContainerHigh = Tone.Dune,
    outline = Color(0xFFB9B39C),
    outlineVariant = Color(0xFFD9D2BA),
)

private val base = Typography()

private val MeadowType = base.copy(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp, lineHeight = 40.sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.Bold),
    labelSmall = base.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp),
)

@Composable
fun MeadowTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = MeadowColors, typography = MeadowType, content = content)
}
