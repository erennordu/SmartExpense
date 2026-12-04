/*
 * ClaudeReceiptScannerTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ClaudeReceiptScanner'ın internete çıkmadan kontrol edilebilen kuralını dener:
 *   API anahtarı boşsa hemen NoApiKey hatası fırlatmalı.
 *
 * Ne işe yarar:
 *   Anahtar henüz yokken (projenin sonuna kadar böyle) uygulamanın boşuna istek atmadığını ve
 *   ekranın "anahtar henüz eklenmedi" diyebileceğini kanıtlar. Gerçek Claude isteği burada denenmez
 *   (anahtar ve internet ister); onu anahtarı aldığımızda emülatörde deneyeceğiz.
 *
 * Kullandığı dosyalar:
 *   - main/.../data/receipt/ClaudeReceiptScanner.kt -> test edilen sınıf
 *   - main/.../data/receipt/ReceiptScanner.kt       -> ReceiptScanException.NoApiKey
 *   - kotlinx-coroutines -> runBlocking (suspend fonksiyonu testten çağırmak için)
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor. Sadece ./gradlew test çalıştırıyor.
 */
package com.eren.smartexpense.data.receipt

import kotlinx.coroutines.runBlocking
import org.junit.Test

class ClaudeReceiptScannerTest {

    // expected = ...: "bu test, şu hata fırlatılırsa BAŞARILI sayılır". Hata fırlatılmazsa ya da
    // başka bir hata fırlatılırsa test kırmızı olur.
    // ::class -> sınıfın kendisi (nesnesi değil). JUnit hangi hatayı beklediğini böyle anlıyor.
    @Test(expected = ReceiptScanException.NoApiKey::class)
    fun `anahtar boşsa internete çıkmadan NoApiKey`() {
        // runBlocking: suspend fonksiyonu normal (suspend olmayan) bir yerden çağırmanın yolu.
        // İçindeki iş bitene kadar bekler. Uygulamada kullanılmaz (ekranı dondurur), testte uygundur.
        // byteArrayOf(1): içinde tek bayt olan sahte bir "fotoğraf"; anahtar kontrolü ona hiç bakmadan dönmeli.
        runBlocking {
            ClaudeReceiptScanner(apiKey = "").scan(byteArrayOf(1))
        }
    }

    @Test(expected = ReceiptScanException.NoApiKey::class)
    fun `sadece boşluktan oluşan anahtar da yok sayılır`() {
        runBlocking {
            ClaudeReceiptScanner(apiKey = "   ").scan(byteArrayOf(1))
        }
    }
}
