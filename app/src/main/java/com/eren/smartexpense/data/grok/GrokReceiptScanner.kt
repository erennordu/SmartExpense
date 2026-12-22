/*
 * GrokReceiptScanner.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Fiş fotoğrafını Grok'a okutur ve cevabı ScannedReceipt'e (mağaza, tutar, tarih, kategori) çevirir.
 *   ReceiptScanner sözleşmesinin Grok ile çalışan uygulaması.
 *
 * Ne işe yarar:
 *   Fiş okumayı Claude'a geçmeden önce Grok ile denememizi sağlar. Talimat ve cevabı çözen kod Claude'unkiyle AYNI;
 *   burada farklı olan yalnızca kalıbın yazılışı ve isteği götüren sınıf (GrokClient).
 *
 * Kullandığı dosyalar:
 *   - data/receipt/ReceiptScanner.kt       -> uyguladığı sözleşme
 *   - data/receipt/ClaudeReceiptScanner.kt -> buildReceiptInstruction (ortak talimat), scannedReceiptFrom (ortak çözücü)
 *   - data/grok/GrokClient.kt              -> fotoğrafı ve talimatı Grok'a götürüp cevabı getirir
 *   - data/grok/GrokQuestionParser.kt      -> orNull: "değer ya da null" kalıbı
 *
 * Bu dosyayı kullananlar:
 *   - AppContainer.kt -> deneme süresince receiptScanner olarak bunu oluşturur
 *   - ui/scan/ReceiptScanViewModel.kt -> ReceiptScanner sözleşmesi üzerinden çağırır (arkada Grok olduğunu bilmez)
 *   - test/.../data/grok/GrokReceiptScannerTest.kt, GrokLiveTest.kt -> sahte ve gerçek Grok ile dener
 */
package com.eren.smartexpense.data.grok

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.receipt.ReceiptScanner
import com.eren.smartexpense.data.receipt.ScannedReceipt
import com.eren.smartexpense.data.receipt.UnreadableReason
import com.eren.smartexpense.data.receipt.buildReceiptInstruction
import com.eren.smartexpense.data.receipt.scannedReceiptFrom
import java.util.Locale

// languageLocale: "uygulamanın dili ne?" sorusunu cevaplayan fonksiyon; "Kontrol et" notu o dilde yazılsın diye.
class GrokReceiptScanner(
    private val client: GrokClient,
    private val languageLocale: () -> Locale = { Locale.forLanguageTag("tr") },
) : ReceiptScanner {

    override suspend fun scan(jpeg: ByteArray): ScannedReceipt =
        scannedReceiptFrom(client.ask(buildReceiptInstruction(languageLocale()), "receipt", grokReceiptSchema(), jpeg))
}

// Cevabın kalıbı; alanlar Claude'daki kalıpla (ClaudeReceiptScanner.buildOutputFormat) aynı olmalı.
internal fun grokReceiptSchema(): Map<String, Any?> {
    val text = mapOf("type" to "string")
    fun oneOf(names: List<String>) = mapOf("type" to "string", "enum" to names)
    val fields = mapOf(
        "storeName" to orNull(text),
        "total" to orNull(text),
        "date" to orNull(text),
        "category" to orNull(oneOf(Category.entries.map { it.name })),
        "uncertainFields" to mapOf("type" to "array", "items" to oneOf(listOf("storeName", "total", "date", "category"))),
        "uncertaintyNote" to orNull(text),
        "unreadableReason" to orNull(oneOf(UnreadableReason.entries.map { it.name })),
    )
    return mapOf(
        "type" to "object",
        "properties" to fields,
        "required" to fields.keys.toList(),
        "additionalProperties" to false,
    )
}
