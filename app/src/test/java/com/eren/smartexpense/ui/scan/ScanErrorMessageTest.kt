/*
 * ScanErrorMessageTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   scanErrorMessage fonksiyonunun her hata türü için doğru Türkçe mesajı (string kaynak
 *   numarasını) seçtiğini kontrol eder. scanErrorKind'in her hatayı doğru türe (ScanErrorKind) çevirdiğini de dener.
 *
 * Ne işe yarar:
 *   Kullanıcı "anahtar yok" hatasında "internet yok" yazısını görmesin diye eşleştirmeyi korur.
 *   Bilinmeyen bir hata gelirse de genel "fiş okunamadı" mesajına düştüğünü doğrular.
 *
 * Kullandığı dosyalar:
 *   - ui/scan/ReceiptScanViewModel.kt -> test edilen scanErrorMessage ve scanErrorKind fonksiyonları
 *   - ui/scan/ReceiptScanState.kt     -> ScanErrorKind
 *   - data/receipt/ReceiptScanner.kt  -> ReceiptScanException hata türleri
 *   - res/values/strings.xml          -> mesaj metinleri (R.string.*)
 *
 * Bu dosyayı kullanan(lar):
 *   - Gradle test görevi (./gradlew test)
 */
package com.eren.smartexpense.ui.scan

import com.eren.smartexpense.R
import com.eren.smartexpense.data.receipt.ReceiptScanException
import org.junit.Assert.assertEquals
import org.junit.Test

class ScanErrorMessageTest {

    // R.string.xxx bir Int'tir (kaynağın numarası); iki numarayı karşılaştırmak yeterli.
    @Test
    fun noApiKey_mapsToNoKeyMessage() {
        assertEquals(R.string.scan_error_no_key, scanErrorMessage(ReceiptScanException.NoApiKey()))
    }

    @Test
    fun invalidKey_mapsToInvalidKeyMessage() {
        assertEquals(R.string.scan_error_invalid_key, scanErrorMessage(ReceiptScanException.InvalidKey()))
    }

    @Test
    fun network_mapsToNetworkMessage() {
        assertEquals(R.string.scan_error_network, scanErrorMessage(ReceiptScanException.Network()))
    }

    // Bakiye bitti / Claude yoğun: kullanıcı sorunu fişte aramasın.
    @Test
    fun unavailable_mapsToUnavailableMessage() {
        assertEquals(R.string.scan_error_unavailable, scanErrorMessage(ReceiptScanException.Unavailable()))
    }

    @Test
    fun unreadable_mapsToUnreadableMessage() {
        assertEquals(R.string.scan_error_unreadable, scanErrorMessage(ReceiptScanException.Unreadable()))
    }

    // Tanımadığımız bir hata (ör. IllegalStateException) genel mesaja düşmeli.
    @Test
    fun unknownError_mapsToUnreadableMessage() {
        assertEquals(R.string.scan_error_unreadable, scanErrorMessage(IllegalStateException()))
    }

    // scanErrorKind: hata alt sayfası (ScanErrorSheet) türe göre çizilir; her tür doğru eşlenmeli.
    @Test
    fun errorKinds_mapToTheirScanErrorKind() {
        assertEquals(ScanErrorKind.NO_API_KEY, scanErrorKind(ReceiptScanException.NoApiKey()))
        assertEquals(ScanErrorKind.INVALID_KEY, scanErrorKind(ReceiptScanException.InvalidKey()))
        assertEquals(ScanErrorKind.NETWORK, scanErrorKind(ReceiptScanException.Network()))
        assertEquals(ScanErrorKind.UNAVAILABLE, scanErrorKind(ReceiptScanException.Unavailable()))
        assertEquals(ScanErrorKind.UNREADABLE, scanErrorKind(ReceiptScanException.Unreadable()))
        assertEquals(ScanErrorKind.UNREADABLE, scanErrorKind(IllegalStateException()))
    }
}
