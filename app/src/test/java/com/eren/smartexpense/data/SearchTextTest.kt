/*
 * SearchTextTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   data/SearchText.kt'deki normalizeForSearch fonksiyonunu dener: Türkçe büyük/küçük harf ve ı/i farkı
 *   yok sayılmalı ("MIGROS", "MİGROS", "Migros", "mıgros" hepsi "migros" olmalı).
 *
 * Ne işe yarar:
 *   Bu fonksiyonu hem Harcamalar araması (ExpensesLogic) hem asistanın mağaza süzmesi (SpendingAnswer)
 *   kullanıyor. Bozulursa iki yer birden yanlış çalışır; bu test onu tek yerden yakalar.
 *
 * Kullandığı dosyalar:
 *   - main/.../data/SearchText.kt -> normalizeForSearch (aynı pakette, import gerekmiyor)
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor. Sadece ./gradlew test çalıştırıyor.
 */
package com.eren.smartexpense.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTextTest {

    @Test
    fun `dotless and dotted capital I both become i`() {
        assertEquals("migros", normalizeForSearch("MIGROS"))
        assertEquals("migros", normalizeForSearch("MİGROS"))
    }

    @Test
    fun `dotless small i becomes i`() {
        assertEquals("migros", normalizeForSearch("mıgros"))
    }

    @Test
    fun `other Turkish letters are only lowercased`() {
        assertEquals("şok çiçek", normalizeForSearch("ŞOK ÇİÇEK"))
    }
}
