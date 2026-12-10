/*
 * AccentColorTest.kt
 * Ne yapar: Vurgu rengi kaydının okunmasını (accentFromStored) ve her vurgu renginin açık/koyu temada
 *   okunur olduğunu (düğme yazısı ile düğme zemini arasında en az 4.5:1 kontrast) kontrol eder.
 * Kontrast: WCAG'ın "göreli parlaklık" formülüyle hesaplanır; 4.5 normal yazı için en düşük okunurluk sınırı.
 */
package com.eren.smartexpense.data.settings

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class AccentColorTest {

    @Test fun stored_null_isBlue() = assertEquals(AccentColor.BLUE, accentFromStored(null))
    @Test fun stored_unknown_isBlue() = assertEquals(AccentColor.BLUE, accentFromStored("nonsense"))
    @Test fun stored_green_isGreen() = assertEquals(AccentColor.GREEN, accentFromStored("GREEN"))

    @Test fun blue_isTodaysColor() {
        assertEquals(Color(0xFF2457D6), accentPalette(AccentColor.BLUE, dark = false).primary)
        assertEquals(Color(0xFF9DB5FF), accentPalette(AccentColor.BLUE, dark = true).primary)
    }

    @Test fun accentPalette_onPrimaryContrastAtLeast4_5() {
        for (accent in AccentColor.entries) for (dark in listOf(false, true)) {
            val p = accentPalette(accent, dark)
            val ratio = contrast(p.primary, p.onPrimary)
            assertTrue("$accent dark=$dark ratio=$ratio", ratio >= 4.5)
            val c = contrast(p.primaryContainer, p.onPrimaryContainer)
            assertTrue("$accent dark=$dark container ratio=$c", c >= 4.5)
        }
    }

    private fun channel(v: Float): Double = if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    private fun luminance(c: Color) = 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a); val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }
}
