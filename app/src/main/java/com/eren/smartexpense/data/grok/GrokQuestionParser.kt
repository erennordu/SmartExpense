/*
 * GrokQuestionParser.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Asistana yazılan cümleyi ("Migros'a 250 TL ekle", "5 taksitle mobilya aldım") Grok'a çözdürür ve SpendingQuery'ye çevirir.
 *   QuestionParser sözleşmesinin Grok ile çalışan uygulaması. Projenin "çevirmeni".
 *
 * Ne işe yarar:
 *   Asistanı Claude'a geçmeden önce Grok ile denememizi sağlar. Talimat Claude'unkiyle AYNI: Grok'ta bulduğumuz bir
 *   talimat hatasını düzeltince Claude da düzelmiş olur.
 *   Gizlilik: Grok'a sadece yazılan cümle, bugünün tarihi ve talimat gider; kayıtlı harcamalar gitmez.
 *
 * Kullandığı dosyalar:
 *   - data/ask/QuestionParser.kt       -> uyguladığı sözleşme
 *   - data/ask/ClaudeQuestionParser.kt -> buildQuestionInstruction: ortak Türkçe talimat
 *   - data/grok/GrokClient.kt          -> isteği Grok'a götürüp cevabı getirir
 *   - data/ask/SpendingQueryParser.kt  -> parseSpendingQueryJson: JSON cevabı SpendingQuery'ye çevirir
 *   - data/model/Category.kt, data/ask/SpendingQuery.kt -> kalıptaki kategori ve tür listeleri
 *
 * Bu dosyayı kullananlar:
 *   - AppContainer.kt -> deneme süresince questionParser olarak bunu oluşturur
 *   - test/.../data/grok/GrokQuestionParserTest.kt, GrokLiveTest.kt -> sahte ve gerçek Grok ile dener
 */
package com.eren.smartexpense.data.grok

import com.eren.smartexpense.data.ask.QueryType
import com.eren.smartexpense.data.ask.QuestionParser
import com.eren.smartexpense.data.ask.SpendingQuery
import com.eren.smartexpense.data.ask.buildQuestionInstruction
import com.eren.smartexpense.data.ask.parseSpendingQueryJson
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.receipt.ReceiptScanException
import java.time.LocalDate

// today: "bugün hangi tarih?" sorusunu cevaplayan fonksiyon; testte sabit bir gün verebilmek için parametre.
class GrokQuestionParser(
    private val client: GrokClient,
    private val today: () -> LocalDate = LocalDate::now,
) : QuestionParser {

    override suspend fun parse(question: String): SpendingQuery {
        // think = false: cevaptan önce düşünmesin. Cümleyi alanlara ayırmak kolay bir iş ve kullanıcı sohbette hızlı cevap
        // bekler. Fiş okumada (GrokReceiptScanner.kt) düşünme açık kalır: orada doğruluk hızdan önemli.
        val reply = client.ask(buildQuestionInstruction(question, today()), "spending_query", grokQuestionSchema(), think = false)
        // JSON anlaşılamazsa null döner -> "soruyu anlayamadım".
        return parseSpendingQueryJson(reply) ?: throw ReceiptScanException.Unreadable()
    }
}

// "Şu tipte bir değer ya da null" kalıbı. Fiş kalıbı da (GrokReceiptScanner.kt) bunu kullanır.
internal fun orNull(type: Map<String, Any?>): Map<String, Any?> = mapOf("anyOf" to listOf(type, mapOf("type" to "null")))

// Cevabın kalıbı. Alanlar Claude'daki kalıpla aynı; fark "yazı ya da null" demenin yolu: Grok'ta anyOf
// ("şunlardan herhangi biri") kullanılır.
internal fun grokQuestionSchema(): Map<String, Any?> {
    val text = mapOf("type" to "string")
    val fields = mapOf(
        "type" to mapOf("type" to "string", "enum" to QueryType.entries.map { it.name }),
        "category" to orNull(mapOf("type" to "string", "enum" to Category.entries.map { it.name })),
        "store" to orNull(text),
        "from" to orNull(text),
        "to" to orNull(text),
        "compareFrom" to orNull(text),
        "compareTo" to orNull(text),
        "amountInKurus" to orNull(mapOf("type" to "integer")),
        "note" to orNull(text),
        "needsClarification" to mapOf("type" to "boolean"),
        // Taksit ve abonelik alanları: taksit sayısı, "tutar aylık mı?" ve ödeme günü.
        "installments" to orNull(mapOf("type" to "integer")),
        "amountIsMonthly" to mapOf("type" to "boolean"),
        "dayOfMonth" to orNull(mapOf("type" to "integer")),
    )
    return mapOf(
        "type" to "object",
        "properties" to fields,
        // Her alan zorunlu: kullanılmayan alan atlanmaz, null yazılır.
        "required" to fields.keys.toList(),
        "additionalProperties" to false,
    )
}
