/*
 * ClaudeErrors.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   claudeErrorToScanException: Claude kütüphanesinin (Anthropic SDK) fırlattığı hatayı bizim hata türümüze çevirir.
 *
 * Ne işe yarar:
 *   Ekran "anahtar geçersiz", "internet yok", "hizmet şu an kullanılamıyor" ve "okunamadı" durumlarını ayırabilir.
 *   Böylece bakiye bitince kullanıcı sorunu fişinde ya da sorusunda aramaz. Fiş okuma ve asistan aynı kuralı kullanır.
 *
 * Kullandığı dosyalar:
 *   - data/receipt/ReceiptScanner.kt -> ReceiptScanException türleri
 *   - Anthropic Java SDK             -> com.anthropic.errors.* hataları
 *
 * Bu dosyayı kullananlar:
 *   - data/receipt/ClaudeReceiptScanner.kt -> fiş okurken yakaladığı SDK hatasını çevirir
 *   - data/ask/ClaudeQuestionParser.kt     -> soru çözerken yakaladığı SDK hatasını çevirir
 *   - test/.../data/receipt/ClaudeErrorsTest.kt -> her hatanın doğru türe gittiğini dener
 */
package com.eren.smartexpense.data.receipt

import com.anthropic.errors.AnthropicException
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.PermissionDeniedException
import com.anthropic.errors.UnauthorizedException

// when yukarıdan aşağıya bakar, ilk uyan dalı seçer. 401 ve 403 de birer AnthropicServiceException olduğu için
// onları genel daldan ÖNCE yazmak zorundayız.
internal fun claudeErrorToScanException(error: AnthropicException): ReceiptScanException = when (error) {
    is UnauthorizedException, is PermissionDeniedException -> ReceiptScanException.InvalidKey() // 401, 403
    is AnthropicIoException -> ReceiptScanException.Network() // istek gidemedi / bağlantı koptu
    // Sunucu "hayır" dedi: bakiye bitti ya da harcama limiti doldu (400), çok istek (429), Claude yoğun (5xx).
    is AnthropicServiceException -> ReceiptScanException.Unavailable()
    // Kalanlar: cevap geldi ama SDK çözemedi.
    else -> ReceiptScanException.Unreadable()
}
