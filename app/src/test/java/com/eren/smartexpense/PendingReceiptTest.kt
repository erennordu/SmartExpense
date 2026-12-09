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
 *   Ayrıca shouldClearPendingReceipt'i dener: bekleyen fiş ayardan SADECE o fişten okunan harcama
 *   kaydedilince silinir; vazgeç, geri, hata ya da "Elle gir" ile boş forma geçilirse kalır.
 *
 * Kullandığı dosyalar:
 *   - main/.../MainActivity.kt -> needsPendingCopy, shouldClearPendingReceipt (aynı pakette, import gerekmiyor)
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

    private val pending = "content://com.eren.smartexpense.fileprovider/receipts/pending_receipt.jpg"

    @Test
    fun `saving the expense read from the pending receipt clears it`() {
        assertTrue(shouldClearPendingReceipt(pending, pending, scanSucceeded = true))
    }

    @Test
    fun `nothing pending is being read so nothing is cleared`() {
        assertFalse(shouldClearPendingReceipt(null, pending, scanSucceeded = true))
    }

    @Test
    fun `saving a different receipt keeps the pending one`() {
        assertFalse(shouldClearPendingReceipt(pending, "content://media/1000012345", scanSucceeded = true))
    }

    @Test
    fun `saving a manual expense after a failed read keeps the pending one`() {
        // Okuma hata verdi, kullanıcı "Elle gir" dedi (tarama sıfırlandı): fiş hâlâ okunmadı.
        assertFalse(shouldClearPendingReceipt(pending, pending, scanSucceeded = false))
    }
}
