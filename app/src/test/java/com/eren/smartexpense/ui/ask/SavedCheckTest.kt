/*
 * SavedCheckTest.kt
 * ------------------------------------------------------------
 * Ne yapar: "Kaydedildi" animasyonunun zaman hesabını dener (ui/ask/SavedCheck.kt): phase ve savedPulse.
 */
package com.eren.smartexpense.ui.ask

import org.junit.Assert.assertEquals
import org.junit.Test

class SavedCheckTest {

    @Test
    fun `parça kendi zamanından önce 0, ortasında yarım, sonra 1`() {
        fun at(millis: Int) = phase(millis / SAVED_ANIMATION_MILLIS.toFloat(), 200, 400)
        assertEquals(0f, at(100), 0.001f)
        assertEquals(0.5f, at(300), 0.001f)
        assertEquals(1f, at(1400), 0.001f)
    }

    // Eski kartlar progress = 1 ile çizilir: tutar yeşil ya da büyümüş kalmamalı.
    @Test
    fun `bitince tutar eski halindedir`() {
        assertEquals(0f, savedPulse(0f), 0.001f)
        assertEquals(1f, savedPulse(1040f / SAVED_ANIMATION_MILLIS), 0.001f)
        assertEquals(0f, savedPulse(1f), 0.001f)
    }
}
