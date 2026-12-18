/*
 * SplashTimingTest.kt
 * ------------------------------------------------------------
 * Ne yapar: Açılış logosunun yalnız ilk açılışta ve hareketi bitene kadar beklettiğini dener (SplashTiming.kt).
 * Bu dosyayı kullanan: uygulama kullanmıyor; ./gradlew test çalıştırır.
 */
package com.eren.smartexpense.ui.splash

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashTimingTest {

    @Test
    fun waitsUntilAnimationEnds_thenOpens() {
        assertTrue(isLogoStillPlaying(processStartMs = 10_000, nowMs = 10_700))
        assertTrue(isLogoStillPlaying(processStartMs = 10_000, nowMs = 10_000 + SPLASH_ANIMATION_MS - 1))
        assertFalse(isLogoStillPlaying(processStartMs = 10_000, nowMs = 10_000 + SPLASH_ANIMATION_MS))
    }

    @Test
    fun returningToRunningApp_doesNotWait() {
        assertFalse(isLogoStillPlaying(processStartMs = 10_000, nowMs = 600_000))
    }
}
