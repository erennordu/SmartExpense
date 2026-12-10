/*
 * LegalLinksTest.kt
 * ------------------------------------------------------------
 * Ne yapar: LegalLinks.kt'deki adres üreticilerini test eder (telefon gerekmez, bilgisayarda çalışır).
 * Kullandığı dosya: main/.../ui/about/LegalLinks.kt
 */
package com.eren.smartexpense.ui.about

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LegalLinksTest {

    @Test
    fun privacyUrl_turkishTag_endsWithTr() {
        assertTrue(privacyUrl("tr-TR").endsWith("privacy-tr.html"))
        assertTrue(privacyUrl("tr").endsWith("privacy-tr.html"))
    }

    @Test
    fun privacyUrl_englishTag_endsWithEn() {
        assertTrue(privacyUrl("en").endsWith("privacy-en.html"))
    }

    @Test
    fun termsUrl_otherLanguage_fallsBackToEnglish() {
        assertTrue(termsUrl("de").endsWith("terms-en.html"))
        assertTrue(termsUrl("").endsWith("terms-en.html"))
        assertTrue(termsUrl("tr-TR").endsWith("terms-tr.html"))
    }

    @Test
    fun allUrls_startWithBase() {
        listOf(privacyUrl("tr"), privacyUrl("en"), termsUrl("tr"), termsUrl("en"))
            .forEach { assertTrue(it.startsWith(LEGAL_BASE_URL)) }
    }

    @Test
    fun playStoreUris_containPackageName() {
        assertEquals("market://details?id=com.eren.smartexpense", playStoreUri("com.eren.smartexpense"))
        assertEquals(
            "https://play.google.com/store/apps/details?id=com.eren.smartexpense",
            playStoreWebUrl("com.eren.smartexpense"),
        )
    }
}
