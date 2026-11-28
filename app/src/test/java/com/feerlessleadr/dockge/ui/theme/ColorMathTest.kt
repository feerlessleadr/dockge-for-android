package com.feerlessleadr.dockge.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The dark theme rules (DESIGN-STANDARDS.md section 1), checked over many hues in both modes. */
class ColorMathTest {
    private val hues = (0 until 360 step 5).map { it.toFloat() }

    private fun seed(h: Float) = ColorMath.hsl(h, 0.8f, 0.5f)

    @Test fun textOnEveryColourReadsAtContrast45() {
        for (dark in listOf(true, false)) for (h in hues) {
            val c = ColorMath.seedColors(seed(h), dark)
            val pairs = listOf(
                "primary" to (c.onPrimary to c.primary),
                "primaryContainer" to (c.onPrimaryContainer to c.primaryContainer),
                "secondary" to (c.onSecondary to c.secondary),
                "secondaryContainer" to (c.onSecondaryContainer to c.secondaryContainer),
                "tertiary" to (c.onTertiary to c.tertiary),
                "surfaceVariant" to (c.onSurfaceVariant to c.surfaceVariant),
            )
            for ((name, p) in pairs) {
                val ratio = ColorMath.contrast(p.first, p.second)
                assertTrue("hue $h dark=$dark $name contrast $ratio", ratio >= 4.5)
            }
        }
    }

    @Test fun bodyTextOnTheSurfaceReadsAtContrast7() {
        for (dark in listOf(true, false)) for (h in hues) {
            val c = ColorMath.seedColors(seed(h), dark)
            assertTrue("hue $h dark=$dark", ColorMath.contrast(c.onSurface, c.surface) >= 7.0)
            assertTrue("hue $h dark=$dark", ColorMath.contrast(c.onBackground, c.background) >= 7.0)
        }
    }

    @Test fun theAccentStandsOutFromTheSurfaceAtContrast3() {
        for (dark in listOf(true, false)) for (h in hues) {
            val c = ColorMath.seedColors(seed(h), dark)
            assertTrue("hue $h dark=$dark primary", ColorMath.contrast(c.primary, c.surface) >= 3.0)
        }
    }

    @Test fun darkSurfacesCarryOnlyAFaintHintOfColour() {
        for (h in hues) {
            val c = ColorMath.seedColors(seed(h), true)
            for (surface in listOf(c.surface, c.surfaceContainer, c.surfaceContainerHigh)) {
                val hsl = ColorMath.toHsl(surface)
                assertTrue("hue $h saturation ${hsl[1]}", hsl[1] <= 0.17f)
                assertTrue("hue $h lightness ${hsl[2]}", hsl[2] <= 0.19f)
            }
            assertEquals("hue $h surface lightness", 0.09f, ColorMath.toHsl(c.surface)[2], 0.01f)
        }
    }

    @Test fun darkAccentsAreSaturatedMidTonesNotPastels() {
        for (h in hues) {
            val hsl = ColorMath.toHsl(ColorMath.seedColors(seed(h), true).primaryContainer)
            assertTrue("hue $h container saturation ${hsl[1]}", hsl[1] >= 0.5f)
        }
        // A blue seed, as the app's brand colour: the accent stays at a mid tone (the recipe starts at 60 percent).
        val brand = ColorMath.toHsl(ColorMath.seedColors(0xFF1D63ED.toInt(), true).primary)
        assertTrue("brand primary lightness ${brand[2]}", brand[2] in 0.55f..0.75f)
        assertTrue("brand primary saturation ${brand[1]}", brand[1] >= 0.75f)
    }
}
