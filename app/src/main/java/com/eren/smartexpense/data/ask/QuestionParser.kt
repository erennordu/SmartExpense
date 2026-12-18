/*
 * QuestionParser.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "Kullanıcının yazdığı soruyu ver, SpendingQuery (filtreli sorgu) al" sözleşmesini (interface) tanımlar.
 *
 * Ne işe yarar:
 *   Soruyu kimin anladığını (Claude mu, testteki sahte çözücü mü, ileride bir sunucu mu) gizler.
 *   Soru ekranı sadece bu sözleşmeyi bilir; arkadaki sınıf değişince ekran etkilenmez.
 *   Hata olursa ReceiptScanException türlerinden biri fırlatılır (ReceiptScanner ile aynı 5 tür).
 *
 * Kullandığı dosyalar:
 *   - data/ask/SpendingQuery.kt             -> parse'ın döndürdüğü paket
 *   - data/receipt/ReceiptScanner.kt        -> fırlatılan hata türleri (ReceiptScanException)
 *
 * Bu dosyayı kullananlar:
 *   - data/ask/ClaudeQuestionParser.kt -> sözleşmeyi Claude API ile yerine getiren sınıf
 *   - AppContainer.kt                  -> ClaudeQuestionParser'ı oluşturup questionParser olarak saklar
 *   - ui/ask/AskViewModel.kt           -> constructor'da bu sözleşmeyi alır, soruyu parse ile çözdürür
 */
package com.eren.smartexpense.data.ask

// interface: sadece "ne" yapılacağını söyler, "nasıl" yapılacağını söylemez (gövdesi yok).
interface QuestionParser {

    // suspend: internet isteği birkaç saniye sürer; suspend fonksiyon beklerken ekranı dondurmaz,
    // ama sadece bir coroutine içinden çağrılabilir.
    // Başarısız olursa ReceiptScanException türlerinden birini fırlatır.
    suspend fun parse(question: String): SpendingQuery
}
