/*
 * ConvertersTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   data/local/Converters.kt içindeki tarih çeviricilerini kontrol eder:
 *   tarih -> yazı, yazı -> tarih ve "gidip geri gelince aynı tarih mi?"
 *
 * Ne işe yarar:
 *   Çevirici bozulursa veritabanındaki bütün tarihler yanlış okunur.
 *   Bunu uygulamayı açmadan, birkaç saniyede yakalamak için.
 *
 * Kullandığı dosyalar:
 *   - main/.../data/local/Converters.kt -> test edilen sınıf (aynı pakette, import gerekmiyor)
 *   - JUnit kütüphanesi
 */
package com.eren.smartexpense.data.local

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ConvertersTest {

    // Room'un yapacağı gibi bir Converters nesnesi oluşturuyoruz.
    private val converters = Converters()

    @Test
    fun `tarih yıl-ay-gün yazısına çevrilir`() {
        assertEquals("2026-12-02", converters.fromDate(LocalDate.of(2026, 12, 2)))
    }

    @Test
    fun `yazı tekrar tarihe çevrilir`() {
        assertEquals(LocalDate.of(2026, 12, 2), converters.toDate("2026-12-02"))
    }

    @Test
    fun `gidip geri gelen tarih değişmez`() {
        // Veritabanına yazıp geri okumanın aynısı: önce yazıya, sonra tekrar tarihe.
        val original = LocalDate.of(2024, 2, 29) // artık yıl, zor bir tarih
        assertEquals(original, converters.toDate(converters.fromDate(original)))
    }
}
