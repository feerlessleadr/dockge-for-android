package com.feerlessleadr.dockge.ui.theme

/** The colours a theme needs, as opaque ARGB integers. */
data class SeedColors(
    val primary: Int, val onPrimary: Int, val primaryContainer: Int, val onPrimaryContainer: Int,
    val secondary: Int, val onSecondary: Int, val secondaryContainer: Int, val onSecondaryContainer: Int,
    val tertiary: Int, val onTertiary: Int,
    val background: Int, val onBackground: Int,
    val surface: Int, val onSurface: Int,
    val surfaceVariant: Int, val onSurfaceVariant: Int,
    val surfaceContainer: Int, val surfaceContainerHigh: Int,
    val outline: Int,
)

/**
 * Builds a readable colour set from one seed colour, following the owner's dark theme rules (C:\dev\_docs\DESIGN-STANDARDS.md,
 * section 1, first decided in Downbeat). In short: dark uses the same recipe as light, with saturated mid-tone accents; the
 * surfaces carry only a faint hint of the colour; text and accents are chosen by contrast, never by a fixed formula
 * (text on a colour at least 4.5, body text on the surface at least 7, an accent against the surface at least 3).
 * Pure arithmetic on hue, saturation and lightness, so it can be unit tested.
 */
object ColorMath {
    fun seedColors(seedArgb: Int, dark: Boolean): SeedColors {
        val hsl = toHsl(seedArgb)
        val h = hsl[0]
        val rawS = hsl[1]
        val s = if (rawS < 0.12f) rawS else rawS.coerceIn(0.35f, 0.85f)
        val tint = minOf(s, 0.3f)
        // Dark, like light, uses mid-tone, fully saturated accents. Pale accents (78 percent lightness and up) turn every
        // saturated colour into a pastel.
        val sd = if (rawS < 0.12f) rawS else rawS.coerceIn(0.75f, 1.0f)
        // Dark surfaces carry only a faint hint of the colour (saturation up to 0.16 at about 9 percent lightness), so the
        // colour comes from the accents.
        val tintD = if (rawS < 0.12f) rawS * 0.5f else (sd * 0.16f).coerceAtMost(0.16f)
        val h2 = (h + 60f) % 360f
        val surface = if (dark) hsl(h, tintD, 0.09f) else hsl(h, tint * 0.4f, 0.98f)
        val primary = if (dark) accent(h, sd, 0.60f, surface, true) else accent(h, s, 0.40f, surface, false)
        val primaryContainer = if (dark) hsl(h, sd * 0.85f, 0.34f) else hsl(h, s, 0.90f)
        val secondary = if (dark) accent(h, sd * 0.55f, 0.68f, surface, true) else accent(h, s * 0.45f, 0.40f, surface, false)
        val secondaryContainer = if (dark) hsl(h, sd * 0.6f, 0.30f) else hsl(h, s * 0.5f, 0.90f)
        val tertiary = if (dark) accent(h2, sd * 0.85f, 0.66f, surface, true) else accent(h2, s * 0.7f, 0.40f, surface, false)
        val surfaceVariant = if (dark) hsl(h, sd * 0.15f, 0.22f) else hsl(h, s * 0.25f, 0.90f)
        val lightText = hsl(h, 0.1f, 0.94f)
        val darkText = hsl(h, 0.15f, 0.10f)
        val preferred = if (dark) darkText else lightText
        return SeedColors(
            primary = primary, onPrimary = pickOn(primary, preferred),
            primaryContainer = primaryContainer, onPrimaryContainer = pickOn(primaryContainer, if (dark) lightText else darkText),
            secondary = secondary, onSecondary = pickOn(secondary, preferred),
            secondaryContainer = secondaryContainer, onSecondaryContainer = pickOn(secondaryContainer, if (dark) lightText else darkText),
            tertiary = tertiary, onTertiary = pickOn(tertiary, preferred),
            background = surface, onBackground = pickOn(surface, if (dark) lightText else darkText, 7.0),
            surface = surface, onSurface = pickOn(surface, if (dark) lightText else darkText, 7.0),
            surfaceVariant = surfaceVariant, onSurfaceVariant = pickOn(surfaceVariant, if (dark) hsl(h, 0.1f, 0.78f) else hsl(h, 0.1f, 0.30f)),
            surfaceContainer = if (dark) hsl(h, tintD, 0.13f) else hsl(h, tint * 0.4f, 0.94f),
            surfaceContainerHigh = if (dark) hsl(h, tintD, 0.17f) else hsl(h, tint * 0.4f, 0.92f),
            outline = hsl(h, if (dark) 0.15f else 0.08f, if (dark) 0.55f else 0.45f),
        )
    }

    /** An accent of the given hue that stands out from [bg] (contrast of at least 3), lighter in dark and darker in light until it does. */
    private fun accent(h: Float, s: Float, startL: Float, bg: Int, dark: Boolean): Int {
        var l = startL
        var color = hsl(h, s, l)
        while (contrast(color, bg) < 3.0 && l in 0.05f..0.95f) {
            l += if (dark) 0.02f else -0.02f
            color = hsl(h, s, l)
        }
        return color
    }

    /** [preferred] if it reads on [bg] with at least [min] contrast, else whichever of white or black reads better. */
    private fun pickOn(bg: Int, preferred: Int, min: Double = 4.5): Int {
        if (contrast(preferred, bg) >= min) return preferred
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        return if (contrast(white, bg) >= contrast(black, bg)) white else black
    }

    /** WCAG contrast ratio between two opaque colours (1 to 21). */
    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun luminance(argb: Int): Double {
        fun channel(v: Int): Double {
            val c = v / 255.0
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel((argb shr 16) and 0xFF) + 0.7152 * channel((argb shr 8) and 0xFF) + 0.0722 * channel(argb and 0xFF)
    }

    /** [hue in degrees, saturation 0..1, lightness 0..1]. */
    fun toHsl(argb: Int): FloatArray {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val l = (max + min) / 2f
        val d = max - min
        if (d == 0f) return floatArrayOf(0f, 0f, l)
        val s = d / (1f - kotlin.math.abs(2f * l - 1f))
        val h = when (max) {
            r -> ((g - b) / d) % 6f
            g -> (b - r) / d + 2f
            else -> (r - g) / d + 4f
        } * 60f
        return floatArrayOf(if (h < 0f) h + 360f else h, s.coerceIn(0f, 1f), l)
    }

    fun hsl(h: Float, s: Float, l: Float): Int {
        val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
        val hp = (((h % 360f) + 360f) % 360f) / 60f
        val x = c * (1f - kotlin.math.abs(hp % 2f - 1f))
        val (r1, g1, b1) = when {
            hp < 1f -> Triple(c, x, 0f)
            hp < 2f -> Triple(x, c, 0f)
            hp < 3f -> Triple(0f, c, x)
            hp < 4f -> Triple(0f, x, c)
            hp < 5f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val m = l - c / 2f
        fun ch(v: Float) = ((v + m) * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(r1) shl 16) or (ch(g1) shl 8) or ch(b1)
    }
}
