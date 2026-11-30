package com.avinash.meadowfork.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertTrue

class AccessibilityContrastTest {
    @Test
    fun saveErrorsMeetNormalTextContrastOnLightPanels() {
        for (surface in lightSurfaces) {
            assertTrue(contrast(Tone.Error, surface) >= 4.5f, "Save error text contrast on $surface")
        }
    }

    @Test
    fun homeCopyKeepsNormalTextContrastEvenOverTheBrightestBackdrop() {
        val brightestFill = homeCopyBacking.compositeOver(Color.White)
        assertTrue(contrast(Color.White, brightestFill) >= 4.5f, "Home copy loses contrast at its lightest backing")
    }

    @Test
    fun smallSecondaryTextMeetsNormalTextContrastOnEveryLightSurface() {
        for (surface in lightSurfaces) {
            assertTrue(contrast(Tone.Muted, surface) >= 4.5f, "Secondary text contrast on $surface")
        }
    }

    @Test
    fun filledAndTintedTagsStayReadableAcrossTheAppPalette() {
        val colours = Tone.species.values + listOf(Tone.Ink, Tone.Leaf, Tone.Muted, Tone.Sun, Tone.Sky, Tone.Clay)
        for (colour in colours) {
            for (filled in listOf(false, true)) {
                for (surface in lightSurfaces) {
                    val fill = (if (filled) colour else colour.copy(alpha = 0.14f)).compositeOver(surface)
                    val foreground = readableTagForeground(fill)
                    assertTrue(contrast(foreground, fill) >= 4.5f, "Tag $colour, filled=$filled on $surface")
                }
            }
        }
    }

    private fun contrast(a: Color, b: Color): Float =
        (maxOf(a.luminance(), b.luminance()) + 0.05f) / (minOf(a.luminance(), b.luminance()) + 0.05f)

    private val lightSurfaces = listOf(
        Tone.Sand, Tone.Dune, Color(0xFFF4EEDB), Color(0xFFF1EAD4),
    )
}
