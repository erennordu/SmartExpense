/*
 * ClaudeErrorsTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   claudeErrorToScanException'ı dener: Claude kütüphanesinin (SDK) fırlattığı hata, bizim doğru hata türümüze çevrilmeli.
 *
 * Ne işe yarar:
 *   Bakiye bitince ya da Claude yoğunken "Fiş okunamadı" denmesini önler. İnternete çıkmaz: SDK hataları elle kurulur.
 *
 * Kullandığı dosyalar:
 *   - main/.../data/receipt/ClaudeErrors.kt   -> test edilen fonksiyon
 *   - main/.../data/receipt/ReceiptScanner.kt -> ReceiptScanException türleri
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor; ./gradlew test ile çalışır.
 */
package com.eren.smartexpense.data.receipt

import com.anthropic.core.JsonValue
import com.anthropic.core.http.Headers
import com.anthropic.errors.AnthropicException
import com.anthropic.errors.AnthropicInvalidDataException
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.BadRequestException
import com.anthropic.errors.InternalServerException
import com.anthropic.errors.PermissionDeniedException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import org.junit.Assert.assertTrue
import org.junit.Test

class ClaudeErrorsTest {

    private val noHeaders = Headers.builder().build()
    private val emptyBody = JsonValue.from(emptyMap<String, String>())

    private fun convert(error: AnthropicException) = claudeErrorToScanException(error)

    // Bakiye bitince ya da koyduğumuz harcama limiti dolunca Claude 400 döndürür.
    @Test
    fun `400 bakiye bitti - hizmet kullanılamıyor`() {
        val error = BadRequestException.builder().headers(noHeaders).body(emptyBody).build()
        assertTrue(convert(error) is ReceiptScanException.Unavailable)
    }

    @Test
    fun `429 çok istek - hizmet kullanılamıyor`() {
        val error = RateLimitException.builder().headers(noHeaders).body(emptyBody).build()
        assertTrue(convert(error) is ReceiptScanException.Unavailable)
    }

    @Test
    fun `529 Claude yoğun - hizmet kullanılamıyor`() {
        val error = InternalServerException.builder().statusCode(529).headers(noHeaders).body(emptyBody).build()
        assertTrue(convert(error) is ReceiptScanException.Unavailable)
    }

    @Test
    fun `401 ve 403 - anahtar geçersiz`() {
        val unauthorized = UnauthorizedException.builder().headers(noHeaders).body(emptyBody).build()
        val denied = PermissionDeniedException.builder().headers(noHeaders).body(emptyBody).build()
        assertTrue(convert(unauthorized) is ReceiptScanException.InvalidKey)
        assertTrue(convert(denied) is ReceiptScanException.InvalidKey)
    }

    @Test
    fun `bağlantı hatası - internet yok`() {
        assertTrue(convert(AnthropicIoException("kopuk")) is ReceiptScanException.Network)
    }

    // Cevap geldi ama SDK onu çözemedi: hizmet çalışıyor, cevap anlaşılmadı.
    @Test
    fun `bozuk cevap - okunamadı`() {
        assertTrue(convert(AnthropicInvalidDataException("bozuk")) is ReceiptScanException.Unreadable)
    }
}
