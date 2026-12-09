/*
 * PendingReceiptTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   MainActivity.kt'deki needsPendingCopy fonksiyonunu dener: "Sonra oku" denince fotoğrafın kopyalanması
 *   SADECE kameranın her seferinde üzerine yazdığı receipt.jpg için gerekir. Adres zaten bekleyen kopyayı
 *   (pending_receipt.jpg) ya da galeriyi gösteriyorsa kopyalanmaz.
 *
 * Ne işe yarar:
 *   Bekleyen fiş tekrar okunup yine internet yüzünden başarısız olursa ve tekrar "Sonra oku" denirse,
 *   kopya yapılsaydı bekleyen fişin yerine kameranın EN SON çektiği (başka) fotoğraf geçerdi. Bu test bunu önler.
 *
 * Kullandığı dosyalar:
 *   - main/.../MainActivity.kt -> needsPendingCopy (aynı pakette, import gerekmiyor)
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor. Sadece ./gradlew test çalıştırıyor.
 */
package com.eren.smartexpense

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingReceiptTest {

    private val ours = "com.eren.smartexpense.fileprovider"

    @Test
    fun `camera photo receipt jpg is copied`() {
        assertTrue(needsPendingCopy(ours, "receipt.jpg", ours))
    }

    @Test
    fun `already pending copy is kept as is`() {
        assertFalse(needsPendingCopy(ours, "pending_receipt.jpg", ours))
    }

    @Test
    fun `gallery uri is not copied`() {
        assertFalse(needsPendingCopy("media", "1000012345", ours))
    }
}
