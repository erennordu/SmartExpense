/*
 * AskErrorMessageTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   askErrorMessage'ın hatayı doğru mesaja çevirdiğini telefon olmadan dener:
 *     - anahtar yok / geçersiz / ağ hatası -> taramadaki mesajlar (scan_error_...)
 *     - "okunamadı" ve beklenmeyen her hata -> "Soruyu anlayamadım" mesajı (fiş mesajı değil)
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/ask/AskViewModel.kt -> askErrorMessage
 *   - data/receipt/ReceiptScanner.kt  -> ReceiptScanException türleri
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor; ./gradlew test ile çalışır.
 */
package com.eren.smartexpense.ui.ask

import com.eren.smartexpense.R
import com.eren.smartexpense.data.receipt.ReceiptScanException
import org.junit.Assert.assertEquals
import org.junit.Test

class AskErrorMessageTest {

    @Test
    fun `no api key uses scan message`() {
        assertEquals(R.string.scan_error_no_key, askErrorMessage(ReceiptScanException.NoApiKey()))
    }

    @Test
    fun `invalid key uses scan message`() {
        assertEquals(R.string.scan_error_invalid_key, askErrorMessage(ReceiptScanException.InvalidKey()))
    }

    @Test
    fun `network uses scan message`() {
        assertEquals(R.string.scan_error_network, askErrorMessage(ReceiptScanException.Network()))
    }

    @Test
    fun `unreadable maps to not understood`() {
        assertEquals(R.string.ask_error_not_understood, askErrorMessage(ReceiptScanException.Unreadable()))
    }

    @Test
    fun `unexpected exception maps to not understood`() {
        assertEquals(R.string.ask_error_not_understood, askErrorMessage(RuntimeException()))
    }
}
