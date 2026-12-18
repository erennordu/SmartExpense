/*
 * ReceiptScanner.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   İki şey tanımlar:
 *     - ReceiptScanner: "fiş fotoğrafını ver, okunan bilgileri al" sözleşmesi (interface)
 *     - ReceiptScanException: okuma başarısız olunca fırlatılan 5 hata türü
 *
 * Ne işe yarar:
 *   Fişi kimin okuduğunu (Claude mu, testteki sahte okuyucu mu, ileride bir sunucu mu) gizler.
 *   ViewModel sadece bu sözleşmeyi bilir; arkadaki sınıfı değiştirmek ViewModel'i ve ekranı etkilemez.
 *   Hata türleri ayrı olduğu için ekran her duruma uygun Türkçe mesajı seçebilir
 *   ("anahtar yok" başka, "internet yok" başka).
 *
 * Kullandığı dosyalar:
 *   - data/receipt/ScannedReceipt.kt -> scan'in döndürdüğü paket; UnreadableReason (Unreadable'ın taşıdığı neden)
 *
 * Bu dosyayı kullananlar:
 *   - data/receipt/ClaudeReceiptScanner.kt -> sözleşmeyi Claude API ile yerine getiren sınıf
 *   - test/.../data/receipt/ClaudeReceiptScannerTest.kt -> hata türlerini kontrol eder
 *   - data/receipt/ClaudeErrors.kt -> SDK hatalarını bu türlere çevirir
 *   - AppContainer.kt -> ClaudeReceiptScanner'ı oluşturup receiptScanner olarak saklar
 *   - data/ask/QuestionParser.kt ve ClaudeQuestionParser.kt -> soru sorma da aynı hata türlerini fırlatır
 *   - ui/scan/ReceiptScanViewModel.kt -> scan'i çağırır, fırlatılan hataları scanErrorMessage ile mesaja çevirir
 */
package com.eren.smartexpense.data.receipt

// interface: sadece "ne" yapılacağını söyler, "nasıl" yapılacağını söylemez (gövdesi yok).
// Bu sözleşmeyi kabul eden her sınıf (": ReceiptScanner" yazan) scan fonksiyonunu kendisi yazmak zorunda.
interface ReceiptScanner {

    // suspend: bu fonksiyon zaman alabilir (internet isteği birkaç saniye sürer). suspend fonksiyonlar
    // beklerken ekranı dondurmaz; ancak bir coroutine içinden çağrılabilir (Room'daki insert gibi).
    // ByteArray: fotoğrafın ham hali, baytların (0-255 arası küçük sayıların) listesi. JPEG dosyası
    // diskte de böyle durur.
    // Başarısız olursa ReceiptScanException türlerinden birini fırlatır.
    suspend fun scan(jpeg: ByteArray): ScannedReceipt
}

// Exception (istisna): "bir şeyler ters gitti" diye fırlatılan nesne. Fırlatılınca (throw) fonksiyon
// orada durur; çağıran yer try/catch ile yakalayıp ne yapacağına karar verir.
// sealed class: alt türleri SADECE bu dosyada tanımlanabilen sınıf. Böylece Kotlin bütün türleri bilir;
// else kolu olmayan bir "when (hata)" yazarsak ve yeni bir tür ekleyip o when'e eklemeyi unutursak
// derleyici hata verir (scanErrorMessage'daki iç when böyle yazıldı).
sealed class ReceiptScanException(message: String) : Exception(message) {
    // Not: adı "Receipt" ile başlasa da bu 5 hata türü her Claude çağrısı için geçerli (fiş okuma, soru çözme):
    // sorun hep aynı çeşitten; anahtar yok / geçersiz, internet yok, hizmet kullanılamıyor, cevap anlaşılmadı.
    // Alt türler: her biri ayrı bir sınıf. Fırlatırken yeni bir tane oluşturuyoruz: throw NoApiKey()
    class NoApiKey : ReceiptScanException("Claude API anahtarı tanımlı değil")         // local.properties'te yok
    class InvalidKey : ReceiptScanException("Claude API anahtarı geçersiz")             // Anthropic reddetti (401/403)
    class Network : ReceiptScanException("İnternet bağlantısı kurulamadı")              // istek gidemedi
    class Unavailable : ReceiptScanException("Claude şu an kullanılamıyor")            // bakiye bitti, limit doldu ya da Claude yoğun
    // reason: Claude nedenini söylediyse (karanlık, bulanık...) o; bilinmiyorsa null. Varsayılan null olduğu için
    // eski "Unreadable()" çağrıları aynen derlenir. val: dışarıdan e.reason diye okunabilsin.
    class Unreadable(val reason: UnreadableReason? = null) : ReceiptScanException("Fiş okunamadı") // cevap gelmedi ya da anlaşılmadı
}
